package com.example.integrations

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

enum class ClipboardContentType {
    URL,
    PHONE_NUMBER,
    TEXT
}

data class ClipboardInsight(
    val rawText: String,
    val type: ClipboardContentType,
    val preview: String
)

/**
 * Foreground-only, privacy-safe clipboard inspector.
 * Android 10+ prohibits silent background clipboard access; this is only invoked when the
 * user returns to ZARA in foreground or explicitly taps Refresh. Never uploads silently.
 */
class ClipboardAssistant(private val context: Context) {

    private val clipboardManager =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    fun inspectCurrentClipboard(): ClipboardInsight? {
        return runCatching {
            val clip = clipboardManager.primaryClip ?: return null
            if (clip.itemCount == 0) return null
            val text = clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
            if (text.isEmpty() || text.length > 4000) return null
            classify(text)
        }.getOrNull()
    }

    fun copyToClipboard(label: String, text: String) {
        val clip = ClipData.newPlainText(label, text)
        clipboardManager.setPrimaryClip(clip)
    }

    companion object {
        fun classify(text: String): ClipboardInsight {
            val trimmed = text.trim()
            val urlRegex = Regex("""^(https?://\S+|www\.\S+)$""", RegexOption.IGNORE_CASE)
            val phoneRegex = Regex("""^\+?[\d\s\-()]{7,18}$""")

            val type = when {
                urlRegex.matches(trimmed) -> ClipboardContentType.URL
                phoneRegex.matches(trimmed) && trimmed.count { it.isDigit() } >= 7 -> ClipboardContentType.PHONE_NUMBER
                else -> ClipboardContentType.TEXT
            }
            val preview = if (trimmed.length > 80) trimmed.take(80) + "…" else trimmed
            return ClipboardInsight(rawText = trimmed, type = type, preview = preview)
        }
    }
}
