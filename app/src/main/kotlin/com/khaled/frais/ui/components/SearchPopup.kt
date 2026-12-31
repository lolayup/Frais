package com.khaled.frais.ui.components

import com.khaled.frais.utils.SemanticSearch
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khaled.frais.app.AppInfo
import com.khaled.frais.app.FraisData
import com.khaled.frais.services.CallManager
import com.khaled.frais.ui.dialer.ContactDetailDialog
import com.khaled.frais.ui.dialer.DialerContact
import com.khaled.frais.ui.home.components.AppOptionsDialog
import com.khaled.frais.ui.home.viewmodel.HomeViewModel
import com.khaled.frais.utils.FuzzySearch
import com.khaled.frais.utils.HPackages
import com.khaled.frais.utils.HUI
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun SearchPopup(
    viewModel: HomeViewModel,
    isDialerSearch: Boolean = false,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    var selectedAppForDialog by remember { mutableStateOf<AppInfo?>(null) }
    var selectedContactForDetail by remember { mutableStateOf<DialerContact?>(null) }

    BackHandler(enabled = true) {
        if (uiState.searchQuery.isNotEmpty()) {
            viewModel.setSearchQuery("")
        } else {
            onClose()
        }
    }

    val searchInBrowser = { query: String ->
        if (query.isNotBlank()) {
            runCatching {
                val encodedQuery = Uri.encode(query.trim())
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encodedQuery")).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                viewModel.setSearchQuery("")
                onClose()
            }.onFailure {
                HUI.showToast("COULD NOT OPEN BROWSER")
            }
        }
    }

    val contactResults = remember(uiState.searchQuery, isDialerSearch) {
        val query = uiState.searchQuery.trim()
        if (!isDialerSearch || query.isEmpty()) {
            emptyList()
        } else {
            val list = mutableListOf<DialerContact>()
            runCatching {
                val cursor = context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone._ID,
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER,
                        ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
                        ContactsContract.CommonDataKinds.Phone.TIMES_CONTACTED
                    ),
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ? OR " + ContactsContract.CommonDataKinds.Phone.NUMBER + " LIKE ?",
                    arrayOf("%$query%", "%$query%"),
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
                )
                cursor?.use {
                    val idCol = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
                    val nameCol = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numCol = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    val photoCol = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                    val timesCol = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TIMES_CONTACTED)

                    while (it.moveToNext()) {
                        val id = if (idCol != -1) it.getString(idCol) ?: "" else ""
                        val name = if (nameCol != -1) it.getString(nameCol) ?: "Unknown" else "Unknown"
                        val number = if (numCol != -1) it.getString(numCol) ?: "" else ""
                        val photoUri = if (photoCol != -1) it.getString(photoCol) else null
                        val times = if (timesCol != -1) it.getInt(timesCol) else 0

                        if (number.isNotBlank()) {
                            list.add(DialerContact(id, name, number, photoUri, times))
                        }
                    }
                }
            }
            list.distinctBy { num ->
                num.number.replace(Regex("[^0-9]"), "").takeLast(10)
            }.take(10)
        }
    }

    val searchResults = remember(
        uiState.allApps,
        uiState.searchQuery,
        isDialerSearch,
        FraisData.fuzzySearch
    ) {
        val query = uiState.searchQuery.trim()

        if (isDialerSearch || query.isEmpty()) {
            emptyList()
        } else {
            uiState.allApps.mapNotNull { app ->
                if (
                    app.packageName == context.packageName ||
                    app.isPrivate ||
                    (!app.isLaunchable && !FraisData.showNonLaunchableApps)
                ) {
                    return@mapNotNull null
                }

                val textScore = FuzzySearch.score(
                    name = app.name,
                    packageName = app.packageName,
                    raw = app.searchRaw,
                    query = query,
                    useFuzzy = FraisData.fuzzySearch
                )

                val semanticScore = SemanticSearch.score(app, query)
                val finalScore = maxOf(textScore, semanticScore)

                if (finalScore > 0) app to finalScore else null
            }.sortedWith(
                compareByDescending<Pair<AppInfo, Int>> { it.second }
                    .thenByDescending { it.first.usageTime }
                    .thenBy { it.first.name.lowercase() }
            ).take(10).map { it.first }
        }
    }

    val topMatch = searchResults.firstOrNull()
    val otherResults = remember(searchResults) { if (searchResults.size > 1) searchResults.drop(1) else emptyList() }

    val launchAppAndReset = { app: AppInfo ->
        viewModel.recordAppSearch(app.packageName)
        viewModel.launchApp(app.packageName, context)
        viewModel.setSearchQuery("")
        onClose()
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        delay(100.milliseconds)
        keyboardController?.show()
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .heightIn(max = 520.dp)
            .pointerInput(Unit) {
                var totalDrag = 0f
                val thresholdPx = 80.dp.toPx()
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        if (!change.isConsumed && dragAmount > 0f) {
                            totalDrag += dragAmount
                        } else {
                            totalDrag = 0f
                        }
                    },
                    onDragEnd = {
                        if (totalDrag >= thresholdPx) {
                            onClose()
                        }
                        totalDrag = 0f
                    }
                )
            },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            SearchField(
                query = uiState.searchQuery,
                onQueryChange = { viewModel.setSearchQuery(it) },
                onClear = { viewModel.setSearchQuery("") },
                onSearchIme = {
                    if (isDialerSearch) {
                        contactResults.firstOrNull()?.let {
                            selectedContactForDetail = it
                        }
                    } else {
                        if (topMatch != null) {
                            launchAppAndReset(topMatch)
                        } else if (uiState.searchQuery.isNotBlank()) {
                            searchInBrowser(uiState.searchQuery)
                        }
                    }
                },
                onBrowserSearch = {
                    searchInBrowser(uiState.searchQuery)
                },
                focusRequester = focusRequester
            )

            if (isDialerSearch) {
                if (contactResults.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Box(modifier = Modifier.weight(1f, fill = false)) {
                        LazyColumn {
                            items(contactResults, key = { it.number }) { contact ->
                                ListItem(
                                    headlineContent = {
                                        Text(
                                            text = contact.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    supportingContent = {
                                        Text(
                                            text = contact.number,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    leadingContent = {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = contact.name.take(1).uppercase(),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedContactForDetail = contact
                                        }
                                )
                                NothingDivider()
                            }
                        }
                    }
                }
            } else {
                if (topMatch != null) {
                    Spacer(Modifier.height(10.dp))
                    TopResultCard(
                        app = topMatch,
                        onClick = { launchAppAndReset(topMatch) },
                        onLongClick = { selectedAppForDialog = topMatch }
                    )

                    if (otherResults.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "OTHER RESULTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                        Box(modifier = Modifier.weight(1f, fill = false)) {
                            LazyColumn {
                                items(otherResults, key = { it.packageName }) { app ->
                                    SearchResultItem(
                                        app = app,
                                        onClick = { launchAppAndReset(app) },
                                        onLongClick = { selectedAppForDialog = app }
                                    )
                                    NothingDivider()
                                }
                            }
                        }
                    }
                } else if (uiState.searchQuery.isNotBlank()) {
                    Spacer(Modifier.height(16.dp))
                    ListItem(
                        headlineContent = {
                            Text(
                                text = "Search \"${uiState.searchQuery}\" in browser",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        leadingContent = {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.OpenInBrowser,
                                        contentDescription = "Browser Search",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                searchInBrowser(uiState.searchQuery)
                            }
                    )
                }
            }
        }
    }

    selectedContactForDetail?.let { contact ->
        ContactDetailDialog(
            contact = contact,
            onDismiss = { selectedContactForDetail = null },
            onCallClick = { c, phoneAccountHandle ->
                CallManager.startCall(c, context, phoneAccountHandle)
                viewModel.setSearchQuery("")
                onClose()
            }
        )
    }

    selectedAppForDialog?.let { app ->
        AppOptionsDialog(
            app = app,
            viewModel = viewModel,
            onDismiss = { selectedAppForDialog = null },
            onUpdate = { viewModel.updateFilteredApps() },
            onFreezeToggle = { appInfo, frozen ->
                selectedAppForDialog = null
                viewModel.setAppFrozen(appInfo, frozen) { success ->
                    HUI.showToast(
                        if (success) (if (frozen) "FROZEN ${appInfo.name}" else "UNFROZEN ${appInfo.name}")
                        else "FAILED TO ${if (frozen) "FREEZE" else "UNFREEZE"} ${appInfo.name}"
                    )
                }
            },
            onDetails = { appInfo ->
                HUI.startActivity(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, HPackages.packageUri(appInfo.packageName))
                selectedAppForDialog = null
            }
        )
    }
}
