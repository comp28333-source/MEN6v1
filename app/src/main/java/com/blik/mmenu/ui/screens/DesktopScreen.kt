package com.blik.mmenu.ui.screens

import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.blik.mmenu.model.EffectiveSettings
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.ui.components.*
import com.blik.mmenu.ui.dialogs.NeuModalDialog
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.neuInset
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.util.DeviceStatsUtils
import com.blik.mmenu.viewmodel.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesktopScreen(
    vm: MenuViewModel,
    settings: MenuSettings,
    eff: EffectiveSettings,
    tokens: NeuThemeTokens,
    allItems: List<MenuItem>,
    navStack: List<String>,
    openWindowIds: Set<String>,
    passwordHash: String,
    storageSizeLabel: String,
    widgetViewFactory: (MenuItem) -> View?
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val rootItems = remember(allItems) {
        allItems.filter { it.visible && it.parentId == null }
    }

    var showDesktopAddModal by remember { mutableStateOf(false) }
    var draggingItemId by remember { mutableStateOf<String?>(null) }
    val activeWidgetEditId by vm.activeWidgetEditId.collectAsState()
    val moveOnDesktopItemId by vm.moveOnDesktopItemId.collectAsState()

    val pinnedItems = remember(settings.pinnedIds, allItems) {
        settings.pinnedIds.mapNotNull { pid -> allItems.find { it.id == pid && it.visible } }
    }
    val runningExtraItems = remember(openWindowIds, pinnedItems, allItems) {
        val pinnedSet = pinnedItems.map { it.id }.toSet()
        openWindowIds.filterNot { pinnedSet.contains(it) }.mapNotNull { id -> allItems.find { it.id == id } }
    }

    val anyTopBtnVisible = settings.showSearchBtn || settings.showLockBtn || settings.showThemeBtn || settings.showSettingsBtn
    val bottomEdgePx = with(density) { 88.dp.toPx() }
    val swipeThresholdPx = with(density) { 60.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(settings.appDrawerSwipeUp) {
                if (!settings.appDrawerSwipeUp) return@pointerInput
                var startedAtBottom = false
                var accum = 0f
                val totalH = size.height.toFloat()
                detectVerticalDragGestures(
                    onDragStart = { startPos ->
                        startedAtBottom = startPos.y >= (totalH - bottomEdgePx)
                        accum = 0f
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (startedAtBottom) {
                            accum += dragAmount
                            if (accum < -swipeThresholdPx) {
                                startedAtBottom = false
                                accum = 0f
                                if (vm.installedApps.value.isEmpty()) vm.loadInstalledAppsAsync()
                                vm.showAppDrawer.value = true
                            }
                        }
                    },
                    onDragEnd = { startedAtBottom = false; accum = 0f },
                    onDragCancel = { startedAtBottom = false; accum = 0f }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (settings.showStatusBar) {
                OsStatusBar(
                    settings = settings,
                    tokens = tokens,
                    openWindowCount = openWindowIds.size,
                    storageSizeLabel = storageSizeLabel,
                    hasPassword = passwordHash.isNotBlank(),
                    onTasksClick = { vm.showTaskSwitcher.value = true }
                )
            }

            if (anyTopBtnVisible) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        if (settings.showSearchBtn) {
                            NeuCircleIconButton(Icons.Rounded.Search, "Поиск", tokens) { vm.showSearchModal.value = true }
                        }
                        if (settings.showLockBtn) {
                            NeuCircleIconButton(
                                icon = Icons.Rounded.Key,
                                contentDescription = "Защита паролем",
                                tokens = tokens,
                                tint = Color(0xFFEAB308),
                                badgeDotColor = if (passwordHash.isNotBlank()) tokens.success else null
                            ) { vm.showPasswordModal.value = true }
                        }
                        if (settings.showThemeBtn) {
                            NeuCircleIconButton(
                                icon = if (tokens.isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                contentDescription = "Переключить тему",
                                tokens = tokens
                            ) { vm.cycleTheme() }
                        }
                        if (settings.showSettingsBtn) {
                            NeuCircleIconButton(Icons.Rounded.Settings, "Настройки", tokens) {
                                vm.manageParentId.value = navStack.lastOrNull()
                                vm.showSettingsModal.value = true
                            }
                        }
                    }
                }
            }

            // Область рабочего стола: слой пустого фона (для добавления) лежит ОТДЕЛЬНО ПОД иконками, чтобы не перехватывать зажатие иконок!
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .combinedClickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = { if (activeWidgetEditId != null) vm.activeWidgetEditId.value = null },
                            onLongClick = {
                                if (activeWidgetEditId != null) {
                                    vm.activeWidgetEditId.value = null
                                } else {
                                    DeviceStatsUtils.vibrate(context, 18)
                                    showDesktopAddModal = true
                                }
                            }
                        )
                )

                if (rootItems.isEmpty()) {
                    EmptyDesktopView(
                        tokens = tokens,
                        onAddCategory = { vm.editingCategoryId.value = null; vm.categoryEditorParentId.value = null; vm.showCategoryEditor.value = true },
                        onAddBlock = { vm.editingBlockId.value = null; vm.blockEditorParentId.value = null; vm.prefillBlockCode.value = null; vm.showBlockEditor.value = true },
                        onAddApp = { vm.appPickerParentId.value = null; if (vm.installedApps.value.isEmpty()) vm.loadInstalledAppsAsync(); vm.showAppPicker.value = true },
                        onAddWidget = { vm.loadInstalledWidgetsAsync(); vm.showWidgetPicker.value = true }
                    )
                } else {
                    when (settings.menuStyle) {
                        "list" -> {
                            DesktopListView(
                                items = rootItems.filter { it.type != "widget" },
                                eff = eff,
                                tokens = tokens,
                                openWindowIds = openWindowIds,
                                isLockedFn = { vm.isItemLocked(it) },
                                onItemClick = { item, origin -> vm.openItem(item.id, origin) },
                                onItemLongClick = { DeviceStatsUtils.vibrate(context, 20); vm.actionSheetItemId.value = it.id }
                            )
                        }
                        "icons" -> {
                            DesktopGridView(
                                items = rootItems.filter { it.type != "widget" },
                                eff = eff,
                                tokens = tokens,
                                openWindowIds = openWindowIds,
                                isLockedFn = { vm.isItemLocked(it) },
                                onItemClick = { item, origin -> vm.openItem(item.id, origin) },
                                onItemLongClick = { DeviceStatsUtils.vibrate(context, 20); vm.actionSheetItemId.value = it.id }
                            )
                        }
                        else -> {
                            FreeLauncherCanvas(
                                items = rootItems,
                                settings = settings,
                                tokens = tokens,
                                openWindowIds = openWindowIds,
                                draggingItemId = draggingItemId,
                                activeWidgetEditId = activeWidgetEditId,
                                moveOnDesktopItemId = moveOnDesktopItemId,
                                isLockedFn = { vm.isItemLocked(it) },
                                widgetViewFactory = widgetViewFactory,
                                onDraggingChange = { draggingItemId = it },
                                onItemClick = { item, origin -> vm.openItem(item.id, origin) },
                                onItemLongAction = { item ->
                                    DeviceStatsUtils.vibrate(context, 24)
                                    vm.actionSheetItemId.value = item.id
                                },
                                onMovePosition = { itemId, nx, ny ->
                                    vm.updateItemPosition(itemId, nx, ny, settings.snapToGrid)
                                },
                                onDropIntoFolder = { draggedId, folder ->
                                    vm.moveItemToParent(draggedId, folder.id, "Перемещено в «${folder.title}»")
                                },
                                onWidgetGeometryChange = { wId, nc, nr, sc, sr ->
                                    vm.updateWidgetGeometryAndShiftIcons(wId, nc, nr, sc, sr)
                                },
                                onFinishWidgetEdit = { vm.activeWidgetEditId.value = null },
                                onDeleteWidget = { wId -> vm.deleteItemById(wId) },
                                onTapPlaceMove = { nx, ny -> moveOnDesktopItemId?.let { id -> vm.updateItemPosition(id, nx, ny, settings.snapToGrid); vm.moveOnDesktopItemId.value = null } }
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                WatermarkBlik(
                    tokens = tokens,
                    modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 4.dp)
                )
                if (settings.showDock) {
                    OsDockBar(
                        settings = settings,
                        pinnedItems = pinnedItems,
                        runningExtraItems = runningExtraItems,
                        openWindowIds = openWindowIds,
                        tokens = tokens,
                        onItemClick = { vm.openItem(it.id) },
                        onItemLongClick = { DeviceStatsUtils.vibrate(context, 18); vm.actionSheetItemId.value = it.id },
                        onOpenAppDrawer = {
                            if (vm.installedApps.value.isEmpty()) vm.loadInstalledAppsAsync()
                            vm.showAppDrawer.value = true
                        },
                        onTasksClick = { vm.showTaskSwitcher.value = true },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }
    }

    if (showDesktopAddModal) {
        NeuModalDialog("ДОБАВИТЬ НА РАБОЧИЙ СТОЛ", tokens, onDismiss = { showDesktopAddModal = false }) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NeuActionPill("📁 Новая папка", tokens, modifier = Modifier.fillMaxWidth()) {
                    showDesktopAddModal = false
                    vm.editingCategoryId.value = null; vm.categoryEditorParentId.value = null; vm.showCategoryEditor.value = true
                }
                NeuActionPill("🧩 Новый HTML-блок", tokens, isPrimary = true, modifier = Modifier.fillMaxWidth()) {
                    showDesktopAddModal = false
                    vm.editingBlockId.value = null; vm.blockEditorParentId.value = null; vm.prefillBlockCode.value = null; vm.showBlockEditor.value = true
                }
                NeuActionPill("📱 Android-приложение", tokens, modifier = Modifier.fillMaxWidth()) {
                    showDesktopAddModal = false
                    vm.appPickerParentId.value = null
                    if (vm.installedApps.value.isEmpty()) vm.loadInstalledAppsAsync()
                    vm.showAppPicker.value = true
                }
                NeuActionPill("🖼 Android-виджет", tokens, modifier = Modifier.fillMaxWidth()) {
                    showDesktopAddModal = false
                    vm.loadInstalledWidgetsAsync()
                    vm.showWidgetPicker.value = true
                }
                NeuActionPill("⚙ Настройки blLauncher", tokens, modifier = Modifier.fillMaxWidth()) {
                    showDesktopAddModal = false
                    vm.showSettingsModal.value = true
                }
            }
        }
    }
}

@Composable
private fun FreeLauncherCanvas(
    items: List<MenuItem>,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    openWindowIds: Set<String>,
    draggingItemId: String?,
    activeWidgetEditId: String?,
    moveOnDesktopItemId: String?,
    isLockedFn: (MenuItem) -> Boolean,
    widgetViewFactory: (MenuItem) -> View?,
    onDraggingChange: (String?) -> Unit,
    onItemClick: (MenuItem, Offset?) -> Unit,
    onItemLongAction: (MenuItem) -> Unit,
    onMovePosition: (String, Float, Float) -> Unit,
    onDropIntoFolder: (String, MenuItem) -> Unit,
    onWidgetGeometryChange: (String, Int, Int, Int, Int) -> Unit,
    onFinishWidgetEdit: () -> Unit,
    onDeleteWidget: (String) -> Unit,
    onTapPlaceMove: (Float, Float) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val cols = settings.desktopCols.coerceIn(2, 12)
    val rows = settings.desktopRows.coerceIn(3, 16)
    var hoveredFolderId by remember { mutableStateOf<String?>(null) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val canvasW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val canvasH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val cellWPx = canvasW / cols
        val cellHPx = canvasH / rows
        val cellWDp = with(density) { cellWPx.toDp() }
        val cellHDp = with(density) { cellHPx.toDp() }

        val fittedIconDp = minOf(
            settings.iconSize.dp,
            (cellWDp - 8.dp).coerceAtLeast(26.dp),
            (cellHDp - 22.dp).coerceAtLeast(26.dp)
        )

        if ((draggingItemId != null || activeWidgetEditId != null || moveOnDesktopItemId != null) && settings.snapToGrid) {
            val gridLineColor = tokens.accent.copy(alpha = 0.24f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                for (c in 0..cols) {
                    val x = c * cellWPx
                    drawLine(gridLineColor, Offset(x, 0f), Offset(x, canvasH), strokeWidth = 1.dp.toPx())
                }
                for (r in 0..rows) {
                    val y = r * cellHPx
                    drawLine(gridLineColor, Offset(0f, y), Offset(canvasW, y), strokeWidth = 1.dp.toPx())
                }
            }
        }

        if (moveOnDesktopItemId != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(20f)
                    .pointerInput(moveOnDesktopItemId, canvasW, canvasH) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val nx = (down.position.x / canvasW).coerceIn(0f, 0.96f)
                            val ny = (down.position.y / canvasH).coerceIn(0f, 0.96f)
                            onTapPlaceMove(nx, ny)
                        }
                    }
            )
        }

        val itemCoords = remember(items, canvasW, canvasH, cols, rows) {
            val stepX = 1f / cols
            val stepY = 1f / rows
            val used = mutableSetOf<Pair<Int, Int>>()
            val coords = mutableMapOf<String, Offset>()

            items.filter { it.type == "widget" }.forEach { w ->
                val c0 = if (w.posX >= 0f) (w.posX / stepX).roundToInt().coerceIn(0, (cols - w.spanCols).coerceAtLeast(0)) else 0
                val r0 = if (w.posY >= 0f) (w.posY / stepY).roundToInt().coerceIn(0, (rows - w.spanRows).coerceAtLeast(0)) else 0
                for (dr in 0 until w.spanRows) {
                    for (dc in 0 until w.spanCols) {
                        used.add((c0 + dc).coerceAtMost(cols - 1) to (r0 + dr).coerceAtMost(rows - 1))
                    }
                }
                coords[w.id] = Offset(c0 * cellWPx, r0 * cellHPx)
            }

            items.filter { it.type != "widget" }.forEach { item ->
                if (!settings.snapToGrid && item.posX >= 0f && item.posY >= 0f) {
                    coords[item.id] = Offset(item.posX.coerceIn(0f, 0.92f) * canvasW, item.posY.coerceIn(0f, 0.92f) * canvasH)
                } else {
                    val prefC = if (item.posX >= 0f) (item.posX / stepX).roundToInt().coerceIn(0, cols - 1) else 0
                    val prefR = if (item.posY >= 0f) (item.posY / stepY).roundToInt().coerceIn(0, rows - 1) else 0
                    var finalCell = prefC to prefR
                    if (used.contains(finalCell)) {
                        var bestDist = Int.MAX_VALUE
                        for (rr in 0 until rows) {
                            for (cc in 0 until cols) {
                                if (!used.contains(cc to rr)) {
                                    val d = kotlin.math.abs(cc - prefC) + kotlin.math.abs(rr - prefR)
                                    if (d < bestDist) {
                                        bestDist = d
                                        finalCell = cc to rr
                                    }
                                }
                            }
                        }
                    }
                    used.add(finalCell)
                    coords[item.id] = Offset(finalCell.first * cellWPx, finalCell.second * cellHPx)
                }
            }
            coords
        }

        // Актуальные ссылки через rememberUpdatedState, чтобы pointerInput(item.id) НИКОГДА не сбрасывался в процессе жеста!
        val curCoords by rememberUpdatedState(itemCoords)
        val curItems by rememberUpdatedState(items)
        val curCols by rememberUpdatedState(cols)
        val curRows by rememberUpdatedState(rows)
        val curCanvasW by rememberUpdatedState(canvasW)
        val curCanvasH by rememberUpdatedState(canvasH)
        val curCellWPx by rememberUpdatedState(cellWPx)
        val curCellHPx by rememberUpdatedState(cellHPx)

        items.forEach { item ->
            key(item.id) {
                val baseOffset = itemCoords[item.id] ?: Offset.Zero
                val curBaseOffset by rememberUpdatedState(baseOffset)
                var dragOffset by remember(item.id) { mutableStateOf(Offset.Zero) }
                var isDraggingThis by remember(item.id) { mutableStateOf(false) }
                var itemRootCenter by remember { mutableStateOf<Offset?>(null) }
                val isFolderHover = hoveredFolderId == item.id

                val isWidget = item.type == "widget"
                val isEditingThisWidget = isWidget && activeWidgetEditId == item.id
                val wSpanC = if (isWidget) item.spanCols.coerceIn(1, cols) else 1
                val wSpanR = if (isWidget) item.spanRows.coerceIn(1, rows) else 1
                val boxWPx = cellWPx * wSpanC
                val boxHPx = cellHPx * wSpanR
                val boxWDp = cellWDp * wSpanC
                val boxHDp = cellHDp * wSpanR

                val maxX = (canvasW - boxWPx).coerceAtLeast(0f)
                val maxY = (canvasH - boxHPx).coerceAtLeast(0f)
                val curX = (baseOffset.x + dragOffset.x).coerceIn(0f, maxX)
                val curY = (baseOffset.y + dragOffset.y).coerceIn(0f, maxY)

                if (isWidget) {
                    var resizeRightPx by remember(item.id, wSpanC) { mutableFloatStateOf(0f) }
                    var resizeBottomPx by remember(item.id, wSpanR) { mutableFloatStateOf(0f) }
                    var resizeLeftPx by remember(item.id, wSpanC) { mutableFloatStateOf(0f) }
                    var resizeTopPx by remember(item.id, wSpanR) { mutableFloatStateOf(0f) }

                    val liveLeftPx = (curX + resizeLeftPx).coerceIn(0f, canvasW - cellWPx)
                    val liveTopPx = (curY + resizeTopPx).coerceIn(0f, canvasH - cellHPx)
                    val liveWDp = with(density) { (boxWPx + resizeRightPx - resizeLeftPx).coerceIn(cellWPx, canvasW).toDp() }
                    val liveHDp = with(density) { (boxHPx + resizeBottomPx - resizeTopPx).coerceIn(cellHPx, canvasH).toDp() }

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(liveLeftPx.roundToInt(), liveTopPx.roundToInt()) }
                            .size(liveWDp, liveHDp)
                            .zIndex(if (isEditingThisWidget) 12f else 0.5f)
                            .padding(3.dp)
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                val hostView = widgetViewFactory(item)
                                if (hostView != null) {
                                    (hostView.parent as? ViewGroup)?.removeView(hostView)
                                    hostView.layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    hostView
                                } else View(ctx)
                            }
                        )

                        if (isEditingThisWidget) {
                            val curCol = (baseOffset.x / cellWPx).roundToInt().coerceIn(0, cols - 1)
                            val curRow = (baseOffset.y / cellHPx).roundToInt().coerceIn(0, rows - 1)

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(tokens.accent.copy(alpha = 0.12f), RoundedCornerShape(tokens.radiusDp))
                                    .border(2.5.dp, tokens.accent, RoundedCornerShape(tokens.radiusDp))
                                    .pointerInput(item.id, cols, rows, cellWPx, cellHPx) {
                                        detectDragGestures(
                                            onDrag = { ch, amt -> ch.consume(); dragOffset += amt },
                                            onDragEnd = {
                                                val nc = ((curBaseOffset.x + dragOffset.x) / curCellWPx).roundToInt()
                                                val nr = ((curBaseOffset.y + dragOffset.y) / curCellHPx).roundToInt()
                                                dragOffset = Offset.Zero
                                                onWidgetGeometryChange(item.id, nc, nr, wSpanC, wSpanR)
                                            },
                                            onDragCancel = { dragOffset = Offset.Zero }
                                        )
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(28.dp).clip(CircleShape).background(tokens.success).clickable { onFinishWidgetEdit() },
                                        contentAlignment = Alignment.Center
                                    ) { Icon(Icons.Rounded.Check, "Готово", tint = Color(0xFF0A2411), modifier = Modifier.size(16.dp)) }
                                    Box(
                                        modifier = Modifier.size(28.dp).clip(CircleShape).background(tokens.danger).clickable { onDeleteWidget(item.id) },
                                        contentAlignment = Alignment.Center
                                    ) { Icon(Icons.Rounded.Close, "Удалить", tint = Color.White, modifier = Modifier.size(16.dp)) }
                                }

                                WidgetEdgeHandle(Modifier.align(Alignment.CenterEnd).offset(x = 6.dp), tokens,
                                    onDrag = { d -> resizeRightPx += d.x },
                                    onDragEnd = {
                                        val deltaC = (resizeRightPx / cellWPx).roundToInt()
                                        resizeRightPx = 0f
                                        onWidgetGeometryChange(item.id, curCol, curRow, (wSpanC + deltaC).coerceIn(1, cols - curCol), wSpanR)
                                    })
                                WidgetEdgeHandle(Modifier.align(Alignment.BottomCenter).offset(y = 6.dp), tokens,
                                    onDrag = { d -> resizeBottomPx += d.y },
                                    onDragEnd = {
                                        val deltaR = (resizeBottomPx / cellHPx).roundToInt()
                                        resizeBottomPx = 0f
                                        onWidgetGeometryChange(item.id, curCol, curRow, wSpanC, (wSpanR + deltaR).coerceIn(1, rows - curRow))
                                    })
                                WidgetEdgeHandle(Modifier.align(Alignment.CenterStart).offset(x = (-6).dp), tokens,
                                    onDrag = { d -> resizeLeftPx += d.x },
                                    onDragEnd = {
                                        val deltaC = (resizeLeftPx / cellWPx).roundToInt()
                                        val newC = (curCol + deltaC).coerceIn(0, curCol + wSpanC - 1)
                                        val newSpanC = (wSpanC - (newC - curCol)).coerceAtLeast(1)
                                        resizeLeftPx = 0f
                                        onWidgetGeometryChange(item.id, newC, curRow, newSpanC, wSpanR)
                                    })
                                WidgetEdgeHandle(Modifier.align(Alignment.TopCenter).offset(y = (-6).dp), tokens,
                                    onDrag = { d -> resizeTopPx += d.y },
                                    onDragEnd = {
                                        val deltaR = (resizeTopPx / cellHPx).roundToInt()
                                        val newR = (curRow + deltaR).coerceIn(0, curRow + wSpanR - 1)
                                        val newSpanR = (wSpanR - (newR - curRow)).coerceAtLeast(1)
                                        resizeTopPx = 0f
                                        onWidgetGeometryChange(item.id, curCol, newR, wSpanC, newSpanR)
                                    })
                            }
                        }
                    }
                } else {
                    val isMoveHighlighted = moveOnDesktopItemId == item.id
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(baseOffset.x.roundToInt(), baseOffset.y.roundToInt()) }
                            .size(boxWDp, boxHDp)
                            .zIndex(if (isDraggingThis || isMoveHighlighted) 10f else 1f)
                            .onGloballyPositioned { coords -> itemRootCenter = coords.boundsInRoot().center }
                            .pointerInput(item.id) {
                                val slop = viewConfiguration.touchSlop
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    var movedEarly = false
                                    var releasedEarly = false

                                    val timed = withTimeoutOrNull(200L) {
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: continue
                                            if (!ch.pressed) {
                                                releasedEarly = true
                                                ch.consume()
                                                return@withTimeoutOrNull false
                                            }
                                            if ((ch.position - down.position).getDistance() > slop) {
                                                movedEarly = true
                                                return@withTimeoutOrNull false
                                            }
                                        }
                                        false
                                    }

                                    if (releasedEarly) {
                                        onItemClick(item, itemRootCenter)
                                        return@awaitEachGesture
                                    }
                                    if (movedEarly || timed != null) {
                                        return@awaitEachGesture
                                    }

                                    // 200ms удержания: иконка приподнимается, можно сразу тащить или дождаться меню
                                    isDraggingThis = true
                                    onDraggingChange(item.id)
                                    DeviceStatsUtils.vibrate(context, 16)

                                    var maxDist = 0f
                                    var menuOpened = false
                                    val menuJob = scope.launch {
                                        delay(550L)
                                        if (maxDist < slop * 1.4f) {
                                            menuOpened = true
                                            isDraggingThis = false
                                            dragOffset = Offset.Zero
                                            hoveredFolderId = null
                                            onDraggingChange(null)
                                            onItemLongAction(item)
                                        }
                                    }

                                    try {
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                            ch.consume()
                                            if (!ch.pressed) break
                                            if (!menuOpened) {
                                                val diff = ch.position - down.position
                                                val dist = diff.getDistance()
                                                if (dist > maxDist) maxDist = dist
                                                if (maxDist >= slop * 1.4f) {
                                                    menuJob.cancel()
                                                    dragOffset = diff
                                                    val cW = curCellWPx
                                                    val cH = curCellHPx
                                                    val centerX = curBaseOffset.x + dragOffset.x + cW / 2f
                                                    val centerY = curBaseOffset.y + dragOffset.y + cH / 2f
                                                    val targetFolder = curItems.firstOrNull { other ->
                                                        other.id != item.id && other.type == "category" && run {
                                                            val oPos = curCoords[other.id] ?: return@run false
                                                            val oCx = oPos.x + cW / 2f
                                                            val oCy = oPos.y + cH / 2f
                                                            hypot(centerX - oCx, centerY - oCy) < minOf(cW, cH) * 0.44f
                                                        }
                                                    }
                                                    if (targetFolder?.id != hoveredFolderId) {
                                                        hoveredFolderId = targetFolder?.id
                                                        if (targetFolder != null) DeviceStatsUtils.vibrate(context, 12)
                                                    }
                                                }
                                            }
                                        }
                                    } finally {
                                        menuJob.cancel()
                                        if (!menuOpened && isDraggingThis) {
                                            val folderTarget = hoveredFolderId?.let { fId -> curItems.find { it.id == fId } }
                                            val nx = ((curBaseOffset.x + dragOffset.x) / curCanvasW).coerceIn(0f, 0.96f)
                                            val ny = ((curBaseOffset.y + dragOffset.y) / curCanvasH).coerceIn(0f, 0.96f)
                                            val movedEnough = maxDist >= slop * 1.4f
                                            isDraggingThis = false
                                            dragOffset = Offset.Zero
                                            hoveredFolderId = null
                                            onDraggingChange(null)
                                            when {
                                                folderTarget != null -> onDropIntoFolder(item.id, folderTarget)
                                                movedEnough -> onMovePosition(item.id, nx, ny)
                                                else -> onItemLongAction(item)
                                            }
                                        } else {
                                            isDraggingThis = false
                                            dragOffset = Offset.Zero
                                            hoveredFolderId = null
                                            onDraggingChange(null)
                                        }
                                    }
                                }
                            }
                            .graphicsLayer {
                                translationX = dragOffset.x
                                translationY = dragOffset.y
                                val sc = if (isDraggingThis) 1.12f else if (isFolderHover || isMoveHighlighted) 1.08f else 1f
                                scaleX = sc
                                scaleY = sc
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        DesktopTileContent(
                            item = item,
                            iconSize = fittedIconDp,
                            tokens = tokens,
                            isRunning = openWindowIds.contains(item.id),
                            isLocked = isLockedFn(item),
                            isDropTarget = isFolderHover
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetEdgeHandle(
    modifier: Modifier,
    tokens: NeuThemeTokens,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit
) {
    Box(
        modifier = modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(tokens.accent)
            .border(2.dp, Color.White, CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDrag = { ch, amt -> ch.consume(); onDrag(amt) },
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd
                )
            }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesktopGridView(
    items: List<MenuItem>,
    eff: EffectiveSettings,
    tokens: NeuThemeTokens,
    openWindowIds: Set<String>,
    isLockedFn: (MenuItem) -> Boolean,
    onItemClick: (MenuItem, Offset?) -> Unit,
    onItemLongClick: (MenuItem) -> Unit
) {
    val cols = eff.iconCols.toIntOrNull()
    val gridCells = if (cols != null) GridCells.Fixed(cols.coerceIn(2, 10)) else GridCells.Adaptive((eff.iconSize + 18).dp)

    LazyVerticalGrid(
        columns = gridCells,
        horizontalArrangement = Arrangement.spacedBy(eff.iconGapX.dp),
        verticalArrangement = Arrangement.spacedBy(eff.iconGapY.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items, key = { it.id }) { item ->
            var center by remember { mutableStateOf<Offset?>(null) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { center = it.boundsInRoot().center }
                    .combinedClickable(onClick = { onItemClick(item, center) }, onLongClick = { onItemLongClick(item) }),
                contentAlignment = Alignment.Center
            ) {
                DesktopTileContent(item, eff.iconSize.dp, tokens, openWindowIds.contains(item.id), isLockedFn(item), false)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesktopListView(
    items: List<MenuItem>,
    eff: EffectiveSettings,
    tokens: NeuThemeTokens,
    openWindowIds: Set<String>,
    isLockedFn: (MenuItem) -> Boolean,
    onItemClick: (MenuItem, Offset?) -> Unit,
    onItemLongClick: (MenuItem) -> Unit
) {
    val gap = maxOf(8, (eff.base.itemPadY * 0.78f).roundToInt()).dp
    LazyColumn(verticalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.fillMaxSize()) {
        items(items, key = { it.id }) { item ->
            val isCat = item.type == "category"
            val isRunning = openWindowIds.contains(item.id)
            val locked = isLockedFn(item)
            var center by remember { mutableStateOf<Offset?>(null) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { center = it.boundsInRoot().center }
                    .neuRaised(tokens, depthScale = 0.85f)
                    .combinedClickable(onClick = { onItemClick(item, center) }, onLongClick = { onItemLongClick(item) })
                    .padding(horizontal = 16.dp, vertical = eff.base.itemPadY.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (eff.showIconsInList) MenuItemIconBox(item.icon, item.type, item.packageName, 28.dp, tokens)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = (if (locked) "🔒 " else "") + tokens.formatText(item.title.ifBlank { "БЕЗ НАЗВАНИЯ" }),
                            color = tokens.text, fontSize = tokens.fontSizeSp.sp, fontWeight = FontWeight.SemiBold,
                            fontFamily = tokens.fontFamily, letterSpacing = tokens.letterSpacingSp.sp,
                            style = TextStyle(shadow = tokens.textShadow), maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        if (item.statusText.isNotBlank()) {
                            Text(item.statusText, color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.badge.isNotBlank()) {
                        Box(modifier = Modifier.defaultMinSize(minWidth = 20.dp, minHeight = 20.dp).clip(CircleShape).background(tokens.danger).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                            Text(item.badge, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (isRunning) Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(tokens.accent))
                    if (isCat) Text("›", color = tokens.textMuted, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun DesktopTileContent(
    item: MenuItem,
    iconSize: Dp,
    tokens: NeuThemeTokens,
    isRunning: Boolean,
    isLocked: Boolean,
    isDropTarget: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(2.dp)
    ) {
        Box(
            modifier = Modifier.then(
                if (isDropTarget) Modifier.border(2.dp, tokens.accent, RoundedCornerShape(tokens.radiusDp * 1.25f)).padding(2.dp)
                else Modifier
            ),
            contentAlignment = Alignment.Center
        ) {
            MenuItemIconBox(item.icon, item.type, item.packageName, iconSize, tokens)
            if (item.badge.isNotBlank()) {
                Box(
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).defaultMinSize(minWidth = 18.dp, minHeight = 18.dp).clip(CircleShape).background(tokens.danger).padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) { Text(item.badge, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold) }
            }
            if (isLocked) {
                Box(
                    modifier = Modifier.align(Alignment.BottomEnd).size(17.dp).clip(CircleShape).background(tokens.surfaceAlt).border(1.dp, tokens.borderColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) { Text("🔒", fontSize = 9.sp) }
            }
            if (isRunning) {
                Box(
                    modifier = Modifier.align(Alignment.BottomCenter).offset(y = 3.dp).width(12.dp).height(3.dp).clip(CircleShape).background(tokens.accent)
                )
            }
        }

        val labelSize = (tokens.fontSizeSp * 0.65f).coerceIn(10f, 13f).sp
        Text(
            text = tokens.formatText(item.title.ifBlank { if (item.type == "category") "ПАПКА" else "БЛОК" }),
            color = tokens.text, fontSize = labelSize, fontWeight = FontWeight.SemiBold,
            fontFamily = tokens.fontFamily, letterSpacing = (tokens.letterSpacingSp * 0.4f).sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            style = TextStyle(shadow = Shadow(color = Color.Black.copy(alpha = 0.65f), offset = Offset(0f, 1f), blurRadius = 3f)),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun EmptyDesktopView(
    tokens: NeuThemeTokens,
    onAddCategory: () -> Unit,
    onAddBlock: () -> Unit,
    onAddApp: () -> Unit,
    onAddWidget: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp).neuInset(tokens).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Рабочий стол пуст.\nСоздайте папку, HTML-блок, ярлык или виджет.",
                color = tokens.textMuted, fontSize = 14.sp, textAlign = TextAlign.Center, fontFamily = tokens.fontFamily
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("+ Папка", tokens, modifier = Modifier.weight(1f), onClick = onAddCategory)
                NeuActionPill("+ Блок", tokens, isPrimary = true, modifier = Modifier.weight(1f), onClick = onAddBlock)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("+ Приложение", tokens, modifier = Modifier.weight(1f), onClick = onAddApp)
                NeuActionPill("+ Виджет", tokens, modifier = Modifier.weight(1f), onClick = onAddWidget)
            }
        }
    }
}
