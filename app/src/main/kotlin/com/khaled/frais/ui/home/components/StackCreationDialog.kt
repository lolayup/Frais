package com.khaled.frais.ui.home.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.app.AppInfo
import com.khaled.frais.ui.components.AppIcon
import com.khaled.frais.ui.components.NothingDialog
import com.khaled.frais.ui.motion.pressPhysics

@Composable
fun StackCreationDialog(
    baseApp: AppInfo,
    allApps: List<AppInfo>,
    stackedPackageNames: Set<String>,
    onDismiss: () -> Unit,
    onCreate: (List<AppInfo>) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val selectedApps = remember { mutableStateListOf(baseApp) }

    val filteredApps = remember(searchQuery, allApps, stackedPackageNames) {
        allApps.filter {
            it.packageName.lowercase() !in stackedPackageNames &&
            it.packageName != baseApp.packageName &&
            (searchQuery.isEmpty() || it.name.contains(searchQuery, ignoreCase = true) || it.packageName.contains(searchQuery, ignoreCase = true))
        }.sortedBy { it.name.lowercase() }
    }

    NothingDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("CREATE APP STACK", fontWeight = FontWeight.Bold, letterSpacing = 1.sp) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "SELECT APPS TO STACK WITH ${baseApp.name.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("SEARCH APPS...", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp)) },
                    singleLine = true
                )

                Spacer(Modifier.height(12.dp))

                Box(modifier = Modifier.height(300.dp)) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(filteredApps) { app ->
                            val isSelected = selectedApps.any { it.packageName == app.packageName }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pressPhysics()
                                    .clickable {
                                        if (isSelected) {
                                            selectedApps.removeAll { it.packageName == app.packageName }
                                        } else {
                                            selectedApps.add(app)
                                        }
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIcon(info = app.applicationInfo, size = 36.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.name.uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 9.sp
                                    )
                                }
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = null
                                )
                            }
                        }
                    }
                }

                if (selectedApps.size > 1) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "SELECTED: ${selectedApps.joinToString { it.name.uppercase() }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(selectedApps.toList()) },
                enabled = selectedApps.size > 1,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.pressPhysics()
            ) {
                Text("CREATE STACK", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.pressPhysics()) {
                Text("CANCEL")
            }
        }
    )
}
