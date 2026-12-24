package com.khaled.frais.features.faces

import android.appwidget.AppWidgetHostView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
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

data class WidgetGridRow(
    val items: List<FraisData.WidgetMetadata>
)

fun createAdaptiveGridRows(widgets: List<FraisData.WidgetMetadata>): List<WidgetGridRow> {
    val rows = mutableListOf<WidgetGridRow>()
    var i = 0
    while (i < widgets.size) {
        val current = widgets[i]
        if (current.span == 2) {
            rows.add(WidgetGridRow(listOf(current)))
            i++
        } else {
            if (i + 1 < widgets.size && widgets[i + 1].span == 1) {
                rows.add(WidgetGridRow(listOf(current, widgets[i + 1])))
                i += 2
            } else {
                rows.add(WidgetGridRow(listOf(current)))
                i++
            }
        }
    }
    return rows
}

@Composable
fun WidgetStack(
    modifier: Modifier = Modifier,
    widgets: List<FraisData.WidgetMetadata>,
    onRemoveWidget: (FraisData.WidgetMetadata) -> Unit,
    onResizeWidget: (FraisData.WidgetMetadata, Int, Float) -> Unit = { _, _, _ -> },
    onGridConfigChange: (FraisData.WidgetMetadata, Int, Int, Float) -> Unit = { _, _, _, _ -> },
    onMoveUp: (FraisData.WidgetMetadata) -> Unit = {},
    onMoveDown: (FraisData.WidgetMetadata) -> Unit = {},
) {
    val rows = remember(widgets) { createAdaptiveGridRows(widgets) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        rows.forEach { row ->
            if (row.items.size == 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.items.forEach { widget ->
                        key(if (widget.appWidgetId == -1) widget.provider else widget.appWidgetId.toString()) {
                            WidgetContainer(
                                modifier = Modifier.weight(1f),
                                widget = widget,
                                onRemove = { onRemoveWidget(widget) },
                                onResize = { height, span, widthFraction ->
                                    onGridConfigChange(widget, height, span, widthFraction)
                                },
                                onMoveUp = { onMoveUp(widget) },
                                onMoveDown = { onMoveDown(widget) }
                            )
                        }
                    }
                }
            } else {
                val singleWidget = row.items[0]
                key(if (singleWidget.appWidgetId == -1) singleWidget.provider else singleWidget.appWidgetId.toString()) {
                    if (singleWidget.span == 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            WidgetContainer(
                                modifier = Modifier.weight(1f),
                                widget = singleWidget,
                                onRemove = { onRemoveWidget(singleWidget) },
                                onResize = { height, span, widthFraction ->
                                    onGridConfigChange(singleWidget, height, span, widthFraction)
                                },
                                onMoveUp = { onMoveUp(singleWidget) },
                                onMoveDown = { onMoveDown(singleWidget) }
                            )
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    } else {
                        WidgetContainer(
                            modifier = Modifier.fillMaxWidth(),
                            widget = singleWidget,
                            onRemove = { onRemoveWidget(singleWidget) },
                            onResize = { height, span, widthFraction ->
                                onGridConfigChange(singleWidget, height, span, widthFraction)
                            },
                            onMoveUp = { onMoveUp(singleWidget) },
                            onMoveDown = { onMoveDown(singleWidget) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WidgetContainer(
    modifier: Modifier = Modifier,
    widget: FraisData.WidgetMetadata,
    onRemove: () -> Unit,
    onResize: (height: Int, span: Int, widthFraction: Float) -> Unit,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {}
) {
    val haptics = LocalHapticFeedback.current
    var showOptions by remember { mutableStateOf(false) }
    var isResizing by remember { mutableStateOf(false) }
    val density = LocalDensity.current

    var liveHeight by remember { mutableIntStateOf(if (widget.height > 0) widget.height else 200) }
    var liveSpan by remember { mutableIntStateOf(widget.span) }
    var liveWidthFraction by remember { mutableFloatStateOf(if (widget.widthFraction > 0f) widget.widthFraction else 1.0f) }

    var isMinimized by remember { mutableStateOf(widget.isMinimized) }

    LaunchedEffect(widget.height, widget.span, widget.widthFraction, widget.isMinimized) {
        if (widget.height > 0) {
            liveHeight = widget.height
        }
        liveSpan = widget.span
        liveWidthFraction = widget.widthFraction
        isMinimized = widget.isMinimized
    }

    Column(
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .pointerInput(isResizing) {
                    detectTapGestures(
                        onTap = {
                            if (isResizing) {
                                isResizing = false
                                onResize(liveHeight, liveSpan, liveWidthFraction)
                            } else {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val targetMinimized = !isMinimized
                                isMinimized = targetMinimized
                                WidgetManager.updateWidgetMinimized(widget, targetMinimized)
                            }
                        },
                        onLongPress = {
                            if (!isResizing) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                showOptions = true
                            }
                        }
                    )
                },
            color = Color.Transparent
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .width(32.dp)
                        .height(3.dp),
                    shape = RoundedCornerShape(1.5.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isMinimized) 0.6f else 0.3f)
                ) {}
            }
        }

        Spacer(Modifier.height(2.dp))

        if (!isMinimized) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(liveHeight.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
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
                }

                if (showOptions) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f), RoundedCornerShape(16.dp))
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .wrapContentHeight(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 4.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        onClick = {
                                            showOptions = false
                                            onMoveUp()
                                        },
                                        modifier = Modifier.weight(1f).height(34.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.ArrowUpward, null, Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("UP", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                        }
                                    }

                                    Surface(
                                        onClick = {
                                            showOptions = false
                                            onMoveDown()
                                        },
                                        modifier = Modifier.weight(1f).height(34.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.ArrowDownward, null, Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("DOWN", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                        }
                                    }

                                    Surface(
                                        onClick = {
                                            val targetSpan = if (liveSpan == 1) 2 else 1
                                            liveSpan = targetSpan
                                            showOptions = false
                                            onResize(liveHeight, targetSpan, if (targetSpan == 1) 0.5f else 1.0f)
                                        },
                                        modifier = Modifier.weight(1.2f).height(34.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.GridView, null, Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (liveSpan == 1) "1/2 (HALF)" else "2/2 (FULL)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        onClick = {
                                            showOptions = false
                                            isResizing = true
                                        },
                                        modifier = Modifier.weight(1f).height(34.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primary
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.AspectRatio, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimary)
                                            Spacer(Modifier.width(4.dp))
                                            Text("RESIZE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary, fontSize = 10.sp)
                                        }
                                    }

                                    Surface(
                                        onClick = {
                                            showOptions = false
                                            onRemove()
                                        },
                                        modifier = Modifier.weight(1f).height(34.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        color = NothingRed.copy(alpha = 0.15f),
                                        border = BorderStroke(1.dp, NothingRed.copy(alpha = 0.3f))
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.Delete, null, Modifier.size(14.dp), tint = NothingRed)
                                            Spacer(Modifier.width(4.dp))
                                            Text("REMOVE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = NothingRed, fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isResizing) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val dragDpY = (dragAmount.y / density.density).toInt()
                                        liveHeight = (liveHeight + dragDpY).coerceIn(80, 800)

                                        val dragFractionX = dragAmount.x / 300f
                                        liveWidthFraction = (liveWidthFraction + dragFractionX).coerceIn(0.4f, 1.0f)
                                        liveSpan = if (liveWidthFraction >= 0.72f) 2 else 1
                                    },
                                    onDragEnd = {},
                                    onDragCancel = {}
                                )
                            }
                    ) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .clickable {
                                    isResizing = false
                                    onResize(liveHeight, liveSpan, if (liveSpan == 1) 0.5f else 1.0f)
                                },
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
                                    contentDescription = "Done",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "$liveHeight DP • ${if (liveSpan == 1) "HALF (1/2)" else "FULL (2/2)"} (Done)",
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

        var lastWidth by remember { mutableIntStateOf(0) }
        var lastHeight by remember { mutableIntStateOf(0) }

        if (hostView != null && createError == null) {
            AndroidView(
                factory = { _ ->
                    (hostView.parent as? android.view.ViewGroup)?.removeView(hostView)
                    hostView
                },
                update = { view ->
                    WidgetManager.startListening()
                    val width = view.width
                    val height = view.height
                    if (width > 0 && height > 0 && (width != lastWidth || height != lastHeight)) {
                        lastWidth = width
                        lastHeight = height
                        WidgetManager.updateWidgetOptions(context, widget.appWidgetId, width, height, providerInfo)
                        view.requestLayout()
                    }
                },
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
