
package com.khaled.frais.ui.home.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.app.AppInfo
import com.khaled.frais.app.AppManager
import com.khaled.frais.ui.components.AppIcon
import com.khaled.frais.ui.components.GlyphState
import com.khaled.frais.ui.components.NothingDivider
import com.khaled.frais.ui.components.NothingDialog
import com.khaled.frais.ui.home.viewmodel.HomeViewModel
import androidx.lifecycle.viewModelScope
import com.khaled.frais.ui.theme.NothingRed
import com.khaled.frais.utils.HPackages
import com.khaled.frais.utils.HStorage
import com.khaled.frais.utils.HUI
import kotlinx.coroutines.launch

@Composable
fun AppOptionsDialog(
    app: AppInfo,
    viewModel: HomeViewModel,
    onDismiss: () -> Unit,
    onUpdate: () -> Unit = {},
    onFreezeToggle: (AppInfo, Boolean) -> Unit,
    onDetails: (AppInfo) -> Unit
) {
    val frozen = app.state == AppInfo.State.FROZEN
    var showUninstallConfirm by remember { mutableStateOf(false) }
    var showStackCreator by remember { mutableStateOf(false) }
    val context = LocalContext.current

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Ltr
    ) {
        NothingDialog(
            onDismissRequest = onDismiss,
            shape = RoundedCornerShape(24.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(
                        info = app.applicationInfo,
                        size = 40.dp,
                        grayscale = frozen,
                        isWhitelisted = app.isWhitelisted
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            app.name.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            app.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            text = {
                Column {
                    NothingDivider(modifier = Modifier.padding(vertical = 8.dp))

                    val rawVersion = HPackages.getVersionName(app.packageName)
                    val shortVersion =
                        if (rawVersion.length > 16) rawVersion.take(14) + "…" else rawVersion

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "VER: $shortVersion",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Start
                        )

                        Spacer(Modifier.width(8.dp))

                        Text(
                            text = "SIZE: ${HStorage.formatSize(app.storageSize)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 9.sp,
                            maxLines = 1
                        )
                    }

                    NothingDivider(modifier = Modifier.padding(vertical = 8.dp))

                    AppOptionsGrid(
                        app = app,
                        frozen = frozen,
                        onFreezeToggle = onFreezeToggle,
                        onTogglePrivate = { viewModel.toggleAppPrivate(it) },
                        onTogglePin = { viewModel.toggleAppPinned(it, !it.pinned) },
                        onUpdate = onUpdate,
                        onDismiss = onDismiss,
                        onShowStackCreator = { showStackCreator = true },
                        onDetails = onDetails,
                        onKill = {
                            val appName = app.name.uppercase()
                            onDismiss()

                            if (!com.khaled.frais.utils.ShizukuHelper.isShizukuGranted()) {
                                com.khaled.frais.utils.ShizukuHelper.promptPermissionOrShowError(
                                    context,
                                    "KILL $appName"
                                )
                            } else {
                                val success =
                                    com.khaled.frais.utils.HShizuku.forceStopApp(app.packageName)

                                if (success) {
                                    HUI.showToast("KILLED $appName")
                                } else {
                                    HUI.showToast("KILL FAILED FOR $appName")
                                }
                            }
                        },
                        onReinstall = {
                            val appName = app.name.uppercase()
                            onDismiss()
                            HUI.showToast("REINSTALLING $appName...")
                            viewModel.triggerTransientGlyph(GlyphState.SCANNING)

                            viewModel.viewModelScope.launch {
                                val success = if (AppManager.checkService()) {
                                    AppManager.reinstallApp(app.packageName)
                                } else {
                                    AppManager.reinstallAppFallback(app.packageName, context)
                                }

                                if (success) {
                                    app.unfrozenAt = System.currentTimeMillis()
                                    app.updateState()
                                    viewModel.refresh()
                                    HUI.showToast("REINSTALLED & RETRIEVED $appName")
                                } else {
                                    HUI.showToast("REINSTALL FAILED FOR $appName")
                                }
                            }
                        },
                        onUninstall = { showUninstallConfirm = true }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text("CLOSE")
                }
            }
        )

        if (showUninstallConfirm) {
            NothingDialog(
                onDismissRequest = { showUninstallConfirm = false },
                title = { Text("UNINSTALL", fontWeight = FontWeight.Bold) },
                text = {
                    Text("ARE YOU SURE YOU WANT TO UNINSTALL '${app.name.uppercase()}'?")
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showUninstallConfirm = false
                            onDismiss()
                            viewModel.triggerTransientGlyph(GlyphState.UNINSTALLING)
                            AppManager.uninstallApp(app.packageName)
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = NothingRed
                        )
                    ) {
                        Text("UNINSTALL")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showUninstallConfirm = false }) {
                        Text("CANCEL")
                    }
                },
                shape = RoundedCornerShape(24.dp)
            )
        }

        if (showStackCreator) {
            StackCreationDialog(
                baseApp = app,
                allApps = viewModel.uiState.collectAsState().value.allApps,
                onDismiss = { showStackCreator = false },
                onCreate = { apps ->
                    viewModel.createStack(apps)
                    showStackCreator = false
                    onDismiss()
                }
            )
        }
    }
}
