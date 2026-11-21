package com.khaled.frais.features.widgets

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.khaled.frais.ui.components.AppIcon
import com.khaled.frais.ui.components.CompactOptionButton
import com.khaled.frais.ui.components.NothingDivider
import com.khaled.frais.ui.components.NothingDialog
import com.khaled.frais.ui.theme.NothingRed
import com.khaled.frais.utils.HMedia
import com.khaled.frais.utils.HPackages
import com.khaled.frais.utils.HUI

@Composable
fun WidgetStack(
    modifier: Modifier = Modifier,
    widgets: List<FraisData.WidgetMetadata>,
    onRemoveWidget: (FraisData.WidgetMetadata) -> Unit,
    onResizeWidget: (FraisData.WidgetMetadata, Int) -> Unit = { _, _ -> },
    state: LazyListState = rememberLazyListState(),
) {
    LazyColumn(
        state = state,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(widgets, key = { if (it.appWidgetId == -1) it.provider else it.appWidgetId.toString() }) { widget ->
            WidgetContainer(
                widget = widget,
                onRemove = { onRemoveWidget(widget) },
            ) { height ->
                onResizeWidget(widget, height)
            }
        }
        
        item {
            Spacer(Modifier.height(100.dp))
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
    
    // Live height state for smooth resizing
    var liveHeight by remember(widget.height) { mutableIntStateOf(if (widget.height > 0) widget.height else 100) }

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
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isResizing) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium)
                    else Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                )
                .clip(MaterialTheme.shapes.medium),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.05f),
            shape = MaterialTheme.shapes.medium
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onLongPress = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                showOptions = true
                            }
                        )
                    }
            ) {
                if (widget.appWidgetId == -1) {
                    BuiltInWidgetRenderer(widget, liveHeight)
                } else {
                    AndroidWidgetHostViewWrapper(widget, liveHeight)
                }
            }
        }

        if (isResizing) {
            // Resize Handle at the bottom
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(32.dp)
                    .offset(y = 16.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val dragDp = (dragAmount / density.density).toInt()
                                liveHeight = (liveHeight + dragDp).coerceIn(40, 600)
                            },
                            onDragEnd = {
                                isResizing = false
                                onResize(liveHeight)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.size(40.dp, 8.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                ) {}
            }
        }
    }
}

@Composable
fun BuiltInWidgetRenderer(widget: FraisData.WidgetMetadata, height: Int) {
    when (widget.provider) {
        FraisData.BUILTIN_WIDGET_MEDIA -> MediaControlWidget(height = height)
        else -> {
            Box(modifier = Modifier.fillMaxWidth().height(height.dp), contentAlignment = Alignment.Center) {
                Text("Unknown Widget: ${widget.provider}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetOptionsDialog(
    widget: FraisData.WidgetMetadata,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
    onResizeRequest: () -> Unit
) {
    val providerInfo = remember(widget.appWidgetId) {
        WidgetManager.getAppWidgetInfo(widget.appWidgetId)
    }
    val context = LocalContext.current
    val appInfo = providerInfo?.let { 
        remember(it.provider.packageName) { HPackages.getApplicationInfoOrNull(it.provider.packageName) }
    }

    NothingDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(info = appInfo, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = providerInfo?.loadLabel(context.packageManager)?.uppercase() ?: "WIDGET",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = providerInfo?.provider?.packageName ?: "Unknown",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = Color.Gray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column {
                NothingDivider(modifier = Modifier.padding(vertical = 8.dp))
                
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = 2
                ) {
                    val buttonModifier = Modifier.weight(1f).height(48.dp)

                    CompactOptionButton(
                        icon = Icons.Default.AspectRatio,
                        label = "RESIZE",
                        onClick = onResizeRequest,
                        modifier = buttonModifier
                    )

                    CompactOptionButton(
                        icon = Icons.Default.Info,
                        label = "DETAILS",
                        onClick = {
                            onDismiss()
                            providerInfo?.let {
                                HUI.startActivity(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    HPackages.packageUri(it.provider.packageName)
                                )
                            }
                        },
                        modifier = buttonModifier
                    )

                    CompactOptionButton(
                        icon = Icons.Default.Delete,
                        label = "REMOVE",
                        color = NothingRed,
                        onClick = onRemove,
                        modifier = buttonModifier
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("CLOSE") }
        }
    )
}

@Composable
fun AndroidWidgetHostViewWrapper(widget: FraisData.WidgetMetadata, height: Int) {
    val context = LocalContext.current
    val providerInfo = remember(widget.appWidgetId) {
        WidgetManager.getAppWidgetInfo(widget.appWidgetId)
    }

    if (providerInfo != null) {
        val heightModifier = if (height > 0) Modifier.height(height.dp) else Modifier.wrapContentHeight()

        val hostView = remember(widget.appWidgetId) {
            runCatching {
                WidgetManager.createView(context, widget.appWidgetId, providerInfo).apply {
                    setAppWidget(widget.appWidgetId, providerInfo)
                }
            }.getOrNull()
        }

        if (hostView != null) {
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
                Text("FAILED TO LOAD WIDGET VIEW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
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
