package com.example.domain

import android.media.AudioManager
import com.example.integrations.SearchEngineTarget
import java.util.Calendar

sealed interface ParsedCommand {
    data class CallNumber(val number: String) : ParsedCommand
    data class CallContact(val contactQuery: String) : ParsedCommand
    data object OpenRecentCalls : ParsedCommand
    data class SearchContact(val query: String) : ParsedCommand

    data class WebSearch(val query: String, val engine: SearchEngineTarget) : ParsedCommand
    data class FetchNews(val isBengali: Boolean) : ParsedCommand
    data class ReadWebpage(val url: String) : ParsedCommand
    data class CompareWebpages(val url1: String, val url2: String) : ParsedCommand
    data class YouTube(val queryOrUrl: String) : ParsedCommand
    data class TranslateText(val text: String, val sourceLang: String, val targetLang: String) : ParsedCommand

    data class GenerateImage(val prompt: String) : ParsedCommand
    data object OpenVision : ParsedCommand
    data object OpenDocument : ParsedCommand

    data class SetAlarm(val hour24: Int, val minute: Int, val label: String, val repeatDaily: Boolean) : ParsedCommand
    data class SetTimer(val seconds: Int, val label: String) : ParsedCommand
    data class CreateReminder(val title: String, val triggerAtMillis: Long, val repeatDaily: Boolean) : ParsedCommand

    data object OpenWifi : ParsedCommand
    data object OpenBluetooth : ParsedCommand
    data object OpenDisplay : ParsedCommand
    data object OpenNotifications : ParsedCommand
    data object OpenSettings : ParsedCommand
    data object OpenCamera : ParsedCommand
    data class ToggleFlashlight(val on: Boolean) : ParsedCommand
    data class AdjustVolume(val direction: Int) : ParsedCommand
    data object ReadBattery : ParsedCommand
    data object ReadStorage : ParsedCommand
    data class LaunchApp(val appName: String) : ParsedCommand

    data class SaveMemory(val content: String) : ParsedCommand
    data class MathCalc(val raw: String) : ParsedCommand
    data class SendSms(val recipient: String, val message: String) : ParsedCommand
    data class MediaControl(val action: String) : ParsedCommand // "PLAY_PAUSE", "NEXT", "PREVIOUS", "STOP"
    data object ReadNotifications : ParsedCommand
    data object OpenBatterySaver : ParsedCommand
    data object GetWeather : ParsedCommand
    data object GetBriefing : ParsedCommand
    data class Conversational(val prompt: String) : ParsedCommand
}

object BilingualIntentParser {

    fun isBengaliText(text: String): Boolean = text.any { it in '\u0980'..'\u09FF' }

    fun splitChainedCommands(rawInput: String): List<String> {
        val parts = rawInput
            .split(Regex("""(?i)\s+(?:এবং|তারপর|ও তারপর|then|and then|and)\s+|;"""))
            .map { it.trim() }
            .filter { it.length >= 2 }
        return if (parts.size >= 2) parts else listOf(rawInput.trim()).filter { it.isNotEmpty() }
    }

    fun parse(rawInput: String): ParsedCommand {
        val input = rawInput.trim()
        val lower = input.lowercase()

        // 1. Recent calls
        if (lower.contains("recent call") || lower.contains("call history") ||
            lower.contains("কল হিস্ট্রি") || lower.contains("রিসেন্ট কল") ||
            lower.contains("recent call dekhao")
        ) {
            return ParsedCommand.OpenRecentCalls
        }

        // 1b. Morning Briefing / Daily Summary
        if (lower.contains("morning briefing") || lower.contains("daily briefing") ||
            lower.contains("সকালের ব্রিফিং") || lower.contains("আজকের ব্রিফিং") ||
            lower.contains("briefing")
        ) {
            return ParsedCommand.GetBriefing
        }

        // 1c. Weather
        if (lower.contains("weather") || lower.contains("আবহাওয়া") || lower.contains("আবহাওয়া") ||
            lower.contains("বৃষ্টি হবে") || lower.contains("তাপমাত্রা")
        ) {
            return ParsedCommand.GetWeather
        }

        // 1d. Read Notifications
        if (lower.contains("notification") || lower.contains("নোটিফিকেশন")) {
            if (lower.contains("settings") || lower.contains("সেটিংস")) {
                return ParsedCommand.OpenNotifications
            }
            return ParsedCommand.ReadNotifications
        }

        // 1e. Battery Saver
        if (lower.contains("battery saver") || lower.contains("power saver") ||
            lower.contains("ব্যাটারি সেভার") || lower.contains("চার্জ সেভ")
        ) {
            return ParsedCommand.OpenBatterySaver
        }

        // 1f. Media & Music Control
        if (lower.contains("next song") || lower.contains("next track") || lower.contains("পরের গান")) {
            return ParsedCommand.MediaControl("NEXT")
        }
        if (lower.contains("previous song") || lower.contains("prev track") || lower.contains("আগের গান")) {
            return ParsedCommand.MediaControl("PREVIOUS")
        }
        if (lower.contains("pause music") || lower.contains("resume music") ||
            lower.contains("play music") || lower.contains("গান থামাও") || lower.contains("মিউজিক থামাও")
        ) {
            return ParsedCommand.MediaControl("PLAY_PAUSE")
        }
        if (lower.contains("stop music") || lower.contains("গান বন্ধ করো")) {
            return ParsedCommand.MediaControl("STOP")
        }

        // 1g. SMS / Message Composer Handoff
        if (lower.startsWith("sms ") || lower.startsWith("text ") || lower.contains("মেসেজ পাঠা") ||
            lower.contains("sms পাঠা") || lower.contains("message dao")
        ) {
            val num = Regex("""(\+?\d[\d\s\-]{5,15}\d)""").find(input)?.value?.replace(Regex("[\\s\\-]"), "").orEmpty()
            val cleanedMsg = input
                .replace(Regex("(?i)(^sms|^text|মেসেজ পাঠাও|মেসেজ পাঠা|sms পাঠাও|message dao|বলে|লিখে)"), "")
                .replace(num, "")
                .trim()
            return ParsedCommand.SendSms(recipient = num, message = cleanedMsg)
        }

        // 2. Live News
        if (lower.contains("আজকের খবর") || lower.contains("খবর বলো") || lower.contains("খবর দাও") ||
            lower.contains("বাংলাদেশ সংবাদ") || lower.contains("today's news") ||
            lower.contains("todays news") || lower.contains("latest news") ||
            lower.contains("ajker khobor") || lower == "news"
        ) {
            return ParsedCommand.FetchNews(isBengaliText(input) || lower.contains("khobor"))
        }

        // 3. Compare two URLs
        val urls = Regex("""https?://\S+|(?:www\.)\S+""").findAll(input).map { it.value }.toList()
        if (urls.size >= 2 && (lower.contains("compare") || lower.contains("তুলনা"))) {
            return ParsedCommand.CompareWebpages(urls[0], urls[1])
        }

        // 4. YouTube URL or YouTube intent (BN + Banglish + EN)
        if (lower.contains("youtube.com") || lower.contains("youtu.be")) {
            return ParsedCommand.YouTube(urls.firstOrNull() ?: input)
        }
        if (lower.contains("youtube") || lower.contains("ইউটিউব") ||
            lower.contains("গান চালা") || lower.contains("ওয়াজ চালা") || lower.contains("ওয়াজ চালা") ||
            lower.contains("gaan chalao") || lower.contains("waz chalao")
        ) {
            val cleaned = input
                .replace(Regex("(?i)(on youtube|in youtube|youtube-এ|youtube এ|youtube e|youtube|ইউটিউবে|ইউটিউব-এ|ইউটিউব|খুলে দাও|চালাও|chalao|khuje dao|খুঁজে দাও|সার্চ করো|একটা|এই ভিডিওটি|খোলো|kholo|play|search|open)"), "")
                .trim()
            return ParsedCommand.YouTube(cleaned)
        }

        // 5. Read / Summarize webpage URL
        if (urls.size == 1 && (lower.contains("summarize") || lower.contains("read") ||
                lower.contains("open") || lower.contains("সারাংশ") || lower.contains("খোলো") || lower.contains("পড়ো"))
        ) {
            return ParsedCommand.ReadWebpage(urls.first())
        }

        // 6. Web Search (Google / Bing)
        if (lower.contains("bing") || lower.contains("বিং")) {
            return ParsedCommand.WebSearch(stripSearchNoise(input), SearchEngineTarget.BING)
        }
        if (lower.contains("google") || lower.contains("গুগল") ||
            lower.contains("সার্চ") || lower.contains("খুঁজে দাও") ||
            lower.contains("খুঁজে বের") || lower.contains("search ") ||
            lower.contains("khuje dao")
        ) {
            return ParsedCommand.WebSearch(stripSearchNoise(input), SearchEngineTarget.GOOGLE)
        }

        // 7. Translation
        if (lower.contains("অনুবাদ") || lower.startsWith("translate ") || lower.contains("translate to ")) {
            val toEn = lower.contains("english") || lower.contains("ইংরেজি")
            val toBn = lower.contains("bengali") || lower.contains("bangla") || lower.contains("বাংলা")
            val cleaned = input
                .replace(Regex("(?i)(translate|to bengali|to bangla|to english|into bengali|into english|বাংলায়|বাংলায়|ইংরেজিতে|অনুবাদ করো|অনুবাদ)"), "")
                .trim()
            if (cleaned.isNotEmpty()) {
                val src = if (isBengaliText(cleaned)) "bn" else "en"
                val tgt = when {
                    toEn -> "en"
                    toBn -> "bn"
                    src == "bn" -> "en"
                    else -> "bn"
                }
                return ParsedCommand.TranslateText(cleaned, src, tgt)
            }
        }

        // 8. Image Generation
        if (lower.contains("ছবি তৈরি") || lower.contains("ছবি বানা") || lower.contains("ইমেজ তৈরি") ||
            lower.contains("লোগো তৈরি") || lower.contains("থাম্বনেইল") ||
            lower.contains("chobi toiri") || lower.contains("chobi banao") ||
            lower.contains("generate image") || lower.contains("create image") ||
            lower.contains("make a logo") || lower.startsWith("draw ")
        ) {
            val prompt = input
                .replace(Regex("(?i)(আমার জন্য|একটা|ছবি তৈরি করো|ছবি বানাও|তৈরি করো|chobi toiri koro|chobi banao|generate an? image( of)?|create an? image( of)?|draw)"), "")
                .trim()
                .ifEmpty { input }
            return ParsedCommand.GenerateImage(prompt)
        }

        // 9. Camera / Vision OCR / QR
        if (lower.contains("কী লেখা আছে") || lower.contains("কি লেখা আছে") ||
            lower.contains("scan qr") || lower.contains("qr code") ||
            lower.contains("read text from image") || lower.contains("ocr") ||
            lower.contains("ছবি বিশ্লেষণ") || lower.contains("স্ক্যান করো")
        ) {
            return ParsedCommand.OpenVision
        }

        // 10. Document / PDF / File Assistant
        if (lower.contains("pdf") || lower.contains("docx") || lower.contains("csv") ||
            lower.contains("ডকুমেন্ট") || lower.contains("ফাইল পড়ো") || lower.contains("ফাইল পড়ো") ||
            lower.contains("open document") || lower.contains("summarize file")
        ) {
            return ParsedCommand.OpenDocument
        }

        // 11. Phone Calling (Bengali + Banglish + English)
        val isCallIntent = lower.contains("ফোন করো") || lower.contains("ফোন দাও") ||
            lower.contains("কল দাও") || lower.contains("কল করো") ||
            lower.contains("phone koro") || lower.contains("call dao") || lower.contains("call koro") ||
            lower.contains("call ") || lower.startsWith("dial ")
        if (isCallIntent) {
            val numMatch = Regex("""(\+?\d[\d\s\-]{5,15}\d)""").find(input)
            if (numMatch != null) {
                val cleanNum = numMatch.value.replace(Regex("[\\s\\-]"), "")
                return ParsedCommand.CallNumber(cleanNum)
            }
            val contactName = input
                .replace(Regex("(?i)(zara|জারা|কে|\\bke\\b|ফোন করো|ফোন দাও|কল দাও|কল করো|phone koro|call dao|call koro|এই নম্বরে|call|dial|please)"), "")
                .replace("-", " ")
                .trim()
            if (contactName.isNotEmpty()) {
                val mappedKin = when (contactName.lowercase()) {
                    "ma", "maa", "ammu", "mom", "mother" -> "মা"
                    "baba", "abbu", "dad", "father" -> "বাবা"
                    else -> contactName
                }
                return ParsedCommand.CallContact(mappedKin)
            }
        }

        // 12. Contact Search
        if (lower.contains("contact") || lower.contains("কনট্যাক্ট") || lower.contains("নম্বর খুঁজে")) {
            val q = input
                .replace(Regex("(?i)(find contact|search contact|কনট্যাক্ট|নম্বর খুঁজে দাও|খোঁজো)"), "")
                .trim()
            if (q.isNotEmpty()) return ParsedCommand.SearchContact(q)
        }

        // 13. Alarms, Timers, Reminders
        if (lower.contains("timer") || lower.contains("টাইমার")) {
            val secs = parseDurationSeconds(lower) ?: 60
            return ParsedCommand.SetTimer(secs, input)
        }
        if (lower.contains("alarm") || lower.contains("অ্যালার্ম") || lower.contains("এলার্ম")) {
            val (h, m) = parseHourMinute(input) ?: (7 to 0)
            val daily = lower.contains("প্রতিদিন") || lower.contains("every day") || lower.contains("daily")
            return ParsedCommand.SetAlarm(h, m, input, daily)
        }
        if (lower.contains("মনে করিয়ে") || lower.contains("মনে করিয়ে") ||
            lower.contains("remind me") || lower.contains("reminder")
        ) {
            val daily = lower.contains("প্রতিদিন") || lower.contains("every day") || lower.contains("daily")
            val (h, m) = parseHourMinute(input) ?: (9 to 0)
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, m)
                set(Calendar.SECOND, 0)
                if (lower.contains("আগামীকাল") || lower.contains("tomorrow") || timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            return ParsedCommand.CreateReminder(input, cal.timeInMillis, daily)
        }

        // 14. Device Control & Settings (BN + Banglish + EN)
        if (lower.contains("wi-fi") || lower.contains("wifi") || lower.contains("ওয়াইফাই") || lower.contains("ওয়াইফাই")) {
            return ParsedCommand.OpenWifi
        }
        if (lower.contains("bluetooth") || lower.contains("ব্লুটুথ")) {
            return ParsedCommand.OpenBluetooth
        }
        if (lower.contains("display settings") || lower.contains("ডিসপ্লে সেটিংস")) {
            return ParsedCommand.OpenDisplay
        }
        if (lower.contains("notification settings") || lower.contains("নোটিফিকেশন সেটিংস")) {
            return ParsedCommand.OpenNotifications
        }
        if (lower.contains("settings") || lower.contains("সেটিংস")) {
            return ParsedCommand.OpenSettings
        }
        if (lower.contains("flashlight") || lower.contains("torch") || lower.contains("ফ্ল্যাশলাইট") || lower.contains("টর্চ")) {
            val off = lower.contains("off") || lower.contains("বন্ধ") || lower.contains("নেভা") || lower.contains("bondho")
            return ParsedCommand.ToggleFlashlight(!off)
        }
        if (lower.contains("camera") || lower.contains("ক্যামেরা")) {
            return ParsedCommand.OpenCamera
        }
        if (lower.contains("volume") || lower.contains("ভলিউম") || lower.contains("সাউন্ড")) {
            return when {
                lower.contains("mute") || lower.contains("মিউট") -> ParsedCommand.AdjustVolume(AudioManager.ADJUST_MUTE)
                lower.contains("down") || lower.contains("lower") || lower.contains("কমা") || lower.contains("komao") -> ParsedCommand.AdjustVolume(AudioManager.ADJUST_LOWER)
                else -> ParsedCommand.AdjustVolume(AudioManager.ADJUST_RAISE)
            }
        }
        if (lower.contains("battery") || lower.contains("ব্যাটারি") || lower.contains("চার্জ কত")) {
            return ParsedCommand.ReadBattery
        }
        if (lower.contains("storage") || lower.contains("স্টোরেজ") || lower.contains("মেমোরি কত")) {
            return ParsedCommand.ReadStorage
        }
        if (lower.startsWith("open ") || lower.endsWith(" খোলো") || lower.endsWith(" ওপেন করো") || lower.endsWith(" kholo")) {
            val app = input
                .replace(Regex("(?i)(^open |খোলো$|ওপেন করো$|kholo$|অ্যাপ )"), "")
                .trim()
            if (app.isNotEmpty() && !app.contains("http")) {
                return ParsedCommand.LaunchApp(app)
            }
        }

        // 15. Save Personal Memory
        if (lower.startsWith("remember ") || lower.startsWith("মনে রেখো") || lower.startsWith("নোট করো")) {
            val content = input
                .replace(Regex("(?i)(^remember( that)?|^মনে রেখো|^নোট করো)"), "")
                .trim()
            return ParsedCommand.SaveMemory(content)
        }

        // 16. Math expression
        if (Regex("""\d+\s*[+\-*/×÷]\s*\d+""").containsMatchIn(input)) {
            return ParsedCommand.MathCalc(input)
        }

        return ParsedCommand.Conversational(input)
    }

    private fun stripSearchNoise(input: String): String {
        return input
            .replace(Regex("(?i)(google-এ|google এ|google e|google|গুগল-এ|গুগলে|bing-এ|bing এ|bing|সার্চ করো|খুঁজে দাও|খুঁজে বের করো|khuje dao|এটা|search for|search on|search)"), "")
            .trim()
            .ifEmpty { input.trim() }
    }

    private fun parseDurationSeconds(lower: String): Int? {
        val num = Regex("""(\d+)""").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: return null
        return when {
            lower.contains("hour") || lower.contains("ঘণ্টা") || lower.contains("ঘন্টা") -> num * 3600
            lower.contains("min") || lower.contains("মিনিট") -> num * 60
            else -> num
        }
    }

    private fun parseHourMinute(input: String): Pair<Int, Int>? {
        val converted = convertBengaliDigits(input)
        val colonMatch = Regex("""(\d{1,2}):(\d{2})\s*(am|pm|সকাল|বিকাল|রাত|দুপুর)?""", RegexOption.IGNORE_CASE).find(converted)
        if (colonMatch != null) {
            var h = colonMatch.groupValues[1].toIntOrNull() ?: return null
            val m = colonMatch.groupValues[2].toIntOrNull() ?: 0
            val period = colonMatch.groupValues[3].lowercase()
            h = applyPeriod(h, period)
            return h.coerceIn(0, 23) to m.coerceIn(0, 59)
        }
        val simpleMatch = Regex("""(\d{1,2})\s*(?:টায়|টা|tay|ta|am|pm)""", RegexOption.IGNORE_CASE).find(converted)
        if (simpleMatch != null) {
            var h = simpleMatch.groupValues[1].toIntOrNull() ?: return null
            val lower = converted.lowercase()
            val period = when {
                lower.contains("pm") || lower.contains("বিকাল") || lower.contains("সন্ধ্যা") || lower.contains("রাত") || lower.contains("দুপুর") -> "pm"
                lower.contains("am") || lower.contains("সকাল") || lower.contains("sokal") || lower.contains("ভোর") -> "am"
                else -> ""
            }
            h = applyPeriod(h, period)
            return h.coerceIn(0, 23) to 0
        }
        return null
    }

    private fun applyPeriod(hour: Int, period: String): Int {
        return when {
            (period == "pm" || period == "বিকাল" || period == "রাত" || period == "দুপুর") && hour in 1..11 -> hour + 12
            (period == "am" || period == "সকাল") && hour == 12 -> 0
            else -> hour
        }
    }

    private fun convertBengaliDigits(text: String): String {
        val map = mapOf('০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4', '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9')
        return buildString {
            text.forEach { ch -> append(map[ch] ?: ch) }
        }
    }
}
