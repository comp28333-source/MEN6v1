package com.blik.mmenu.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.blik.mmenu.BuildConfig
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.ui.components.NeuActionPill
import com.blik.mmenu.ui.components.WatermarkBlik
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.neuInset
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.util.SystemBarsUtils
import com.blik.mmenu.viewmodel.*
import kotlin.math.roundToInt

@Composable
fun NeuModalDialog(
    title: String,
    tokens: NeuThemeTokens,
    onDismiss: () -> Unit,
    wide: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val curDensity = LocalDensity.current
    val sysFontScale = LocalContext.current.resources.configuration.fontScale
    val dlgDensity = remember(curDensity.density, sysFontScale, tokens.uiScale) {
        Density(curDensity.density, sysFontScale * tokens.uiScale)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalDensity provides dlgDensity) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x94080A0E))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                    .padding(horizontal = 14.dp, vertical = 22.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = if (wide) 640.dp else 480.dp)
                        .fillMaxWidth()
                        .heightIn(max = 760.dp)
                        .neuRaised(tokens, cornerRadius = tokens.radiusDp * 1.4f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = title,
                            color = tokens.text,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            fontFamily = tokens.fontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.75f, depthScale = 0.7f)
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, "Закрыть", tint = tokens.text, modifier = Modifier.size(18.dp))
                        }
                    }
                    content()
                }
            }
        }
    }
}

@Composable
fun NeuSectionLabel(text: String, tokens: NeuThemeTokens, trailing: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = tokens.textMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, fontFamily = tokens.fontFamily)
        if (trailing != null) {
            Text(trailing, color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = tokens.fontFamily)
        }
    }
}

@Composable
fun NeuSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    tokens: NeuThemeTokens,
    stepDecimals: Int = 0,
    onValueChange: (Float) -> Unit
) {
    val valLabel = if (stepDecimals == 0) "${value.roundToInt()}$unit" else String.format("%.${stepDecimals}f$unit", value)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        NeuSectionLabel(label, tokens, valLabel)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = tokens.accent,
                activeTrackColor = tokens.accent,
                inactiveTrackColor = tokens.textMuted.copy(alpha = 0.3f)
            )
        )
    }
}

@Composable
fun NeuCheckRow(
    label: String,
    checked: Boolean,
    tokens: NeuThemeTokens,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (checked) tokens.accent else tokens.inputBg)
                .border(1.5.dp, if (checked) tokens.accent else tokens.textMuted.copy(alpha = 0.45f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) Icon(Icons.Rounded.Check, null, tint = tokens.accentContrast, modifier = Modifier.size(15.dp))
        }
        Text(label, color = tokens.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = tokens.fontFamily)
    }
}

@Composable
fun NeuInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    tokens: NeuThemeTokens,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1
) {
    Box(modifier = modifier.fillMaxWidth().neuInset(tokens).padding(horizontal = 12.dp, vertical = 10.dp)) {
        if (value.isEmpty()) {
            Text(placeholder, color = tokens.textMuted.copy(alpha = 0.7f), fontSize = 13.sp, fontFamily = tokens.fontFamily)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            textStyle = TextStyle(color = tokens.text, fontSize = 14.sp, fontFamily = tokens.fontFamily),
            cursorBrush = SolidColor(tokens.accent),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun NeuChoiceChip(
    label: String,
    selected: Boolean,
    tokens: NeuThemeTokens,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.8f, depthScale = 0.65f, customBorder = if (selected) tokens.accent else null)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
    ) {
        leading?.invoke()
        Text(
            text = label,
            color = if (selected) tokens.accent else tokens.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = tokens.fontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SettingsModal(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    allItems: List<MenuItem>,
    storageSizeLabel: String,
    pickedDrawerIconUrl: String?,
    onClearPickedDrawerIcon: () -> Unit,
    onPickWallpaper: () -> Unit,
    onPickVideoWallpaper: () -> Unit,
    onPickDrawerIconPhoto: () -> Unit,
    onCropDrawerIcon: (String) -> Unit = {},
    onOpenExportFull: () -> Unit
) {
    val activeTab by vm.settingsTab.collectAsState()
    val activeCat = vm.getActiveCategory()

    LaunchedEffect(pickedDrawerIconUrl) {
        if (!pickedDrawerIconUrl.isNullOrBlank()) {
            vm.updateDrawerIconEverywhere(pickedDrawerIconUrl)
            onClearPickedDrawerIcon()
        }
    }

    val row1 = listOf(0 to "⚙ Система", 1 to "🖥 Стол", 2 to "🪟 Меню", 3 to "🎨 Темы")
    val row2 = listOf(4 to "🖼 Обои", 5 to "📊 Статус", 6 to "📌 Док", 7 to "📁 Пункты")

    NeuModalDialog(title = "НАСТРОЙКИ v${BuildConfig.VERSION_NAME}", tokens = tokens, onDismiss = { vm.showSettingsModal.value = false }) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row1.forEach { (idx, lbl) ->
                    SettingsTabPill(lbl, activeTab == idx, tokens, Modifier.weight(1f)) { vm.settingsTab.value = idx }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row2.forEach { (idx, lbl) ->
                    SettingsTabPill(lbl, activeTab == idx, tokens, Modifier.weight(1f)) { vm.settingsTab.value = idx }
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(tokens.borderColor))

        when (activeTab) {
            0 -> SystemSettingsTab(vm, settings, tokens, allItems, storageSizeLabel, onOpenExportFull)
            1 -> DesktopGridSettingsTab(vm, settings, tokens, activeCat)
            2 -> StartMenuSettingsTab(vm, settings, tokens)
            3 -> ThemesAndStyleSettingsTab(vm, settings, tokens)
            4 -> WallpapersSettingsTab(vm, settings, tokens, onPickWallpaper, onPickVideoWallpaper)
            5 -> StatusBarSettingsTab(vm, settings, tokens)
            6 -> DockSettingsTab(vm, settings, tokens, onPickDrawerIconPhoto, onCropDrawerIcon)
            else -> ManageItemsTab(vm, tokens, allItems)
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(tokens.borderColor))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            WatermarkBlik(tokens = tokens)
            Text("blLauncher v${BuildConfig.VERSION_NAME}", color = tokens.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SettingsTabPill(label: String, active: Boolean, tokens: NeuThemeTokens, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .neuRaised(
                tokens,
                cornerRadius = tokens.radiusDp * 0.75f,
                depthScale = 0.55f,
                surfaceColor = if (active) tokens.accent else tokens.surfaceAlt.copy(alpha = 0.7f),
                customBorder = if (active) tokens.accent else null
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (active) tokens.accentContrast else tokens.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = tokens.fontFamily, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun SystemSettingsTab(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    allItems: List<MenuItem>,
    storageSizeLabel: String,
    onOpenExportFull: () -> Unit
) {
    val context = LocalContext.current
    val isHome = remember(settings.systemLauncherEnabled) { SystemBarsUtils.isDefaultLauncher(context) }
    val hasLauncherPwd by vm.passwordHash.collectAsState()
    val hasVaultPwd by vm.vaultPasswordHash.collectAsState()

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        NeuSectionLabel("ШРИФТ ЛАУНЧЕРА (МЕНЮ, НАСТРОЙКИ, ИКОНКИ)", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NeuSliderRow("РАЗМЕР ШРИФТА СИСТЕМЫ И МЕНЮ", settings.uiFontScale.toFloat(), 80f..180f, "%", tokens) { v ->
                vm.updateSettings { it.copy(uiFontScale = v.roundToInt()) }
            }
            NeuSliderRow("ПОДПИСИ ИКОНОК НА СТОЛЕ", settings.desktopFontSize.toFloat(), 9f..24f, "SP", tokens) { v ->
                vm.updateSettings { it.copy(desktopFontSize = v.roundToInt()) }
            }
        }

        NeuSectionLabel("ЗАЩИТА И ЛАУНЧЕР", tokens)
        NeuActionPill(
            text = if (hasLauncherPwd.isNotBlank()) "🔒 Защита лаунчера (вкл.) ✓" else "🔒 Защита лаунчера (вход в систему)",
            tokens = tokens,
            isPrimary = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            vm.showPasswordModal.value = true
        }
        NeuActionPill(
            text = if (hasVaultPwd.isNotBlank()) "🛡 Защита Личного Сейфа (вкл.) ✓" else "🛡 Защита только для Сейфа (отдельно)",
            tokens = tokens,
            modifier = Modifier.fillMaxWidth()
        ) {
            vm.showVaultSetupModal.value = true
        }
        NeuActionPill(
            text = if (isHome) "🏠 Home Screen: blLauncher ✓" else "🏠 Назначить Home Screen",
            tokens = tokens,
            modifier = Modifier.fillMaxWidth()
        ) { vm.openSystemLauncherSettings() }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NeuActionPill("⚙ Настройки", tokens, modifier = Modifier.weight(1f)) {
                vm.addSpecialShortcut("settings", "НАСТРОЙКИ", "vec:sliders|${settings.accent}", null)
            }
            NeuActionPill("📱 Приложения", tokens, modifier = Modifier.weight(1f)) {
                vm.addSpecialShortcut("drawer", "ПРИЛОЖЕНИЯ", "vec:grid|${settings.accent}", null)
            }
        }
        NeuActionPill("⚡ Добавить мини-виджет ОЗУ (оптимизация) на стол", tokens, modifier = Modifier.fillMaxWidth()) {
            vm.addSpecialShortcut("ram_boost", "ОЗУ ⚡", "", null)
        }

        NeuSectionLabel("ЖЕСТЫ", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NeuCheckRow("Свайп вниз по столу → шторка уведомлений Android", settings.swipeDownNotif, tokens) { v ->
                vm.updateSettings(true) { it.copy(swipeDownNotif = v) }
            }
        }

        NeuSectionLabel("ОРИЕНТАЦИЯ ЭКРАНА", tokens)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NeuChoiceChip("🔄 Авто", settings.screenOrientation == "auto", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(screenOrientation = "auto") } }
            NeuChoiceChip("📱 Портрет", settings.screenOrientation == "portrait", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(screenOrientation = "portrait") } }
            NeuChoiceChip("🖥 Альбом", settings.screenOrientation == "landscape", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(screenOrientation = "landscape") } }
        }

        NeuSectionLabel("КНОПКИ В ПРАВОМ ВЕРХНЕМ УГЛУ", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            NeuCheckRow("🔍 Кнопка «Поиск»", settings.showSearchBtn, tokens) { v -> vm.updateSettings(true) { it.copy(showSearchBtn = v) } }
            NeuCheckRow("🔑 Кнопка «Защита»", settings.showLockBtn, tokens) { v -> vm.updateSettings(true) { it.copy(showLockBtn = v) } }
            NeuCheckRow("🌓 Кнопка «Смена темы»", settings.showThemeBtn, tokens) { v -> vm.updateSettings(true) { it.copy(showThemeBtn = v) } }
            NeuCheckRow("⚙ Кнопка «Настройки»", settings.showSettingsBtn, tokens) { v -> vm.updateSettings(true) { it.copy(showSettingsBtn = v) } }
        }

        NeuSectionLabel("ХРАНИЛИЩЕ, БЭКАП И СБРОС", tokens)
        val catsCount = allItems.count { it.type == "category" }
        val appsCount = allItems.count { it.type == "app" }
        val wgtsCount = allItems.count { it.type == "widget" }
        val blocksCount = allItems.count { it.type == "block" }
        Row(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("SQLite: $storageSizeLabel", color = tokens.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("$catsCount пап. • $blocksCount бл. • $appsCount пр. • $wgtsCount видж.", color = tokens.textMuted, fontSize = 11.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NeuActionPill("Экспорт JSON", tokens, modifier = Modifier.weight(1f), onClick = onOpenExportFull)
            NeuActionPill("Импорт", tokens, modifier = Modifier.weight(1f)) { vm.showImportModal.value = true }
            NeuActionPill("Сброс вида", tokens, isDanger = true, modifier = Modifier.weight(1f)) {
                vm.updateSettings(true) { cur ->
                    MenuSettings(
                        pinnedIds = cur.pinnedIds, lockMode = cur.lockMode, autoLockMode = cur.autoLockMode,
                        biometricEnabled = cur.biometricEnabled, flagSecure = false, systemLauncherEnabled = cur.systemLauncherEnabled
                    )
                }
                vm.showToast("Оформление сброшено")
            }
        }
    }
}

@Composable
internal fun DesktopGridSettingsTab(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    activeCat: MenuItem?
) {
    val curPage by vm.currentDesktopPage.collectAsState()
    val safeCurPage = curPage.coerceIn(0, (settings.desktopPageCount - 1).coerceAtLeast(0))

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (activeCat != null) {
            Row(
                modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Папка: ${activeCat.title}", color = tokens.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                NeuActionPill("✎ Настроить вид", tokens) {
                    vm.editingCategoryId.value = activeCat.id
                    vm.categoryEditorParentId.value = activeCat.parentId
                    vm.showCategoryEditor.value = true
                }
            }
        }

        NeuSectionLabel("ЭКРАНЫ РАБОЧЕГО СТОЛА (ОСНОВНОЙ: №${settings.homePageIndex + 1})", tokens, "${settings.desktopPageCount} шт.")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            NeuActionPill("➕ Экран слева", tokens, modifier = Modifier.weight(1f)) { vm.insertDesktopPageAt(0) }
            NeuActionPill("➕ Экран справа", tokens, modifier = Modifier.weight(1f)) { vm.insertDesktopPageAt(settings.desktopPageCount) }
        }
        if (settings.desktopPageCount > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("🏠 Экран №${safeCurPage + 1} основным", tokens, modifier = Modifier.weight(1f)) {
                    vm.setHomeDesktopPage(safeCurPage)
                }
                if (safeCurPage > 0) {
                    NeuActionPill("◀", tokens) { vm.swapDesktopPages(safeCurPage, safeCurPage - 1) }
                }
                if (safeCurPage < settings.desktopPageCount - 1) {
                    NeuActionPill("▶", tokens) { vm.swapDesktopPages(safeCurPage, safeCurPage + 1) }
                }
            }
        }

        NeuSectionLabel("СТИЛЬ ГЛАВНОГО РАБОЧЕГО СТОЛА", tokens)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NeuChoiceChip("❖ Свободно", settings.menuStyle == "free", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(menuStyle = "free") } }
            NeuChoiceChip("⊞ Сетка", settings.menuStyle == "icons", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(menuStyle = "icons") } }
            NeuChoiceChip("☰ Список", settings.menuStyle == "list", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(menuStyle = "list") } }
        }

        NeuSectionLabel("СЕТКА И ИКОНКИ РАБОЧЕГО СТОЛА", tokens)
        NeuCheckRow("ПРИВЯЗКА К СЕТКЕ ПРИ ПЕРЕТАСКИВАНИИ", settings.snapToGrid, tokens) { v -> vm.updateSettings(true) { it.copy(snapToGrid = v) } }
        NeuSliderRow("СТОЛБЦЫ РАБОЧЕГО СТОЛА", settings.desktopCols.toFloat(), 2f..12f, "", tokens) { v -> vm.updateSettings { it.copy(desktopCols = v.roundToInt()) } }
        NeuSliderRow("СТРОКИ РАБОЧЕГО СТОЛА", settings.desktopRows.toFloat(), 3f..16f, "", tokens) { v -> vm.updateSettings { it.copy(desktopRows = v.roundToInt()) } }
        NeuSliderRow("РАЗМЕР ИКОНОК", settings.iconSize.toFloat(), 40f..96f, "DP", tokens) { v -> vm.updateSettings { it.copy(iconSize = v.roundToInt()) } }
        NeuSliderRow("ОТСТУП ПО ГОРИЗОНТАЛИ", settings.iconGapX.toFloat(), 2f..32f, "DP", tokens) { v -> vm.updateSettings { it.copy(iconGapX = v.roundToInt()) } }
        NeuSliderRow("ОТСТУП ПО ВЕРТИКАЛИ", settings.iconGapY.toFloat(), 4f..36f, "DP", tokens) { v -> vm.updateSettings { it.copy(iconGapY = v.roundToInt()) } }
        NeuCheckRow("ПОКАЗЫВАТЬ ИКОНКИ В РЕЖИМЕ «СПИСОК»", settings.showIconsInList, tokens) { v -> vm.updateSettings(true) { it.copy(showIconsInList = v) } }

        NeuSectionLabel("КАТЕГОРИИ / ПАПКИ (ОБЩИЕ НАСТРОЙКИ ПО УМОЛЧАНИЮ)", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeuChoiceChip("⊞ Сетка", settings.categoryStyle != "list", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(categoryStyle = "icons") } }
                NeuChoiceChip("☰ Список", settings.categoryStyle == "list", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(categoryStyle = "list") } }
            }
            NeuSliderRow("КОЛОНОК В ОКНЕ ПАПКИ", settings.folderCols.toFloat(), 2f..6f, "", tokens) { v -> vm.updateSettings { it.copy(folderCols = v.roundToInt()) } }
            NeuSliderRow("РАЗМЕР ИКОНОК В ПАПКАХ", settings.categoryIconSize.toFloat(), 36f..96f, "DP", tokens) { v -> vm.updateSettings { it.copy(categoryIconSize = v.roundToInt()) } }
            NeuSliderRow("РАЗМЕР ШРИФТА В ПАПКАХ", settings.categoryFontSize.toFloat(), 8f..22f, "SP", tokens) { v -> vm.updateSettings { it.copy(categoryFontSize = v.roundToInt()) } }
            NeuSliderRow("ОТСТУП В ПАПКАХ (ГОРИЗ.)", settings.categoryIconGapX.toFloat(), 2f..32f, "DP", tokens) { v -> vm.updateSettings { it.copy(categoryIconGapX = v.roundToInt()) } }
            NeuSliderRow("ОТСТУП В ПАПКАХ (ВЕРТ.)", settings.categoryIconGapY.toFloat(), 4f..36f, "DP", tokens) { v -> vm.updateSettings { it.copy(categoryIconGapY = v.roundToInt()) } }
            NeuSliderRow("АНИМАЦИЯ ПАПКИ (0 = ВЫКЛ)", settings.folderAnimMs.toFloat(), 0f..450f, " МС", tokens) { v -> vm.updateSettings { it.copy(folderAnimMs = v.roundToInt()) } }
            NeuCheckRow("Иконки в списке внутри папок", settings.categoryShowIconsInList, tokens) { v -> vm.updateSettings(true) { it.copy(categoryShowIconsInList = v) } }
            NeuSectionLabel("ТЕМА ВСЕХ ПАПОК ПО УМОЛЧАНИЮ", tokens)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                NeuChoiceChip("Как система", settings.categoryTheme == "inherit", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(categoryTheme = "inherit") } }
                NeuChoiceChip("Тёмная", settings.categoryTheme == "flat_dark", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(categoryTheme = "flat_dark") } }
                NeuChoiceChip("Светлая", settings.categoryTheme == "flat_light", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(categoryTheme = "flat_light") } }
            }
        }

        NeuSectionLabel("МЕНЮ ВСЕХ ПРИЛОЖЕНИЙ (APP DRAWER)", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NeuCheckRow("СВАЙП СНИЗУ ВВЕРХ ДЛЯ ОТКРЫТИЯ", settings.appDrawerSwipeUp, tokens) { v -> vm.updateSettings(true) { it.copy(appDrawerSwipeUp = v) } }
            NeuCheckRow("АВТОДОБАВЛЕНИЕ НОВЫХ ПРИЛОЖЕНИЙ НА СТОЛ", settings.autoAddNewApps, tokens) { v -> vm.updateSettings(true) { it.copy(autoAddNewApps = v) } }
            NeuSliderRow("КОЛОНОК В МЕНЮ ПРИЛОЖЕНИЙ", settings.appDrawerCols.toFloat(), 3f..7f, "", tokens) { v -> vm.updateSettings { it.copy(appDrawerCols = v.roundToInt()) } }
            NeuSliderRow("РАЗМЕР ИКОНОК ПРИЛОЖЕНИЙ", settings.appDrawerIconSize.toFloat(), 40f..84f, "DP", tokens) { v -> vm.updateSettings { it.copy(appDrawerIconSize = v.roundToInt()) } }
        }
    }
}
