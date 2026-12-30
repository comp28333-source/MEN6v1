package com.blik.mmenu.ui.screens

import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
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
import com.blik.mmenu.util.BlAccessibilityService
import com.blik.mmenu.util.DeviceStatsUtils
import com.blik.mmenu.viewmodel.*
import kotlinx.coroutines.Job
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
    unreadCounts: Map<String, Int> = emptyMap(),
    onRequestPickDrawerPhoto: () -> Unit = {},
    onRequestCropDrawerIcon: (String) -> Unit = {},
    widgetViewFactory: (MenuItem) -> View?
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val rootItems = remember(allItems) {
        allItems.filter { it.visible && it.parentId == null }
    }

    val pageCount = settings.desktopPageCount.coerceIn(1, 20)
    val homePage = settings.homePageIndex.coerceIn(0, pageCount - 1)
    val vmCurrentPage by vm.currentDesktopPage.collectAsState()
    val homeJumpNonce by vm.homeJumpNonce.collectAsState()
    val pagerState = rememberPagerState(
        initialPage = vmCurrentPage.coerceIn(0, pageCount - 1),
        pageCount = { pageCount }
    )

    // Синхронизируем номер страницы только когда скролл завершён (чтобы не прерывать анимацию перехода на Home!)
    LaunchedEffect(pagerState.settledPage, pagerState.isScrollInProgress) {
        if (!pagerState.isScrollInProgress && vm.currentDesktopPage.value != pagerState.settledPage) {
            vm.currentDesktopPage.value = pagerState.settledPage
        }
    }
    LaunchedEffect(vmCurrentPage, pageCount, homeJumpNonce) {
        val safe = vmCurrentPage.coerceIn(0, pageCount - 1)
        if (pagerState.currentPage != safe || pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(safe)
        }
    }

    var showDesktopAddModal by remember { mutableStateOf(false) }
    var showPageManagerModal by remember { mutableStateOf(false) }
    var draggingItemId by remember { mutableStateOf<String?>(null) }
    var dragGhostItem by remember { mutableStateOf<MenuItem?>(null) }
    var dragGhostRootPos by remember { mutableStateOf(Offset.Zero) }
    var dragEdgeHintDir by remember { mutableIntStateOf(0) }
    var pagerRootBounds by remember { mutableStateOf<Rect?>(null) }

    val activeWidgetEditId by vm.activeWidgetEditId.collectAsState()

    LaunchedEffect(pagerState.isScrollInProgress) {
        if (pagerState.isScrollInProgress) {
            if (activeWidgetEditId != null) vm.activeWidgetEditId.value = null
            if (draggingItemId != null) {
                draggingItemId = null
                dragGhostItem = null
                dragEdgeHintDir = 0
            }
        }
    }

    // Авто-очистка если редактируемый или перетаскиваемый элемент был удалён
    LaunchedEffect(rootItems) {
        if (draggingItemId != null && rootItems.none { it.id == draggingItemId }) {
            draggingItemId = null
            dragGhostItem = null
            dragEdgeHintDir = 0
        }
        if (activeWidgetEditId != null && rootItems.none { it.id == activeWidgetEditId }) {
            vm.activeWidgetEditId.value = null
        }
    }

    val dockItems = remember(allItems) {
        allItems.filter { it.visible && it.parentId == MenuViewModel.DOCK_PARENT_ID }
    }
    val pinnedItems = remember(settings.pinnedIds, allItems) {
        settings.pinnedIds.mapNotNull { pid -> allItems.find { it.id == pid && it.visible } }
    }
    val runningExtraItems = remember(openWindowIds, pinnedItems, allItems) {
        val pinnedSet = pinnedItems.map { it.id }.toSet()
        openWindowIds.filterNot { pinnedSet.contains(it) }.mapNotNull { id -> allItems.find { it.id == id } }
    }

    var dockRootBounds by remember { mutableStateOf<Rect?>(null) }
    val dockSlotBounds = remember { mutableStateMapOf<Int, Rect>() }
    var hoveredDockSlot by remember { mutableStateOf<Int?>(null) }
    var dockAddSlotIdx by remember { mutableStateOf<Int?>(null) }
    var showDrawerIconModal by remember { mutableStateOf(false) }

    val anyTopBtnVisible = settings.showSearchBtn || settings.showLockBtn || settings.showThemeBtn || settings.showSettingsBtn
    val bottomEdgePx = with(density) { 88.dp.toPx() }
    val swipeThresholdPx = with(density) { 60.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(settings.appDrawerSwipeUp, settings.swipeDownNotif) {
                if (!settings.appDrawerSwipeUp && !settings.swipeDownNotif) return@pointerInput
                var startedAtBottom = false
                var accum = 0f
                val totalH = size.height.toFloat()
                detectVerticalDragGestures(
                    onDragStart = { startPos ->
                        startedAtBottom = startPos.y >= (totalH - bottomEdgePx)
                        accum = 0f
                    },
                    onVerticalDrag = { _, dragAmount ->
                        accum += dragAmount
                        if (startedAtBottom && settings.appDrawerSwipeUp) {
                            if (accum < -swipeThresholdPx) {
                                startedAtBottom = false
                                accum = 0f
                                if (vm.installedApps.value.isEmpty()) vm.loadInstalledAppsAsync()
                                vm.showAppDrawer.value = true
                            }
                        } else if (!startedAtBottom && settings.swipeDownNotif && accum > swipeThresholdPx * 1.25f) {
                            accum = 0f
                            BlAccessibilityService.expandNotificationPanel(context)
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

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { pagerRootBounds = it.boundsInRoot() }
            ) {
                if (settings.menuStyle == "list") {
                    DesktopListView(
                        items = rootItems.filter { it.type != "widget" },
                        eff = eff, tokens = tokens, openWindowIds = openWindowIds,
                        isLockedFn = { vm.isItemLocked(it) }, unreadCounts = unreadCounts,
                        onItemClick = { item, origin -> vm.openItem(item.id, origin) },
                        onItemLongClick = { DeviceStatsUtils.vibrate(context, 20); vm.actionSheetItemId.value = it.id }
                    )
                } else if (settings.menuStyle == "icons") {
                    DesktopGridView(
                        items = rootItems.filter { it.type != "widget" },
                        eff = eff, tokens = tokens, openWindowIds = openWindowIds,
                        isLockedFn = { vm.isItemLocked(it) }, unreadCounts = unreadCounts,
                        onItemClick = { item, origin -> vm.openItem(item.id, origin) },
                        onItemLongClick = { DeviceStatsUtils.vibrate(context, 20); vm.actionSheetItemId.value = it.id }
                    )
                } else {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = pageCount,
                        userScrollEnabled = (draggingItemId == null && activeWidgetEditId == null),
                        modifier = Modifier.fillMaxSize()
                    ) { pageIdx ->
                        val pageItems = remember(rootItems, pageIdx, pageCount) {
                            rootItems.filter { it.page.coerceIn(0, pageCount - 1) == pageIdx }
                        }
                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .combinedClickable(
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() },
                                        onClick = { if (activeWidgetEditId != null) vm.activeWidgetEditId.value = null },
                                        onDoubleClick = {
                                            if (settings.doubleTapLock && activeWidgetEditId == null) {
                                                val svc = BlAccessibilityService.instance
                                                if (svc == null || !svc.lockNow()) {
                                                    vm.showToast("Включите спец. возможности для блокировки")
                                                }
                                            }
                                        },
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

                            if (pageItems.isEmpty() && pageIdx == 0 && rootItems.isEmpty()) {
                                EmptyDesktopView(
                                    tokens = tokens,
                                    onAddCategory = { vm.editingCategoryId.value = null; vm.categoryEditorParentId.value = null; vm.showCategoryEditor.value = true },
                                    onAddBlock = { vm.editingBlockId.value = null; vm.blockEditorParentId.value = null; vm.prefillBlockCode.value = null; vm.showBlockEditor.value = true },
                                    onAddApp = { vm.appPickerParentId.value = null; if (vm.installedApps.value.isEmpty()) vm.loadInstalledAppsAsync(); vm.showAppPicker.value = true },
                                    onAddWidget = { vm.loadInstalledWidgetsAsync(); vm.showWidgetPicker.value = true },
                                    onAddPython = { vm.editingPythonId.value = null; vm.pythonEditorParentId.value = null; vm.showPythonEditor.value = true }
                                )
                            } else {
                                FreeLauncherCanvas(
                                    pageIdx = pageIdx,
                                    activePagerPage = pagerState.currentPage,
                                    pageCount = pageCount,
                                    items = pageItems,
                                    allRootItems = rootItems,
                                    settings = settings,
                                    tokens = tokens,
                                    openWindowIds = openWindowIds,
                                    draggingItemId = draggingItemId,
                                    activeWidgetEditId = activeWidgetEditId,
                                    pagerRootBounds = pagerRootBounds,
                                    isLockedFn = { vm.isItemLocked(it) },
                                    unreadCounts = unreadCounts,
                                    dockRootBounds = dockRootBounds,
                                    dockSlotBounds = dockSlotBounds,
                                    onHoveredDockSlotChange = { hoveredDockSlot = it },
                                    onDropIntoDock = { draggedId, slotIdx -> vm.moveItemToDockSlot(draggedId, slotIdx) },
                                    widgetViewFactory = widgetViewFactory,
                                    onDraggingState = { id, itemObj, rootPos, edgeDir ->
                                        draggingItemId = id
                                        dragGhostItem = itemObj
                                        dragGhostRootPos = rootPos
                                        dragEdgeHintDir = edgeDir
                                    },
                                    onRequestPageStep = { delta ->
                                        val next = (pagerState.currentPage + delta).coerceIn(0, pageCount - 1)
                                        if (next != pagerState.currentPage) {
                                            scope.launch { pagerState.animateScrollToPage(next) }
                                        }
                                    },
                                    onItemClick = { item, origin -> vm.openItem(item.id, origin) },
                                    onItemLongAction = { item ->
                                        DeviceStatsUtils.vibrate(context, 24)
                                        vm.actionSheetItemId.value = item.id
                                    },
                                    onMovePosition = { itemId, nx, ny, targetPage ->
                                        vm.updateItemPosition(itemId, nx, ny, settings.snapToGrid, targetPage)
                                    },
                                    onDropIntoFolder = { draggedId, folder ->
                                        vm.moveItemToParent(draggedId, folder.id, "Перемещено в «${folder.title}»")
                                    },
                                    onWidgetGeometryChange = { wId, nc, nr, sc, sr, targetPage ->
                                        vm.updateWidgetGeometryAndShiftIcons(wId, nc, nr, sc, sr, targetPage)
                                    },
                                    onWidgetMovePage = { wId, delta ->
                                        val next = (pagerState.currentPage + delta).coerceIn(0, pageCount - 1)
                                        if (next != pagerState.currentPage) {
                                            vm.moveItemToDesktopPage(wId, next)
                                        }
                                    },
                                    onFinishWidgetEdit = { vm.activeWidgetEditId.value = null },
                                    onDeleteWidget = { wId -> vm.deleteItemById(wId) }
                                )
                            }
                        }
                    }
                }

                if (activeWidgetEditId != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp)
                            .zIndex(40f)
                            .neuRaised(tokens, cornerRadius = 999.dp, depthScale = 0.8f, surfaceColor = tokens.accent)
                            .clickable { vm.activeWidgetEditId.value = null }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text("✓ Готово (выйти из правки виджета)", color = tokens.accentContrast, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }

                                // Индикатор перелистывания страницы у левого/правого края во время перетаскивания
                if (dragEdgeHintDir != 0) {
                    Box(
                        modifier = Modifier
                            .align(if (dragEdgeHintDir < 0) Alignment.CenterStart else Alignment.CenterEnd)
                            .padding(horizontal = 4.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(tokens.accent.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (dragEdgeHintDir < 0) "◀" else "▶",
                            color = tokens.accentContrast,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (settings.menuStyle == "free") {
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(999.dp))
                        .background(tokens.surface.copy(alpha = 0.55f))
                        .clickable { showPageManagerModal = true }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 0 until pageCount) {
                        val isCur = pagerState.currentPage == i
                        val isHome = homePage == i
                        if (isHome) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = "Основной экран",
                                tint = if (isCur) tokens.accent else tokens.textMuted.copy(alpha = 0.7f),
                                modifier = Modifier.size(if (isCur) 15.dp else 12.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(if (isCur) 9.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (isCur) tokens.accent else tokens.textMuted.copy(alpha = 0.45f))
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
                        dockItems = dockItems,
                        pinnedItems = pinnedItems,
                        runningExtraItems = runningExtraItems,
                        openWindowIds = openWindowIds,
                        tokens = tokens,
                        hoveredDockSlot = hoveredDockSlot,
                        onDockBoundsChanged = { dockRootBounds = it },
                        onSlotBoundsChanged = { idx, rect -> dockSlotBounds[idx] = rect },
                        onItemClick = { vm.openItem(it.id) },
                        onItemLongClick = { DeviceStatsUtils.vibrate(context, 18); vm.actionSheetItemId.value = it.id },
                        onEmptySlotClick = { slotIdx -> dockAddSlotIdx = slotIdx },
                        onMoveDockSlot = { id, toSlot -> vm.moveItemToDockSlot(id, toSlot) },
                        onDragDockToDesktop = { itemId, rootPos ->
                            val nx = (rootPos.x / context.resources.displayMetrics.widthPixels.toFloat()).coerceIn(0f, 0.9f)
                            val ny = (rootPos.y / context.resources.displayMetrics.heightPixels.toFloat()).coerceIn(0f, 0.8f)
                            vm.moveDockItemToDesktop(itemId, nx, ny, pagerState.currentPage)
                        },
                        onOpenAppDrawer = {
                            if (vm.installedApps.value.isEmpty()) vm.loadInstalledAppsAsync()
                            vm.showAppDrawer.value = true
                        },
                        onDrawerBtnLongClick = {
                            DeviceStatsUtils.vibrate(context, 18)
                            showDrawerIconModal = true
                        },
                        onTasksClick = { vm.showTaskSwitcher.value = true },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }

        // Плавающий призрак иконки/папки/виджета ПОВЕРХ HorizontalPager — никогда не обрезается при смене страниц!
        dragGhostItem?.let { ghost ->
            val iconSz = settings.iconSize.dp
            val halfPx = with(density) { (iconSz / 2).toPx() }
            if (ghost.type == "widget") {
                Box(
                    modifier = Modifier
                        .offset { IntOffset((dragGhostRootPos.x - halfPx * 1.4f).roundToInt(), (dragGhostRootPos.y - halfPx).roundToInt()) }
                        .size(iconSz * 1.6f, iconSz)
                        .clip(RoundedCornerShape(tokens.radiusDp))
                        .background(tokens.accent.copy(alpha = 0.3f))
                        .border(2.dp, tokens.accent, RoundedCornerShape(tokens.radiusDp))
                        .zIndex(50f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(ghost.title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Box(
                    modifier = Modifier
                        .offset { IntOffset((dragGhostRootPos.x - halfPx).roundToInt(), (dragGhostRootPos.y - halfPx).roundToInt()) }
                        .width(iconSz + 18.dp)
                        .scale(1.14f)
                        .zIndex(50f),
                    contentAlignment = Alignment.Center
                ) {
                    DesktopTileContent(
                        item = ghost,
                        iconSize = iconSz,
                        tokens = tokens,
                        isRunning = openWindowIds.contains(ghost.id),
                        isLocked = vm.isItemLocked(ghost),
                        isDropTarget = false
                    )
                }
            }
        }
    }

    if (showDrawerIconModal) {
        var showSvg by remember { mutableStateOf(false) }
        var iconTxt by remember(settings.appDrawerIcon) {
            mutableStateOf(
                if (settings.appDrawerIcon.startsWith("data:image/") || settings.appDrawerIcon.startsWith("file://")) "" else settings.appDrawerIcon
            )
        }
        NeuModalDialog("ИКОНКА КНОПКИ ПРИЛОЖЕНИЙ", tokens, onDismiss = { showDrawerIconModal = false }) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MenuItemIconBox(settings.appDrawerIcon, "drawer", "", 56.dp, tokens, bareIcon = settings.dockDrawerNoIconBg)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NeuActionPill("✨ Иконки", tokens, modifier = Modifier.weight(1f)) { showSvg = true }
                            NeuActionPill("🖼 Фото", tokens, modifier = Modifier.weight(1f)) {
                                showDrawerIconModal = false
                                onRequestPickDrawerPhoto()
                            }
                            if (settings.appDrawerIcon.startsWith("file://") || settings.appDrawerIcon.startsWith("data:image/")) {
                                NeuActionPill("✂", tokens) {
                                    showDrawerIconModal = false
                                    onRequestCropDrawerIcon(settings.appDrawerIcon)
                                }
                            }
                            NeuActionPill("Сброс", tokens) {
                                iconTxt = ""
                                vm.updateDrawerIconEverywhere("")
                            }
                        }
                        com.blik.mmenu.ui.dialogs.NeuInputField(iconTxt, { v ->
                            iconTxt = v
                            vm.updateDrawerIconEverywhere(v.trim())
                        }, "URL, <svg> или эмодзи", tokens)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    NeuActionPill("Скрыть из Дока", tokens, isDanger = true, modifier = Modifier.weight(1f)) {
                        vm.setAppDrawerButtonVisible(false)
                        showDrawerIconModal = false
                    }
                    NeuActionPill("Готово", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                        showDrawerIconModal = false
                    }
                }
            }
        }
        if (showSvg) {
            com.blik.mmenu.ui.dialogs.IconPickerDialog(tokens = tokens, onDismiss = { showSvg = false }) { vec ->
                iconTxt = vec
                vm.updateDrawerIconEverywhere(vec)
                showSvg = false
            }
        }
    }

    if (showPageManagerModal) {
        NeuModalDialog("ЭКРАНЫ РАБОЧЕГО СТОЛА", tokens, onDismiss = { showPageManagerModal = false }) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in 0 until pageCount) {
                    val isHome = homePage == i
                    val isCur = pagerState.currentPage == i
                    val countOnPage = rootItems.count { it.page.coerceIn(0, pageCount - 1) == i }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuRaised(tokens, depthScale = 0.65f, customBorder = if (isCur) tokens.accent else null)
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(i) }
                                showPageManagerModal = false
                            }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Экран №${i + 1}" + if (isHome) "  (🏠 Основной)" else "",
                                color = if (isHome) tokens.accent else tokens.text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Элементов: $countOnPage", color = tokens.textMuted, fontSize = 11.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (i > 0) {
                                NeuActionPill("◀", tokens) { vm.swapDesktopPages(i, i - 1) }
                            }
                            if (i < pageCount - 1) {
                                NeuActionPill("▶", tokens) { vm.swapDesktopPages(i, i + 1) }
                            }
                            if (!isHome) {
                                NeuActionPill("🏠", tokens) { vm.setHomeDesktopPage(i) }
                            }
                            if (pageCount > 1) {
                                NeuActionPill("✕", tokens, isDanger = true) { vm.removeDesktopPage(i) }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    NeuActionPill("➕ Экран слева", tokens, modifier = Modifier.weight(1f)) {
                        vm.insertDesktopPageAt(0)
                    }
                    NeuActionPill("➕ Экран справа", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                        vm.insertDesktopPageAt(pageCount)
                    }
                }
            }
        }
    }

    if (showDesktopAddModal) {
        NeuModalDialog("ДОБАВИТЬ НА ЭКРАН №${pagerState.currentPage + 1}", tokens, onDismiss = { showDesktopAddModal = false }) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NeuActionPill("📁 Новая папка", tokens, modifier = Modifier.fillMaxWidth()) {
                    showDesktopAddModal = false
                    vm.editingCategoryId.value = null; vm.categoryEditorParentId.value = null; vm.showCategoryEditor.value = true
                }
                NeuActionPill("🐍 Новый Python (.py)", tokens, isPrimary = true, modifier = Modifier.fillMaxWidth()) {
                    showDesktopAddModal = false
                    vm.editingPythonId.value = null; vm.pythonEditorParentId.value = null; vm.showPythonEditor.value = true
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
                NeuActionPill("⚡ Мини-виджет ОЗУ (Оптимизация)", tokens, modifier = Modifier.fillMaxWidth()) {
                    showDesktopAddModal = false
                    vm.addSpecialShortcut("ram_boost", "ОЗУ ⚡", "", null)
                }
                NeuActionPill("⚡ Мини-виджет ОЗУ (Оптимизация)", tokens, modifier = Modifier.fillMaxWidth()) {
                    showDesktopAddModal = false
                    vm.addSpecialShortcut("ram_boost", "ОЗУ ⚡", "", null)
                }
                NeuActionPill("🖼 Android-виджет", tokens, modifier = Modifier.fillMaxWidth()) {
                    showDesktopAddModal = false
                    vm.loadInstalledWidgetsAsync()
                    vm.showWidgetPicker.value = true
                }
                NeuActionPill("📄 Экраны рабочего стола", tokens, modifier = Modifier.fillMaxWidth()) {
                    showDesktopAddModal = false
                    showPageManagerModal = true
                }
                NeuActionPill("⚙ Настройки blLauncher", tokens, modifier = Modifier.fillMaxWidth()) {
                    showDesktopAddModal = false
                    vm.showSettingsModal.value = true
                }
            }
        }
    }

    dockAddSlotIdx?.let { slotIdx ->
        NeuModalDialog("ДОБАВИТЬ В ДОК (ЯЧЕЙКА №${slotIdx + 1})", tokens, onDismiss = { dockAddSlotIdx = null }) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NeuActionPill("📱 Android-приложение", tokens, isPrimary = true, modifier = Modifier.fillMaxWidth()) {
                    dockAddSlotIdx = null
                    vm.dockTargetSlot.value = slotIdx
                    vm.appPickerParentId.value = MenuViewModel.DOCK_PARENT_ID
                    if (vm.installedApps.value.isEmpty()) vm.loadInstalledAppsAsync()
                    vm.showAppPicker.value = true
                }
                NeuActionPill("🧩 HTML-блок", tokens, modifier = Modifier.fillMaxWidth()) {
                    dockAddSlotIdx = null
                    vm.dockTargetSlot.value = slotIdx
                    vm.editingBlockId.value = null
                    vm.blockEditorParentId.value = MenuViewModel.DOCK_PARENT_ID
                    vm.prefillBlockCode.value = null
                    vm.showBlockEditor.value = true
                }
                NeuActionPill("🐍 Python-блок (.py)", tokens, modifier = Modifier.fillMaxWidth()) {
                    dockAddSlotIdx = null
                    vm.dockTargetSlot.value = slotIdx
                    vm.editingPythonId.value = null
                    vm.pythonEditorParentId.value = MenuViewModel.DOCK_PARENT_ID
                    vm.showPythonEditor.value = true
                }
                NeuActionPill("📁 Папка в Док", tokens, modifier = Modifier.fillMaxWidth()) {
                    dockAddSlotIdx = null
                    vm.dockTargetSlot.value = slotIdx
                    vm.editingCategoryId.value = null
                    vm.categoryEditorParentId.value = MenuViewModel.DOCK_PARENT_ID
                    vm.showCategoryEditor.value = true
                }
                NeuActionPill("⚡ Мини-виджет ОЗУ (Оптимизация)", tokens, modifier = Modifier.fillMaxWidth()) {
                    dockAddSlotIdx = null
                    vm.dockTargetSlot.value = slotIdx
                    vm.addSpecialShortcut("ram_boost", "ОЗУ ⚡", "", MenuViewModel.DOCK_PARENT_ID)
                }
                NeuActionPill("⚡ Мини-виджет ОЗУ (Оптимизация)", tokens, modifier = Modifier.fillMaxWidth()) {
                    dockAddSlotIdx = null
                    vm.dockTargetSlot.value = slotIdx
                    vm.addSpecialShortcut("ram_boost", "ОЗУ ⚡", "", MenuViewModel.DOCK_PARENT_ID)
                }
                NeuActionPill("⚙ Ярлык Настроек", tokens, modifier = Modifier.fillMaxWidth()) {
                    dockAddSlotIdx = null
                    vm.dockTargetSlot.value = slotIdx
                    vm.addSpecialShortcut("settings", "НАСТРОЙКИ", "vec:sliders|${settings.accent}", MenuViewModel.DOCK_PARENT_ID)
                }
                NeuActionPill("⊞ Меню всех приложений", tokens, modifier = Modifier.fillMaxWidth()) {
                    dockAddSlotIdx = null
                    vm.dockTargetSlot.value = slotIdx
                    vm.addSpecialShortcut("drawer", "ПРИЛОЖЕНИЯ", "vec:grid|${settings.accent}", MenuViewModel.DOCK_PARENT_ID)
                }
            }
        }
    }
}

@Composable
private fun FreeLauncherCanvas(
    pageIdx: Int,
    activePagerPage: Int,
    pageCount: Int,
    items: List<MenuItem>,
    allRootItems: List<MenuItem>,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    openWindowIds: Set<String>,
    draggingItemId: String?,
    activeWidgetEditId: String?,
    pagerRootBounds: Rect?,
    isLockedFn: (MenuItem) -> Boolean,
    unreadCounts: Map<String, Int> = emptyMap(),
    dockRootBounds: Rect? = null,
    dockSlotBounds: Map<Int, Rect> = emptyMap(),
    onHoveredDockSlotChange: (Int?) -> Unit = {},
    onDropIntoDock: (String, Int) -> Unit = { _, _ -> },
    widgetViewFactory: (MenuItem) -> View?,
    onDraggingState: (String?, MenuItem?, Offset, Int) -> Unit,
    onRequestPageStep: (Int) -> Unit,
    onItemClick: (MenuItem, Offset?) -> Unit,
    onItemLongAction: (MenuItem) -> Unit,
    onMovePosition: (String, Float, Float, Int) -> Unit,
    onDropIntoFolder: (String, MenuItem) -> Unit,
    onWidgetGeometryChange: (String, Int, Int, Int, Int, Int) -> Unit,
    onWidgetMovePage: (String, Int) -> Unit,
    onFinishWidgetEdit: () -> Unit,
    onDeleteWidget: (String) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val cols = settings.desktopCols.coerceIn(2, 12)
    val rows = settings.desktopRows.coerceIn(3, 16)
    var hoveredFolderId by remember { mutableStateOf<String?>(null) }
    val edgeMarginPx = with(density) { 40.dp.toPx() }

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

        if (pageIdx == activePagerPage && (draggingItemId != null || activeWidgetEditId != null) && settings.snapToGrid) {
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

        val curAllRoot by rememberUpdatedState(allRootItems)
        val curActivePage by rememberUpdatedState(activePagerPage)
        val curPageCount by rememberUpdatedState(pageCount)
        val curPagerBounds by rememberUpdatedState(pagerRootBounds)
        val curDockBounds by rememberUpdatedState(dockRootBounds)
        val curDockSlotBounds by rememberUpdatedState(dockSlotBounds)
        val curCanvasW by rememberUpdatedState(canvasW)
        val curCanvasH by rememberUpdatedState(canvasH)
        val curCellWPx by rememberUpdatedState(cellWPx)
        val curCellHPx by rememberUpdatedState(cellHPx)

        items.forEach { item ->
            key(item.id) {
                val baseOffset = itemCoords[item.id] ?: Offset.Zero
                val curBaseOffset by rememberUpdatedState(baseOffset)
                var isDraggingThis by remember(item.id) { mutableStateOf(false) }
                var tileLayoutCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                var itemRootCenter by remember { mutableStateOf<Offset?>(null) }
                val isFolderHover = hoveredFolderId == item.id

                DisposableEffect(item.id) {
                    onDispose {
                        if (isDraggingThis) {
                            onDraggingState(null, null, Offset.Zero, 0)
                            onHoveredDockSlotChange(null)
                        }
                    }
                }

                val isWidget = item.type == "widget"
                val isEditingThisWidget = isWidget && activeWidgetEditId == item.id
                val wSpanC = if (isWidget) item.spanCols.coerceIn(1, cols) else 1
                val wSpanR = if (isWidget) item.spanRows.coerceIn(1, rows) else 1
                val boxWPx = cellWPx * wSpanC
                val boxHPx = cellHPx * wSpanR
                val boxWDp = cellWDp * wSpanC
                val boxHDp = cellHDp * wSpanR

                if (isWidget) {
                    var dragDelta by remember(item.id) { mutableStateOf(Offset.Zero) }
                    var resizeRightPx by remember(item.id, wSpanC) { mutableFloatStateOf(0f) }
                    var resizeBottomPx by remember(item.id, wSpanR) { mutableFloatStateOf(0f) }
                    var resizeLeftPx by remember(item.id, wSpanC) { mutableFloatStateOf(0f) }
                    var resizeTopPx by remember(item.id, wSpanR) { mutableFloatStateOf(0f) }

                    val maxX = (canvasW - boxWPx).coerceAtLeast(0f)
                    val maxY = (canvasH - boxHPx).coerceAtLeast(0f)
                    val curX = (baseOffset.x + dragDelta.x).coerceIn(0f, maxX)
                    val curY = (baseOffset.y + dragDelta.y).coerceIn(0f, maxY)
                    val liveLeftPx = (curX + resizeLeftPx).coerceIn(0f, canvasW - cellWPx)
                    val liveTopPx = (curY + resizeTopPx).coerceIn(0f, canvasH - cellHPx)
                    val liveWDp = with(density) { (boxWPx + resizeRightPx - resizeLeftPx).coerceIn(cellWPx, canvasW).toDp() }
                    val liveHDp = with(density) { (boxHPx + resizeBottomPx - resizeTopPx).coerceIn(cellHPx, canvasH).toDp() }

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(liveLeftPx.roundToInt(), liveTopPx.roundToInt()) }
                            .size(liveWDp, liveHDp)
                            .zIndex(if (isEditingThisWidget) 12f else 0.5f)
                            .alpha(if (isDraggingThis) 0.15f else 1f)
                            .onGloballyPositioned { tileLayoutCoords = it }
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
                            var wEdgeJob by remember { mutableStateOf<Job?>(null) }
                            var wLastDir by remember { mutableIntStateOf(0) }
                            var wRootPos by remember { mutableStateOf(Offset.Zero) }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(tokens.accent.copy(alpha = 0.12f), RoundedCornerShape(tokens.radiusDp))
                                    .border(2.5.dp, tokens.accent, RoundedCornerShape(tokens.radiusDp))
                                    .pointerInput(item.id, cols, rows, cellWPx, cellHPx) {
                                        detectDragGestures(
                                            onDragStart = { startPt ->
                                                wLastDir = 0
                                                wRootPos = tileLayoutCoords?.localToRoot(startPt) ?: Offset.Zero
                                            },
                                            onDrag = { ch, amt ->
                                                ch.consume()
                                                dragDelta += amt
                                                val rootPt = tileLayoutCoords?.localToRoot(ch.position) ?: (wRootPos + amt)
                                                wRootPos = rootPt
                                                val pBounds = curPagerBounds
                                                val localScreenX = if (pBounds != null) (rootPt.x - pBounds.left) else rootPt.x
                                                val dir = when {
                                                    localScreenX > curCanvasW - edgeMarginPx && curActivePage < curPageCount - 1 -> 1
                                                    localScreenX < edgeMarginPx && curActivePage > 0 -> -1
                                                    else -> 0
                                                }
                                                if (dir != wLastDir) {
                                                    wEdgeJob?.cancel()
                                                    wLastDir = dir
                                                    if (dir != 0) {
                                                        wEdgeJob = scope.launch {
                                                            delay(480L)
                                                            wLastDir = 0
                                                            dragDelta = Offset.Zero
                                                            onWidgetMovePage(item.id, dir)
                                                        }
                                                    }
                                                }
                                            },
                                            onDragEnd = {
                                                wEdgeJob?.cancel()
                                                val nc = ((curBaseOffset.x + dragDelta.x) / curCellWPx).roundToInt()
                                                val nr = ((curBaseOffset.y + dragDelta.y) / curCellHPx).roundToInt()
                                                dragDelta = Offset.Zero
                                                onWidgetGeometryChange(item.id, nc, nr, wSpanC, wSpanR, pageIdx)
                                            },
                                            onDragCancel = {
                                                wEdgeJob?.cancel()
                                                dragDelta = Offset.Zero
                                            }
                                        )
                                    }
                            ) {
                                // Кнопки переноса на соседний экран + Готово + Удалить
                                Row(
                                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (pageCount > 1 && pageIdx > 0) {
                                        Box(
                                            modifier = Modifier.size(28.dp).clip(CircleShape).background(tokens.surfaceAlt).clickable { onWidgetMovePage(item.id, -1) },
                                            contentAlignment = Alignment.Center
                                        ) { Text("◀", color = tokens.text, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                    }
                                    if (pageCount > 1 && pageIdx < pageCount - 1) {
                                        Box(
                                            modifier = Modifier.size(28.dp).clip(CircleShape).background(tokens.surfaceAlt).clickable { onWidgetMovePage(item.id, 1) },
                                            contentAlignment = Alignment.Center
                                        ) { Text("▶", color = tokens.text, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                    }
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
                                        onWidgetGeometryChange(item.id, curCol, curRow, (wSpanC + deltaC).coerceIn(1, cols - curCol), wSpanR, pageIdx)
                                    })
                                WidgetEdgeHandle(Modifier.align(Alignment.BottomCenter).offset(y = 6.dp), tokens,
                                    onDrag = { d -> resizeBottomPx += d.y },
                                    onDragEnd = {
                                        val deltaR = (resizeBottomPx / cellHPx).roundToInt()
                                        resizeBottomPx = 0f
                                        onWidgetGeometryChange(item.id, curCol, curRow, wSpanC, (wSpanR + deltaR).coerceIn(1, rows - curRow), pageIdx)
                                    })
                                WidgetEdgeHandle(Modifier.align(Alignment.CenterStart).offset(x = (-6).dp), tokens,
                                    onDrag = { d -> resizeLeftPx += d.x },
                                    onDragEnd = {
                                        val deltaC = (resizeLeftPx / cellWPx).roundToInt()
                                        val newC = (curCol + deltaC).coerceIn(0, curCol + wSpanC - 1)
                                        val newSpanC = (wSpanC - (newC - curCol)).coerceAtLeast(1)
                                        resizeLeftPx = 0f
                                        onWidgetGeometryChange(item.id, newC, curRow, newSpanC, wSpanR, pageIdx)
                                    })
                                WidgetEdgeHandle(Modifier.align(Alignment.TopCenter).offset(y = (-6).dp), tokens,
                                    onDrag = { d -> resizeTopPx += d.y },
                                    onDragEnd = {
                                        val deltaR = (resizeTopPx / cellHPx).roundToInt()
                                        val newR = (curRow + deltaR).coerceIn(0, curRow + wSpanR - 1)
                                        val newSpanR = (wSpanR - (newR - curRow)).coerceAtLeast(1)
                                        resizeTopPx = 0f
                                        onWidgetGeometryChange(item.id, curCol, newR, wSpanC, newSpanR, pageIdx)
                                    })
                            }
                        }
                    }
                } else {
                    var suppressTap by remember(item.id) { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(baseOffset.x.roundToInt(), baseOffset.y.roundToInt()) }
                            .size(boxWDp, boxHDp)
                            .zIndex(if (isDraggingThis) 10f else 1f)
                            .alpha(if (isDraggingThis) 0f else 1f)
                            .onGloballyPositioned { coords ->
                                tileLayoutCoords = coords
                                itemRootCenter = coords.boundsInRoot().center
                            }
                            .pointerInput(item.id) {
                                detectTapGestures(
                                    onTap = { if (!suppressTap) onItemClick(item, itemRootCenter) }
                                )
                            }
                            .pointerInput(item.id) {
                                val slop = viewConfiguration.touchSlop
                                var totalDrag = 0f
                                var edgeJob: Job? = null
                                var lastEdgeDir = 0
                                var lastRootPos = Offset.Zero
                                var localDockHover: Int? = null

                                detectDragGesturesAfterLongPress(
                                    onDragStart = { startPt ->
                                        suppressTap = true
                                        totalDrag = 0f
                                        lastEdgeDir = 0
                                        localDockHover = null
                                        isDraggingThis = true
                                        lastRootPos = tileLayoutCoords?.localToRoot(startPt) ?: itemRootCenter ?: Offset.Zero
                                        onDraggingState(item.id, item, lastRootPos, 0)
                                        DeviceStatsUtils.vibrate(context, 18)
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        totalDrag += dragAmount.getDistance()
                                        val rootPt = tileLayoutCoords?.localToRoot(change.position) ?: (lastRootPos + dragAmount)
                                        lastRootPos = rootPt

                                        val pBounds = curPagerBounds
                                        val screenX = if (pBounds != null) (rootPt.x - pBounds.left) else rootPt.x
                                        val screenY = if (pBounds != null) (rootPt.y - pBounds.top) else rootPt.y

                                        val dir = when {
                                            screenX > curCanvasW - edgeMarginPx && curActivePage < curPageCount - 1 -> 1
                                            screenX < edgeMarginPx && curActivePage > 0 -> -1
                                            else -> 0
                                        }
                                        onDraggingState(item.id, item, rootPt, dir)

                                        if (dir != lastEdgeDir) {
                                            edgeJob?.cancel()
                                            lastEdgeDir = dir
                                            if (dir != 0) {
                                                edgeJob = scope.launch {
                                                    delay(430L)
                                                    onRequestPageStep(dir)
                                                    lastEdgeDir = 0
                                                }
                                            }
                                        }

                                        // Проверка наведения на Нижний Док
                                        val inDock = curDockBounds?.contains(rootPt) == true
                                        val hitDockSlot = if (inDock) {
                                            curDockSlotBounds.entries.minByOrNull { (_, r) ->
                                                hypot((rootPt.x - r.center.x).toDouble(), (rootPt.y - r.center.y).toDouble())
                                            }?.key ?: 0
                                        } else null
                                        if (hitDockSlot != localDockHover) {
                                            localDockHover = hitDockSlot
                                            onHoveredDockSlotChange(hitDockSlot)
                                            if (hitDockSlot != null) DeviceStatsUtils.vibrate(context, 12)
                                        }

                                        // Папка-приёмник: ПАПКА НЕ ЛОЖИТСЯ В ДРУГУЮ ПАПКУ (только не-папки проваливаются внутрь!)
                                        val targetFolder = if (hitDockSlot == null && item.type != "category") {
                                            curAllRoot.filter { it.page.coerceIn(0, curPageCount - 1) == curActivePage }
                                                .firstOrNull { other ->
                                                    other.id != item.id && other.type == "category" && run {
                                                        val stepX = 1f / cols
                                                        val stepY = 1f / rows
                                                        val oc = if (other.posX >= 0f) (other.posX / stepX).roundToInt() else 0
                                                        val or = if (other.posY >= 0f) (other.posY / stepY).roundToInt() else 0
                                                        val oCx = oc * curCellWPx + curCellWPx / 2f
                                                        val oCy = or * curCellHPx + curCellHPx / 2f
                                                        hypot(screenX - oCx, screenY - oCy) < minOf(curCellWPx, curCellHPx) * 0.44f
                                                    }
                                                }
                                        } else null

                                        if (targetFolder?.id != hoveredFolderId) {
                                            hoveredFolderId = targetFolder?.id
                                            if (targetFolder != null) DeviceStatsUtils.vibrate(context, 12)
                                        }
                                    },
                                    onDragEnd = {
                                        edgeJob?.cancel()
                                        val targetPage = curActivePage
                                        val dockSlot = localDockHover
                                        val folderTarget = if (dockSlot == null && item.type != "category") {
                                            hoveredFolderId?.let { fId -> curAllRoot.find { it.id == fId } }
                                        } else null

                                        val pBounds = curPagerBounds
                                        val localX = ((if (pBounds != null) (lastRootPos.x - pBounds.left) else lastRootPos.x) - curCellWPx / 2f)
                                        val localY = ((if (pBounds != null) (lastRootPos.y - pBounds.top) else lastRootPos.y) - curCellHPx / 2f)
                                        val nx = (localX / curCanvasW).coerceIn(0f, 0.96f)
                                        val ny = (localY / curCanvasH).coerceIn(0f, 0.96f)
                                        val moved = totalDrag >= slop * 1.2f

                                        isDraggingThis = false
                                        hoveredFolderId = null
                                        localDockHover = null
                                        onHoveredDockSlotChange(null)
                                        onDraggingState(null, null, Offset.Zero, 0)
                                        scope.launch { delay(90L); suppressTap = false }

                                        when {
                                            dockSlot != null -> onDropIntoDock(item.id, dockSlot)
                                            folderTarget != null -> onDropIntoFolder(item.id, folderTarget)
                                            moved || targetPage != pageIdx -> onMovePosition(item.id, nx, ny, targetPage)
                                            else -> onItemLongAction(item)
                                        }
                                    },
                                    onDragCancel = {
                                        edgeJob?.cancel()
                                        isDraggingThis = false
                                        hoveredFolderId = null
                                        localDockHover = null
                                        onHoveredDockSlotChange(null)
                                        onDraggingState(null, null, Offset.Zero, 0)
                                        scope.launch { delay(90L); suppressTap = false }
                                    }
                                )
                            }
                            .scale(if (isFolderHover) 1.08f else 1f),
                        contentAlignment = Alignment.Center
                    ) {
                        val effectiveBadge = item.badge.ifBlank {
                            if (settings.showAppBadges && item.type == "app") (unreadCounts[item.packageName]?.takeIf { it > 0 }?.toString() ?: "") else ""
                        }
                        DesktopTileContent(
                            item = if (effectiveBadge != item.badge) item.copy(badge = effectiveBadge) else item,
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
    unreadCounts: Map<String, Int> = emptyMap(),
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
                val eb = item.badge.ifBlank {
                    if (eff.base.showAppBadges && item.type == "app") (unreadCounts[item.packageName]?.takeIf { it > 0 }?.toString() ?: "") else ""
                }
                DesktopTileContent(if (eb != item.badge) item.copy(badge = eb) else item, eff.iconSize.dp, tokens, openWindowIds.contains(item.id), isLockedFn(item), false)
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
    unreadCounts: Map<String, Int> = emptyMap(),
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
                    val eb = item.badge.ifBlank {
                        if (eff.base.showAppBadges && item.type == "app") (unreadCounts[item.packageName]?.takeIf { it > 0 }?.toString() ?: "") else ""
                    }
                    if (eb.isNotBlank()) {
                        Box(modifier = Modifier.defaultMinSize(minWidth = 20.dp, minHeight = 20.dp).clip(CircleShape).background(tokens.danger).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                            Text(eb, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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

        val labelSize = (tokens.desktopFontSp / tokens.uiScale).sp
        Text(
            text = tokens.formatText(item.title.ifBlank { if (item.type == "category") "ПАПКА" else "БЛОК" }),
            color = tokens.text, fontSize = labelSize, fontWeight = FontWeight.SemiBold,
            fontFamily = tokens.fontFamily, letterSpacing = (tokens.letterSpacingSp * 0.4f).sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            style = TextStyle(shadow = if (tokens.renderStyle == "flat" && !tokens.isDark) null else Shadow(color = Color.Black.copy(alpha = 0.65f), offset = Offset(0f, 1f), blurRadius = 3f)),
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
    onAddWidget: () -> Unit,
    onAddPython: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp).neuInset(tokens).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Рабочий стол пуст.\nСоздайте папку, HTML/Python-блок, ярлык или виджет.",
                color = tokens.textMuted, fontSize = 14.sp, textAlign = TextAlign.Center, fontFamily = tokens.fontFamily
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("+ Папка", tokens, modifier = Modifier.weight(1f), onClick = onAddCategory)
                NeuActionPill("+ Блок", tokens, isPrimary = true, modifier = Modifier.weight(1f), onClick = onAddBlock)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("+ Python", tokens, modifier = Modifier.weight(1f), onClick = onAddPython)
                NeuActionPill("+ Прил.", tokens, modifier = Modifier.weight(1f), onClick = onAddApp)
                NeuActionPill("+ Виджет", tokens, modifier = Modifier.weight(1f), onClick = onAddWidget)
            }
        }
    }
}
