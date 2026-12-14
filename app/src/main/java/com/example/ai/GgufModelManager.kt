package com.example.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.core.DeviceInspector
import com.example.database.InstalledModelEntity
import com.example.database.ZaraRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class CompatibilityReport(
    val hasEnoughRam: Boolean,
    val hasEnoughStorage: Boolean,
    val availableRamGb: Double,
    val requiredRamGb: Double,
    val freeStorageBytes: Long,
    val requiredStorageBytes: Long
) {
    val isCompatible: Boolean get() = hasEnoughRam && hasEnoughStorage
}

class GgufModelManager(
    private val context: Context,
    private val deviceInspector: DeviceInspector,
    private val repository: ZaraRepository
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val modelsDir: File
        get() = File(context.filesDir, "gguf_models").apply { if (!exists()) mkdirs() }

    private val _downloadState = MutableStateFlow<ModelDownloadState>(ModelDownloadState.Idle)
    val downloadState: StateFlow<ModelDownloadState> = _downloadState.asStateFlow()

    @Volatile
    private var activeCall: Call? = null

    fun checkCompatibility(spec: GgufModelSpec): CompatibilityReport {
        val snapshot = deviceInspector.getHardwareSnapshot()
        val hasEnoughRam = snapshot.totalRamGb >= spec.minRamGb * 0.85
        val hasEnoughStorage = snapshot.freeStorageBytes >= (spec.sizeBytes + 256L * 1024L * 1024L)
        return CompatibilityReport(
            hasEnoughRam = hasEnoughRam,
            hasEnoughStorage = hasEnoughStorage,
            availableRamGb = snapshot.totalRamGb,
            requiredRamGb = spec.minRamGb,
            freeStorageBytes = snapshot.freeStorageBytes,
            requiredStorageBytes = spec.sizeBytes
        )
    }

    suspend fun downloadModel(spec: GgufModelSpec): Result<InstalledModelEntity> =
        withContext(Dispatchers.IO) {
            if (!deviceInspector.checkNetworkOnline()) {
                val msg = "No internet connection. Connect to Wi-Fi or mobile data to download ${spec.name}."
                _downloadState.value = ModelDownloadState.Failed(spec.id, msg)
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val compat = checkCompatibility(spec)
            if (!compat.hasEnoughStorage) {
                val needed = deviceInspector.formatBytes(spec.sizeBytes)
                val avail = deviceInspector.formatBytes(compat.freeStorageBytes)
                val msg = "Insufficient storage: needs $needed, available $avail."
                _downloadState.value = ModelDownloadState.Failed(spec.id, msg)
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val destFile = File(modelsDir, spec.fileName)
            val partFile = File(modelsDir, "${spec.fileName}.part")
            if (partFile.exists()) partFile.delete()

            _downloadState.value = ModelDownloadState.Downloading(
                modelId = spec.id,
                modelName = spec.name,
                progress = 0f,
                bytesRead = 0L,
                totalBytes = spec.sizeBytes
            )

            try {
                val request = Request.Builder()
                    .url(spec.downloadUrl)
                    .header("User-Agent", "ZARA-Android-Assistant/1.0")
                    .build()

                val call = httpClient.newCall(request)
                activeCall = call
                val response = call.execute()

                if (!response.isSuccessful) {
                    val err = "Download failed (HTTP ${response.code}). You can also import a local .gguf file."
                    _downloadState.value = ModelDownloadState.Failed(spec.id, err)
                    return@withContext Result.failure(IllegalStateException(err))
                }

                val body = response.body ?: throw IllegalStateException("Empty response body")
                val contentLength = body.contentLength().takeIf { it > 0 } ?: spec.sizeBytes

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var bytesReadTotal = 0L
                        var read: Int
                        var lastEmit = 0L
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            bytesReadTotal += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 180L) {
                                lastEmit = now
                                val pct = (bytesReadTotal.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                                _downloadState.value = ModelDownloadState.Downloading(
                                    modelId = spec.id,
                                    modelName = spec.name,
                                    progress = pct,
                                    bytesRead = bytesReadTotal,
                                    totalBytes = contentLength
                                )
                            }
                        }
                        output.flush()
                    }
                }

                if (!isValidGgufMagic(partFile)) {
                    partFile.delete()
                    val msg = "Downloaded file is not a valid GGUF model archive."
                    _downloadState.value = ModelDownloadState.Failed(spec.id, msg)
                    return@withContext Result.failure(IllegalArgumentException(msg))
                }

                if (destFile.exists()) destFile.delete()
                if (!partFile.renameTo(destFile)) {
                    partFile.copyTo(destFile, overwrite = true)
                    partFile.delete()
                }

                val entity = InstalledModelEntity(
                    id = spec.id,
                    name = spec.name,
                    family = spec.family.name,
                    fileName = spec.fileName,
                    localPath = destFile.absolutePath,
                    sizeBytes = destFile.length(),
                    minRamGb = spec.minRamGb,
                    contextLength = spec.recommendedContext,
                    license = spec.license,
                    isCustomImport = false
                )
                repository.upsertInstalledModel(entity)
                _downloadState.value = ModelDownloadState.Completed(spec.id)
                Result.success(entity)
            } catch (e: CancellationException) {
                partFile.delete()
                _downloadState.value = ModelDownloadState.Idle
                Result.failure(e)
            } catch (e: Exception) {
                partFile.delete()
                val msg = e.message ?: "Model download interrupted."
                _downloadState.value = ModelDownloadState.Failed(spec.id, msg)
                Result.failure(e)
            } finally {
                activeCall = null
            }
        }

    fun cancelDownload() {
        activeCall?.cancel()
        activeCall = null
        _downloadState.value = ModelDownloadState.Idle
    }

    suspend fun importLocalGguf(uri: Uri): Result<InstalledModelEntity> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val displayName = resolveFileName(uri) ?: "imported_model_${System.currentTimeMillis()}.gguf"
                if (!displayName.lowercase().endsWith(".gguf")) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Only .gguf model files are supported for secure local inference.")
                    )
                }

                // Verify magic header bytes before copying entire multi-GB file
                val headerOk = resolver.openInputStream(uri)?.use { stream ->
                    val magic = ByteArray(4)
                    val n = stream.read(magic)
                    n == 4 &&
                        magic[0] == 0x47.toByte() &&
                        magic[1] == 0x47.toByte() &&
                        magic[2] == 0x55.toByte() &&
                        magic[3] == 0x46.toByte()
                } ?: false

                if (!headerOk) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Invalid GGUF file header. Security check rejected this file.")
                    )
                }

                val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val destFile = File(modelsDir, safeName)
                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                } ?: return@withContext Result.failure(IllegalStateException("Unable to open selected file."))

                val guessedFamily = when {
                    safeName.contains("qwen", ignoreCase = true) -> ModelFamily.QWEN
                    safeName.contains("gemma", ignoreCase = true) -> ModelFamily.GEMMA
                    safeName.contains("llama", ignoreCase = true) -> ModelFamily.LLAMA
                    else -> ModelFamily.CUSTOM
                }

                val entity = InstalledModelEntity(
                    id = "custom_${safeName.lowercase()}",
                    name = safeName.removeSuffix(".gguf"),
                    family = guessedFamily.name,
                    fileName = safeName,
                    localPath = destFile.absolutePath,
                    sizeBytes = destFile.length(),
                    minRamGb = 2.0,
                    contextLength = 2048,
                    license = "User Imported GGUF",
                    isCustomImport = true
                )
                repository.upsertInstalledModel(entity)
                Result.success(entity)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun deleteModel(model: InstalledModelEntity) = withContext(Dispatchers.IO) {
        val file = File(model.localPath)
        if (file.exists()) file.delete()
        repository.deleteInstalledModel(model.id)
    }

    private fun isValidGgufMagic(file: File): Boolean {
        if (!file.exists() || file.length() < 16L) return false
        return runCatching {
            FileInputStream(file).use { fis ->
                val magic = ByteArray(4)
                fis.read(magic) == 4 &&
                    magic[0] == 0x47.toByte() &&
                    magic[1] == 0x47.toByte() &&
                    magic[2] == 0x55.toByte() &&
                    magic[3] == 0x46.toByte()
            }
        }.getOrDefault(false)
    }

    private fun resolveFileName(uri: Uri): String? {
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIdx >= 0) cursor.getString(nameIdx) else null
        }
    }
}
