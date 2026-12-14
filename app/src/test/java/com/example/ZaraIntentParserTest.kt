package com.example

import com.example.domain.BilingualIntentParser
import com.example.domain.ParsedCommand
import com.example.integrations.ClipboardAssistant
import com.example.integrations.ClipboardContentType
import com.example.integrations.SearchEngineTarget
import com.example.safety.SafeMathEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZaraIntentParserTest {

    @Test
    fun parsesBengaliCallingCommands() {
        val momCall = BilingualIntentParser.parse("মাকে ফোন করো")
        assertTrue(momCall is ParsedCommand.CallContact)
        assertEquals("মা", (momCall as ParsedCommand.CallContact).contactQuery)

        val numCall = BilingualIntentParser.parse("এই নম্বরে কল করো 01712345678")
        assertTrue(numCall is ParsedCommand.CallNumber)
        assertEquals("01712345678", (numCall as ParsedCommand.CallNumber).number)

        val recent = BilingualIntentParser.parse("আমার Recent Calls দেখাও")
        assertTrue(recent is ParsedCommand.OpenRecentCalls)
    }

    @Test
    fun parsesSearchAndYoutubeAndDeviceCommands() {
        val google = BilingualIntentParser.parse("Google-এ Python programming শেখার উপায় সার্চ করো")
        assertTrue(google is ParsedCommand.WebSearch)
        assertEquals(SearchEngineTarget.GOOGLE, (google as ParsedCommand.WebSearch).engine)

        val yt = BilingualIntentParser.parse("YouTube-এ একটা বাংলা গান চালাও")
        assertTrue(yt is ParsedCommand.YouTube)

        val wifi = BilingualIntentParser.parse("Wi-Fi সেটিংস খোলো")
        assertTrue(wifi is ParsedCommand.OpenWifi)

        val alarm = BilingualIntentParser.parse("আগামীকাল সকাল ৭টায় অ্যালার্ম দাও")
        assertTrue(alarm is ParsedCommand.SetAlarm)
        assertEquals(7, (alarm as ParsedCommand.SetAlarm).hour24)
    }

    @Test
    fun evaluatesMathSafely() {
        val result = SafeMathEvaluator.tryEvaluate("(25 * 4) + 12 / 3")
        assertEquals(104.0, result!!, 0.0001)
    }

    @Test
    fun parsesBanglishAndNewsAndTranslateCommands() {
        val momBanglish = BilingualIntentParser.parse("ma ke phone koro")
        assertTrue(momBanglish is ParsedCommand.CallContact)
        assertEquals("মা", (momBanglish as ParsedCommand.CallContact).contactQuery)

        val newsBn = BilingualIntentParser.parse("আজকের খবর বলো")
        assertTrue(newsBn is ParsedCommand.FetchNews)
        assertTrue((newsBn as ParsedCommand.FetchNews).isBengali)

        val newsBanglish = BilingualIntentParser.parse("ajker khobor bolo")
        assertTrue(newsBanglish is ParsedCommand.FetchNews)
        assertTrue((newsBanglish as ParsedCommand.FetchNews).isBengali)

        val tr = BilingualIntentParser.parse("translate Hello world to bengali")
        assertTrue(tr is ParsedCommand.TranslateText)
        assertEquals("en", (tr as ParsedCommand.TranslateText).sourceLang)
        assertEquals("bn", tr.targetLang)
    }

    @Test
    fun splitsChainedCommandsInBengaliAndEnglish() {
        val bnParts = BilingualIntentParser.splitChainedCommands("Wi-Fi সেটিংস খোলো এবং আজকের আবহাওয়া বলো")
        assertEquals(2, bnParts.size)
        assertEquals("Wi-Fi সেটিংস খোলো", bnParts[0])
        assertEquals("আজকের আবহাওয়া বলো", bnParts[1])

        val enParts = BilingualIntentParser.splitChainedCommands("morning briefing then next song")
        assertEquals(2, enParts.size)
        assertTrue(BilingualIntentParser.parse(enParts[0]) is ParsedCommand.GetBriefing)
        assertTrue(BilingualIntentParser.parse(enParts[1]) is ParsedCommand.MediaControl)
    }

    @Test
    fun parsesAutomationMediaWeatherSmsAndNotificationIntents() {
        val weather = BilingualIntentParser.parse("আজকের আবহাওয়া কেমন")
        assertTrue(weather is ParsedCommand.GetWeather)

        val briefing = BilingualIntentParser.parse("সকালের ব্রিফিং দাও")
        assertTrue(briefing is ParsedCommand.GetBriefing)

        val notif = BilingualIntentParser.parse("নোটিফিকেশন পড়ে শোনাও")
        assertTrue(notif is ParsedCommand.ReadNotifications)

        val notifSettings = BilingualIntentParser.parse("নোটিফিকেশন সেটিংস খোলো")
        assertTrue(notifSettings is ParsedCommand.OpenNotifications)

        val saver = BilingualIntentParser.parse("ব্যাটারি সেভার চালু করো")
        assertTrue(saver is ParsedCommand.OpenBatterySaver)

        val nextSong = BilingualIntentParser.parse("পরের গান চালাও")
        assertEquals("NEXT", (nextSong as ParsedCommand.MediaControl).action)

        val sms = BilingualIntentParser.parse("sms 01712345678 আমি আসছি")
        assertTrue(sms is ParsedCommand.SendSms)
        assertEquals("01712345678", (sms as ParsedCommand.SendSms).recipient)
        assertEquals("আমি আসছি", sms.message)
    }

    @Test
    fun classifiesClipboardContentAccurately() {
        val url = ClipboardAssistant.classify("https://example.com/article")
        assertEquals(ClipboardContentType.URL, url.type)

        val phone = ClipboardAssistant.classify("+880 1712-345678")
        assertEquals(ClipboardContentType.PHONE_NUMBER, phone.type)

        val text = ClipboardAssistant.classify("আজকে বাজারে যেতে হবে")
        assertEquals(ClipboardContentType.TEXT, text.type)
    }
}
