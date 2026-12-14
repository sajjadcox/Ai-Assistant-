package com.example.integrations

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

data class ContactMatch(
    val id: String,
    val displayName: String,
    val phoneNumber: String,
    val typeLabel: String
)

sealed interface CallExecutionResult {
    data class DialerOpened(val targetName: String, val phoneNumber: String) : CallExecutionResult
    data class DirectCallStarted(val targetName: String, val phoneNumber: String) : CallExecutionResult
    data class DisambiguationNeeded(val query: String, val matches: List<ContactMatch>) : CallExecutionResult
    data class PermissionRequired(val permission: String, val reason: String) : CallExecutionResult
    data class NotFound(val query: String) : CallExecutionResult
    data class Error(val message: String) : CallExecutionResult
}

class PhoneCallIntegration(private val context: Context) {

    private val bengaliKinshipAliases = mapOf(
        "মা" to listOf("মা", "Ma", "Mom", "Mother", "Amma", "আম্মা", "Ammu", "আম্মু"),
        "বাবা" to listOf("বাবা", "Baba", "Dad", "Father", "Abbu", "আব্বু"),
        "ভাই" to listOf("ভাই", "Bhai", "Brother"),
        "আপু" to listOf("আপু", "Apu", "Sister", "Didi")
    )

    fun extractPhoneNumber(input: String): String? {
        val match = Regex("""(\+?\d[\d\s\-]{6,15}\d)""").find(input) ?: return null
        val cleaned = match.value.replace(Regex("[\\s\\-]"), "")
        return if (cleaned.count { it.isDigit() } >= 7) cleaned else null
    }

    fun searchContacts(rawQuery: String): Result<List<ContactMatch>> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return Result.failure(SecurityException("READ_CONTACTS permission required"))
        }

        val cleanedQuery = rawQuery.trim()
        val searchTerms = expandAliases(cleanedQuery)
        val results = linkedMapOf<String, ContactMatch>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE
        )

        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val typeIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)

            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx)?.trim().orEmpty()
                val number = cursor.getString(numIdx)?.trim().orEmpty()
                if (name.isEmpty() || number.isEmpty()) continue

                val matchesAny = searchTerms.any { term ->
                    name.contains(term, ignoreCase = true)
                }
                if (matchesAny) {
                    val normalizedNum = number.replace(Regex("[\\s\\-]"), "")
                    val key = "${name.lowercase()}_$normalizedNum"
                    if (!results.containsKey(key)) {
                        val typeInt = if (typeIdx >= 0) cursor.getInt(typeIdx) else ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                        val typeLabel = ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                            context.resources,
                            typeInt,
                            ""
                        ).toString()
                        results[key] = ContactMatch(
                            id = cursor.getString(idIdx).orEmpty(),
                            displayName = name,
                            phoneNumber = number,
                            typeLabel = typeLabel
                        )
                    }
                }
            }
        }

        return Result.success(results.values.take(8))
    }

    fun executeCall(
        targetName: String,
        phoneNumber: String,
        useDirectCall: Boolean
    ): CallExecutionResult {
        val cleanNumber = phoneNumber.replace(Regex("[^+\\d]"), "")
        if (cleanNumber.isEmpty()) {
            return CallExecutionResult.Error("Invalid phone number.")
        }

        return if (useDirectCall) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
                != PackageManager.PERMISSION_GRANTED
            ) {
                return CallExecutionResult.PermissionRequired(
                    permission = Manifest.permission.CALL_PHONE,
                    reason = "CALL_PHONE permission is required for Direct Call. Falling back to Dialer."
                )
            }
            try {
                val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$cleanNumber")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                CallExecutionResult.DirectCallStarted(targetName, phoneNumber)
            } catch (e: Exception) {
                CallExecutionResult.Error(e.message ?: "Unable to start direct call.")
            }
        } else {
            try {
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanNumber")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                CallExecutionResult.DialerOpened(targetName, phoneNumber)
            } catch (e: Exception) {
                CallExecutionResult.Error(e.message ?: "No Phone Dialer app found.")
            }
        }
    }

    fun openRecentCalls(): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                type = CallLog.Calls.CONTENT_TYPE
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                val fallback = Intent(Intent.ACTION_DIAL).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            }.getOrDefault(false)
        }
    }

    fun openWhatsAppHandoff(phoneNumber: String): Boolean {
        val digits = phoneNumber.filter { it.isDigit() }
        if (digits.isEmpty()) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun expandAliases(query: String): List<String> {
        val list = mutableListOf(query)
        bengaliKinshipAliases.forEach { (key, aliases) ->
            if (query.equals(key, ignoreCase = true) || aliases.any { it.equals(query, ignoreCase = true) }) {
                list.addAll(aliases)
            }
        }
        return list.distinct()
    }
}
