package com.blik.mmenu.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.blik.mmenu.model.InstalledAppInfo
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.ui.components.NeuActionPill
import com.blik.mmenu.ui.components.NeuCircleIconButton
import com.blik.mmenu.ui.dialogs.NeuInputField
import com.blik.mmenu.ui.dialogs.NeuModalDialog
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.util.AppLauncherUtils
import com.blik.mmenu.util.DeviceStatsUtils
import com.blik.mmenu.viewmodel.MenuViewModel
import com.blik.mmenu.viewmodel.addAndroidAppAt
import com.blik.mmenu.viewmodel.addAndroidApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun AppDrawerOverlay(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    apps: List<InstalledAppInfo>,
    isLoading: Boolean,
    targetParentId: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var longPressedApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    var draggingApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var draggingRootPos by remember { mutableStateOf(Offset.Zero) }
    var isDraggingOntoDesktop by remember { mutableStateOf(false) }

    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    val drawerAlpha = (settings.glassOpacity.coerceIn(25, 98) / 100f)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val rootW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val rootH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (isDraggingOntoDesktop) 0f else 1f)
                .background(tokens.bg.copy(alpha = drawerAlpha))
                .pointerInput(Unit) {
                    var downDrag = 0f
                    detectVerticalDragGestures(
                        onDragStart = { downDrag = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            downDrag += dragAmount
                            if (downDrag > 140f) onDismiss()
                        }
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        NeuInputField(query, { query = it }, "🔍 Поиск приложений (${apps.size})...", tokens)
                    }
                    NeuCircleIconButton(Icons.Rounded.Close, "Закрыть", tokens, size = 40.dp, onClick = onDismiss)
                }

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Загрузка приложений...", color = tokens.textMuted, fontSize = 14.sp)
                    }
                } else {
                    val cols = settings.appDrawerCols.coerceIn(3, 7)
                    val iconDp = settings.appDrawerIconSize.coerceIn(40, 84).dp

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            val cachedBmp = remember(app.packageName) { AppLauncherUtils.getCachedAppIcon(app.packageName) }
                            val bmp by produceState<ImageBitmap?>(initialValue = cachedBmp, app.packageName) {
                                if (value == null) {
                                    value = withContext(Dispatchers.IO) {
                                        AppLauncherUtils.getAppIconBitmap(context, app.packageName)
                                    }
                                }
                            }
                            var tileTopLeft by remember { mutableStateOf(Offset.Zero) }
                            var suppressTap by remember(app.packageName) { mutableStateOf(false) }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { tileTopLeft = it.boundsInRoot().topLeft }
                                    .pointerInput(app.packageName) {
                                        detectTapGestures(
                                            onTap = {
                                                if (!suppressTap) {
                                                    onDismiss()
                                                    AppLauncherUtils.launchAndroidApp(context, app.packageName)
                                                }
                                            }
                                        )
                                    }
                                    .pointerInput(app.packageName) {
                                        val slop = viewConfiguration.touchSlop
                                        var totalDrag = 0f
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { startOffset ->
                                                suppressTap = true
                                                totalDrag = 0f
                                                draggingApp = app
                                                draggingRootPos = tileTopLeft + startOffset
                                                isDraggingOntoDesktop = false
                                                DeviceStatsUtils.vibrate(context, 18)
                                            },
                                            onDrag = { ch, amt ->
                                                ch.consume()
                                                draggingRootPos += amt
                                                totalDrag += amt.getDistance()
                                                if (totalDrag > slop * 1.3f && !isDraggingOntoDesktop) {
                                                    isDraggingOntoDesktop = true
                                                }
                                            },
                                            onDragEnd = {
                                                val droppedApp = draggingApp
                                                val wasDragged = isDraggingOntoDesktop
                                                val pos = draggingRootPos
                                                draggingApp = null
                                                isDraggingOntoDesktop = false
                                                scope.launch { delay(90L); suppressTap = false }
                                                if (wasDragged && droppedApp != null) {
                                                    val nx = ((pos.x - with(density) { 28.dp.toPx() }) / rootW).coerceIn(0f, 0.94f)
                                                    val ny = ((pos.y - with(density) { 56.dp.toPx() }) / rootH).coerceIn(0f, 0.94f)
                                                    vm.addAndroidAppAt(droppedApp, nx, ny)
                                                    onDismiss()
                                                } else if (droppedApp != null) {
                                                    longPressedApp = droppedApp
                                                }
                                            },
                                            onDragCancel = {
                                                draggingApp = null
                                                isDraggingOntoDesktop = false
                                                scope.launch { delay(90L); suppressTap = false }
                                            }
                                        )
                                    }
                                    .padding(2.dp)
                            ) {
                                Box(modifier = Modifier.size(iconDp), contentAlignment = Alignment.Center) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp!!,
                                            contentDescription = app.label,
                                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(tokens.radiusDp))
                                        )
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize().neuRaised(tokens, depthScale = 0.6f), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Apps, null, tint = tokens.accent, modifier = Modifier.size(iconDp * 0.55f))
                                        }
                                    }
                                }
                                Text(
                                    text = tokens.formatText(app.label),
                                    color = tokens.text,
                                    fontSize = (tokens.desktopFontSp / tokens.uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = tokens.fontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        // Плавающая иконка под пальцем во время перетаскивания на рабочий стол
        draggingApp?.let { app ->
            if (isDraggingOntoDesktop) {
                val bmp = remember(app.packageName) { AppLauncherUtils.getCachedAppIcon(app.packageName) }
                val iconSz = settings.iconSize.dp
                val halfPx = with(density) { (iconSz / 2).toPx() }
                Box(
                    modifier = Modifier
                        .offset { IntOffset((draggingRootPos.x - halfPx).roundToInt(), (draggingRootPos.y - halfPx).roundToInt()) }
                        .size(iconSz)
                        .scale(1.15f)
                        .zIndex(20f),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(bitmap = bmp, contentDescription = null, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(tokens.radiusDp)))
                    } else {
                        Box(modifier = Modifier.fillMaxSize().neuRaised(tokens), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Apps, null, tint = tokens.accent, modifier = Modifier.size(iconSz * 0.6f))
                        }
                    }
                }
            }
        }
    }

    longPressedApp?.let { app ->
        NeuModalDialog(app.label, tokens, onDismiss = { longPressedApp = null }) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NeuActionPill("▶ Запустить", tokens, isPrimary = true, modifier = Modifier.fillMaxWidth()) {
                    longPressedApp = null
                    onDismiss()
                    AppLauncherUtils.launchAndroidApp(context, app.packageName)
                }
                NeuActionPill("➕ Добавить на рабочий стол", tokens, modifier = Modifier.fillMaxWidth()) {
                    vm.addAndroidApps(listOf(app), targetParentId)
                    longPressedApp = null
                }
                NeuActionPill("ℹ О приложении (Android)", tokens, modifier = Modifier.fillMaxWidth()) {
                    longPressedApp = null
                    AppLauncherUtils.openAppInfo(context, app.packageName)
                }
                NeuActionPill("Отмена", tokens, modifier = Modifier.fillMaxWidth()) { longPressedApp = null }
            }
        }
    }
}
