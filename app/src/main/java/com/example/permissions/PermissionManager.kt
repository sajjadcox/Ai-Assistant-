package com.example.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

data class ZaraPermissionStatus(
    val permission: String,
    val titleEn: String,
    val titleBn: String,
    val purposeEn: String,
    val purposeBn: String,
    val isGranted: Boolean,
    val isRequiredAtRuntime: Boolean = true
)

class PermissionManager(private val context: Context) {

    fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun getAllPermissionStatuses(): List<ZaraPermissionStatus> {
        val list = mutableListOf(
            ZaraPermissionStatus(
                permission = Manifest.permission.RECORD_AUDIO,
                titleEn = "Microphone (Voice Commands)",
                titleBn = "মাইক্রোফোন (ভয়েস কমান্ড)",
                purposeEn = "Used only when you tap Push-to-Talk or enable opt-in wake word.",
                purposeBn = "শুধুমাত্র আপনি মাইক বাটনে চাপ দিলে কথা শোনার জন্য ব্যবহৃত হয়।",
                isGranted = isGranted(Manifest.permission.RECORD_AUDIO)
            ),
            ZaraPermissionStatus(
                permission = Manifest.permission.READ_CONTACTS,
                titleEn = "Contacts (Smart Calling)",
                titleBn = "কনট্যাক্টস (স্মার্ট কলিং)",
                purposeEn = "Lets ZARA find people by name when you say 'মাকে ফোন করো'.",
                purposeBn = "নাম ধরে ফোন করার কমান্ড দিলে কনট্যাক্ট খুঁজে বের করতে সাহায্য করে।",
                isGranted = isGranted(Manifest.permission.READ_CONTACTS)
            ),
            ZaraPermissionStatus(
                permission = Manifest.permission.CALL_PHONE,
                titleEn = "Direct Phone Call (Optional)",
                titleBn = "ডাইরেক্ট ফোন কল (ঐচ্ছিক)",
                purposeEn = "Only needed if you turn on Direct Call instead of the default Dialer.",
                purposeBn = "ডিফল্ট ডায়ালারের বদলে সরাসরি কল করতে চাইলে প্রয়োজন হয়।",
                isGranted = isGranted(Manifest.permission.CALL_PHONE)
            ),
            ZaraPermissionStatus(
                permission = Manifest.permission.CAMERA,
                titleEn = "Camera (AI Vision & Scanning)",
                titleBn = "ক্যামেরা (ভিশন ও স্ক্যানিং)",
                purposeEn = "Captures photos for on-device OCR, object recognition, and QR scanning.",
                purposeBn = "ছবি থেকে লেখা পড়া, QR স্ক্যান ও অবজেক্ট চেনার জন্য ব্যবহৃত হয়।",
                isGranted = isGranted(Manifest.permission.CAMERA)
            )
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(
                ZaraPermissionStatus(
                    permission = Manifest.permission.POST_NOTIFICATIONS,
                    titleEn = "Notifications (Reminders)",
                    titleBn = "নোটিফিকেশন (রিমাইন্ডার)",
                    purposeEn = "Shows your scheduled reminders and daily routine alerts.",
                    purposeBn = "নির্ধারিত সময়ে রিমাইন্ডার অ্যালার্ট দেখানোর জন্য ব্যবহৃত হয়।",
                    isGranted = isGranted(Manifest.permission.POST_NOTIFICATIONS)
                )
            )
        }
        return list
    }

    fun openAppPermissionSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
