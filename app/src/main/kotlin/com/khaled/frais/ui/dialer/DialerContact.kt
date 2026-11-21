package com.khaled.frais.ui.dialer

import android.content.ContentUris
import android.net.Uri
import android.provider.ContactsContract

data class DialerContact(
    val id: String, // CONTACT_ID
    val name: String,
    val number: String,
    val photoUri: String?,
    val timesContacted: Int = 0,
    val lookupKey: String? = null
) {
    fun getContactUri(): Uri {
        val contactIdLong = id.toLongOrNull() ?: 0L
        if (!lookupKey.isNullOrBlank() && contactIdLong > 0L) {
            return ContactsContract.Contacts.getLookupUri(contactIdLong, lookupKey)
        }
        if (contactIdLong > 0L) {
            return ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactIdLong)
        }
        return ContactsContract.Contacts.CONTENT_URI
    }
}
