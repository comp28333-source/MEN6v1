package com.blik.mmenu.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.blik.mmenu.BuildConfig
import com.blik.mmenu.model.AppPresets
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.ui.components.MenuItemIconBox
import com.blik.mmenu.ui.components.NeuActionPill
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.hslToRgb
import com.blik.mmenu.ui.theme.neuInset
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.ui.theme.parseHexColor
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
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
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

@Composable
fun NeuSectionLabel(text: String, tokens: NeuThemeTokens, trailing: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = tokens.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp, fontFamily = tokens.fontFamily)
        if (trailing != null) {
            Text(trailing, color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = tokens.fontFamily)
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
        Text(label, color = tokens.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = tokens.fontFamily)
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
            fontSize = 12.sp,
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
    onPickHtml3dFile: () -> Unit,
    pickedHtml3dCode: String?,
    onClearPickedHtml3d: () -> Unit,
    onPickDrawerIconPhoto: () -> Unit,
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

    NeuModalDialog(title = "НАСТРОЙКИ v${BuildConfig.VERSION_NAME}", tokens = tokens, onDismiss = { vm.showSettingsModal.value = false }) {
        Row(modifier = Modifier.fillMaxWidth().border(1.dp, tokens.borderColor)) {
            listOf("Общие", "Статус", "Док", "Пункты").forEachIndexed { idx, label ->
                val active = activeTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (active) tokens.surfaceAlt.copy(alpha = 0.6f) else Color.Transparent)
                        .clickable { vm.settingsTab.value = idx }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (active) tokens.text else tokens.textMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = tokens.fontFamily, maxLines = 1)
                    if (active) Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(tokens.accent))
                }
            }
        }

        when (activeTab) {
            0 -> GeneralSettingsTab(
                vm = vm, settings = settings, tokens = tokens, activeCat = activeCat,
                allItems = allItems, storageSizeLabel = storageSizeLabel,
                onPickWallpaper = onPickWallpaper, onPickVideoWallpaper = onPickVideoWallpaper, onPickHtml3dFile = onPickHtml3dFile, pickedHtml3dCode = pickedHtml3dCode, onClearPickedHtml3d = onClearPickedHtml3d, onOpenExportFull = onOpenExportFull
            )
            1 -> StatusBarSettingsTab(vm = vm, settings = settings, tokens = tokens)
            2 -> DockSettingsTab(vm = vm, settings = settings, tokens = tokens, onPickDrawerIconPhoto = onPickDrawerIconPhoto)
            else -> ManageItemsTab(vm = vm, tokens = tokens, allItems = allItems)
        }
    }
}

@Composable
private fun GeneralSettingsTab(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    activeCat: MenuItem?,
    allItems: List<MenuItem>,
    storageSizeLabel: String,
    onPickWallpaper: () -> Unit,
    onPickVideoWallpaper: () -> Unit,
    onPickHtml3dFile: () -> Unit,
    pickedHtml3dCode: String?,
    onClearPickedHtml3d: () -> Unit,
    onOpenExportFull: () -> Unit
) {
    val context = LocalContext.current
    val isHome = remember(settings.systemLauncherEnabled) { SystemBarsUtils.isDefaultLauncher(context) }
    val accentSwatches = remember {
        listOf("#007aff", "#00b4d8", "#10b981", "#a855f7", "#f43f5e", "#d97706", "#eab308", "#ec4899")
    }
    var accentHexInput by remember(settings.accent) { mutableStateOf(settings.accent.uppercase()) }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        if (activeCat != null) {
            Row(
                modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Папка: ${activeCat.title}", color = tokens.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                NeuActionPill("✎ Настроить вид", tokens) {
                    vm.editingCategoryId.value = activeCat.id
                    vm.categoryEditorParentId.value = activeCat.parentId
                    vm.showCategoryEditor.value = true
                }
            }
        }

        NeuSectionLabel("ЖЕСТЫ РАБОЧЕГО СТОЛА (v${BuildConfig.VERSION_NAME})", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NeuCheckRow("Свайп вниз по столу → шторка уведомлений Android", settings.swipeDownNotif, tokens) { v ->
                vm.updateSettings(true) { it.copy(swipeDownNotif = v) }
            }
        }

        NeuSectionLabel("ЗАЩИТА И СИСТЕМНЫЙ ЛАУНЧЕР", tokens)
        NeuActionPill("🔒 Пароль / PIN / Биометрия", tokens, isPrimary = true, modifier = Modifier.fillMaxWidth()) {
            vm.showPasswordModal.value = true
        }
        NeuActionPill(
            text = if (isHome) "🏠 Home Screen: blLauncher ✓" else "🏠 Назначить Home Screen",
            tokens = tokens,
            modifier = Modifier.fillMaxWidth()
        ) { vm.openSystemLauncherSettings() }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NeuActionPill("⚙ Ярлык Настроек на стол", tokens, modifier = Modifier.weight(1f)) {
                vm.addSpecialShortcut("settings", "НАСТРОЙКИ", "vec:sliders|${settings.accent}", null)
            }
            NeuActionPill("📱 Ярлык Приложений", tokens, modifier = Modifier.weight(1f)) {
                vm.addSpecialShortcut("drawer", "ПРИЛОЖЕНИЯ", "vec:grid|${settings.accent}", null)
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

        NeuSectionLabel("СТИЛЬ ГЛАВНОГО РАБОЧЕГО СТОЛА", tokens)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NeuChoiceChip("❖ Свободно", settings.menuStyle == "free", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(menuStyle = "free") } }
            NeuChoiceChip("⊞ Сетка", settings.menuStyle == "icons", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(menuStyle = "icons") } }
            NeuChoiceChip("☰ Список", settings.menuStyle == "list", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(menuStyle = "list") } }
        }

        NeuSectionLabel("СТИЛЬ ВНУТРИ ПАПОК (ПО УМОЛЧАНИЮ)", tokens)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NeuChoiceChip("⊞ Сетка", settings.categoryStyle != "list", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(categoryStyle = "icons") } }
            NeuChoiceChip("☰ Список", settings.categoryStyle == "list", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(categoryStyle = "list") } }
        }

        NeuSectionLabel("ЭКРАНЫ РАБОЧЕГО СТОЛА (ОСНОВНОЙ: №${settings.homePageIndex + 1})", tokens, "${settings.desktopPageCount} шт.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NeuActionPill("➕ Добавить экран", tokens, modifier = Modifier.weight(1f)) { vm.addDesktopPage() }
            if (settings.desktopPageCount > 1) {
                NeuActionPill("🏠 Текущий основным", tokens, modifier = Modifier.weight(1f)) {
                    vm.setHomeDesktopPage(vm.currentDesktopPage.value)
                }
            }
        }

        NeuCheckRow("ПРИВЯЗКА К СЕТКЕ ПРИ ПЕРЕТАСКИВАНИИ", settings.snapToGrid, tokens) { v -> vm.updateSettings(true) { it.copy(snapToGrid = v) } }
        NeuSliderRow("СТОЛБЦЫ РАБОЧЕГО СТОЛА", settings.desktopCols.toFloat(), 2f..12f, "", tokens) { v -> vm.updateSettings { it.copy(desktopCols = v.roundToInt()) } }
        NeuSliderRow("СТРОКИ РАБОЧЕГО СТОЛА", settings.desktopRows.toFloat(), 3f..16f, "", tokens) { v -> vm.updateSettings { it.copy(desktopRows = v.roundToInt()) } }
        NeuSliderRow("КОЛОНОК В ОКНЕ ПАПКИ", settings.folderCols.toFloat(), 2f..6f, "", tokens) { v -> vm.updateSettings { it.copy(folderCols = v.roundToInt()) } }
        NeuSliderRow("АНИМАЦИЯ ПАПКИ (0 = ВЫКЛ)", settings.folderAnimMs.toFloat(), 0f..450f, " МС", tokens) { v -> vm.updateSettings { it.copy(folderAnimMs = v.roundToInt()) } }
        NeuSliderRow("РАЗМЕР ИКОНОК", settings.iconSize.toFloat(), 40f..96f, "DP", tokens) { v -> vm.updateSettings { it.copy(iconSize = v.roundToInt()) } }
        NeuSliderRow("ОТСТУП ПО ГОРИЗОНТАЛИ", settings.iconGapX.toFloat(), 2f..32f, "DP", tokens) { v -> vm.updateSettings { it.copy(iconGapX = v.roundToInt()) } }
        NeuSliderRow("ОТСТУП ПО ВЕРТИКАЛИ", settings.iconGapY.toFloat(), 4f..36f, "DP", tokens) { v -> vm.updateSettings { it.copy(iconGapY = v.roundToInt()) } }
        NeuCheckRow("ПОКАЗЫВАТЬ ИКОНКИ В РЕЖИМЕ «СПИСОК»", settings.showIconsInList, tokens) { v -> vm.updateSettings(true) { it.copy(showIconsInList = v) } }

        NeuSectionLabel("ТЕМА ОФОРМЛЕНИЯ И КАСТОМНЫЕ ЦВЕТА", tokens)
        val themeEntries = remember { AppPresets.THEMES.entries.toList() }
        themeEntries.chunked(2).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { (key, pal) ->
                    val dotSurf = parseHexColor(pal.surfaceHex)
                    val dotAcc = parseHexColor(pal.defaultAccent)
                    NeuChoiceChip(
                        label = pal.name,
                        selected = !settings.customThemeColors && settings.theme == key,
                        tokens = tokens,
                        modifier = Modifier.weight(1f),
                        leading = {
                            Box(modifier = Modifier.size(15.dp).clip(CircleShape).background(Brush.linearGradient(listOf(dotSurf, dotAcc))).border(1.dp, Color.Gray.copy(alpha = 0.5f), CircleShape))
                        }
                    ) { vm.updateSettings(true) { it.copy(theme = key, customThemeColors = false) } }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        NeuCheckRow("СВОИ ЦВЕТА ТЕМЫ (ФОН, ПАНЕЛИ, ТЕКСТ)", settings.customThemeColors, tokens) { v ->
            val pal = AppPresets.THEMES[settings.theme] ?: AppPresets.THEMES["dark"]!!
            vm.updateSettings(true) {
                it.copy(
                    customThemeColors = v,
                    customBgColor = it.customBgColor.ifBlank { pal.bgHex },
                    customSurfaceColor = it.customSurfaceColor.ifBlank { pal.surfaceHex },
                    customSurfaceAltColor = it.customSurfaceAltColor.ifBlank { pal.surfaceAltHex },
                    customTextColor = it.customTextColor.ifBlank { pal.textHex },
                    customTextMutedColor = it.customTextMutedColor.ifBlank { pal.textMutedHex }
                )
            }
        }
        if (settings.customThemeColors) {
            Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NeuSectionLabel("Фон (HEX)", tokens)
                NeuInputField(settings.customBgColor, { v -> vm.updateSettings { it.copy(customBgColor = v) } }, "#181C23", tokens)
                NeuSectionLabel("Плитки и панели (HEX)", tokens)
                NeuInputField(settings.customSurfaceColor, { v -> vm.updateSettings { it.copy(customSurfaceColor = v) } }, "#202630", tokens)
                NeuSectionLabel("Основной текст (HEX)", tokens)
                NeuInputField(settings.customTextColor, { v -> vm.updateSettings { it.copy(customTextColor = v) } }, "#EEF2F7", tokens)
                NeuSectionLabel("Вторичный текст (HEX)", tokens)
                NeuInputField(settings.customTextMutedColor, { v -> vm.updateSettings { it.copy(customTextMutedColor = v) } }, "#8D99AB", tokens)
            }
        }

        NeuSectionLabel("ОБОИ И ПРОЗРАЧНОСТЬ (0% = 100% ПРОЗРАЧНО)", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppPresets.WALLPAPERS.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { wp ->
                        NeuChoiceChip(
                            label = wp.name,
                            selected = settings.wallpaper == wp.key,
                            tokens = tokens,
                            modifier = Modifier.weight(1f),
                            leading = {
                                Box(modifier = Modifier.size(13.dp).clip(CircleShape).background(if (wp.colors.isEmpty()) Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)) else Brush.linearGradient(wp.colors)).border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape))
                            }
                        ) { vm.updateSettings(true) { it.copy(wallpaper = wp.key) } }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("🖼 Фото-обои", tokens, modifier = Modifier.weight(1f), onClick = onPickWallpaper)
                NeuActionPill("🎬 Видео (MP4)", tokens, isPrimary = settings.wallpaper == "video", modifier = Modifier.weight(1f), onClick = onPickVideoWallpaper)
            }
            NeuActionPill("🧊 Интерактивные 3D HTML обои", tokens, isPrimary = settings.wallpaper == "html3d", modifier = Modifier.fillMaxWidth()) {
                vm.updateSettings(true) { it.copy(wallpaper = "html3d") }
            }
            if (settings.wallpaper == "html3d") {
                var showHtml3dEditor by remember { mutableStateOf(false) }
                var html3dDraft by remember(settings.wallpaperHtml3dCode) { mutableStateOf(settings.wallpaperHtml3dCode) }
                LaunchedEffect(pickedHtml3dCode) {
                    if (!pickedHtml3dCode.isNullOrBlank()) {
                        html3dDraft = pickedHtml3dCode
                        vm.updateSettings(true) { it.copy(wallpaper = "html3d", wallpaperHtml3dPreset = "custom", wallpaperHtml3dCode = pickedHtml3dCode) }
                        onClearPickedHtml3d()
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    AppPresets.HTML3D_PRESETS.forEach { (k, lbl, _) ->
                        NeuChoiceChip(lbl, settings.wallpaperHtml3dPreset == k, tokens, Modifier.weight(1f)) {
                            vm.updateSettings(true) { it.copy(wallpaper = "html3d", wallpaperHtml3dPreset = k) }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    NeuChoiceChip("Свой HTML", settings.wallpaperHtml3dPreset == "custom", tokens, Modifier.weight(1f)) {
                        showHtml3dEditor = true
                    }
                    NeuActionPill("📁 .html", tokens, onClick = onPickHtml3dFile)
                }
                NeuCheckRow("Интерактивная реакция 3D-обоев на касания", settings.wallpaperInteractive3d, tokens) { v ->
                    vm.updateSettings(true) { it.copy(wallpaperInteractive3d = v) }
                }
                if (showHtml3dEditor) {
                    NeuModalDialog("КОД 3D HTML ОБОЕВ", tokens, wide = true, onDismiss = { showHtml3dEditor = false }) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 280.dp).neuInset(tokens).padding(10.dp)) {
                                BasicTextField(
                                    value = html3dDraft,
                                    onValueChange = { html3dDraft = it },
                                    textStyle = TextStyle(color = tokens.text, fontSize = 12.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                                    cursorBrush = SolidColor(tokens.accent),
                                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                NeuActionPill("ПРИМЕНИТЬ", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                                    vm.updateSettings(true) { it.copy(wallpaper = "html3d", wallpaperHtml3dPreset = "custom", wallpaperHtml3dCode = html3dDraft) }
                                    showHtml3dEditor = false
                                }
                                NeuActionPill("ОТМЕНА", tokens, modifier = Modifier.weight(1f)) { showHtml3dEditor = false }
                            }
                        }
                    }
                }
            }
            NeuSliderRow("НЕПРОЗРАЧНОСТЬ ИКОНОК И ПАНЕЛЕЙ", settings.glassOpacity.toFloat(), 0f..100f, "%", tokens) { v -> vm.updateSettings { it.copy(glassOpacity = v.roundToInt()) } }
            NeuSliderRow("НЕПРОЗРАЧНОСТЬ ОКОН ПАПОК", settings.folderOpacity.toFloat(), 0f..100f, "%", tokens) { v -> vm.updateSettings { it.copy(folderOpacity = v.roundToInt()) } }
            NeuSliderRow("ЗАТЕМНЕНИЕ ОБОЕВ", settings.wallpaperDim.toFloat(), 0f..75f, "%", tokens) { v -> vm.updateSettings { it.copy(wallpaperDim = v.roundToInt()) } }
        }

        NeuSectionLabel("НЕОНОВАЯ ПОДСВЕТКА ТЕНИ", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppPresets.NEON_PRESETS.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { np ->
                        val dotCol = when {
                            np.rgb != null -> Color(np.rgb.first, np.rgb.second, np.rgb.third)
                            np.key == "custom" -> { val (r, g, b) = hslToRgb(settings.neonHue, 100, 52); Color(r, g, b) }
                            else -> Color.Transparent
                        }
                        NeuChoiceChip(np.name, settings.neonPreset == np.key, tokens, Modifier.weight(1f), leading = {
                            Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(dotCol).border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape))
                        }) {
                            vm.updateSettings(true) { it.copy(neonPreset = np.key, neonHue = if (np.key != "none" && np.key != "custom") np.hue else it.neonHue) }
                        }
                    }
                }
            }
            val (hr, hg, hb) = hslToRgb(settings.neonHue, 100, 52)
            NeuSectionLabel("ОТТЕНОК НЕОНА", tokens, "${settings.neonHue}°")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(Color(hr, hg, hb)).border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape))
                Slider(value = settings.neonHue.toFloat(), onValueChange = { v -> vm.updateSettings { it.copy(neonHue = v.roundToInt(), neonPreset = "custom") } }, valueRange = 0f..360f, colors = SliderDefaults.colors(thumbColor = Color(hr, hg, hb), activeTrackColor = Color(hr, hg, hb)), modifier = Modifier.weight(1f))
            }
            NeuSliderRow("ЯРКОСТЬ НЕОНА", settings.neonStrength.toFloat(), 20f..160f, "%", tokens) { v ->
                vm.updateSettings { it.copy(neonStrength = v.roundToInt(), neonPreset = if (it.neonPreset == "none") "custom" else it.neonPreset) }
            }
        }

        NeuSectionLabel("АКЦЕНТНЫЙ ЦВЕТ", tokens, settings.accent.uppercase())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            accentSwatches.forEach { hex ->
                Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(parseHexColor(hex)).border(2.dp, if (settings.accent.equals(hex, true)) Color.White else Color.Transparent, CircleShape).clickable {
                    accentHexInput = hex.uppercase(); vm.updateSettings(true) { it.copy(accent = hex) }
                })
            }
        }
        NeuInputField(accentHexInput, { v -> accentHexInput = v; if (v.matches(Regex("^#[0-9a-fA-F]{6}$"))) vm.updateSettings(true) { it.copy(accent = v.lowercase()) } }, "#007AFF", tokens)

        NeuSliderRow("СКРУГЛИТЬ УГЛЫ", settings.radius.toFloat(), 0f..28f, "DP", tokens) { v -> vm.updateSettings { it.copy(radius = v.roundToInt()) } }
        NeuSliderRow("ГЛУБИНА 3D ТЕНИ", settings.shadowDepth.toFloat(), 0f..14f, "DP", tokens) { v -> vm.updateSettings { it.copy(shadowDepth = v.roundToInt()) } }
        NeuSliderRow("ИНТЕНСИВНОСТЬ ТЕНИ", settings.shadowIntensity.toFloat(), 0f..150f, "%", tokens) { v -> vm.updateSettings { it.copy(shadowIntensity = v.roundToInt()) } }

        NeuSectionLabel("ШРИФТ", tokens)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("system" to "System", "roboto" to "Roboto", "serif" to "Serif", "monospace" to "Mono").forEach { (k, lbl) ->
                NeuChoiceChip(lbl, settings.fontFamily == k, tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(fontFamily = k) } }
            }
        }
        NeuSliderRow("РАЗМЕР ТЕКСТА", settings.fontSize.toFloat(), 12f..26f, "SP", tokens) { v -> vm.updateSettings { it.copy(fontSize = v.roundToInt()) } }
        NeuSliderRow("ИНТЕРВАЛ БУКВ", settings.letterSpacing, 0f..4f, "SP", tokens, stepDecimals = 1) { v -> vm.updateSettings { it.copy(letterSpacing = (v * 2f).roundToInt() / 2f) } }
        NeuSliderRow("ВЫСОТА ПУНКТОВ (СПИСОК)", settings.itemPadY.toFloat(), 8f..26f, "DP", tokens) { v -> vm.updateSettings { it.copy(itemPadY = v.roundToInt()) } }

        NeuCheckRow("3D ТЕНЬ ТЕКСТА", settings.textShadow, tokens) { v -> vm.updateSettings(true) { it.copy(textShadow = v) } }
        NeuCheckRow("ЗАГЛАВНЫЕ БУКВЫ (CAPS)", settings.uppercase, tokens) { v -> vm.updateSettings(true) { it.copy(uppercase = v) } }
        NeuCheckRow("РАЗМЫТИЕ ФОНА (BLUR)", settings.backdropBlur, tokens) { v -> vm.updateSettings(true) { it.copy(backdropBlur = v) } }

        NeuSectionLabel("ХРАНИЛИЩЕ, БЭКАП И СБРОС", tokens)
        val catsCount = allItems.count { it.type == "category" }
        val appsCount = allItems.count { it.type == "app" }
        val wgtsCount = allItems.count { it.type == "widget" }
        val blocksCount = allItems.count { it.type == "block" }
        Row(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("SQLite: $storageSizeLabel", color = tokens.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("$catsCount пап. • $blocksCount бл. • $appsCount пр. • $wgtsCount видж.", color = tokens.textMuted, fontSize = 10.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NeuActionPill("Экспорт JSON", tokens, modifier = Modifier.weight(1f), onClick = onOpenExportFull)
            NeuActionPill("Импорт", tokens, modifier = Modifier.weight(1f)) { vm.showImportModal.value = true }
            NeuActionPill("Сброс вида", tokens, isDanger = true, modifier = Modifier.weight(1f)) {
                vm.updateSettings(true) { cur ->
                    MenuSettings(
                        pinnedIds = cur.pinnedIds, lockMode = cur.lockMode, autoLockMode = cur.autoLockMode,
                        biometricEnabled = cur.biometricEnabled, flagSecure = cur.flagSecure, systemLauncherEnabled = cur.systemLauncherEnabled
                    )
                }
                vm.showToast("Оформление сброшено")
            }
        }
    }
}

@Composable
private fun StatusBarSettingsTab(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        NeuSectionLabel("ВЕРХНИЙ СТАТУС-БАР", tokens)
        NeuCheckRow("ПОКАЗЫВАТЬ ВЕРХНИЙ СТАТУС-БАР", settings.showStatusBar, tokens) { v ->
            vm.updateSettings(true) { it.copy(showStatusBar = v) }
        }

        NeuActionPill(
            text = "✨ 100% Прозрачный (без фона и рамки)",
            tokens = tokens,
            isPrimary = settings.statusBarStyle == "transparent" || settings.statusBarOpacity == 0,
            modifier = Modifier.fillMaxWidth()
        ) {
            vm.updateSettings(true) { it.copy(statusBarStyle = "transparent", statusBarOpacity = 0) }
        }

        NeuSectionLabel("СТИЛЬ ОФОРМЛЕНИЯ", tokens)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            NeuChoiceChip("Пилюля", settings.statusBarStyle == "pill", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(statusBarStyle = "pill", statusBarOpacity = if (it.statusBarOpacity == 0) 90 else it.statusBarOpacity) }
            }
            NeuChoiceChip("Полоса", settings.statusBarStyle == "bar", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(statusBarStyle = "bar", statusBarOpacity = if (it.statusBarOpacity == 0) 90 else it.statusBarOpacity) }
            }
            NeuChoiceChip("Прозрач.", settings.statusBarStyle == "transparent", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(statusBarStyle = "transparent", statusBarOpacity = 0) }
            }
        }

        NeuSliderRow("ПРОЗРАЧНОСТЬ ФОНА (0% = БЕЗ ФОНА)", settings.statusBarOpacity.toFloat(), 0f..100f, "%", tokens) { v ->
            val pVal = v.roundToInt()
            vm.updateSettings {
                it.copy(
                    statusBarOpacity = pVal,
                    statusBarStyle = if (pVal == 0) "transparent" else if (it.statusBarStyle == "transparent") "pill" else it.statusBarStyle
                )
            }
        }
        NeuSliderRow("ВЫСОТА СТАТУС-БАРА", settings.statusBarHeightDp.toFloat(), 22f..56f, "DP", tokens) { v ->
            vm.updateSettings { it.copy(statusBarHeightDp = v.roundToInt()) }
        }
        NeuSliderRow("ОТСТУП СВЕРХУ", settings.statusBarPadTopDp.toFloat(), 0f..32f, "DP", tokens) { v ->
            vm.updateSettings { it.copy(statusBarPadTopDp = v.roundToInt()) }
        }
        NeuSliderRow("РАЗМЕР ШРИФТА И ИКОНОК", settings.statusBarFontSize.toFloat(), 9f..16f, "SP", tokens) { v ->
            vm.updateSettings { it.copy(statusBarFontSize = v.roundToInt()) }
        }

        NeuSectionLabel("ЭЛЕМЕНТЫ НА СТАТУС-БАРЕ", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NeuCheckRow("Часы", settings.statusBarShowClock, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowClock = v) } }
            NeuCheckRow("Секунды в часах", settings.statusBarShowSeconds, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowSeconds = v) } }
            NeuCheckRow("Дата", settings.statusBarShowDate, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowDate = v) } }
            NeuCheckRow("Аккумулятор % (мигающая молния ⚡)", settings.statusBarShowBattery, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowBattery = v) } }
            NeuCheckRow("Режим звука (Звук / Вибро / Тишина)", settings.statusBarShowRinger, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowRinger = v) } }
            NeuCheckRow("Wi-Fi статус", settings.statusBarShowWifi, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowWifi = v) } }
            NeuCheckRow("Bluetooth статус", settings.statusBarShowBt, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowBt = v) } }
            NeuCheckRow("Мобильная сеть / Авиарежим", settings.statusBarShowMobile, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowMobile = v) } }
            NeuCheckRow("Скорость интернета (↓ Загрузка / ↑ Выгрузка)", settings.statusBarShowSpeed, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowSpeed = v) } }
            NeuCheckRow("Свободная память (RAM)", settings.statusBarShowRam, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowRam = v) } }
            NeuCheckRow("Температура батареи (°C)", settings.statusBarShowTemp, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowTemp = v) } }
            NeuCheckRow("Размер базы данных", settings.statusBarShowStorage, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowStorage = v) } }
            NeuCheckRow("Счётчик открытых окон ⧉", settings.statusBarShowTasks, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowTasks = v) } }
        }
    }
}

@Composable
private fun DockSettingsTab(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    onPickDrawerIconPhoto: () -> Unit
) {
    var showDrawerSvgPicker by remember { mutableStateOf(false) }
    var drawerIconInput by remember(settings.appDrawerIcon) {
        mutableStateOf(
            if (settings.appDrawerIcon.startsWith("data:image/") || settings.appDrawerIcon.startsWith("file://")) "" else settings.appDrawerIcon
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        NeuSectionLabel("НИЖНИЙ ДОК (ПОЛНАЯ НАСТРОЙКА)", tokens)
        NeuCheckRow("ПОКАЗЫВАТЬ НИЖНИЙ ДОК", settings.showDock, tokens) { v ->
            vm.updateSettings(true) { it.copy(showDock = v) }
        }
        NeuCheckRow("УБРАТЬ КВАДРАТЫ ВОКРУГ ИКОНОК В ДОКЕ", settings.dockNoIconBg, tokens) { v ->
            vm.updateSettings(true) { it.copy(dockNoIconBg = v) }
        }

        NeuActionPill(
            text = "✨ 100% Прозрачный Док (без фона и рамки)",
            tokens = tokens,
            isPrimary = settings.dockStyle == "transparent" || settings.dockOpacity == 0,
            modifier = Modifier.fillMaxWidth()
        ) {
            vm.updateSettings(true) { it.copy(dockStyle = "transparent", dockOpacity = 0, dockNoIconBg = true) }
        }

        NeuSectionLabel("СТИЛЬ КОНТЕЙНЕРА ДОКА", tokens)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            NeuChoiceChip("Пилюля", settings.dockStyle == "pill", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(dockStyle = "pill", dockOpacity = if (it.dockOpacity == 0) 90 else it.dockOpacity) }
            }
            NeuChoiceChip("Полоса", settings.dockStyle == "bar", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(dockStyle = "bar", dockOpacity = if (it.dockOpacity == 0) 90 else it.dockOpacity) }
            }
            NeuChoiceChip("Прозрач.", settings.dockStyle == "transparent", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(dockStyle = "transparent", dockOpacity = 0) }
            }
        }

        NeuSliderRow("ПРОЗРАЧНОСТЬ ДОКА (0% = БЕЗ ФОНА)", settings.dockOpacity.toFloat(), 0f..100f, "%", tokens) { v ->
            val pVal = v.roundToInt()
            vm.updateSettings {
                it.copy(
                    dockOpacity = pVal,
                    dockStyle = if (pVal == 0) "transparent" else if (it.dockStyle == "transparent") "pill" else it.dockStyle
                )
            }
        }
        NeuSliderRow("СТОЛБЦОВ В СЕТКЕ ДОКА", settings.dockCols.toFloat(), 3f..8f, "", tokens) { v ->
            vm.updateSettings { it.copy(dockCols = v.roundToInt()) }
        }
        NeuSliderRow("СТРОК В СЕТКЕ ДОКА", settings.dockRows.toFloat(), 1f..2f, "", tokens) { v ->
            vm.updateSettings { it.copy(dockRows = v.roundToInt()) }
        }
        NeuSliderRow("РАЗМЕР ИКОНОК В ДОКЕ", settings.dockIconSize.toFloat(), 28f..64f, "DP", tokens) { v ->
            vm.updateSettings { it.copy(dockIconSize = v.roundToInt()) }
        }
        NeuSliderRow("ОТСТУП СНИЗУ", settings.dockPadBottomDp.toFloat(), 0f..36f, "DP", tokens) { v ->
            vm.updateSettings { it.copy(dockPadBottomDp = v.roundToInt()) }
        }

        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NeuCheckRow("Показывать подписи под иконками", settings.dockShowLabels, tokens) { v -> vm.updateSettings(true) { it.copy(dockShowLabels = v) } }
            NeuCheckRow("Показывать пустые ячейки «+» для добавления", settings.dockShowEmptyAdd, tokens) { v -> vm.updateSettings(true) { it.copy(dockShowEmptyAdd = v) } }
            NeuCheckRow("Показывать фоновые запущенные блоки", settings.dockShowRunning, tokens) { v -> vm.updateSettings(true) { it.copy(dockShowRunning = v) } }
            NeuCheckRow("Показывать кнопку диспетчера окон ⧉", settings.dockShowTasksBtn, tokens) { v -> vm.updateSettings(true) { it.copy(dockShowTasksBtn = v) } }
        }

        NeuSectionLabel("ЯРЛЫК И МЕНЮ ВСЕХ ПРИЛОЖЕНИЙ (APP DRAWER)", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NeuCheckRow("СВАЙП СНИЗУ ВВЕРХ ДЛЯ ОТКРЫТИЯ", settings.appDrawerSwipeUp, tokens) { v -> vm.updateSettings(true) { it.copy(appDrawerSwipeUp = v) } }
            NeuCheckRow("КНОПКА ПРИЛОЖЕНИЙ (ПЕРЕМЕЩАЕМАЯ В ДОКЕ/НА СТОЛЕ)", settings.appDrawerDockBtn, tokens) { v -> vm.setAppDrawerButtonVisible(v) }
            NeuCheckRow("АВТОДОБАВЛЕНИЕ НОВЫХ ПРИЛОЖЕНИЙ НА СТОЛ", settings.autoAddNewApps, tokens) { v -> vm.updateSettings(true) { it.copy(autoAddNewApps = v) } }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MenuItemIconBox(settings.appDrawerIcon, "drawer", "", 50.dp, tokens, bareIcon = settings.dockNoIconBg)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NeuActionPill("✨ Иконки", tokens, modifier = Modifier.weight(1f)) { showDrawerSvgPicker = true }
                        NeuActionPill("🖼 Фото", tokens, modifier = Modifier.weight(1f), onClick = onPickDrawerIconPhoto)
                        NeuActionPill("Сброс", tokens) {
                            drawerIconInput = ""
                            vm.updateDrawerIconEverywhere("")
                        }
                    }
                    NeuInputField(drawerIconInput, { v ->
                        drawerIconInput = v
                        vm.updateDrawerIconEverywhere(v.trim())
                    }, "URL, <svg> или эмодзи", tokens)
                }
            }
            NeuSliderRow("КОЛОНОК В МЕНЮ ПРИЛОЖЕНИЙ", settings.appDrawerCols.toFloat(), 3f..7f, "", tokens) { v -> vm.updateSettings { it.copy(appDrawerCols = v.roundToInt()) } }
            NeuSliderRow("РАЗМЕР ИКОНОК ПРИЛОЖЕНИЙ", settings.appDrawerIconSize.toFloat(), 40f..84f, "DP", tokens) { v -> vm.updateSettings { it.copy(appDrawerIconSize = v.roundToInt()) } }
        }
    }

    if (showDrawerSvgPicker) {
        IconPickerDialog(tokens = tokens, onDismiss = { showDrawerSvgPicker = false }) { chosenVec ->
            drawerIconInput = chosenVec
            vm.updateDrawerIconEverywhere(chosenVec)
            showDrawerSvgPicker = false
        }
    }
}

@Composable
private fun ManageItemsTab(vm: MenuViewModel, tokens: NeuThemeTokens, allItems: List<MenuItem>) {
    val parentId by vm.manageParentId.collectAsState()
    var filterQuery by remember { mutableStateOf("") }
    val path = remember(parentId, allItems) { vm.getCategoryPath(parentId) }
    val currentItems = remember(allItems, parentId, filterQuery) {
        val q = filterQuery.trim().lowercase()
        allItems.filter { it.parentId == parentId && (q.isEmpty() || it.title.lowercase().contains(q)) }
    }

    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            NeuActionPill("+ Папка", tokens, modifier = Modifier.weight(1f)) {
                vm.editingCategoryId.value = null; vm.categoryEditorParentId.value = parentId; vm.showCategoryEditor.value = true
            }
            NeuActionPill("+ .py", tokens, modifier = Modifier.weight(1f)) {
                vm.editingPythonId.value = null; vm.pythonEditorParentId.value = parentId; vm.showPythonEditor.value = true
            }
            NeuActionPill("+ Блок", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                vm.editingBlockId.value = null; vm.blockEditorParentId.value = parentId; vm.prefillBlockCode.value = null; vm.showBlockEditor.value = true
            }
            NeuActionPill("+ Прил.", tokens, modifier = Modifier.weight(1f)) {
                vm.appPickerParentId.value = parentId; if (vm.installedApps.value.isEmpty()) vm.loadInstalledAppsAsync(); vm.showAppPicker.value = true
            }
            NeuActionPill("+ Виджет", tokens, modifier = Modifier.weight(1f)) {
                vm.loadInstalledWidgetsAsync(); vm.showWidgetPicker.value = true
            }
        }

        NeuInputField(filterQuery, { filterQuery = it }, "🔍 Быстрый фильтр в текущей папке...", tokens)

        Row(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("🏠 Главная", color = if (path.isEmpty()) tokens.text else tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(enabled = path.isNotEmpty()) { vm.manageParentId.value = null })
            path.forEachIndexed { idx, cat ->
                Text("›", color = tokens.textMuted, fontSize = 12.sp)
                val isLast = idx == path.lastIndex
                Text("📁 ${cat.title}", color = if (isLast) tokens.text else tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable(enabled = !isLast) { vm.manageParentId.value = cat.id })
            }
        }

        if (currentItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(22.dp), contentAlignment = Alignment.Center) {
                Text(if (filterQuery.isNotBlank()) "Совпадений не найдено" else "Здесь пока пусто", color = tokens.textMuted, fontSize = 13.sp)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(currentItems, key = { _, it -> it.id }) { idx, item ->
                    val isCat = item.type == "category"
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.weight(1f).neuInset(tokens).clickable {
                                when {
                                    isCat -> { filterQuery = ""; vm.manageParentId.value = item.id }
                                    item.type == "python" -> { vm.editingPythonId.value = item.id; vm.pythonEditorParentId.value = item.parentId; vm.showPythonEditor.value = true }
                                    item.type == "block" -> { vm.editingBlockId.value = item.id; vm.blockEditorParentId.value = item.parentId; vm.prefillBlockCode.value = null; vm.showBlockEditor.value = true }
                                    item.type == "app" || item.type == "drawer" || item.type == "settings" -> { vm.editingAppId.value = item.id; vm.showAppEditor.value = true }
                                    else -> vm.actionSheetItemId.value = item.id
                                }
                            }.padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MenuItemIconBox(item.icon, item.type, item.packageName, 24.dp, tokens)
                            Text((if (item.locked) "🔒 " else "") + item.title.ifBlank { "БЕЗ НАЗВАНИЯ" }, color = tokens.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (isCat) Text("${allItems.count { it.parentId == item.id }}", color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Box(
                            modifier = Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(if (item.visible) tokens.accent else tokens.inputBg).border(1.dp, tokens.borderColor, RoundedCornerShape(6.dp)).clickable { vm.toggleVisibleItem(item.id) },
                            contentAlignment = Alignment.Center
                        ) { if (item.visible) Icon(Icons.Rounded.Check, null, tint = tokens.accentContrast, modifier = Modifier.size(14.dp)) }

                        MiniSquareBtn("⋮", tokens) { vm.actionSheetItemId.value = item.id }
                        MiniSquareBtn("✎", tokens, color = tokens.accent) {
                            when {
                                isCat -> { vm.editingCategoryId.value = item.id; vm.categoryEditorParentId.value = item.parentId; vm.showCategoryEditor.value = true }
                                item.type == "python" -> { vm.editingPythonId.value = item.id; vm.pythonEditorParentId.value = item.parentId; vm.showPythonEditor.value = true }
                                item.type == "block" -> { vm.editingBlockId.value = item.id; vm.blockEditorParentId.value = item.parentId; vm.prefillBlockCode.value = null; vm.showBlockEditor.value = true }
                                item.type == "app" || item.type == "drawer" || item.type == "settings" -> { vm.editingAppId.value = item.id; vm.showAppEditor.value = true }
                                else -> vm.actionSheetItemId.value = item.id
                            }
                        }
                        MiniSquareBtn("▲", tokens, enabled = idx > 0 && filterQuery.isBlank()) { vm.moveSiblingOrder(item.id, parentId, -1) }
                        MiniSquareBtn("▼", tokens, enabled = idx < currentItems.lastIndex && filterQuery.isBlank()) { vm.moveSiblingOrder(item.id, parentId, 1) }
                        MiniSquareBtn("✕", tokens, color = tokens.danger) { vm.deleteItemById(item.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniSquareBtn(label: String, tokens: NeuThemeTokens, color: Color = tokens.text, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(28.dp).neuRaised(tokens, cornerRadius = 8.dp, depthScale = 0.55f).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (enabled) color else tokens.textMuted.copy(alpha = 0.35f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
