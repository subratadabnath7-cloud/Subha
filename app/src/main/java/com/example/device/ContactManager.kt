package com.example.device

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat

private const val TAG = "ContactManager"

data class ContactMatch(
    val contactId: String,
    val displayName: String,
    val phoneNumber: String,
    val normalizedNumber: String
)

enum class ContactCommandType(val label: String) {
    CALL("Call"),
    MESSAGE("Message")
}

sealed interface ContactLookupResult {
    data object PermissionDenied : ContactLookupResult
    data class Found(val contact: ContactMatch) : ContactLookupResult
    data class MultipleMatches(val query: String, val candidates: List<ContactMatch>) : ContactLookupResult
    data class NotFound(val query: String) : ContactLookupResult
}

/**
 * Resolves contact names against Android ContactsContract when READ_CONTACTS is granted.
 */
class ContactManager(private val context: Context) {

    fun hasReadContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun searchContactByName(nameQuery: String): ContactLookupResult {
        val cleaned = nameQuery.trim()
        if (cleaned.isBlank()) {
            return ContactLookupResult.NotFound(nameQuery)
        }
        if (!hasReadContactsPermission()) {
            return ContactLookupResult.PermissionDenied
        }

        val matches = mutableListOf<ContactMatch>()
        val seenKeys = mutableSetOf<String>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER
        )

        val selection = "LOWER(${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME}) LIKE ?"
        val selectionArgs = arrayOf("%${cleaned.lowercase()}%")
        val sortOrder = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"

        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val normIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER)

                while (cursor.moveToNext()) {
                    val contactId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else ""
                    val displayName = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                    val rawNumber = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                    val normalized = if (normIdx >= 0) {
                        cursor.getString(normIdx)?.trim().takeUnless { it.isNullOrBlank() } ?: normalizePhone(rawNumber)
                    } else {
                        normalizePhone(rawNumber)
                    }

                    if (displayName.isNotBlank() && rawNumber.isNotBlank()) {
                        val dedupeKey = "${displayName.lowercase()}|$normalized"
                        if (seenKeys.add(dedupeKey)) {
                            matches.add(
                                ContactMatch(
                                    contactId = contactId,
                                    displayName = displayName,
                                    phoneNumber = rawNumber,
                                    normalizedNumber = normalized
                                )
                            )
                        }
                    }
                }
            }
        } catch (se: SecurityException) {
            Log.w(TAG, "Contacts lookup blocked without READ_CONTACTS permission: ${se.message}")
            return ContactLookupResult.PermissionDenied
        } catch (e: Exception) {
            Log.e(TAG, "Contacts lookup error for '$cleaned': ${e.message}", e)
            return ContactLookupResult.NotFound(cleaned)
        }

        if (matches.isEmpty()) {
            return ContactLookupResult.NotFound(cleaned)
        }

        val queryLower = cleaned.lowercase()
        val exactMatches = matches.filter { it.displayName.equals(cleaned, ignoreCase = true) }
        if (exactMatches.size == 1) {
            return ContactLookupResult.Found(exactMatches.first())
        }
        if (exactMatches.size > 1) {
            return ContactLookupResult.MultipleMatches(cleaned, exactMatches.take(5))
        }

        val uniquePeopleCount = matches.map { it.contactId.ifBlank { it.displayName.lowercase() } }.toSet().size
        if (matches.size == 1 || uniquePeopleCount == 1) {
            return ContactLookupResult.Found(matches.first())
        }

        val sorted = matches.sortedWith(
            compareByDescending<ContactMatch> { it.displayName.lowercase().startsWith(queryLower) }
                .thenBy { it.displayName.lowercase() }
        )
        return ContactLookupResult.MultipleMatches(cleaned, sorted.take(5))
    }

    private fun normalizePhone(number: String): String {
        return number.filter { it.isDigit() || it == '+' }
    }
}
