package com.khaled.frais.features.faces

import android.appwidget.AppWidgetHostView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.khaled.frais.app.FraisData
import com.khaled.frais.services.CallManager
import com.khaled.frais.ui.components.CompactOptionButton
import com.khaled.frais.ui.components.NothingDialog
import com.khaled.frais.ui.main.MainActivity
import com.khaled.frais.ui.theme.NothingRed
import com.khaled.frais.utils.HLog
import com.khaled.frais.utils.HUI

@Composable
fun WidgetStack(
    modifier: Modifier = Modifier,
    widgets: List<FraisData.WidgetMetadata>,
    onRemoveWidget: (FraisData.WidgetMetadata) -> Unit,
    onResizeWidget: (FraisData.WidgetMetadata, Int) -> Unit = { _, _ -> },
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        widgets.forEach { widget ->
            key(if (widget.appWidgetId == -1) widget.provider else widget.appWidgetId.toString()) {
                WidgetContainer(
                    widget = widget,
                    onRemove = { onRemoveWidget(widget) },
                ) { height ->
                    onResizeWidget(widget, height)
                }
            }
        }
    }
}

fun Modifier.detectLongPressOnly(onLongPress: () -> Unit): Modifier = this.pointerInput(onLongPress) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        val longPressTimeout = 400L
        val change = withTimeoutOrNull(longPressTimeout) {
            var released = false
            while (!released) {
                val event = awaitPointerEvent()
                if (event.changes.all { !it.pressed }) {
                    released = true
                }
            }
            true
        }
        if (change == null) {
            onLongPress()
            while (true) {
                val event = awaitPointerEvent()
                if (event.changes.all { !it.pressed }) break
                event.changes.forEach { it.consume() }
            }
        }
    }
}

@Composable
fun WidgetContainer(
    widget: FraisData.WidgetMetadata,
    onRemove: () -> Unit,
    onResize: (Int) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var showOptions by remember { mutableStateOf(value = false) }
    var isResizing by remember { mutableStateOf(value = false) }
    val density = LocalDensity.current

    var liveHeight by remember { mutableIntStateOf(if (widget.height > 0) widget.height else 200) }

    LaunchedEffect(widget.height) {
        if (widget.height > 0) {
            liveHeight = widget.height
        }
    }

    if (showOptions) {
        WidgetOptionsDialog(
            widget = widget,
            onDismiss = { showOptions = false },
            onRemove = onRemove,
        ) {
            isResizing = true
            showOptions = false
        }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isResizing) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                    else Modifier
                )
        ) {
            if (widget.appWidgetId == -1) {
                BuiltInWidgetRenderer(widget, liveHeight)
            } else {
                AndroidWidgetHostViewWrapper(
                    widget = widget,
                    height = liveHeight
                )
            }

            if (!isResizing) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .detectLongPressOnly {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showOptions = true
                        }
                )
            }
        }

        if (isResizing) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val dragDp = (dragAmount / density.density).toInt()
                                liveHeight = (liveHeight + dragDp).coerceIn(60, 800)
                            },
                            onDragEnd = {
                                isResizing = false
                                onResize(liveHeight)
                            },
                            onDragCancel = {
                                isResizing = false
                            }
                        )
                    }
            ) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapVert,
                            contentDescription = "Resize",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$liveHeight DP",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BuiltInWidgetRenderer(widget: FraisData.WidgetMetadata, height: Int) {
    when (widget.provider) {
        FraisData.BUILTIN_WIDGET_MEDIA -> MediaControlWidget(height = height)
        FraisData.BUILTIN_WIDGET_STATUS_INFO -> StatusInfoBarWidget()
        FraisData.BUILTIN_WIDGET_NOTIFICATION -> NotificationHubWidget()
        FraisData.BUILTIN_WIDGET_ACTIVE_CALL -> {
            val activeCall by CallManager.activeCall.collectAsState()
            ActiveCallWidget(call = activeCall)
        }
        else -> {
            Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                Text("Unknown Built-in Widget: ${widget.provider}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun AndroidWidgetHostViewWrapper(
    widget: FraisData.WidgetMetadata,
    height: Int
) {
    val context = LocalContext.current
    val providerInfo = remember(widget.appWidgetId) {
        WidgetManager.getAppWidgetInfo(widget.appWidgetId)
    }

    val heightModifier = if (height > 0) Modifier.height(height.dp) else Modifier.height(120.dp)

    if (providerInfo != null) {
        var createError by remember(widget.appWidgetId) { mutableStateOf<String?>(null) }
        val hostView = remember(widget.appWidgetId) {
            runCatching {
                WidgetManager.createView(context, widget.appWidgetId, providerInfo).apply {
                    setAppWidget(widget.appWidgetId, providerInfo)
                }
            }.onSuccess {
                createError = null
            }.onFailure { err ->
                HLog.e(err)
                createError = err.localizedMessage ?: "Failed to inflate widget view"
            }.getOrNull()
        }

        if (hostView != null && createError == null) {
            AndroidView(
                factory = { hostView },
                modifier = Modifier
                    .fillMaxWidth()
                    .then(heightModifier)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (height > 0) height.dp else 100.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "COULD NOT LOAD WIDGET (${createError ?: "Binding failed"})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("WIDGET PROVIDER NOT FOUND", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
fun WidgetOptionsDialog(
    @Suppress("UNUSED_PARAMETER") widget: FraisData.WidgetMetadata,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
    onStartResize: () -> Unit
) {
    NothingDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        border = null,
        title = null,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    onClick = {
                        onDismiss()
                        onStartResize()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AspectRatio,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "RESIZE WIDGET",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            letterSpacing = 1.sp
                        )
                    }
                }

                Surface(
                    onClick = {
                        onDismiss()
                        onRemove()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = NothingRed.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, NothingRed.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = NothingRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "REMOVE WIDGET",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = NothingRed,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        },
        confirmButton = null
    )
}

private data class NativeWidgetOption(
    val id: String,
    val name: String,
    val description: String,
    val icon: ImageVector
)

@Composable
fun AddWidgetDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Native Faces, 1: System App Widgets
    val systemProviders = remember { WidgetAddFlowHandler.getInstalledWidgets(context) }

    val nativeWidgets = remember {
        listOf(
            NativeWidgetOption(FraisData.BUILTIN_WIDGET_STATUS_INFO, "Status Info Bar", "Clock, battery, day & week progress", Icons.Default.Sensors),
            NativeWidgetOption(FraisData.BUILTIN_WIDGET_MEDIA, "Media Controls", "Playback controls & album art", Icons.Default.MusicNote),
            NativeWidgetOption(FraisData.BUILTIN_WIDGET_NOTIFICATION, "Notification Hub", "Recent notifications overview", Icons.Default.Notifications),
            NativeWidgetOption(FraisData.BUILTIN_WIDGET_ACTIVE_CALL, "Call Controls", "Active call status & controls", Icons.Default.Call)
        )
    }

    NothingDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        border = null,
        title = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Pill 1: FACES
                Surface(
                    onClick = { selectedTab = 0 },
                    shape = RoundedCornerShape(16.dp),
                    color = if (selectedTab == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "FACES",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedTab == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Pill 2: SYSTEM
                Surface(
                    onClick = { selectedTab = 1 },
                    shape = RoundedCornerShape(16.dp),
                    color = if (selectedTab == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "SYSTEM",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedTab == 1) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(480.dp)
            ) {
                if (selectedTab == 0) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(nativeWidgets, key = { it.id }) { option ->
                            Surface(
                                onClick = {
                                    onDismiss()
                                    WidgetManager.addBuiltInWidget(option.id)
                                    HUI.showToast("ADDED ${option.name.uppercase()}")
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = option.icon,
                                                contentDescription = option.name,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = option.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = option.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Add",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (systemProviders.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "NO SYSTEM WIDGETS FOUND",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(systemProviders, key = { it.provider.flattenToString() }) { providerInfo ->
                                val label = providerInfo.loadLabel(context.packageManager)
                                val pkg = providerInfo.provider.packageName
                                val icon = remember(providerInfo) {
                                    runCatching { providerInfo.loadIcon(context, 0) }.getOrNull()
                                }

                                Surface(
                                    onClick = {
                                        onDismiss()
                                        MainActivity.instance?.startWidgetFlow(providerInfo)
                                            ?: HUI.showToast("UNABLE TO START WIDGET FLOW")
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                if (icon != null) {
                                                    AndroidView(
                                                        factory = { ctx ->
                                                            android.widget.ImageView(ctx).apply {
                                                                setImageDrawable(icon)
                                                                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                                                            }
                                                        },
                                                        modifier = Modifier.size(32.dp)
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Default.Widgets,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = pkg,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Add",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}
