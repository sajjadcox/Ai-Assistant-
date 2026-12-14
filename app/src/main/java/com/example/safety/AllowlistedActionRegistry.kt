package com.example.safety

import com.example.integrations.ContactMatch

enum class AllowlistedActionId {
    CALL_CONTACT,
    CALL_NUMBER,
    OPEN_RECENT_CALLS,
    WEB_SEARCH_GOOGLE,
    WEB_SEARCH_BING,
    READ_WEBPAGE,
    COMPARE_WEBPAGES,
    YOUTUBE_PLAY_SEARCH,
    GENERATE_IMAGE,
    OPEN_VISION_SCANNER,
    OPEN_DOCUMENT_READER,
    SET_ALARM,
    SET_TIMER,
    CREATE_REMINDER,
    ADD_TODO,
    OPEN_SETTINGS_WIFI,
    OPEN_SETTINGS_BLUETOOTH,
    OPEN_SETTINGS_MAIN,
    OPEN_SETTINGS_NOTIFICATIONS,
    OPEN_SETTINGS_DISPLAY,
    OPEN_CAMERA,
    TOGGLE_FLASHLIGHT,
    VOLUME_UP,
    VOLUME_DOWN,
    VOLUME_MUTE,
    READ_BATTERY,
    READ_STORAGE,
    LAUNCH_APP,
    SAVE_MEMORY,
    MATH_CALCULATION,
    CONVERSATIONAL_AI
}

sealed interface AssistantUiPrompt {
    data class ConfirmCall(
        val targetName: String,
        val phoneNumber: String,
        val useDirectCall: Boolean
    ) : AssistantUiPrompt

    data class DisambiguateContacts(
        val query: String,
        val matches: List<ContactMatch>
    ) : AssistantUiPrompt

    data class RequestRuntimePermission(
        val permission: String,
        val rationaleBn: String,
        val rationaleEn: String,
        val pendingCommand: String
    ) : AssistantUiPrompt

    data class ConfirmSms(
        val recipient: String,
        val message: String
    ) : AssistantUiPrompt
}

object SafeMathEvaluator {
    fun tryEvaluate(input: String): Double? {
        val cleaned = input
            .replace("×", "*")
            .replace("÷", "/")
            .replace(Regex("[^0-9.+\\-*/()\\s]"), "")
            .trim()
        if (cleaned.isEmpty() || !cleaned.any { it in "+-*/" } || !cleaned.any { it.isDigit() }) {
            return null
        }
        return runCatching { Parser(cleaned).parseExpression() }.getOrNull()
    }

    private class Parser(private val src: String) {
        private var pos = -1
        private var ch = 0

        private fun nextChar() {
            ch = if (++pos < src.length) src[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parseExpression(): Double {
            nextChar()
            val x = parseAddSub()
            if (pos < src.length) throw IllegalArgumentException("Unexpected char")
            return x
        }

        private fun parseAddSub(): Double {
            var x = parseMulDiv()
            while (true) {
                x = when {
                    eat('+'.code) -> x + parseMulDiv()
                    eat('-'.code) -> x - parseMulDiv()
                    else -> return x
                }
            }
        }

        private fun parseMulDiv(): Double {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*'.code) -> x * parseFactor()
                    eat('/'.code) -> {
                        val d = parseFactor()
                        if (d == 0.0) throw ArithmeticException("Division by zero")
                        x / d
                    }
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()
            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = parseAddSub()
                if (!eat(')'.code)) throw IllegalArgumentException("Missing )")
            } else if (ch in '0'.code..'9'.code || ch == '.'.code) {
                while (ch in '0'.code..'9'.code || ch == '.'.code) nextChar()
                x = src.substring(startPos, pos).toDouble()
            } else {
                throw IllegalArgumentException("Unexpected token")
            }
            return x
        }
    }
}
