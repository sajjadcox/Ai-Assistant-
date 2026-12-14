package com.example.integrations

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DeviceControlIntegration(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            _isTorchOn.value = enabled
        }
    }

    init {
        runCatching { cameraManager.registerTorchCallback(torchCallback, null) }
    }

    fun setFlashlight(enabled: Boolean): Result<Boolean> {
        return runCatching {
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: throw IllegalStateException("No camera flash hardware found on this device.")

            cameraManager.setTorchMode(cameraId, enabled)
            _isTorchOn.value = enabled
            enabled
        }
    }

    fun openSettingsScreen(action: String): Boolean {
        return runCatching {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            }.getOrDefault(false)
        }
    }

    fun openSystemCamera(): Boolean {
        return runCatching {
            val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun adjustVolume(streamType: Int = AudioManager.STREAM_MUSIC, direction: Int): String {
        val flag = AudioManager.FLAG_SHOW_UI
        return runCatching {
            when (direction) {
                AudioManager.ADJUST_RAISE -> audioManager.adjustStreamVolume(streamType, AudioManager.ADJUST_RAISE, flag)
                AudioManager.ADJUST_LOWER -> audioManager.adjustStreamVolume(streamType, AudioManager.ADJUST_LOWER, flag)
                AudioManager.ADJUST_MUTE -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        audioManager.adjustStreamVolume(streamType, AudioManager.ADJUST_MUTE, flag)
                    }
                }
                AudioManager.ADJUST_UNMUTE -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        audioManager.adjustStreamVolume(streamType, AudioManager.ADJUST_UNMUTE, flag)
                    }
                }
                else -> audioManager.adjustStreamVolume(streamType, AudioManager.ADJUST_SAME, flag)
            }
            val current = audioManager.getStreamVolume(streamType)
            val max = audioManager.getStreamMaxVolume(streamType)
            val pct = if (max > 0) (current * 100) / max else 0
            "Volume set to $pct% ($current/$max)."
        }.getOrElse {
            "Unable to adjust system volume: ${it.message}"
        }
    }

    fun getMediaVolumeProgress(): Float {
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return current.toFloat() / max.toFloat()
    }

    fun setMediaVolumeProgress(fraction: Float): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * max).toInt()
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        }
        return (target * 100) / max
    }

    data class InstalledAppInfo(
        val label: String,
        val packageName: String
    )

    fun getInstalledApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }
        return resolveInfos
            .map { info ->
                InstalledAppInfo(
                    label = info.loadLabel(pm).toString(),
                    packageName = info.activityInfo.packageName
                )
            }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun launchPackage(packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return true
    }

    fun launchInstalledApp(appQuery: String): Result<String> {
        val cleaned = appQuery.trim()
        val apps = getInstalledApps()
        val match = apps.firstOrNull {
            it.label.equals(cleaned, ignoreCase = true) || it.label.contains(cleaned, ignoreCase = true)
        } ?: return Result.failure(NoSuchElementException("App '$cleaned' not found or not visible."))

        return if (launchPackage(match.packageName)) {
            Result.success(match.label)
        } else {
            Result.failure(IllegalStateException("App '${match.label}' cannot be launched."))
        }
    }
}
