package com.khaled.frais.ui.home.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.app.AppInfo
import com.khaled.frais.ui.theme.NothingRed

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppOptionsGrid(
    app: AppInfo,
    frozen: Boolean,
    onFreezeToggle: (AppInfo, Boolean) -> Unit,
    onTogglePrivate: (AppInfo) -> Unit = {},
    onTogglePin: (AppInfo) -> Unit = {},
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
    onShowStackCreator: () -> Unit,
    onShowTimerPicker: () -> Unit,
    onDetails: (AppInfo) -> Unit,
    onReinstall: () -> Unit,
    onKill: () -> Unit = {},
    onUninstall: () -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        maxItemsInEachRow = 2
    ) {
        val buttonModifier = Modifier.weight(1f).height(52.dp)

        // 1. Freeze / Unfreeze
        val freezeTint = if (frozen) MaterialTheme.colorScheme.primary else NothingRed
        AppOptionCard(
            icon = if (frozen) Icons.Default.PlayArrow else Icons.Default.AcUnit,
            label = if (frozen) "UNFREEZE" else "FREEZE",
            tint = freezeTint,
            modifier = buttonModifier,
            onClick = { onFreezeToggle(app, !frozen) }
        )

        // 2. Kill (formerly Force Stop)
        AppOptionCard(
            icon = Icons.Default.Cancel,
            label = "KILL",
            tint = NothingRed,
            modifier = buttonModifier,
            onClick = onKill
        )

        // 3. Pin / Unpin
        if (!app.isPrivate) {
            val pinTint = if (app.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            AppOptionCard(
                icon = Icons.Default.PushPin,
                label = if (app.pinned) "UNPIN" else "PIN",
                tint = pinTint,
                modifier = buttonModifier,
                onClick = { onTogglePin(app); onDismiss() }
            )

            // 4. Trust / Untrust
            val trustTint = if (app.whitelisted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            AppOptionCard(
                icon = Icons.Default.Shield,
                label = if (app.whitelisted) "UNTRUST" else "TRUST",
                tint = trustTint,
                modifier = buttonModifier,
                onClick = { app.whitelisted = !app.whitelisted; onUpdate(); onDismiss() }
            )
        }

        // 5. Timer Reminder
        AppOptionCard(
            icon = Icons.Default.Timer,
            label = "TIMER",
            tint = MaterialTheme.colorScheme.primary,
            modifier = buttonModifier,
            onClick = onShowTimerPicker
        )

        // 6. Secure / Restore Private
        val privateTint = if (app.isPrivate) MaterialTheme.colorScheme.primary else NothingRed
        AppOptionCard(
            icon = if (app.isPrivate) Icons.Default.Visibility else Icons.Default.Lock,
            label = if (app.isPrivate) "RESTORE" else "SECURE",
            tint = privateTint,
            modifier = buttonModifier,
            onClick = { onTogglePrivate(app); onDismiss() }
        )

        // 7. Stack
        AppOptionCard(
            icon = Icons.Default.Layers,
            label = "STACK",
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = buttonModifier,
            onClick = onShowStackCreator
        )

        // 8. Remove / Restore Home
        val hiddenTint = if (app.hiddenFromHome) MaterialTheme.colorScheme.primary else NothingRed
        AppOptionCard(
            icon = if (app.hiddenFromHome) Icons.Default.Visibility else Icons.Default.VisibilityOff,
            label = if (app.hiddenFromHome) "RESTORE" else "REMOVE",
            tint = hiddenTint,
            modifier = buttonModifier,
            onClick = { app.hiddenFromHome = !app.hiddenFromHome; onUpdate(); onDismiss() }
        )

        // 9. Details
        AppOptionCard(
            icon = Icons.Default.Info,
            label = "DETAILS",
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = buttonModifier,
            onClick = { onDetails(app) }
        )

        // 10. Reinstall
        AppOptionCard(
            icon = Icons.Default.Refresh,
            label = "REINSTALL",
            tint = MaterialTheme.colorScheme.primary,
            modifier = buttonModifier,
            onClick = onReinstall
        )

        // 11. Uninstall
        AppOptionCard(
            icon = Icons.Default.Delete,
            label = "UNINSTALL",
            tint = NothingRed,
            modifier = buttonModifier,
            onClick = onUninstall
        )
    }
}

@Composable
fun AppOptionCard(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = tint.copy(alpha = 0.15f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
