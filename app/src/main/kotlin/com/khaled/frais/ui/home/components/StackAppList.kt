package com.khaled.frais.ui.home.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khaled.frais.app.AppInfo
import com.khaled.frais.ui.components.AppIcon
import com.khaled.frais.ui.motion.pressPhysics
import com.khaled.frais.ui.theme.NothingRed

@Composable
fun StackAppList(
    apps: List<AppInfo>,
    onSelectApp: (AppInfo) -> Unit,
    onRemoveApp: (String) -> Unit,
) {
    LazyColumn {
        items(apps, key = { app -> "stack_${app.packageName}" }) { app ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressPhysics()
                    .clickable { onSelectApp(app) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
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
                IconButton(
                    onClick = { onRemoveApp(app.packageName) },
                    modifier = Modifier.size(32.dp).pressPhysics()
                ) {
                    Icon(Icons.Default.Close, null, modifier = Modifier.size(16.dp), tint = NothingRed)
                }
            }
        }
    }
}
