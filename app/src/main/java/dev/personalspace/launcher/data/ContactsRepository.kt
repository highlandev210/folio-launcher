package dev.personalspace.launcher.data

import android.Manifest
import android.content.Context
import android.provider.ContactsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ContactMatch(val name: String, val number: String, val type: String)

@Singleton
open class ContactsRepository @Inject constructor(@ApplicationContext private val context: Context) {
    open suspend fun search(query: String, limit: Int = 4): List<ContactMatch> = withContext(Dispatchers.IO) {
        if (query.isBlank() || !Access.granted(context, Manifest.permission.READ_CONTACTS)) return@withContext emptyList()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
            ContactsContract.CommonDataKinds.Phone.LABEL,
        )
        val results = LinkedHashMap<String, ContactMatch>()
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} LIKE ?",
                arrayOf("%${query.trim()}%"),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC",
            )?.use { cursor ->
                while (cursor.moveToNext() && results.size < limit) {
                    val name = cursor.getString(0) ?: continue
                    val number = cursor.getString(1) ?: continue
                    val type = ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                        context.resources, cursor.getInt(2), cursor.getString(3),
                    ).toString()
                    results.putIfAbsent(name, ContactMatch(name, number, type))
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        }
        results.values.toList()
    }

    /** Whether a person URI or name from a notification belongs to a starred contact. */
    fun isStarred(personUri: String): Boolean {
        if (!Access.granted(context, Manifest.permission.READ_CONTACTS)) return false
        return try {
            val uri = android.net.Uri.parse(personUri)
            val selection: String?
            val args: Array<String>?
            val target = when (uri.scheme) {
                "tel" -> {
                    selection = null; args = null
                    android.net.Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, android.net.Uri.encode(uri.schemeSpecificPart))
                }
                "mailto" -> {
                    selection = null; args = null
                    android.net.Uri.withAppendedPath(ContactsContract.CommonDataKinds.Email.CONTENT_LOOKUP_URI, android.net.Uri.encode(uri.schemeSpecificPart))
                }
                "content" -> { selection = null; args = null; uri }
                else -> return false
            }
            context.contentResolver.query(target, arrayOf(ContactsContract.Contacts.STARRED), selection, args, null)?.use { cursor ->
                cursor.moveToFirst() && cursor.getInt(0) == 1
            } ?: false
        } catch (_: Exception) {
            false
        }
    }
}
