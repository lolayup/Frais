package com.khaled.frais.ui.dialer

import android.app.Application
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RecentCallItem(
    val id: String,
    val name: String,
    val number: String,
    val type: Int,
    val date: Long,
    val duration: Long
)

class DialerViewModel(application: Application) : AndroidViewModel(application) {
    private val _enteredNumber = MutableStateFlow("")
    val enteredNumber = _enteredNumber.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _contacts = MutableStateFlow<List<DialerContact>>(emptyList())
    val contacts = _contacts.asStateFlow()

    private val _frequentlyContacted = MutableStateFlow<List<DialerContact>>(emptyList())
    val frequentlyContacted = _frequentlyContacted.asStateFlow()

    private val _recentCalls = MutableStateFlow<List<RecentCallItem>>(emptyList())
    val recentCalls = _recentCalls.asStateFlow()

    private val _dismissedMissedCallIds = MutableStateFlow(com.khaled.frais.app.FraisData.dismissedMissedCallIds.toSet())
    val dismissedMissedCallIds = _dismissedMissedCallIds.asStateFlow()

    private val _hasPermission = MutableStateFlow(false)
    val hasPermission = _hasPermission.asStateFlow()

    fun dismissMissedCall(id: String) {
        synchronized(com.khaled.frais.app.FraisData.dismissedMissedCallIds) {
            com.khaled.frais.app.FraisData.dismissedMissedCallIds.add(id)
        }
        com.khaled.frais.app.FraisData.saveDismissedMissedCalls()
        _dismissedMissedCallIds.value = com.khaled.frais.app.FraisData.dismissedMissedCallIds.toSet()
    }

    init {
        viewModelScope.launch {
            com.khaled.frais.services.CallManager.callEndedEvent.collect { timestamp ->
                if (timestamp > 0L && _hasPermission.value) {
                    kotlinx.coroutines.delay(500)
                    loadContactsAndRecentCalls()
                    kotlinx.coroutines.delay(1000)
                    loadContactsAndRecentCalls()
                }
            }
        }
        viewModelScope.launch {
            com.khaled.frais.services.CallManager.activeCall.collect { call ->
                if (call == null && _hasPermission.value) {
                    kotlinx.coroutines.delay(600)
                    loadContactsAndRecentCalls()
                    kotlinx.coroutines.delay(1200)
                    loadContactsAndRecentCalls()
                }
            }
        }
    }

    fun setHasPermission(granted: Boolean) {
        _hasPermission.value = granted
        if (granted) {
            loadContactsAndRecentCalls()
        }
    }

    fun appendDigit(digit: String) {
        _enteredNumber.value += digit
    }

    fun deleteDigit() {
        if (_enteredNumber.value.isNotEmpty()) {
            _enteredNumber.value = _enteredNumber.value.dropLast(1)
        }
    }

    fun clearNumber() {
        _enteredNumber.value = ""
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    private fun normalizeNumber(number: String): String {
        return number.replace(Regex("[^0-9]"), "").takeLast(10)
    }

    private fun calculateFrequentlyContacted(
        contactsList: List<DialerContact>,
        recentCallsList: List<RecentCallItem>
    ): List<DialerContact> {
        if (recentCallsList.isEmpty()) {
            return contactsList.sortedByDescending { it.timesContacted }.take(8)
        }

        data class AggregateStats(
            val rawNumber: String,
            val cachedName: String,
            var callCount: Int = 0,
            var totalDurationSeconds: Long = 0L
        ) {
            val score: Long
                get() = (callCount * 100L) + totalDurationSeconds
        }

        val statsMap = mutableMapOf<String, AggregateStats>()

        for (call in recentCallsList) {
            val norm = normalizeNumber(call.number)
            if (norm.isBlank()) continue

            val stats = statsMap.getOrPut(norm) {
                AggregateStats(rawNumber = call.number, cachedName = call.name)
            }
            stats.callCount++
            stats.totalDurationSeconds += call.duration.coerceAtLeast(0L)
        }

        val contactsByNormNumber = contactsList.associateBy { normalizeNumber(it.number) }

        val rankedList = statsMap.values
            .sortedByDescending { it.score }
            .map { stats ->
                val norm = normalizeNumber(stats.rawNumber)
                val matchingContact = contactsByNormNumber[norm]
                if (matchingContact != null) {
                    matchingContact.copy(timesContacted = stats.callCount)
                } else {
                    DialerContact(
                        id = stats.rawNumber,
                        name = if (stats.cachedName.isNotBlank() && stats.cachedName != stats.rawNumber) stats.cachedName else stats.rawNumber,
                        number = stats.rawNumber,
                        photoUri = null,
                        timesContacted = stats.callCount
                    )
                }
            }
            .distinctBy { normalizeNumber(it.number) }

        return if (rankedList.isNotEmpty()) {
            rankedList.take(8)
        } else {
            contactsList.sortedByDescending { it.timesContacted }.take(8)
        }
    }

    fun loadContactsAndRecentCalls() {
        viewModelScope.launch(Dispatchers.IO) {
            val contactsList = mutableListOf<DialerContact>()
            runCatching {
                val cursor = getApplication<Application>().contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                        ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER,
                        ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
                        ContactsContract.CommonDataKinds.Phone.TIMES_CONTACTED
                    ),
                    null, null,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
                )
                cursor?.use {
                    val contactIdCol = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                    val lookupCol = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                    val nameCol = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numCol = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    val photoCol = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                    val timesCol = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TIMES_CONTACTED)

                    while (it.moveToNext()) {
                        val contactId = if (contactIdCol != -1) it.getString(contactIdCol) ?: "" else ""
                        val lookupKey = if (lookupCol != -1) it.getString(lookupCol) else null
                        val name = if (nameCol != -1) it.getString(nameCol) ?: "Unknown" else "Unknown"
                        val number = if (numCol != -1) it.getString(numCol) ?: "" else ""
                        val photoUri = if (photoCol != -1) it.getString(photoCol) else null
                        val times = if (timesCol != -1) it.getInt(timesCol) else 0

                        if (number.isNotBlank()) {
                            contactsList.add(DialerContact(contactId, name, number, photoUri, times, lookupKey))
                        }
                    }
                }
            }

            val recentCallsList = mutableListOf<RecentCallItem>()
            runCatching {
                val cursor = getApplication<Application>().contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    arrayOf(
                        CallLog.Calls._ID,
                        CallLog.Calls.CACHED_NAME,
                        CallLog.Calls.NUMBER,
                        CallLog.Calls.TYPE,
                        CallLog.Calls.DATE,
                        CallLog.Calls.DURATION
                    ),
                    null, null,
                    CallLog.Calls.DATE + " DESC"
                )
                cursor?.use {
                    val idCol = it.getColumnIndex(CallLog.Calls._ID)
                    val nameCol = it.getColumnIndex(CallLog.Calls.CACHED_NAME)
                    val numCol = it.getColumnIndex(CallLog.Calls.NUMBER)
                    val typeCol = it.getColumnIndex(CallLog.Calls.TYPE)
                    val dateCol = it.getColumnIndex(CallLog.Calls.DATE)
                    val durCol = it.getColumnIndex(CallLog.Calls.DURATION)

                    while (it.moveToNext()) {
                        val id = if (idCol != -1) it.getString(idCol) ?: "" else ""
                        val number = if (numCol != -1) it.getString(numCol) ?: "" else ""
                        val rawName = if (nameCol != -1) it.getString(nameCol) else null
                        val name = if (!rawName.isNullOrBlank()) rawName else if (number.isNotBlank()) number else "Unknown"
                        val type = if (typeCol != -1) it.getInt(typeCol) else CallLog.Calls.INCOMING_TYPE
                        val date = if (dateCol != -1) it.getLong(dateCol) else 0L
                        val duration = if (durCol != -1) it.getLong(durCol) else 0L

                        if (number.isNotBlank()) {
                            recentCallsList.add(RecentCallItem(id, name, number, type, date, duration))
                        }
                    }
                }
            }

            val distinctContacts = contactsList.distinctBy { normalizeNumber(it.number) }
            val computedFrequentlyContacted = calculateFrequentlyContacted(distinctContacts, recentCallsList)

            val freqMap = computedFrequentlyContacted.associateBy { normalizeNumber(it.number) }
            val contactsWithStats = distinctContacts.map { contact ->
                val norm = normalizeNumber(contact.number)
                val freq = freqMap[norm]
                if (freq != null) {
                    contact.copy(timesContacted = freq.timesContacted)
                } else {
                    contact
                }
            }

            val frequentlySortedContacts = contactsWithStats.sortedWith(
                compareByDescending<DialerContact> { it.timesContacted }
                    .thenBy { it.name.lowercase() }
            )

            withContext(Dispatchers.Main) {
                _contacts.value = frequentlySortedContacts
                _recentCalls.value = recentCallsList.take(50)
                _frequentlyContacted.value = computedFrequentlyContacted
            }
        }
    }

    fun loadContacts() {
        loadContactsAndRecentCalls()
    }

    fun loadRecentCalls() {
        loadContactsAndRecentCalls()
    }

    fun deleteRecentCall(item: RecentCallItem) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val cr = getApplication<Application>().contentResolver
                cr.delete(CallLog.Calls.CONTENT_URI, "${CallLog.Calls._ID} = ?", arrayOf(item.id))
            }
            loadContactsAndRecentCalls()
        }
    }

    fun deleteContact(contact: DialerContact, onResult: (Boolean, String?) -> Unit = { _, _ -> }) {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val hasWritePermission = androidx.core.content.ContextCompat.checkSelfPermission(
                app, android.Manifest.permission.WRITE_CONTACTS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

            if (!hasWritePermission) {
                withContext(Dispatchers.Main) {
                    onResult(false, "WRITE_CONTACTS_PERMISSION_REQUIRED")
                }
                return@launch
            }

            val deleted = runCatching {
                val cr = app.contentResolver
                val contactIdLong = contact.id.toLongOrNull()
                if (contactIdLong != null && contactIdLong > 0L) {
                    val rows = cr.delete(
                        ContactsContract.RawContacts.CONTENT_URI,
                        "${ContactsContract.RawContacts.CONTACT_ID} = ?",
                        arrayOf(contact.id)
                    )
                    rows > 0
                } else {
                    val rows = cr.delete(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        "${ContactsContract.CommonDataKinds.Phone.NUMBER} = ?",
                        arrayOf(contact.number)
                    )
                    rows > 0
                }
            }.getOrDefault(false)

            withContext(Dispatchers.Main) {
                if (deleted) {
                    loadContactsAndRecentCalls()
                    onResult(true, null)
                } else {
                    onResult(false, "FAILED_TO_DELETE")
                }
            }
        }
    }

    fun makeCall(number: String) {
        if (number.isNotBlank()) {
            com.khaled.frais.services.CallManager.startCallByNumber(number, getApplication())
        }
    }
}
