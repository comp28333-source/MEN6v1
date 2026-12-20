package com.blik.mmenu.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blik.mmenu.model.EffectiveSettings
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.ui.components.NeuActionPill
import com.blik.mmenu.ui.components.NeuCircleIconButton
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.neuInset
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.util.DeviceStatsUtils
import com.blik.mmenu.viewmodel.MenuViewModel
import kotlin.math.ceil
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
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
    isClosing: Boolean
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val activeCat = remember(navStack, allItems) {
        navStack.lastOrNull()?.let { id -> allItems.find { it.id == id && it.type == "category" } }
    } ?: return

    val folderItems = remember(allItems, activeCat.id) {
        allItems.filter { it.visible && it.parentId == activeCat.id && it.type != "widget" }
    }

    var showFolderAddRow by remember(activeCat.id) { mutableStateOf(false) }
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

    val folderSurfAlpha = settings.folderOpacity.coerceIn(0, 100) / 100f
    val folderSurf = tokens.surface.copy(alpha = folderSurfAlpha)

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

        // Позиционируем окно папки прямо возле точки нажатия, не выходя за границы экрана
        val origin = originInRoot ?: Offset(screenW / 2f, screenH / 2f)
        val targetLeft = (origin.x - popupWPx / 2f).coerceIn(marginPx, (screenW - popupWPx - marginPx).coerceAtLeast(marginPx))
        val targetTop = (origin.y - popupHPx * 0.35f).coerceIn(marginPx * 2.5f, (screenH - popupHPx - marginPx * 2.5f).coerceAtLeast(marginPx))

        val pivotX = ((origin.x - targetLeft) / popupWPx).coerceIn(0.05f, 0.95f)
        val pivotY = ((origin.y - targetTop) / popupHPx).coerceIn(0.05f, 0.95f)
        val scaleVal = 0.16f + 0.84f * p

        Column(
            modifier = Modifier
                .offset { IntOffset(targetLeft.roundToInt(), targetTop.roundToInt()) }
                .width(popupWDp)
                .heightIn(max = with(density) { maxAllowedH.toDp() })
                .graphicsLayer {
                    transformOrigin = TransformOrigin(pivotX, pivotY)
                    scaleX = scaleVal
                    scaleY = scaleVal
                    alpha = p.coerceIn(0f, 1f)
                }
                .neuRaised(tokens, cornerRadius = tokens.radiusDp * 1.5f, depthScale = 0.9f, surfaceColor = folderSurf)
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
                        vm.editingCategoryId.value = null
                        vm.categoryEditorParentId.value = activeCat.id
                        vm.showCategoryEditor.value = true
                    }
                    NeuActionPill("+ Блок", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                        showFolderAddRow = false
                        vm.editingBlockId.value = null
                        vm.blockEditorParentId.value = activeCat.id
                        vm.prefillBlockCode.value = null
                        vm.showBlockEditor.value = true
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
                Box(
                    modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Папка пуста", color = tokens.textMuted, fontSize = 13.sp)
                        NeuActionPill("+ Добавить", tokens, isPrimary = true) { showFolderAddRow = true }
                    }
                }
            } else if (isListMode) {
                Box(modifier = Modifier.weight(1f, fill = false).fillMaxWidth()) {
                    DesktopListView(
                        items = folderItems,
                        eff = eff,
                        tokens = tokens,
                        openWindowIds = openWindowIds,
                        isLockedFn = { vm.isItemLocked(it) },
                        onItemClick = { item, orig -> vm.openItem(item.id, orig) },
                        onItemLongClick = {
                            DeviceStatsUtils.vibrate(context, 20)
                            vm.actionSheetItemId.value = it.id
                        }
                    )
                }
            } else {
                // Компактная сетка строго под размер и количество иконок!
                val chunkedRows = remember(folderItems, cols) { folderItems.chunked(cols) }
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(gapY)
                ) {
                    chunkedRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(gapX)
                        ) {
                            rowItems.forEach { item ->
                                var center by remember { mutableStateOf<Offset?>(null) }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .onGloballyPositioned { center = it.boundsInRoot().center }
                                        .combinedClickable(
                                            onClick = { vm.openItem(item.id, center) },
                                            onLongClick = {
                                                DeviceStatsUtils.vibrate(context, 20)
                                                vm.actionSheetItemId.value = item.id
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    DesktopTileContent(
                                        item = item,
                                        iconSize = eff.iconSize.dp,
                                        tokens = tokens,
                                        isRunning = openWindowIds.contains(item.id),
                                        isLocked = vm.isItemLocked(item),
                                        isDropTarget = false
                                    )
                                }
                            }
                            repeat(cols - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Нижний заголовок папки (как на скриншоте)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (navStack.size > 1) {
                        NeuCircleIconButton(Icons.Rounded.ArrowBack, "Назад", tokens, size = 28.dp) {
                            vm.exitCategory()
                        }
                    }
                    Text(
                        text = tokens.formatText(activeCat.title.ifBlank { "ПАПКА" }),
                        color = tokens.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = tokens.fontFamily,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    NeuCircleIconButton(
                        icon = if (showFolderAddRow) Icons.Rounded.Close else Icons.Rounded.Add,
                        contentDescription = "Добавить",
                        tokens = tokens,
                        tint = tokens.accent,
                        size = 28.dp
                    ) { showFolderAddRow = !showFolderAddRow }
                    NeuCircleIconButton(Icons.Rounded.MoreVert, "Настройки папки", tokens, size = 28.dp) {
                        vm.actionSheetItemId.value = activeCat.id
                    }
                }
            }
        }
    }
}
