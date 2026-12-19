package com.blik.mmenu.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
    val activeCat = remember(navStack, allItems) {
        navStack.lastOrNull()?.let { id -> allItems.find { it.id == id && it.type == "category" } }
    }
    val currentParentId = activeCat?.id
    val visibleItems = remember(allItems, currentParentId) {
        allItems.filter { it.visible && it.parentId == currentParentId }
    }

    var isEditingTitle by remember { mutableStateOf(false) }
    var inlineTitleDraft by remember { mutableStateOf("") }
    var showQuickAddBar by remember { mutableStateOf(false) }

    // Drag & Drop state for Free Desktop
    var draggingItemId by remember { mutableStateOf<String?>(null) }
    var hoveredBackBtn by remember { mutableStateOf(false) }
    var backBtnRootBounds by remember { mutableStateOf<Rect?>(null) }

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
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Custom OS Status Bar
        if (settings.showStatusBar) {
            OsStatusBar(
                tokens = tokens,
                openWindowCount = openWindowIds.size,
                storageSizeLabel = storageSizeLabel,
                hasPassword = passwordHash.isNotBlank(),
                onTasksClick = { vm.showTaskSwitcher.value = true }
            )
        }

        // 2. Top Header: Title on Left + Search/Key/Theme/Settings in Top-Right Corner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Back Button (if inside folder) + Title
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeCat != null) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .onGloballyPositioned { backBtnRootBounds = it.boundsInRoot() }
                            .neuRaised(
                                tokens,
                                cornerRadius = 18.dp,
                                depthScale = 0.75f,
                                customBorder = if (hoveredBackBtn) tokens.accent else null
                            )
                            .scale(if (hoveredBackBtn) 1.15f else 1f)
                            .clickable { vm.exitCategory() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBack,
                            contentDescription = "Назад",
                            tint = if (hoveredBackBtn) tokens.accent else tokens.text,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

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
                            vm.renameActiveTitle(inlineTitleDraft)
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
                        vm.renameActiveTitle(inlineTitleDraft)
                        isEditingTitle = false
                    }
                } else {
                    val rawTitle = activeCat?.title?.ifBlank { "КАТЕГОРИЯ" } ?: settings.menuTitle.ifBlank { "МЕНЮ" }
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

            // Top-Right Corner Action Buttons: Search, Lock/Key, Themes, Settings
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                NeuCircleIconButton(
                    icon = Icons.Rounded.Search,
                    contentDescription = "Поиск",
                    tokens = tokens,
                    onClick = { vm.showSearchModal.value = true }
                )
                NeuCircleIconButton(
                    icon = Icons.Rounded.Key,
                    contentDescription = "Защита паролем",
                    tokens = tokens,
                    tint = Color(0xFFEAB308),
                    badgeDotColor = if (passwordHash.isNotBlank()) tokens.success else null,
                    onClick = { vm.showPasswordModal.value = true }
                )
                NeuCircleIconButton(
                    icon = if (tokens.isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                    contentDescription = "Переключить тему",
                    tokens = tokens,
                    onClick = { vm.cycleTheme() }
                )
                NeuCircleIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Настройки",
                    tokens = tokens,
                    onClick = {
                        vm.manageParentId.value = currentParentId
                        vm.showSettingsModal.value = true
                    }
                )
            }
        }

        // Quick Add Toolbar (toggled by long-press on empty space or + button)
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
                    vm.categoryEditorParentId.value = currentParentId
                    vm.showCategoryEditor.value = true
                }
                NeuActionPill("+ Блок", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                    showQuickAddBar = false
                    vm.editingBlockId.value = null
                    vm.blockEditorParentId.value = currentParentId
                    vm.prefillBlockCode.value = null
                    vm.showBlockEditor.value = true
                }
                NeuActionPill("+ Прил.", tokens, modifier = Modifier.weight(1f)) {
                    showQuickAddBar = false
                    vm.appPickerParentId.value = currentParentId
                    vm.loadInstalledAppsAsync()
                    vm.showAppPicker.value = true
                }
                NeuCircleIconButton(Icons.Rounded.Close, "Скрыть", tokens, size = 32.dp) {
                    showQuickAddBar = false
                }
            }
        }

        // 3. Fullscreen Desktop Canvas (No Boxed Window!)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .combinedClickable(
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    onClick = {
                        if (isEditingTitle) {
                            vm.renameActiveTitle(inlineTitleDraft)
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
            if (visibleItems.isEmpty()) {
                EmptyDesktopView(
                    activeCat = activeCat,
                    tokens = tokens,
                    onAddCategory = {
                        vm.editingCategoryId.value = null
                        vm.categoryEditorParentId.value = currentParentId
                        vm.showCategoryEditor.value = true
                    },
                    onAddBlock = {
                        vm.editingBlockId.value = null
                        vm.blockEditorParentId.value = currentParentId
                        vm.prefillBlockCode.value = null
                        vm.showBlockEditor.value = true
                    },
                    onAddApp = {
                        vm.appPickerParentId.value = currentParentId
                        vm.loadInstalledAppsAsync()
                        vm.showAppPicker.value = true
                    }
                )
            } else {
                when (eff.activeStyle) {
                    "list" -> {
                        DesktopListView(
                            items = visibleItems,
                            eff = eff,
                            tokens = tokens,
                            openWindowIds = openWindowIds,
                            isLockedFn = { vm.isItemLocked(it) },
                            onItemClick = { vm.openItem(it.id) },
                            onItemLongClick = {
                                DeviceStatsUtils.vibrate(context, 20)
                                vm.actionSheetItemId.value = it.id
                            }
                        )
                    }
                    "icons" -> {
                        DesktopGridView(
                            items = visibleItems,
                            eff = eff,
                            tokens = tokens,
                            openWindowIds = openWindowIds,
                            isLockedFn = { vm.isItemLocked(it) },
                            onItemClick = { vm.openItem(it.id) },
                            onItemLongClick = {
                                DeviceStatsUtils.vibrate(context, 20)
                                vm.actionSheetItemId.value = it.id
                            }
                        )
                    }
                    else -> {
                        // "free": Real AOS Launcher Canvas with free drag-and-drop everywhere!
                        FreeLauncherCanvas(
                            items = visibleItems,
                            eff = eff,
                            settings = settings,
                            tokens = tokens,
                            openWindowIds = openWindowIds,
                            draggingItemId = draggingItemId,
                            backBtnRootBounds = backBtnRootBounds,
                            isLockedFn = { vm.isItemLocked(it) },
                            onDragStateChange = { id, overBack ->
                                draggingItemId = id
                                hoveredBackBtn = overBack
                            },
                            onItemClick = { vm.openItem(it.id) },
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
                            onDropToBack = { draggedId ->
                                val upperParent = activeCat?.parentId
                                vm.moveItemToParent(
                                    draggedId,
                                    upperParent,
                                    if (upperParent != null) "Перемещено на уровень выше" else "Перемещено в главное меню"
                                )
                            }
                        )
                    }
                }
            }

            // Subtle floating '+' button in bottom-right of desktop canvas if user wants quick add without remembering long-press
            if (visibleItems.isNotEmpty() && !showQuickAddBar) {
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

        // 4. Bottom Dock + Watermark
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FreeLauncherCanvas(
    items: List<MenuItem>,
    eff: EffectiveSettings,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    openWindowIds: Set<String>,
    draggingItemId: String?,
    backBtnRootBounds: Rect?,
    isLockedFn: (MenuItem) -> Boolean,
    onDragStateChange: (String?, Boolean) -> Unit,
    onItemClick: (MenuItem) -> Unit,
    onItemLongAction: (MenuItem) -> Unit,
    onMovePosition: (String, Float, Float) -> Unit,
    onDropIntoFolder: (String, MenuItem) -> Unit,
    onDropToBack: (String) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val iconSizeDp = eff.iconSize.dp
    val tileWidthDp = (eff.iconSize + 24).dp
    val tileHeightDp = (eff.iconSize + 30).dp

    var canvasRootTopLeft by remember { mutableStateOf(Offset.Zero) }
    var hoveredFolderId by remember { mutableStateOf<String?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                canvasRootTopLeft = coords.boundsInRoot().topLeft
            }
    ) {
        val canvasW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val canvasH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val tileWPx = with(density) { tileWidthDp.toPx() }
        val tileHPx = with(density) { tileHeightDp.toPx() }
        val maxX = (canvasW - tileWPx).coerceAtLeast(1f)
        val maxY = (canvasH - tileHPx).coerceAtLeast(1f)

        // Compute base positions for items (fallback grid if posX/posY < 0)
        val itemCoords = remember(items, canvasW, canvasH) {
            val cols = eff.iconCols.toIntOrNull() ?: 4
            items.mapIndexed { index, item ->
                val nx = if (item.posX >= 0f) item.posX.coerceIn(0f, 0.9f)
                else ((index % cols) * (1f / cols) + 0.02f).coerceIn(0f, 0.85f)
                val ny = if (item.posY >= 0f) item.posY.coerceIn(0f, 0.9f)
                else ((index / cols) * 0.145f + 0.02f).coerceIn(0f, 0.86f)
                item.id to Offset(nx * canvasW, ny * canvasH)
            }.toMap()
        }

        items.forEach { item ->
            key(item.id) {
                val baseOffset = itemCoords[item.id] ?: Offset.Zero
                var dragOffset by remember(item.id, baseOffset) { mutableStateOf(Offset.Zero) }
                var isDraggingThis by remember { mutableStateOf(false) }
                val isFolderHover = hoveredFolderId == item.id

                val curX = (baseOffset.x + dragOffset.x).coerceIn(0f, maxX)
                val curY = (baseOffset.y + dragOffset.y).coerceIn(0f, maxY)

                Box(
                    modifier = Modifier
                        .offset { IntOffset(curX.roundToInt(), curY.roundToInt()) }
                        .width(tileWidthDp)
                        .zIndex(if (isDraggingThis) 10f else 1f)
                        .scale(if (isDraggingThis) 1.09f else if (isFolderHover) 1.08f else 1f)
                        .pointerInput(item.id, itemCoords, backBtnRootBounds) {
                            var holdActionJob: kotlinx.coroutines.Job? = null
                            var totalDragDist = 0f
                            var cancelledForAction = false

                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    cancelledForAction = false
                                    totalDragDist = 0f
                                    isDraggingThis = true
                                    onDragStateChange(item.id, false)
                                    DeviceStatsUtils.vibrate(context, 18)

                                    holdActionJob?.cancel()
                                    holdActionJob = scope.launch {
                                        delay(420L)
                                        if (isDraggingThis && totalDragDist < 18f) {
                                            cancelledForAction = true
                                            isDraggingThis = false
                                            dragOffset = Offset.Zero
                                            hoveredFolderId = null
                                            onDragStateChange(null, false)
                                            onItemLongAction(item)
                                        }
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    if (cancelledForAction) return@detectDragGesturesAfterLongPress
                                    change.consume()
                                    dragOffset += dragAmount
                                    totalDragDist += hypot(dragAmount.x, dragAmount.y)
                                    if (totalDragDist > 18f) {
                                        holdActionJob?.cancel()
                                    }

                                    val centerX = baseOffset.x + dragOffset.x + tileWPx / 2f
                                    val centerY = baseOffset.y + dragOffset.y + tileHPx / 2f
                                    val rootPoint = Offset(canvasRootTopLeft.x + centerX, canvasRootTopLeft.y + centerY)

                                    val overBack = backBtnRootBounds?.inflate(24f)?.contains(rootPoint) == true
                                    onDragStateChange(item.id, overBack)

                                    if (overBack) {
                                        hoveredFolderId = null
                                    } else {
                                        val targetFolder = items.firstOrNull { other ->
                                            other.id != item.id && other.type == "category" && run {
                                                val oPos = itemCoords[other.id] ?: return@run false
                                                val oCx = oPos.x + tileWPx / 2f
                                                val oCy = oPos.y + tileHPx / 2f
                                                hypot(centerX - oCx, centerY - oCy) < tileWPx * 0.45f
                                            }
                                        }
                                        if (targetFolder?.id != hoveredFolderId) {
                                            hoveredFolderId = targetFolder?.id
                                            if (targetFolder != null) DeviceStatsUtils.vibrate(context, 12)
                                        }
                                    }
                                },
                                onDragEnd = {
                                    holdActionJob?.cancel()
                                    if (cancelledForAction) return@detectDragGesturesAfterLongPress
                                    val centerX = baseOffset.x + dragOffset.x + tileWPx / 2f
                                    val centerY = baseOffset.y + dragOffset.y + tileHPx / 2f
                                    val rootPoint = Offset(canvasRootTopLeft.x + centerX, canvasRootTopLeft.y + centerY)
                                    val overBack = backBtnRootBounds?.inflate(24f)?.contains(rootPoint) == true
                                    val folderTarget = hoveredFolderId?.let { fId -> items.find { it.id == fId } }

                                    val nx = ((baseOffset.x + dragOffset.x) / canvasW).coerceIn(0f, 0.88f)
                                    val ny = ((baseOffset.y + dragOffset.y) / canvasH).coerceIn(0f, 0.88f)

                                    isDraggingThis = false
                                    dragOffset = Offset.Zero
                                    hoveredFolderId = null
                                    onDragStateChange(null, false)

                                    when {
                                        overBack -> onDropToBack(item.id)
                                        folderTarget != null -> onDropIntoFolder(item.id, folderTarget)
                                        totalDragDist > 8f -> onMovePosition(item.id, nx, ny)
                                    }
                                },
                                onDragCancel = {
                                    holdActionJob?.cancel()
                                    isDraggingThis = false
                                    dragOffset = Offset.Zero
                                    hoveredFolderId = null
                                    onDragStateChange(null, false)
                                }
                            )
                        }
                        .clickable { onItemClick(item) }
                ) {
                    DesktopTileContent(
                        item = item,
                        iconSize = iconSizeDp,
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
private fun DesktopGridView(
    items: List<MenuItem>,
    eff: EffectiveSettings,
    tokens: NeuThemeTokens,
    openWindowIds: Set<String>,
    isLockedFn: (MenuItem) -> Boolean,
    onItemClick: (MenuItem) -> Unit,
    onItemLongClick: (MenuItem) -> Unit
) {
    val cols = eff.iconCols.toIntOrNull()
    val gridCells = if (cols != null) GridCells.Fixed(cols.coerceIn(2, 8)) else GridCells.Adaptive((eff.iconSize + 18).dp)

    LazyVerticalGrid(
        columns = gridCells,
        horizontalArrangement = Arrangement.spacedBy(eff.iconGapX.dp),
        verticalArrangement = Arrangement.spacedBy(eff.iconGapY.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items, key = { it.id }) { item ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { onItemClick(item) },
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
private fun DesktopListView(
    items: List<MenuItem>,
    eff: EffectiveSettings,
    tokens: NeuThemeTokens,
    openWindowIds: Set<String>,
    isLockedFn: (MenuItem) -> Boolean,
    onItemClick: (MenuItem) -> Unit,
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuRaised(tokens, depthScale = 0.85f)
                    .combinedClickable(
                        onClick = { onItemClick(item) },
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
                        MenuItemIconBox(
                            iconRaw = item.icon,
                            itemType = item.type,
                            packageName = item.packageName,
                            size = 28.dp,
                            tokens = tokens
                        )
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

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(tokens.accent)
                        )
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
private fun DesktopTileContent(
    item: MenuItem,
    iconSize: Dp,
    tokens: NeuThemeTokens,
    isRunning: Boolean,
    isLocked: Boolean,
    isDropTarget: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .then(
                    if (isDropTarget) Modifier
                        .border(2.dp, tokens.accent, RoundedCornerShape(tokens.radiusDp * 1.25f))
                        .padding(2.dp)
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            MenuItemIconBox(
                iconRaw = item.icon,
                itemType = item.type,
                packageName = item.packageName,
                size = iconSize,
                tokens = tokens
            )
            if (item.badge.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-4).dp)
                        .defaultMinSize(minWidth = 19.dp, minHeight = 19.dp)
                        .clip(CircleShape)
                        .background(tokens.danger)
                        .padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(item.badge, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            if (isLocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(18.dp)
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
                        .offset(y = 4.dp)
                        .width(12.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(tokens.accent)
                )
            }
        }

        val labelSize = (tokens.fontSizeSp * 0.68f).coerceIn(11f, 14f).sp
        Text(
            text = tokens.formatText(item.title.ifBlank { if (item.type == "category") "КАТЕГОРИЯ" else "БЛОК" }),
            color = tokens.text,
            fontSize = labelSize,
            fontWeight = FontWeight.SemiBold,
            fontFamily = tokens.fontFamily,
            letterSpacing = (tokens.letterSpacingSp * 0.5f).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = TextStyle(
                shadow = androidx.compose.ui.graphics.Shadow(
                    color = Color.Black.copy(alpha = 0.55f),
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
    activeCat: MenuItem?,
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
                text = if (activeCat != null) "В категории «${activeCat.title}» пока пусто."
                else "Рабочий стол пока пуст.\nСоздайте папку, HTML-блок или добавьте Android-приложение.",
                color = tokens.textMuted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                fontFamily = tokens.fontFamily
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                NeuActionPill("+ Папка", tokens, modifier = Modifier.weight(1f), onClick = onAddCategory)
                NeuActionPill("+ Блок", tokens, isPrimary = true, modifier = Modifier.weight(1f), onClick = onAddBlock)
            }
            NeuActionPill("+ Android-приложение", tokens, modifier = Modifier.fillMaxWidth(), onClick = onAddApp)
        }
    }
}
