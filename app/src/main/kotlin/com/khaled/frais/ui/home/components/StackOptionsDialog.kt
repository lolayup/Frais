package com.khaled.frais.ui.home.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.app.AppInfo
import com.khaled.frais.ui.components.AppIcon
import com.khaled.frais.ui.components.CompactOptionButton
import com.khaled.frais.ui.components.NothingDialog
import com.khaled.frais.ui.components.NothingDivider
import com.khaled.frais.ui.home.viewmodel.GridItem
import com.khaled.frais.ui.motion.pressPhysics
import com.khaled.frais.ui.theme.NothingRed

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StackOptionsDialog(
    group: GridItem.Group,
    allApps: List<AppInfo>,
    isPinned: Boolean,
    onDismiss: () -> Unit,
    onAddApp: (String) -> Unit,
    onRemoveApp: (String) -> Unit,
    onSelectApp: (AppInfo) -> Unit = {},
    onTogglePin: (Boolean) -> Unit,
    onDeleteStack: () -> Unit
) {
    var isAddingApps by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val stackPackageNames = remember(group.apps) { group.apps.map { it.packageName }.toSet() }

    val availableApps = remember(searchQuery, allApps, stackPackageNames, isAddingApps) {
        if (!isAddingApps) emptyList()
        else allApps.filter { app ->
            app.packageName !in stackPackageNames &&
            (searchQuery.isEmpty() || app.name.contains(searchQuery, ignoreCase = true) || app.packageName.contains(searchQuery, ignoreCase = true))
        }.sortedBy { it.name.lowercase() }
    }

    NothingDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("STACK OPTIONS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                NothingDivider(modifier = Modifier.padding(vertical = 8.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = 2
                ) {
                    val buttonModifier = Modifier.weight(1f).height(48.dp).pressPhysics()

                    CompactOptionButton(
                        icon = Icons.Default.PushPin,
                        label = if (isPinned) "UNPIN STACK" else "PIN STACK",
                        color = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { onTogglePin(!isPinned); onDismiss() },
                        modifier = buttonModifier
                    )

                    CompactOptionButton(
                        icon = if (isAddingApps) Icons.Default.Close else Icons.Default.Add,
                        label = if (isAddingApps) "CANCEL ADD" else "ADD APPS",
                        onClick = { isAddingApps = !isAddingApps; searchQuery = "" },
                        modifier = buttonModifier
                    )

                    CompactOptionButton(
                        icon = Icons.Default.Delete,
                        label = "DISBAND",
                        color = NothingRed,
                        onClick = { onDeleteStack(); onDismiss() },
                        modifier = buttonModifier
                    )
                }

                NothingDivider(modifier = Modifier.padding(vertical = 12.dp))

                if (isAddingApps) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("SEARCH APPS TO ADD...", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))

                    Box(modifier = Modifier.heightIn(max = 200.dp)) {
                        LazyColumn {
                            itemsIndexed(availableApps, key = { _, app -> "add_${app.packageName}" }) { _, app ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pressPhysics()
                                        .clickable { onAddApp(app.packageName) }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppIcon(info = app.applicationInfo, size = 32.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = app.name.uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(Icons.Default.Add, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        "APPS IN STACK (${group.apps.size}) - TAP APP FOR OPTIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))

                    Box(modifier = Modifier.heightIn(max = 220.dp)) {
                        StackAppList(
                            apps = group.apps,
                            onSelectApp = onSelectApp,
                            onRemoveApp = onRemoveApp
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.pressPhysics()) { Text("CLOSE") }
        }
    )
}
