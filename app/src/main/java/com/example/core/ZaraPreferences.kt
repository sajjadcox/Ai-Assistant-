package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zaraDataStore: DataStore<Preferences> by preferencesDataStore(name = "zara_prefs")

enum class AppLanguage(val labelEn: String, val labelBn: String) {
    AUTO("Auto (BN + EN)", "স্বয়ংক্রিয় (বাংলা + ইংরেজি)"),
    BENGALI("বাংলা (Bengali)", "বাংলা"),
    ENGLISH("English", "ইংরেজি")
}

data class ZaraUserSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val appLanguage: AppLanguage = AppLanguage.AUTO,
    val ttsSpeed: Float = 1.0f,
    val ttsVoiceName: String = "",
    val autoSpeakReplies: Boolean = true,
    val conversationMode: Boolean = false,
    val wakeWordEnabled: Boolean = false,
    val directCallEnabled: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val activeModelId: String = "",
    val contextLength: Int = 2048,
    val customInstructions: String = "",
    val onlineAssistanceAllowed: Boolean = true,
    // Automation & privacy controls
    val autoExecuteSafeActions: Boolean = true,
    val confirmBeforeCall: Boolean = true,
    val confirmBeforeSms: Boolean = true,
    val clipboardSmartBarEnabled: Boolean = true,
    val batterySaverThreshold: Int = 20,
    val widgetShowWeather: Boolean = true,
    val widgetShowNews: Boolean = true,
    val widgetShowBattery: Boolean = true,
    val widgetShowReminders: Boolean = true,
    val defaultWeatherCity: String = "Dhaka",
    val defaultWeatherLat: Float = 23.8103f,
    val defaultWeatherLon: Float = 90.4125f
)

class ZaraPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val TTS_VOICE_NAME = stringPreferencesKey("tts_voice_name")
        val AUTO_SPEAK_REPLIES = booleanPreferencesKey("auto_speak_replies")
        val CONVERSATION_MODE = booleanPreferencesKey("conversation_mode")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val DIRECT_CALL_ENABLED = booleanPreferencesKey("direct_call_enabled")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val ACTIVE_MODEL_ID = stringPreferencesKey("active_model_id")
        val CONTEXT_LENGTH = intPreferencesKey("context_length")
        val CUSTOM_INSTRUCTIONS = stringPreferencesKey("custom_instructions")
        val ONLINE_ASSISTANCE_ALLOWED = booleanPreferencesKey("online_assistance_allowed")
        val AUTO_EXECUTE_SAFE = booleanPreferencesKey("auto_execute_safe")
        val CONFIRM_BEFORE_CALL = booleanPreferencesKey("confirm_before_call")
        val CONFIRM_BEFORE_SMS = booleanPreferencesKey("confirm_before_sms")
        val CLIPBOARD_SMART_BAR = booleanPreferencesKey("clipboard_smart_bar")
        val BATTERY_SAVER_THRESHOLD = intPreferencesKey("battery_saver_threshold")
        val WIDGET_SHOW_WEATHER = booleanPreferencesKey("widget_show_weather")
        val WIDGET_SHOW_NEWS = booleanPreferencesKey("widget_show_news")
        val WIDGET_SHOW_BATTERY = booleanPreferencesKey("widget_show_battery")
        val WIDGET_SHOW_REMINDERS = booleanPreferencesKey("widget_show_reminders")
        val DEFAULT_WEATHER_CITY = stringPreferencesKey("default_weather_city")
        val DEFAULT_WEATHER_LAT = floatPreferencesKey("default_weather_lat")
        val DEFAULT_WEATHER_LON = floatPreferencesKey("default_weather_lon")
    }

    val settingsFlow: Flow<ZaraUserSettings> = context.zaraDataStore.data.map { prefs ->
        ZaraUserSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            appLanguage = runCatching {
                AppLanguage.valueOf(prefs[Keys.APP_LANGUAGE] ?: AppLanguage.AUTO.name)
            }.getOrDefault(AppLanguage.AUTO),
            ttsSpeed = (prefs[Keys.TTS_SPEED] ?: 1.0f).coerceIn(0.6f, 1.8f),
            ttsVoiceName = prefs[Keys.TTS_VOICE_NAME] ?: "",
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK_REPLIES] ?: true,
            conversationMode = prefs[Keys.CONVERSATION_MODE] ?: false,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            directCallEnabled = prefs[Keys.DIRECT_CALL_ENABLED] ?: false,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
            activeModelId = prefs[Keys.ACTIVE_MODEL_ID] ?: "",
            contextLength = (prefs[Keys.CONTEXT_LENGTH] ?: 2048).coerceIn(512, 4096),
            customInstructions = prefs[Keys.CUSTOM_INSTRUCTIONS] ?: "",
            onlineAssistanceAllowed = prefs[Keys.ONLINE_ASSISTANCE_ALLOWED] ?: true,
            autoExecuteSafeActions = prefs[Keys.AUTO_EXECUTE_SAFE] ?: true,
            confirmBeforeCall = prefs[Keys.CONFIRM_BEFORE_CALL] ?: true,
            confirmBeforeSms = prefs[Keys.CONFIRM_BEFORE_SMS] ?: true,
            clipboardSmartBarEnabled = prefs[Keys.CLIPBOARD_SMART_BAR] ?: true,
            batterySaverThreshold = (prefs[Keys.BATTERY_SAVER_THRESHOLD] ?: 20).coerceIn(10, 50),
            widgetShowWeather = prefs[Keys.WIDGET_SHOW_WEATHER] ?: true,
            widgetShowNews = prefs[Keys.WIDGET_SHOW_NEWS] ?: true,
            widgetShowBattery = prefs[Keys.WIDGET_SHOW_BATTERY] ?: true,
            widgetShowReminders = prefs[Keys.WIDGET_SHOW_REMINDERS] ?: true,
            defaultWeatherCity = prefs[Keys.DEFAULT_WEATHER_CITY] ?: "Dhaka",
            defaultWeatherLat = prefs[Keys.DEFAULT_WEATHER_LAT] ?: 23.8103f,
            defaultWeatherLon = prefs[Keys.DEFAULT_WEATHER_LON] ?: 90.4125f
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.zaraDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.zaraDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setTtsSpeed(speed: Float) {
        context.zaraDataStore.edit { it[Keys.TTS_SPEED] = speed.coerceIn(0.6f, 1.8f) }
    }

    suspend fun setTtsVoiceName(voiceName: String) {
        context.zaraDataStore.edit { it[Keys.TTS_VOICE_NAME] = voiceName }
    }

    suspend fun setAutoSpeakReplies(enabled: Boolean) {
        context.zaraDataStore.edit { it[Keys.AUTO_SPEAK_REPLIES] = enabled }
    }

    suspend fun setConversationMode(enabled: Boolean) {
        context.zaraDataStore.edit { it[Keys.CONVERSATION_MODE] = enabled }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.zaraDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setDirectCallEnabled(enabled: Boolean) {
        context.zaraDataStore.edit { it[Keys.DIRECT_CALL_ENABLED] = enabled }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.zaraDataStore.edit { it[Keys.BIOMETRIC_LOCK_ENABLED] = enabled }
    }

    suspend fun setActiveModelId(modelId: String) {
        context.zaraDataStore.edit { it[Keys.ACTIVE_MODEL_ID] = modelId }
    }

    suspend fun setContextLength(length: Int) {
        context.zaraDataStore.edit { it[Keys.CONTEXT_LENGTH] = length.coerceIn(512, 4096) }
    }

    suspend fun setCustomInstructions(instructions: String) {
        context.zaraDataStore.edit { it[Keys.CUSTOM_INSTRUCTIONS] = instructions }
    }

    suspend fun setOnlineAssistanceAllowed(allowed: Boolean) {
        context.zaraDataStore.edit { it[Keys.ONLINE_ASSISTANCE_ALLOWED] = allowed }
    }

    suspend fun setAutoExecuteSafeActions(enabled: Boolean) {
        context.zaraDataStore.edit { it[Keys.AUTO_EXECUTE_SAFE] = enabled }
    }

    suspend fun setConfirmBeforeCall(enabled: Boolean) {
        context.zaraDataStore.edit { it[Keys.CONFIRM_BEFORE_CALL] = enabled }
    }

    suspend fun setConfirmBeforeSms(enabled: Boolean) {
        context.zaraDataStore.edit { it[Keys.CONFIRM_BEFORE_SMS] = enabled }
    }

    suspend fun setClipboardSmartBarEnabled(enabled: Boolean) {
        context.zaraDataStore.edit { it[Keys.CLIPBOARD_SMART_BAR] = enabled }
    }

    suspend fun setBatterySaverThreshold(pct: Int) {
        context.zaraDataStore.edit { it[Keys.BATTERY_SAVER_THRESHOLD] = pct.coerceIn(10, 50) }
    }

    suspend fun setWidgetConfig(showWeather: Boolean, showNews: Boolean, showBattery: Boolean, showReminders: Boolean) {
        context.zaraDataStore.edit {
            it[Keys.WIDGET_SHOW_WEATHER] = showWeather
            it[Keys.WIDGET_SHOW_NEWS] = showNews
            it[Keys.WIDGET_SHOW_BATTERY] = showBattery
            it[Keys.WIDGET_SHOW_REMINDERS] = showReminders
        }
    }

    suspend fun setWeatherLocation(city: String, lat: Float, lon: Float) {
        context.zaraDataStore.edit {
            it[Keys.DEFAULT_WEATHER_CITY] = city.ifBlank { "Dhaka" }
            it[Keys.DEFAULT_WEATHER_LAT] = lat
            it[Keys.DEFAULT_WEATHER_LON] = lon
        }
    }
}
