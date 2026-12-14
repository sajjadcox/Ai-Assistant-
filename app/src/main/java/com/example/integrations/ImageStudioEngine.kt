package com.example.integrations

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.core.DeviceInspector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class StudioTemplate(
    val label: String,
    val width: Int,
    val height: Int,
    val aspectLabel: String
) {
    SQUARE_ART("AI Artwork (1:1)", 1024, 1024, "1:1"),
    LOGO("Logo / Emblem", 1024, 1024, "1:1"),
    YOUTUBE_THUMBNAIL("YouTube Thumbnail", 1280, 720, "16:9"),
    POSTER("Poster / Flyer", 900, 1200, "3:4"),
    SOCIAL_BANNER("Social Graphic", 1200, 675, "16:9")
}

enum class PhotoFilterMode(val label: String) {
    NONE("Original"),
    ENHANCE("Auto Enhance"),
    GRAYSCALE("Mono"),
    SEPIA("Warm Vintage"),
    CYBER_TEAL("Cyber Teal")
}

class ImageStudioEngine(
    private val context: Context,
    private val deviceInspector: DeviceInspector
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val studioDir: File
        get() = File(context.filesDir, "studio_images").apply { if (!exists()) mkdirs() }

    suspend fun generateOnlineFree(
        prompt: String,
        template: StudioTemplate
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!deviceInspector.checkNetworkOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Device is offline. Switch to Offline Graphic Studio or connect to internet.")
            )
        }
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter an image prompt."))
        }

        val styledPrompt = when (template) {
            StudioTemplate.LOGO -> "minimalist vector emblem logo design, $cleanPrompt, clean background"
            StudioTemplate.YOUTUBE_THUMBNAIL -> "bold vibrant youtube thumbnail artwork, $cleanPrompt, high contrast"
            StudioTemplate.POSTER -> "editorial graphic poster design, $cleanPrompt, crisp composition"
            StudioTemplate.SOCIAL_BANNER -> "modern social media banner illustration, $cleanPrompt"
            StudioTemplate.SQUARE_ART -> cleanPrompt
        }

        val encoded = URLEncoder.encode(styledPrompt, "UTF-8")
        val url = "https://image.pollinations.ai/prompt/$encoded?width=${template.width}&height=${template.height}&nologo=true"

        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "ZARA-Android-Studio/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Free online generator returned HTTP ${resp.code}. Try Offline Graphic Studio.")
                    )
                }
                val bytes = resp.body?.bytes() ?: return@withContext Result.failure(
                    IllegalStateException("Empty image data received.")
                )
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: return@withContext Result.failure(IllegalStateException("Server did not return a valid image."))
                val file = saveBitmapInternal(decoded, "zara_ai_${System.currentTimeMillis()}.png")
                decoded.recycle()
                Result.success(file)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createOfflineGraphicComposition(
        titleText: String,
        template: StudioTemplate,
        primaryHex: Int = Color.parseColor("#22D3EE"),
        secondaryHex: Int = Color.parseColor("#0E1525"),
        accentHex: Int = Color.parseColor("#34D399")
    ): Result<File> = withContext(Dispatchers.Default) {
        runCatching {
            val w = template.width
            val h = template.height
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            // Procedural multi-stop atmospheric backdrop
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(secondaryHex, Color.parseColor("#0B132B"), Color.parseColor("#112240")),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

            // Radial aura
            val cx = w * 0.5f
            val cy = h * 0.45f
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, min(w, h) * 0.55f,
                    intArrayOf(adjustAlpha(primaryHex, 110), adjustAlpha(accentHex, 45), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, min(w, h) * 0.55f, glowPaint)

            // Geometric neural ring pattern
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = min(w, h) * 0.008f
                color = adjustAlpha(primaryHex, 180)
            }
            val baseRadius = min(w, h) * 0.24f
            canvas.drawCircle(cx, cy, baseRadius, ringPaint)
            ringPaint.color = adjustAlpha(accentHex, 130)
            ringPaint.strokeWidth = min(w, h) * 0.004f
            canvas.drawCircle(cx, cy, baseRadius * 1.28f, ringPaint)

            // Orbiting nodes
            val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex }
            for (i in 0 until 8) {
                val angle = Math.toRadians(i * 45.0)
                val nx = cx + (baseRadius * 1.28f * cos(angle)).toFloat()
                val ny = cy + (baseRadius * 1.28f * sin(angle)).toFloat()
                canvas.drawCircle(nx, ny, min(w, h) * 0.012f, nodePaint)
            }

            // Title / Emblem lettering
            val displayLabel = titleText.trim().ifEmpty { "ZARA" }.take(38)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = when (template) {
                    StudioTemplate.LOGO -> min(w, h) * 0.12f
                    StudioTemplate.YOUTUBE_THUMBNAIL -> h * 0.095f
                    else -> min(w, h) * 0.068f
                }
            }
            val textY = if (template == StudioTemplate.LOGO) cy + textPaint.textSize * 0.35f else h * 0.80f
            canvas.drawText(displayLabel, cx, textY, textPaint)

            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = adjustAlpha(primaryHex, 220)
                textAlign = Paint.Align.CENTER
                textSize = min(w, h) * 0.026f
            }
            canvas.drawText("${template.label} • ZARA Offline Studio", cx, h * 0.90f, subPaint)

            val file = saveBitmapInternal(bmp, "zara_studio_${System.currentTimeMillis()}.png")
            bmp.recycle()
            file
        }
    }

    suspend fun editImageFile(
        sourceFile: File,
        filterMode: PhotoFilterMode,
        brightness: Float,
        contrast: Float,
        cropRatio: Float?, // e.g., 1f, 16f/9f, 3f/4f, null = keep original
        targetWidth: Int? = null,
        backgroundReplaceHex: Int? = null
    ): Result<File> = withContext(Dispatchers.Default) {
        runCatching {
            val original = BitmapFactory.decodeFile(sourceFile.absolutePath)
                ?: throw IllegalStateException("Could not decode image for editing.")

            // 1. Optional aspect ratio center crop
            val cropped = if (cropRatio != null) {
                val srcRatio = original.width.toFloat() / original.height.toFloat()
                val (cw, ch) = if (srcRatio > cropRatio) {
                    (original.height * cropRatio).toInt() to original.height
                } else {
                    original.width to (original.width / cropRatio).toInt()
                }
                val x = ((original.width - cw) / 2).coerceAtLeast(0)
                val y = ((original.height - ch) / 2).coerceAtLeast(0)
                Bitmap.createBitmap(original, x, y, cw.coerceAtLeast(1), ch.coerceAtLeast(1))
            } else {
                original
            }

            // 2. Optional resize
            val resized = if (targetWidth != null && targetWidth in 128..2048 && targetWidth != cropped.width) {
                val aspect = cropped.height.toFloat() / cropped.width.toFloat()
                Bitmap.createScaledBitmap(cropped, targetWidth, (targetWidth * aspect).toInt().coerceAtLeast(1), true)
            } else {
                cropped
            }

            // 3. Apply ColorMatrix + optional backdrop matte frame
            val outBmp = Bitmap.createBitmap(resized.width, resized.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBmp)

            if (backgroundReplaceHex != null) {
                canvas.drawColor(backgroundReplaceHex)
            }

            val cm = ColorMatrix()
            when (filterMode) {
                PhotoFilterMode.NONE -> Unit
                PhotoFilterMode.ENHANCE -> {
                    val sat = ColorMatrix().apply { setSaturation(1.22f) }
                    cm.postConcat(sat)
                }
                PhotoFilterMode.GRAYSCALE -> cm.setSaturation(0f)
                PhotoFilterMode.SEPIA -> {
                    cm.setSaturation(0f)
                    val sepia = ColorMatrix(
                        floatArrayOf(
                            1.15f, 0f, 0f, 0f, 20f,
                            0f, 1.0f, 0f, 0f, 10f,
                            0f, 0f, 0.78f, 0f, -10f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                    cm.postConcat(sepia)
                }
                PhotoFilterMode.CYBER_TEAL -> {
                    val cyber = ColorMatrix(
                        floatArrayOf(
                            0.85f, 0f, 0f, 0f, -10f,
                            0f, 1.12f, 0f, 0f, 10f,
                            0f, 0.1f, 1.25f, 0f, 24f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                    cm.postConcat(cyber)
                }
            }

            val bOffset = (brightness - 1f) * 120f
            val cMatrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, bOffset,
                    0f, contrast, 0f, 0f, bOffset,
                    0f, 0f, contrast, 0f, bOffset,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            cm.postConcat(cMatrix)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(cm)
            }
            if (backgroundReplaceHex != null) {
                val pad = (min(resized.width, resized.height) * 0.06f)
                val destRect = RectF(pad, pad, resized.width - pad, resized.height - pad)
                canvas.drawBitmap(resized, null, destRect, paint)
            } else {
                canvas.drawBitmap(resized, 0f, 0f, paint)
            }

            val outFile = saveBitmapInternal(outBmp, "zara_edit_${System.currentTimeMillis()}.png")
            outBmp.recycle()
            if (resized !== cropped) resized.recycle()
            if (cropped !== original) cropped.recycle()
            original.recycle()
            outFile
        }
    }

    suspend fun saveUserSelectedImageLocally(uri: Uri): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                ?: throw IllegalStateException("Unable to decode selected image.")
            val file = saveBitmapInternal(bmp, "zara_import_${System.currentTimeMillis()}.png")
            bmp.recycle()
            file
        }
    }

    suspend fun exportToDeviceGallery(file: File): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = file.name
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ZARA")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore gallery entry.")

            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            "Saved to Pictures/ZARA/$fileName"
        }
    }

    fun shareImageFile(file: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share ZARA Studio Image").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun saveBitmapInternal(bitmap: Bitmap, fileName: String): File {
        val file = File(studioDir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        return file
    }

    private fun adjustAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
