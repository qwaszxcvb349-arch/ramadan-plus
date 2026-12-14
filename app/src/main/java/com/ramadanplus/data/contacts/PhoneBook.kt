package com.ramadanplus.data.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import java.security.MessageDigest

/**
 * The phone's own address book, read only when the جهات الاتصال tab asks for it.
 *
 * His reference is iPhone WhatsApp, where that tab is the address book itself, so the tab reads the
 * phone book rather than only the people the service already knows (main, 14 December). Two rules
 * shape this file:
 *
 * - nothing is read until the permission is granted, and the permission is requested on that tab and
 *   nowhere else. [canRead] answers whether it has been granted; this class never asks for it.
 * - no raw number leaves the phone. Matching is by [hashForMatch], and that is the only form of a
 *   number this class hands to anything outside the device.
 */
class PhoneBook(
    private val context: Context,
    private val defaultDialCode: String = "20",
) {

    /** Whether the phone has already allowed the address book to be read. Asking is the caller's job. */
    fun canRead(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * The people in the phone book who have at least one number, in the order the phone returns
     * them, capped at [limit].
     *
     * An empty list means either "no permission" or "no contacts", and the caller distinguishes them
     * with [canRead] rather than guessing from the size. A person with no name is kept under an empty
     * name instead of being dropped: they are in the phone book, and hiding them would make the count
     * on screen disagree with the phone.
     */
    fun read(limit: Int = 500): List<PhoneBookPerson> {
        if (!canRead()) return emptyList()
        val byId = LinkedHashMap<Long, MutableList<String>>()
        val names = HashMap<Long, String>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC",
        )?.use { cursor ->
            val idAt = cursor.getColumnIndex(projection[0])
            val nameAt = cursor.getColumnIndex(projection[1])
            val numberAt = cursor.getColumnIndex(projection[2])
            while (cursor.moveToNext() && byId.size < limit) {
                val id = cursor.getLong(idAt)
                val name = cursor.getString(nameAt) ?: ""
                val raw = cursor.getString(numberAt) ?: continue
                val e164 = normalizeToE164(raw, defaultDialCode) ?: continue
                names[id] = name
                val numbers = byId.getOrPut(id) { mutableListOf() }
                if (!numbers.contains(e164)) numbers.add(e164)
            }
        }
        return byId.map { (id, numbers) -> PhoneBookPerson(name = names[id] ?: "", numbers = numbers) }
    }
}

/** One person from the phone book, with every number of theirs that could be read as E.164. */
data class PhoneBookPerson(val name: String, val numbers: List<String>)

/**
 * A number as E.164, or null when it cannot be one.
 *
 * The phone book holds numbers in whatever shape each person typed: local (01012345678), with the
 * country code (201012345678 or +201012345678), with spaces, dashes or brackets. [defaultDialCode]
 * is used only when the number carries no country code of its own. A number shorter than eight
 * digits is not a phone number and is dropped rather than padded into a wrong one.
 */
fun normalizeToE164(raw: String, defaultDialCode: String = "20"): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val digits = trimmed.filter { it.isDigit() }
    if (digits.length < 8) return null
    return when {
        trimmed.startsWith("+") -> "+$digits"
        digits.startsWith("00") -> "+" + digits.drop(2)
        digits.startsWith(defaultDialCode) && digits.length >= 11 -> "+$digits"
        digits.startsWith("0") -> "+" + defaultDialCode + digits.drop(1)
        else -> "+" + defaultDialCode + digits
    }
}

/**
 * The form a number takes when it is sent to the service to be matched.
 *
 * SHA-256, lowercase hex, over the E.164 string - the same number always hashes the same way, and
 * the service never receives the number itself. This is the only shape of a number that leaves the
 * phone.
 *
 * The convention is stated here once so there is a single place to change it: the service's route is
 * `POST /contacts/match` with `{"hashes": [...]}`, and the salt (if any) and the exact input string
 * are the backend's to confirm. Nothing in the UI depends on a match until that confirmation arrives.
 */
fun hashForMatch(e164: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(e164.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { byte -> "%02x".format(byte) }
}
