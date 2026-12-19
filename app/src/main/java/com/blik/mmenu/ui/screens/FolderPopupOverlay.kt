package com.blik.mmenu.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.blik.mmenu.viewmodel.getDescendantIds
import kotlinx.coroutines.launch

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
    val activeCat = remember(navStack, allItems) {
        navStack.lastOrNull()?.let { id -> allItems.find { it.id == id && it.type == "category" } }
    } ?: return

    val folderItems = remember(allItems, activeCat.id) {
        allItems.filter { it.visible && it.parentId == activeCat.id }
    }

    var showFolderAddRow by remember(activeCat.id) { mutableStateOf(false) }
    var cardCenterInRoot by remember { mutableStateOf<Offset?>(null) }

    val animProgress = remember { Animatable(if (settings.folderAnimMs > 0) 0f else 1f) }

    // Анимация раскрытия прямо из нажатой иконки категории
    LaunchedEffect(Unit) {
        if (settings.folderAnimMs > 0) {
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = settings.folderAnimMs.coerceIn(80, 500), easing = FastOutSlowInEasing)
            )
        }
    }

    // Обратная анимация схлопывания обратно в эту же иконку категории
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
    val deltaX = if (originInRoot != null && cardCenterInRoot != null) (originInRoot.x - cardCenterInRoot!!.x) * (1f - p) else 0f
    val deltaY = if (originInRoot != null && cardCenterInRoot != null) (originInRoot.y - cardCenterInRoot!!.y) * (1f - p) else 0f
    val scaleVal = 0.22f + 0.78f * p

    val folderEff = remember(eff, settings.folderCols) {
        val colsOverride = eff.iconCols.takeIf { it != "auto" } ?: settings.folderCols.coerceIn(2, 6).toString()
        eff.copy(iconCols = colsOverride)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f * p))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { vm.closeFolderPopup() }
            ),
        contentAlignment = Alignment.Center
    ) {
        // Всплывающее окно категории (не на весь экран, как на скрине!)
        Column(
            modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 48.dp)
                .widthIn(max = settings.menuWidth.coerceIn(270, 520).dp)
                .fillMaxWidth(0.88f)
                .heightIn(min = 180.dp, max = 460.dp)
                .onGloballyPositioned { coords ->
                    if (cardCenterInRoot == null) {
                        cardCenterInRoot = coords.boundsInRoot().center
                    }
                }
                .graphicsLayer {
                    scaleX = scaleVal
                    scaleY = scaleVal
                    translationX = deltaX
                    translationY = deltaY
                    alpha = p.coerceIn(0f, 1f)
                }
                .neuRaised(tokens, cornerRadius = tokens.radiusDp * 1.55f, depthScale = 0.95f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showFolderAddRow) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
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
                        vm.loadInstalledAppsAsync()
                        vm.showAppPicker.value = true
                    }
                }
            }

            // Содержимое категории (сетка или список)
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .heightIn(max = 330.dp)
            ) {
                if (folderItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuInset(tokens)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("В папке «${activeCat.title}» пока пусто", color = tokens.textMuted, fontSize = 13.sp)
                            NeuActionPill("+ Добавить сюда", tokens, isPrimary = true) {
                                showFolderAddRow = true
                            }
                        }
                    }
                } else if (folderEff.activeStyle == "list") {
                    DesktopListView(
                        items = folderItems,
                        eff = folderEff,
                        tokens = tokens,
                        openWindowIds = openWindowIds,
                        isLockedFn = { vm.isItemLocked(it) },
                        onItemClick = { item, origin -> vm.openItem(item.id, origin) },
                        onItemLongClick = {
                            DeviceStatsUtils.vibrate(context, 20)
                            vm.actionSheetItemId.value = it.id
                        }
                    )
                } else {
                    DesktopGridView(
                        items = folderItems,
                        eff = folderEff,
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
            }

            // Нижний заголовок папки (как «ДЕЖУРСТВО   ⋮» на скриншоте)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (navStack.size > 1) {
                        NeuCircleIconButton(
                            icon = Icons.Rounded.ArrowBack,
                            contentDescription = "Назад",
                            tokens = tokens,
                            size = 30.dp
                        ) { vm.exitCategory() }
                    }
                    Text(
                        text = tokens.formatText(activeCat.title.ifBlank { "КАТЕГОРИЯ" }),
                        color = tokens.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = tokens.fontFamily,
                        letterSpacing = 0.8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NeuCircleIconButton(
                        icon = if (showFolderAddRow) Icons.Rounded.Close else Icons.Rounded.Add,
                        contentDescription = "Добавить в папку",
                        tokens = tokens,
                        tint = tokens.accent,
                        size = 30.dp
                    ) { showFolderAddRow = !showFolderAddRow }

                    NeuCircleIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "Настройки папки",
                        tokens = tokens,
                        size = 30.dp
                    ) { vm.actionSheetItemId.value = activeCat.id }
                }
            }
        }
    }
}
