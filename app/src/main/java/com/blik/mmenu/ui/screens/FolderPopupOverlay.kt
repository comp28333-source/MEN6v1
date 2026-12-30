package com.blik.mmenu.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.blik.mmenu.model.EffectiveSettings
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.ui.components.NeuActionPill
import com.blik.mmenu.ui.components.NeuCircleIconButton
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.resolveThemeTokens
import com.blik.mmenu.ui.theme.neuInset
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.util.DeviceStatsUtils
import com.blik.mmenu.viewmodel.MenuViewModel
import com.blik.mmenu.viewmodel.moveItemToParent
import com.blik.mmenu.viewmodel.reorderFolderItems
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun FolderPopupOverlay(
    vm: MenuViewModel,
    settings: MenuSettings,
    eff: EffectiveSettings,
    tokens: NeuThemeTokens,
    allItems: List<MenuItem>,
    navStack: List<String>,
    openWindowIds: Set<String>,
    originInRoot: Offset?,
    isClosing: Boolean,
    unreadCounts: Map<String, Int> = emptyMap()
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val activeCat = remember(navStack, allItems) {
        navStack.lastOrNull()?.let { id -> allItems.find { it.id == id && it.type == "category" } }
    } ?: return

    val folderItems = remember(allItems, activeCat.id) {
        allItems.filter { it.visible && it.parentId == activeCat.id && it.type != "widget" }
    }

    var showFolderAddRow by remember(activeCat.id) { mutableStateOf(false) }
    var cardRootBounds by remember { mutableStateOf<Rect?>(null) }
    val tileRootBounds = remember { mutableStateMapOf<String, Rect>() }
    var draggingOutHint by remember { mutableStateOf(false) }
    var hoveredSwapId by remember { mutableStateOf<String?>(null) }

    val animProgress = remember { Animatable(if (settings.folderAnimMs > 0) 0f else 1f) }

    LaunchedEffect(Unit) {
        if (settings.folderAnimMs > 0) {
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = settings.folderAnimMs.coerceIn(80, 500), easing = FastOutSlowInEasing)
            )
        }
    }

    LaunchedEffect(isClosing) {
        if (isClosing) {
            if (settings.folderAnimMs > 0) {
                animProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = (settings.folderAnimMs * 0.85f).toInt().coerceIn(80, 420), easing = FastOutSlowInEasing)
                )
            }
            vm.finishCloseFolder()
        }
    }

    val p = animProgress.value
    val folderColsCfg = eff.iconCols.toIntOrNull() ?: settings.folderCols.coerceIn(2, 6)
    val isListMode = eff.activeStyle == "list"
    val itemCount = folderItems.size.coerceAtLeast(1)
    val cols = if (isListMode) 1 else minOf(itemCount, folderColsCfg).coerceAtLeast(2)
    val rowsCount = if (isListMode) itemCount.coerceAtMost(5) else ceil(itemCount.toFloat() / cols).toInt().coerceAtMost(5)

    val tileW = (eff.iconSize + 22).dp
    val tileH = (eff.iconSize + 26).dp
    val gapX = eff.iconGapX.dp
    val gapY = eff.iconGapY.dp

    val desiredContentW = if (isListMode) 280.dp else (tileW * cols + gapX * (cols - 1) + 28.dp).coerceAtLeast(200.dp)
    val desiredContentH = if (isListMode) (56.dp * rowsCount + 66.dp) else (tileH * rowsCount + gapY * (rowsCount - 1) + 74.dp)

    val importedPacks by vm.importedThemes.collectAsState()
    val folderTokens = remember(eff, tokens, importedPacks) {
        val activePack = if (eff.theme == "imported" && settings.activeCustomThemeId.isNotBlank()) {
            importedPacks.find { it.id == settings.activeCustomThemeId }
        } else null
        resolveThemeTokens(eff, activePack).copy(desktopFontSp = eff.fontSizeSp.toFloat())
    }
    val folderSurfAlpha = settings.folderOpacity.coerceIn(0, 100) / 100f
    val folderSurf = folderTokens.surface.copy(alpha = folderSurfAlpha)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.40f * p))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { vm.closeFolderPopup() }
            )
    ) {
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        val marginPx = with(density) { 12.dp.toPx() }
        val maxAllowedW = (screenW - marginPx * 2).coerceAtLeast(200f)
        val maxAllowedH = (screenH * 0.72f).coerceAtLeast(200f)

        val popupWPx = with(density) { desiredContentW.toPx() }.coerceIn(with(density) { 190.dp.toPx() }, maxAllowedW)
        val popupHPx = with(density) {
            (if (folderItems.isEmpty() || showFolderAddRow) desiredContentH + 64.dp else desiredContentH).toPx()
        }.coerceIn(with(density) { 150.dp.toPx() }, maxAllowedH)

        val popupWDp = with(density) { popupWPx.toDp() }

        val origin = originInRoot ?: Offset(screenW / 2f, screenH / 2f)
        val targetLeft = (origin.x - popupWPx / 2f).coerceIn(marginPx, (screenW - popupWPx - marginPx).coerceAtLeast(marginPx))
        val targetTop = (origin.y - popupHPx * 0.35f).coerceIn(marginPx * 2.5f, (screenH - popupHPx - marginPx * 2.5f).coerceAtLeast(marginPx))

        val pivotX = ((origin.x - targetLeft) / popupWPx).coerceIn(0.05f, 0.95f)
        val pivotY = ((origin.y - targetTop) / popupHPx).coerceIn(0.05f, 0.95f)
        val scaleVal = 0.16f + 0.84f * p

        if (draggingOutHint) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 42.dp)
                    .neuRaised(tokens, cornerRadius = 999.dp, depthScale = 0.7f, customBorder = tokens.accent)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("⬆ Отпустите, чтобы вынести на рабочий стол", color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Column(
            modifier = Modifier
                .offset { IntOffset(targetLeft.roundToInt(), targetTop.roundToInt()) }
                .width(popupWDp)
                .heightIn(max = with(density) { maxAllowedH.toDp() })
                .onGloballyPositioned { cardRootBounds = it.boundsInRoot() }
                .graphicsLayer {
                    transformOrigin = TransformOrigin(pivotX, pivotY)
                    scaleX = scaleVal
                    scaleY = scaleVal
                    alpha = p.coerceIn(0f, 1f)
                }
                .neuRaised(folderTokens, cornerRadius = folderTokens.radiusDp * 1.5f, depthScale = 0.9f, surfaceColor = folderSurf)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showFolderAddRow) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    NeuActionPill("+ Папка", tokens, modifier = Modifier.weight(1f)) {
                        showFolderAddRow = false
                        vm.editingCategoryId.value = null; vm.categoryEditorParentId.value = activeCat.id; vm.showCategoryEditor.value = true
                    }
                    NeuActionPill("+ Блок", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                        showFolderAddRow = false
                        vm.editingBlockId.value = null; vm.blockEditorParentId.value = activeCat.id; vm.prefillBlockCode.value = null; vm.showBlockEditor.value = true
                    }
                    NeuActionPill("+ .py", tokens, modifier = Modifier.weight(1f)) {
                        showFolderAddRow = false
                        vm.editingPythonId.value = null; vm.pythonEditorParentId.value = activeCat.id; vm.showPythonEditor.value = true
                    }
                    NeuActionPill("+ Прил.", tokens, modifier = Modifier.weight(1f)) {
                        showFolderAddRow = false
                        vm.appPickerParentId.value = activeCat.id
                        if (vm.installedApps.value.isEmpty()) vm.loadInstalledAppsAsync()
                        vm.showAppPicker.value = true
                    }
                }
            }

            if (folderItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(16.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Папка пуста", color = tokens.textMuted, fontSize = 13.sp)
                        NeuActionPill("+ Добавить", tokens, isPrimary = true) { showFolderAddRow = true }
                    }
                }
            } else if (isListMode) {
                Box(modifier = Modifier.weight(1f, fill = false).fillMaxWidth()) {
                    DesktopListView(
                        items = folderItems, eff = eff, tokens = tokens, openWindowIds = openWindowIds,
                        isLockedFn = { vm.isItemLocked(it) },
                        onItemClick = { item, orig -> vm.openItem(item.id, orig) },
                        onItemLongClick = { DeviceStatsUtils.vibrate(context, 20); vm.actionSheetItemId.value = it.id }
                    )
                }
            } else {
                val chunkedRows = remember(folderItems, cols) { folderItems.chunked(cols) }
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(gapY)
                ) {
                    chunkedRows.forEach { rowItems ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gapX)) {
                            rowItems.forEach { item ->
                                key(item.id) {
                                    var center by remember { mutableStateOf<Offset?>(null) }
                                    var dragOffset by remember(item.id) { mutableStateOf(Offset.Zero) }
                                    var isDraggingThis by remember(item.id) { mutableStateOf(false) }
                                    var suppressTap by remember(item.id) { mutableStateOf(false) }
                                    val isSwapTarget = hoveredSwapId == item.id

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .zIndex(if (isDraggingThis) 10f else 1f)
                                            .onGloballyPositioned { coords ->
                                                val b = coords.boundsInRoot()
                                                center = b.center
                                                tileRootBounds[item.id] = b
                                            }
                                            .pointerInput(item.id) {
                                                detectTapGestures(onTap = { if (!suppressTap) vm.openItem(item.id, center) })
                                            }
                                            .pointerInput(item.id) {
                                                val slop = viewConfiguration.touchSlop
                                                var totalDrag = 0f
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        suppressTap = true
                                                        totalDrag = 0f
                                                        isDraggingThis = true
                                                        DeviceStatsUtils.vibrate(context, 18)
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragOffset += dragAmount
                                                        totalDrag += dragAmount.getDistance()

                                                        val curPos = (center ?: Offset.Zero) + dragOffset
                                                        val cardB = cardRootBounds
                                                        val isOutside = cardB != null && !cardB.contains(curPos)
                                                        draggingOutHint = isOutside

                                                        if (isOutside) {
                                                            hoveredSwapId = null
                                                        } else {
                                                            val hit = tileRootBounds.entries.firstOrNull { (otherId, rect) ->
                                                                otherId != item.id && rect.contains(curPos)
                                                            }?.key
                                                            if (hit != hoveredSwapId) {
                                                                hoveredSwapId = hit
                                                                if (hit != null) DeviceStatsUtils.vibrate(context, 10)
                                                            }
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        val wasOutside = draggingOutHint
                                                        val swapTarget = hoveredSwapId
                                                        val moved = totalDrag >= slop * 1.2f

                                                        isDraggingThis = false
                                                        dragOffset = Offset.Zero
                                                        draggingOutHint = false
                                                        hoveredSwapId = null
                                                        scope.launch { delay(90L); suppressTap = false }

                                                        when {
                                                            wasOutside -> vm.moveItemToParent(item.id, activeCat.parentId, "Вынесено из папки")
                                                            swapTarget != null -> vm.reorderFolderItems(activeCat.id, item.id, swapTarget)
                                                            !moved -> vm.actionSheetItemId.value = item.id
                                                        }
                                                    },
                                                    onDragCancel = {
                                                        isDraggingThis = false
                                                        dragOffset = Offset.Zero
                                                        draggingOutHint = false
                                                        hoveredSwapId = null
                                                        scope.launch { delay(90L); suppressTap = false }
                                                    }
                                                )
                                            }
                                            .graphicsLayer {
                                                translationX = dragOffset.x
                                                translationY = dragOffset.y
                                                val sc = if (isDraggingThis) 1.12f else if (isSwapTarget) 1.07f else 1f
                                                scaleX = sc
                                                scaleY = sc
                                            }
                                            .then(
                                                if (isSwapTarget) Modifier.border(1.5.dp, tokens.accent, RoundedCornerShape(tokens.radiusDp))
                                                else Modifier
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        DesktopTileContent(
                                            item = run {
                                                val eb = item.badge.ifBlank {
                                                    if (settings.showAppBadges && item.type == "app") (unreadCounts[item.packageName]?.takeIf { it > 0 }?.toString() ?: "") else ""
                                                }
                                                if (eb != item.badge) item.copy(badge = eb) else item
                                            },
                                            iconSize = eff.iconSize.dp,
                                            tokens = folderTokens,
                                            isRunning = openWindowIds.contains(item.id),
                                            isLocked = vm.isItemLocked(item),
                                            isDropTarget = false
                                        )
                                    }
                                }
                            }
                            repeat(cols - rowItems.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (navStack.size > 1) {
                        NeuCircleIconButton(Icons.Rounded.ArrowBack, "Назад", tokens, size = 28.dp) { vm.exitCategory() }
                    }
                    Text(
                        text = tokens.formatText(activeCat.title.ifBlank { "ПАПКА" }),
                        color = tokens.text, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        fontFamily = tokens.fontFamily, letterSpacing = 0.6.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    NeuCircleIconButton(
                        icon = if (showFolderAddRow) Icons.Rounded.Close else Icons.Rounded.Add,
                        contentDescription = "Добавить", tokens = tokens, tint = tokens.accent, size = 28.dp
                    ) { showFolderAddRow = !showFolderAddRow }
                    NeuCircleIconButton(Icons.Rounded.MoreVert, "Настройки папки", tokens, size = 28.dp) {
                        vm.actionSheetItemId.value = activeCat.id
                    }
                }
            }
        }
    }
}
