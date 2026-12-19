package com.blik.mmenu.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.blik.mmenu.model.EffectiveSettings
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.ui.components.*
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
    storageSizeLabel: String
) {
    val context = LocalContext.current
    // Рабочий стол всегда отображает корень (папки открываются всплывающим окном поверх!)
    val rootItems = remember(allItems) {
        allItems.filter { it.visible && it.parentId == null }
    }

    var isEditingTitle by remember { mutableStateOf(false) }
    var inlineTitleDraft by remember { mutableStateOf("") }
    var showQuickAddBar by remember { mutableStateOf(false) }
    var draggingItemId by remember { mutableStateOf<String?>(null) }

    val pinnedItems = remember(settings.pinnedIds, allItems) {
        settings.pinnedIds.mapNotNull { pid -> allItems.find { it.id == pid && it.visible } }
    }
    val runningExtraItems = remember(openWindowIds, pinnedItems, allItems) {
        val pinnedSet = pinnedItems.map { it.id }.toSet()
        openWindowIds.filterNot { pinnedSet.contains(it) }.mapNotNull { id -> allItems.find { it.id == id } }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (settings.showStatusBar) {
            OsStatusBar(
                tokens = tokens,
                openWindowCount = openWindowIds.size,
                storageSizeLabel = storageSizeLabel,
                hasPassword = passwordHash.isNotBlank(),
                onTasksClick = { vm.showTaskSwitcher.value = true }
            )
        }

        // Верхняя панель: заголовок слева + Поиск/Ключ/Темы/Настройки в правом верхнем углу
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isEditingTitle) {
                    BasicTextField(
                        value = inlineTitleDraft,
                        onValueChange = { inlineTitleDraft = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = tokens.text,
                            fontSize = (tokens.fontSizeSp * 1.02f).sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = tokens.fontFamily,
                            letterSpacing = tokens.letterSpacingSp.sp
                        ),
                        cursorBrush = SolidColor(tokens.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            vm.updateSettings(true) { it.copy(menuTitle = inlineTitleDraft.trim().ifBlank { "МЕНЮ" }) }
                            isEditingTitle = false
                        }),
                        modifier = Modifier
                            .weight(1f)
                            .neuInset(tokens)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                    NeuCircleIconButton(
                        icon = Icons.Rounded.Check,
                        contentDescription = "Сохранить",
                        tokens = tokens,
                        tint = tokens.success,
                        size = 32.dp
                    ) {
                        vm.updateSettings(true) { it.copy(menuTitle = inlineTitleDraft.trim().ifBlank { "МЕНЮ" }) }
                        isEditingTitle = false
                    }
                } else {
                    val rawTitle = settings.menuTitle.ifBlank { "МЕНЮ" }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.clickable {
                            inlineTitleDraft = rawTitle
                            isEditingTitle = true
                        }
                    ) {
                        Text(
                            text = tokens.formatText(rawTitle),
                            color = tokens.text,
                            fontSize = (tokens.fontSizeSp * 1.05f).sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = tokens.fontFamily,
                            letterSpacing = (tokens.letterSpacingSp + 0.5f).sp,
                            style = TextStyle(shadow = tokens.textShadow),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Переименовать",
                            tint = tokens.textMuted.copy(alpha = 0.65f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                NeuCircleIconButton(Icons.Rounded.Search, "Поиск", tokens) {
                    vm.showSearchModal.value = true
                }
                NeuCircleIconButton(
                    icon = Icons.Rounded.Key,
                    contentDescription = "Защита паролем",
                    tokens = tokens,
                    tint = Color(0xFFEAB308),
                    badgeDotColor = if (passwordHash.isNotBlank()) tokens.success else null
                ) { vm.showPasswordModal.value = true }
                NeuCircleIconButton(
                    icon = if (tokens.isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                    contentDescription = "Переключить тему",
                    tokens = tokens
                ) { vm.cycleTheme() }
                NeuCircleIconButton(Icons.Rounded.Settings, "Настройки", tokens) {
                    vm.manageParentId.value = navStack.lastOrNull()
                    vm.showSettingsModal.value = true
                }
            }
        }

        if (showQuickAddBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuRaised(tokens, depthScale = 0.75f)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NeuActionPill("+ Папка", tokens, modifier = Modifier.weight(1f)) {
                    showQuickAddBar = false
                    vm.editingCategoryId.value = null
                    vm.categoryEditorParentId.value = null
                    vm.showCategoryEditor.value = true
                }
                NeuActionPill("+ Блок", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                    showQuickAddBar = false
                    vm.editingBlockId.value = null
                    vm.blockEditorParentId.value = null
                    vm.prefillBlockCode.value = null
                    vm.showBlockEditor.value = true
                }
                NeuActionPill("+ Прил.", tokens, modifier = Modifier.weight(1f)) {
                    showQuickAddBar = false
                    vm.appPickerParentId.value = null
                    vm.loadInstalledAppsAsync()
                    vm.showAppPicker.value = true
                }
                NeuCircleIconButton(Icons.Rounded.Close, "Скрыть", tokens, size = 32.dp) {
                    showQuickAddBar = false
                }
            }
        }

        // Полноэкранный рабочий стол (без рамки!)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .combinedClickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {
                        if (isEditingTitle) {
                            vm.updateSettings(true) { it.copy(menuTitle = inlineTitleDraft.trim().ifBlank { "МЕНЮ" }) }
                            isEditingTitle = false
                        }
                        if (showQuickAddBar) showQuickAddBar = false
                    },
                    onLongClick = {
                        DeviceStatsUtils.vibrate(context, 18)
                        showQuickAddBar = !showQuickAddBar
                    }
                )
        ) {
            if (rootItems.isEmpty()) {
                EmptyDesktopView(
                    tokens = tokens,
                    onAddCategory = {
                        vm.editingCategoryId.value = null
                        vm.categoryEditorParentId.value = null
                        vm.showCategoryEditor.value = true
                    },
                    onAddBlock = {
                        vm.editingBlockId.value = null
                        vm.blockEditorParentId.value = null
                        vm.prefillBlockCode.value = null
                        vm.showBlockEditor.value = true
                    },
                    onAddApp = {
                        vm.appPickerParentId.value = null
                        vm.loadInstalledAppsAsync()
                        vm.showAppPicker.value = true
                    }
                )
            } else {
                when (settings.menuStyle) {
                    "list" -> {
                        DesktopListView(
                            items = rootItems,
                            eff = eff,
                            tokens = tokens,
                            openWindowIds = openWindowIds,
                            isLockedFn = { vm.isItemLocked(it) },
                            onItemClick = { item, origin -> vm.openItem(item.id, origin) },
                            onItemLongClick = {
                                DeviceStatsUtils.vibrate(context, 20)
                                vm.actionSheetItemId.value = it.id
                            }
                        )
                    }
                    "icons" -> {
                        DesktopGridView(
                            items = rootItems,
                            eff = eff,
                            tokens = tokens,
                            openWindowIds = openWindowIds,
                            isLockedFn = { vm.isItemLocked(it) },
                            onItemClick = { item, origin -> vm.openItem(item.id, origin) },
                            onItemLongClick = {
                                DeviceStatsUtils.vibrate(context, 20)
                                vm.actionSheetItemId.value = it.id
                            }
                        )
                    }
                    else -> {
                        FreeLauncherCanvas(
                            items = rootItems,
                            settings = settings,
                            tokens = tokens,
                            openWindowIds = openWindowIds,
                            draggingItemId = draggingItemId,
                            isLockedFn = { vm.isItemLocked(it) },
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
                            }
                        )
                    }
                }
            }

            if (rootItems.isNotEmpty() && !showQuickAddBar) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(34.dp)
                        .alpha(0.75f)
                        .neuRaised(tokens, cornerRadius = 17.dp, depthScale = 0.65f)
                        .clickable { showQuickAddBar = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, "Добавить", tint = tokens.accent, modifier = Modifier.size(18.dp))
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            WatermarkBlik(
                tokens = tokens,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 4.dp)
            )
            if (settings.showDock && (pinnedItems.isNotEmpty() || runningExtraItems.isNotEmpty())) {
                OsDockBar(
                    pinnedItems = pinnedItems,
                    runningExtraItems = runningExtraItems,
                    openWindowIds = openWindowIds,
                    tokens = tokens,
                    onItemClick = { vm.openItem(it.id) },
                    onItemLongClick = { vm.actionSheetItemId.value = it.id },
                    onTasksClick = { vm.showTaskSwitcher.value = true },
                    modifier = Modifier.align(Alignment.Center)
                )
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
    isLockedFn: (MenuItem) -> Boolean,
    onDraggingChange: (String?) -> Unit,
    onItemClick: (MenuItem, Offset?) -> Unit,
    onItemLongAction: (MenuItem) -> Unit,
    onMovePosition: (String, Float, Float) -> Unit,
    onDropIntoFolder: (String, MenuItem) -> Unit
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

        // Иконка автоматически подстраивается под размер ячейки и выбранный размер иконки
        val fittedIconDp = minOf(
            settings.iconSize.dp,
            (cellWDp - 8.dp).coerceAtLeast(26.dp),
            (cellHDp - 22.dp).coerceAtLeast(26.dp)
        )

        // Подсветка сетки во время перетаскивания
        if (draggingItemId != null && settings.snapToGrid) {
            val gridLineColor = tokens.accent.copy(alpha = 0.22f)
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

        val itemCoords = remember(items, canvasW, canvasH, cols, rows) {
            items.mapIndexed { index, item ->
                val nx = if (item.posX >= 0f) item.posX.coerceIn(0f, 1f - 1f / cols)
                else ((index % cols).toFloat() / cols)
                val ny = if (item.posY >= 0f) item.posY.coerceIn(0f, 1f - 1f / rows)
                else (((index / cols) % rows).toFloat() / rows)
                item.id to Offset(nx * canvasW, ny * canvasH)
            }.toMap()
        }

        items.forEach { item ->
            key(item.id) {
                val baseOffset = itemCoords[item.id] ?: Offset.Zero
                var dragOffset by remember(item.id, baseOffset) { mutableStateOf(Offset.Zero) }
                var isDraggingThis by remember { mutableStateOf(false) }
                var itemRootCenter by remember { mutableStateOf<Offset?>(null) }
                val isFolderHover = hoveredFolderId == item.id

                val maxX = (canvasW - cellWPx).coerceAtLeast(0f)
                val maxY = (canvasH - cellHPx).coerceAtLeast(0f)
                val curX = (baseOffset.x + dragOffset.x).coerceIn(0f, maxX)
                val curY = (baseOffset.y + dragOffset.y).coerceIn(0f, maxY)

                Box(
                    modifier = Modifier
                        .offset { IntOffset(curX.roundToInt(), curY.roundToInt()) }
                        .size(cellWDp, cellHDp)
                        .zIndex(if (isDraggingThis) 10f else 1f)
                        .scale(if (isDraggingThis) 1.1f else if (isFolderHover) 1.08f else 1f)
                        .onGloballyPositioned { coords ->
                            itemRootCenter = coords.boundsInRoot().center
                        }
                        .pointerInput(item.id, itemCoords, cols, rows) {
                            var holdActionJob: kotlinx.coroutines.Job? = null
                            var totalDragDist = 0f
                            var cancelledForAction = false

                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    cancelledForAction = false
                                    totalDragDist = 0f
                                    isDraggingThis = true
                                    onDraggingChange(item.id)
                                    DeviceStatsUtils.vibrate(context, 18)

                                    holdActionJob?.cancel()
                                    holdActionJob = scope.launch {
                                        delay(420L)
                                        if (isDraggingThis && totalDragDist < 16f) {
                                            cancelledForAction = true
                                            isDraggingThis = false
                                            dragOffset = Offset.Zero
                                            hoveredFolderId = null
                                            onDraggingChange(null)
                                            onItemLongAction(item)
                                        }
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    if (cancelledForAction) return@detectDragGesturesAfterLongPress
                                    change.consume()
                                    dragOffset += dragAmount
                                    totalDragDist += hypot(dragAmount.x, dragAmount.y)
                                    if (totalDragDist > 16f) holdActionJob?.cancel()

                                    val centerX = baseOffset.x + dragOffset.x + cellWPx / 2f
                                    val centerY = baseOffset.y + dragOffset.y + cellHPx / 2f

                                    val targetFolder = items.firstOrNull { other ->
                                        other.id != item.id && other.type == "category" && run {
                                            val oPos = itemCoords[other.id] ?: return@run false
                                            val oCx = oPos.x + cellWPx / 2f
                                            val oCy = oPos.y + cellHPx / 2f
                                            hypot(centerX - oCx, centerY - oCy) < minOf(cellWPx, cellHPx) * 0.45f
                                        }
                                    }
                                    if (targetFolder?.id != hoveredFolderId) {
                                        hoveredFolderId = targetFolder?.id
                                        if (targetFolder != null) DeviceStatsUtils.vibrate(context, 12)
                                    }
                                },
                                onDragEnd = {
                                    holdActionJob?.cancel()
                                    if (cancelledForAction) return@detectDragGesturesAfterLongPress
                                    val folderTarget = hoveredFolderId?.let { fId -> items.find { it.id == fId } }
                                    val nx = ((baseOffset.x + dragOffset.x) / canvasW).coerceIn(0f, 0.96f)
                                    val ny = ((baseOffset.y + dragOffset.y) / canvasH).coerceIn(0f, 0.96f)

                                    isDraggingThis = false
                                    dragOffset = Offset.Zero
                                    hoveredFolderId = null
                                    onDraggingChange(null)

                                    when {
                                        folderTarget != null -> onDropIntoFolder(item.id, folderTarget)
                                        totalDragDist > 8f -> onMovePosition(item.id, nx, ny)
                                    }
                                },
                                onDragCancel = {
                                    holdActionJob?.cancel()
                                    isDraggingThis = false
                                    dragOffset = Offset.Zero
                                    hoveredFolderId = null
                                    onDraggingChange(null)
                                }
                            )
                        }
                        .clickable { onItemClick(item, itemRootCenter) },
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
                    .combinedClickable(
                        onClick = { onItemClick(item, center) },
                        onLongClick = { onItemLongClick(item) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                DesktopTileContent(
                    item = item,
                    iconSize = eff.iconSize.dp,
                    tokens = tokens,
                    isRunning = openWindowIds.contains(item.id),
                    isLocked = isLockedFn(item),
                    isDropTarget = false
                )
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
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(gap),
        modifier = Modifier.fillMaxSize()
    ) {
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
                    .combinedClickable(
                        onClick = { onItemClick(item, center) },
                        onLongClick = { onItemLongClick(item) }
                    )
                    .padding(horizontal = 16.dp, vertical = eff.base.itemPadY.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (eff.showIconsInList) {
                        MenuItemIconBox(item.icon, item.type, item.packageName, 28.dp, tokens)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = (if (locked) "🔒 " else "") + tokens.formatText(item.title.ifBlank { "БЕЗ НАЗВАНИЯ" }),
                            color = tokens.text,
                            fontSize = tokens.fontSizeSp.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = tokens.fontFamily,
                            letterSpacing = tokens.letterSpacingSp.sp,
                            style = TextStyle(shadow = tokens.textShadow),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.statusText.isNotBlank()) {
                            Text(
                                text = item.statusText,
                                color = tokens.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.badge.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                                .clip(CircleShape)
                                .background(tokens.danger)
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(item.badge, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (isRunning) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(tokens.accent))
                    }
                    if (isCat) {
                        Text("›", color = tokens.textMuted, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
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
                if (isDropTarget) Modifier
                    .border(2.dp, tokens.accent, RoundedCornerShape(tokens.radiusDp * 1.25f))
                    .padding(2.dp)
                else Modifier
            ),
            contentAlignment = Alignment.Center
        ) {
            MenuItemIconBox(item.icon, item.type, item.packageName, iconSize, tokens)
            if (item.badge.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-4).dp)
                        .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                        .clip(CircleShape)
                        .background(tokens.danger)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(item.badge, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            if (isLocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(tokens.surfaceAlt)
                        .border(1.dp, tokens.borderColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🔒", fontSize = 9.sp)
                }
            }
            if (isRunning) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 3.dp)
                        .width(12.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(tokens.accent)
                )
            }
        }

        val labelSize = (tokens.fontSizeSp * 0.65f).coerceIn(10f, 13f).sp
        Text(
            text = tokens.formatText(item.title.ifBlank { if (item.type == "category") "ПАПКА" else "БЛОК" }),
            color = tokens.text,
            fontSize = labelSize,
            fontWeight = FontWeight.SemiBold,
            fontFamily = tokens.fontFamily,
            letterSpacing = (tokens.letterSpacingSp * 0.4f).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = TextStyle(
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.65f),
                    offset = Offset(0f, 1f),
                    blurRadius = 3f
                )
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun EmptyDesktopView(
    tokens: NeuThemeTokens,
    onAddCategory: () -> Unit,
    onAddBlock: () -> Unit,
    onAddApp: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .neuInset(tokens)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Рабочий стол пока пуст.\nСоздайте папку, HTML-блок или добавьте Android-приложение.",
                color = tokens.textMuted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                fontFamily = tokens.fontFamily
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("+ Папка", tokens, modifier = Modifier.weight(1f), onClick = onAddCategory)
                NeuActionPill("+ Блок", tokens, isPrimary = true, modifier = Modifier.weight(1f), onClick = onAddBlock)
            }
            NeuActionPill("+ Android-приложение", tokens, modifier = Modifier.fillMaxWidth(), onClick = onAddApp)
        }
    }
}
