package com.khaled.frais.features.faces

import androidx.compose.ui.text.style.TextAlign

import androidx.compose.material.icons.filled.ArrowBack

import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.rememberScrollState

import android.os.Build

import android.appwidget.AppWidgetProviderInfo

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
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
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
    val refreshVersion by WidgetManager.refreshVersion.collectAsState()

    val providerInfo = remember(widget.appWidgetId, refreshVersion) {
        WidgetManager.getAppWidgetInfo(widget.appWidgetId)
    }

    val heightModifier = if (height > 0) Modifier.height(height.dp) else Modifier.height(120.dp)

    if (providerInfo != null) {
        var createError by remember(widget.appWidgetId, refreshVersion) { mutableStateOf<String?>(null) }
        val hostView = remember(widget.appWidgetId, refreshVersion) {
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

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedNativeId by remember { mutableStateOf<String?>(null) }
    var selectedSystemProvider by remember {
        mutableStateOf<AppWidgetProviderInfo?>(null)
    }

    var expandedSystemPackage by remember {
        mutableStateOf<String?>(null)
    }

    var systemProviders by remember {
        mutableStateOf(WidgetAddFlowHandler.getInstalledWidgets(context))
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1) {
            systemProviders = WidgetAddFlowHandler.getInstalledWidgets(context)
        }
    }

    val nativeWidgets = remember {
        listOf(
            NativeWidgetOption(
                FraisData.BUILTIN_WIDGET_MEDIA,
                "Media Controls",
                "Playback controls & album art",
                Icons.Default.MusicNote
            ),
            NativeWidgetOption(
                FraisData.BUILTIN_WIDGET_NOTIFICATION,
                "Notification Hub",
                "Recent notifications overview",
                Icons.Default.Notifications
            ),
            NativeWidgetOption(
                FraisData.BUILTIN_WIDGET_ACTIVE_CALL,
                "Call Controls",
                "Active call status & controls",
                Icons.Default.Call
            )
        )
    }

    val selectedNative = nativeWidgets.find {
        it.id == selectedNativeId
    }

    NothingDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        border = null,
        title = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (
                        selectedNative != null || selectedSystemProvider != null
                    ) "WIDGET PREVIEW" else "ADD WIDGETS",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = {
                            selectedTab = 0
                            selectedNativeId = null
                            selectedSystemProvider = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selectedTab == 0)
                            MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "FACES",
                                fontWeight = FontWeight.Bold,
                                color = if (selectedTab == 0)
                                    MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            selectedTab = 1
                            selectedNativeId = null
                            selectedSystemProvider = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selectedTab == 1)
                            MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "SYSTEM",
                                fontWeight = FontWeight.Bold,
                                color = if (selectedTab == 1)
                                    MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
                // =====================================
                // BUILT-IN WIDGET DETAILS
                // =====================================

                if (selectedNative != null && selectedTab == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        TextButton(
                            onClick = { selectedNativeId = null }
                        ) {
                            Icon(Icons.Default.ArrowBack, null)
                            Spacer(Modifier.width(6.dp))
                            Text("ALL FACES")
                        }

                        BuiltInWidgetPreview(
                            option = selectedNative,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                        )

                        Text(
                            selectedNative.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            selectedNative.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            "FRAIS BUILT-IN WIDGET",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Spacer(Modifier.height(4.dp))

                        Button(
                            onClick = {
                                val option = selectedNative
                                onDismiss()
                                WidgetManager.addBuiltInWidget(option.id)
                                HUI.showToast(
                                    "ADDED ${option.name.uppercase()}"
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Icon(Icons.Default.Add, null)
                            Spacer(Modifier.width(8.dp))
                            Text("ADD WIDGET")
                        }
                    }
                }

                // =====================================
                // ANDROID WIDGET DETAILS
                // =====================================

                else if (selectedSystemProvider != null && selectedTab == 1) {
                    val providerInfo = selectedSystemProvider!!

                    val label = providerInfo
                        .loadLabel(context.packageManager)
                        .toString()

                    val packageName = providerInfo.provider.packageName

                    val appLabel = remember(providerInfo) {
                        runCatching {
                            val appInfo = context.packageManager
                                .getApplicationInfo(packageName, 0)

                            context.packageManager
                                .getApplicationLabel(appInfo)
                                .toString()
                        }.getOrDefault(packageName)
                    }

                    val sizeLabel =
                        "${providerInfo.minWidth} × ${providerInfo.minHeight} dp"

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TextButton(
                            onClick = { selectedSystemProvider = null }
                        ) {
                            Icon(Icons.Default.ArrowBack, null)
                            Spacer(Modifier.width(6.dp))
                            Text("ALL WIDGETS")
                        }

                        SystemWidgetPreview(
                            providerInfo = providerInfo,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(225.dp)
                        )

                        Text(
                            label,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            appLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    sizeLabel,
                                    modifier = Modifier.padding(
                                        horizontal = 10.dp,
                                        vertical = 6.dp
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }

                            if (providerInfo.configure != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Text(
                                        "SETUP REQUIRED",
                                        modifier = Modifier.padding(
                                            horizontal = 10.dp,
                                            vertical = 6.dp
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }

                        Text(
                            packageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(Modifier.height(4.dp))

                        Button(
                            onClick = {
                                val activity = MainActivity.instance

                                if (activity != null) {
                                    onDismiss()
                                    activity.startWidgetFlow(providerInfo)
                                } else {
                                    HUI.showToast(
                                        "UNABLE TO START WIDGET FLOW"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Icon(Icons.Default.Add, null)
                            Spacer(Modifier.width(8.dp))
                            Text("ADD WIDGET")
                        }
                    }
                }

                // =====================================
                // BUILT-IN WIDGET GALLERY
                // =====================================

                else if (selectedTab == 0) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(nativeWidgets, key = { it.id }) { option ->
                            Surface(
                                onClick = {
                                    selectedNativeId = option.id
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant
                                        .copy(alpha = 0.3f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    BuiltInWidgetPreview(
                                        option = option,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(126.dp)
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                option.name,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Text(
                                                option.description,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = "Preview",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // =====================================
                // SYSTEM WIDGET GALLERY - GROUPED BY APP
                // =====================================

                else {
                    val groupedProviders = remember(systemProviders) {
                        systemProviders
                            .groupBy { it.provider.packageName }
                            .entries
                            .sortedBy { entry ->
                                runCatching {
                                    val info = context.packageManager
                                        .getApplicationInfo(entry.key, 0)
                                    context.packageManager
                                        .getApplicationLabel(info)
                                        .toString()
                                        .lowercase()
                                }.getOrDefault(entry.key.lowercase())
                            }
                    }

                    if (groupedProviders.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Widgets,
                                    contentDescription = null,
                                    modifier = Modifier.size(40.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "NO SYSTEM WIDGETS FOUND",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            groupedProviders.forEach { entry ->
                                val packageName = entry.key
                                val providers = entry.value

                                item(key = "app_$packageName") {
                                    val appLabel = remember(packageName) {
                                        runCatching {
                                            val info = context.packageManager
                                                .getApplicationInfo(packageName, 0)
                                            context.packageManager
                                                .getApplicationLabel(info)
                                                .toString()
                                        }.getOrDefault(packageName)
                                    }

                                    val appIcon = remember(packageName) {
                                        runCatching {
                                            context.packageManager
                                                .getApplicationIcon(packageName)
                                        }.getOrNull()
                                    }

                                    val expanded =
                                        expandedSystemPackage == packageName

                                    Surface(
                                        onClick = {
                                            expandedSystemPackage =
                                                if (expanded) null else packageName
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant
                                                .copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            if (appIcon != null) {
                                                AndroidView(
                                                    factory = { viewContext ->
                                                        android.widget.ImageView(viewContext).apply {
                                                            scaleType =
                                                                android.widget.ImageView.ScaleType.FIT_CENTER
                                                            setImageDrawable(appIcon)
                                                        }
                                                    },
                                                    modifier = Modifier.size(42.dp)
                                                )
                                            } else {
                                                Icon(
                                                    Icons.Default.Widgets,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(42.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }

                                            Column(
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    appLabel,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    packageName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            Text(
                                                "${providers.size} WIDGETS",
                                                modifier = Modifier
                                                    .background(
                                                        MaterialTheme.colorScheme.secondaryContainer,
                                                        RoundedCornerShape(8.dp)
                                                    )
                                                    .padding(
                                                        horizontal = 9.dp,
                                                        vertical = 6.dp
                                                    ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                fontWeight = FontWeight.Bold
                                            )

                                            Icon(
                                                if (expanded) Icons.Default.ExpandLess
                                                else Icons.Default.ExpandMore,
                                                contentDescription = if (expanded) "Collapse" else "Expand",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                if (expandedSystemPackage == packageName) {
                                    items(
                                        providers,
                                        key = { it.provider.flattenToString() }
                                    ) { providerInfo ->
                                        val widgetLabel = remember(providerInfo) {
                                            providerInfo.loadLabel(context.packageManager)
                                                .toString()
                                        }

                                        Surface(
                                            onClick = {
                                                selectedSystemProvider = providerInfo
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.outlineVariant
                                                    .copy(alpha = 0.3f)
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 14.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                SystemWidgetPreview(
                                                    providerInfo = providerInfo,
                                                    modifier = Modifier.size(
                                                        width = 104.dp,
                                                        height = 88.dp
                                                    )
                                                )

                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Text(
                                                        widgetLabel,
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        "${providerInfo.minWidth} × ${providerInfo.minHeight} dp",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    if (providerInfo.configure != null) {
                                                        Text(
                                                            "SETUP REQUIRED",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.tertiary
                                                        )
                                                    }
                                                    Text(
                                                        "TAP TO PREVIEW",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }

                                                Icon(
                                                    Icons.Default.ArrowForward,
                                                    contentDescription = "Preview widget",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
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

// =========================================
// BUILT-IN WIDGET VISUAL PREVIEW
// =========================================

@Composable
private fun BuiltInWidgetPreview(
    option: NativeWidgetOption,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF151922),
        border = BorderStroke(
            1.dp,
            Color.White.copy(alpha = 0.10f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    option.icon,
                    contentDescription = null,
                    tint = Color(0xFF65BFFF),
                    modifier = Modifier.size(20.dp)
                )

                Text(
                    option.name.uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp
                )

                Spacer(Modifier.weight(1f))

                Text(
                    "FRAIS",
                    color = Color(0xFF888F9D),
                    fontSize = 9.sp
                )
            }

            when (option.id) {
                FraisData.BUILTIN_WIDGET_MEDIA -> {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF293447),
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.MusicNote,
                                    null,
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "NOTHING PLAYING",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Media controls",
                                color = Color(0xFF9BA4B2),
                                fontSize = 10.sp
                            )
                        }
                    }

                    Text(
                        "PREVIOUS       PLAY       NEXT",
                        color = Color(0xFF65BFFF),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                FraisData.BUILTIN_WIDGET_NOTIFICATION -> {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        repeat(2) { index ->
                            Surface(
                                color = Color(0xFF242B37),
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(
                                                if (index == 0) Color(0xFF65BFFF)
                                                else Color(0xFFFF6B6B),
                                                CircleShape
                                            )
                                    )
                                    Column {
                                        Text(
                                            if (index == 0) "Notifications" else "Recent activity",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "Your notifications appear here",
                                            color = Color(0xFF9BA4B2),
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                FraisData.BUILTIN_WIDGET_ACTIVE_CALL -> {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF244F41),
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Call,
                                    null,
                                    tint = Color(0xFF65DDA8),
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "NO ACTIVE CALL",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Call information appears here",
                                color = Color(0xFF9BA4B2),
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// =========================================
// ANDROID WIDGET PROVIDER PREVIEW
// =========================================

@Composable
private fun SystemWidgetPreview(
    providerInfo: AppWidgetProviderInfo,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val previewImage = remember(providerInfo) {
        runCatching {
            providerInfo.loadPreviewImage(
                context,
                context.resources.displayMetrics.densityDpi
            )
        }.getOrNull()
    }

    val appIcon = remember(providerInfo) {
        runCatching {
            providerInfo.loadIcon(context, 0)
        }.getOrNull()
    }

    val previewLayoutId = remember(providerInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            providerInfo.previewLayout
        } else {
            0
        }
    }

    val hasProviderPreview = previewImage != null || previewLayoutId != 0
    val displayDrawable = previewImage ?: appIcon

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            if (previewLayoutId != 0 || displayDrawable != null) {
                AndroidView(
                    factory = { viewContext ->
                        val root = android.widget.FrameLayout(viewContext)

                        val layoutPreview = if (previewLayoutId != 0) {
                            runCatching {
                                android.widget.RemoteViews(
                                    providerInfo.provider.packageName,
                                    previewLayoutId
                                ).apply(viewContext, root)
                            }.getOrNull()
                        } else {
                            null
                        }

                        if (layoutPreview != null) {
                            if (layoutPreview.parent == null) {
                                root.addView(
                                    layoutPreview,
                                    android.widget.FrameLayout.LayoutParams(
                                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                        android.view.ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        } else if (displayDrawable != null) {
                            val imageView = android.widget.ImageView(viewContext).apply {
                                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                                setImageDrawable(displayDrawable)
                                contentDescription = "Widget preview"
                            }

                            root.addView(
                                imageView,
                                android.widget.FrameLayout.LayoutParams(
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }

                        root
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    Icons.Default.Widgets,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
            }

            if (!hasProviderPreview) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        "APP ICON · NO PREVIEW PROVIDED",
                        modifier = Modifier.padding(
                            horizontal = 8.dp,
                            vertical = 4.dp
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
