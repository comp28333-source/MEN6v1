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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.blik.mmenu.viewmodel.*
import kotlinx.coroutines.launch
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
        Text(
            text = text,
            color = tokens.textMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            fontFamily = tokens.fontFamily
        )
        if (trailing != null) {
            Text(
                text = trailing,
                color = tokens.accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = tokens.fontFamily
            )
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
            if (checked) {
                Icon(Icons.Rounded.Check, null, tint = tokens.accentContrast, modifier = Modifier.size(15.dp))
            }
        }
        Text(
            text = label,
            color = tokens.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = tokens.fontFamily
        )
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
    Box(
        modifier = modifier
            .fillMaxWidth()
            .neuInset(tokens)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = tokens.textMuted.copy(alpha = 0.7f),
                fontSize = 13.sp,
                fontFamily = tokens.fontFamily
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            textStyle = TextStyle(
                color = tokens.text,
                fontSize = 14.sp,
                fontFamily = tokens.fontFamily
            ),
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
            .neuRaised(
                tokens,
                cornerRadius = tokens.radiusDp * 0.8f,
                depthScale = 0.65f,
                customBorder = if (selected) tokens.accent else null
            )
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
    onPickWallpaper: () -> Unit,
    onOpenExportFull: () -> Unit
) {
    val activeTab by vm.settingsTab.collectAsState()
    val activeCat = vm.getActiveCategory()
    val scope = rememberCoroutineScope()

    NeuModalDialog(
        title = "НАСТРОЙКИ",
        tokens = tokens,
        onDismiss = { vm.showSettingsModal.value = false }
    ) {
        // Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, tokens.borderColor)
        ) {
            listOf("Общие", "Пункты меню").forEachIndexed { idx, label ->
                val active = activeTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (active) tokens.surfaceAlt.copy(alpha = 0.6f) else Color.Transparent)
                        .clickable { vm.settingsTab.value = idx }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) tokens.text else tokens.textMuted,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = tokens.fontFamily
                    )
                    if (active) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(tokens.accent)
                        )
                    }
                }
            }
        }

        if (activeTab == 0) {
            GeneralSettingsTab(
                vm = vm,
                settings = settings,
                tokens = tokens,
                activeCat = activeCat,
                allItems = allItems,
                storageSizeLabel = storageSizeLabel,
                onPickWallpaper = onPickWallpaper,
                onOpenExportFull = onOpenExportFull
            )
        } else {
            ManageItemsTab(
                vm = vm,
                tokens = tokens,
                allItems = allItems
            )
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
    onOpenExportFull: () -> Unit
) {
    val accentSwatches = remember {
        listOf("#007aff", "#00b4d8", "#10b981", "#a855f7", "#f43f5e", "#d97706", "#eab308", "#ec4899")
    }
    var accentHexInput by remember(settings.accent) { mutableStateOf(settings.accent.uppercase()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (activeCat != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuInset(tokens)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Папка: ${activeCat.title}",
                    color = tokens.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                NeuActionPill("✎ Настроить вид", tokens) {
                    vm.editingCategoryId.value = activeCat.id
                    vm.categoryEditorParentId.value = activeCat.parentId
                    vm.showCategoryEditor.value = true
                }
            }
        }

        // Main desktop style
        NeuSectionLabel("СТИЛЬ ГЛАВНОГО РАБОЧЕГО СТОЛА", tokens)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NeuChoiceChip("❖ Свободно", settings.menuStyle == "free", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(menuStyle = "free") }
            }
            NeuChoiceChip("⊞ Сетка", settings.menuStyle == "icons", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(menuStyle = "icons") }
            }
            NeuChoiceChip("☰ Список", settings.menuStyle == "list", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(menuStyle = "list") }
            }
        }

        // Category inner style
        NeuSectionLabel("СТИЛЬ ВНУТРИ КАТЕГОРИЙ (ПО УМОЛЧАНИЮ)", tokens)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NeuChoiceChip("❖ Свободно", settings.categoryStyle == "free", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(categoryStyle = "free") }
            }
            NeuChoiceChip("⊞ Сетка", settings.categoryStyle == "icons", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(categoryStyle = "icons") }
            }
            NeuChoiceChip("☰ Список", settings.categoryStyle == "list", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(categoryStyle = "list") }
            }
        }

        NeuCheckRow("ПРИВЯЗКА К СЕТКЕ ПРИ ПЕРЕТАСКИВАНИИ", settings.snapToGrid, tokens) { v ->
            vm.updateSettings(true) { it.copy(snapToGrid = v) }
        }

        NeuSliderRow("СТОЛБЦЫ РАБОЧЕГО СТОЛА", settings.desktopCols.toFloat(), 2f..12f, "", tokens) { v ->
            vm.updateSettings { it.copy(desktopCols = v.roundToInt()) }
        }
        NeuSliderRow("СТРОКИ РАБОЧЕГО СТОЛА", settings.desktopRows.toFloat(), 3f..16f, "", tokens) { v ->
            vm.updateSettings { it.copy(desktopRows = v.roundToInt()) }
        }
        NeuSliderRow("КОЛОНОК В ОКНЕ ПАПКИ", settings.folderCols.toFloat(), 2f..6f, "", tokens) { v ->
            vm.updateSettings { it.copy(folderCols = v.roundToInt()) }
        }
        NeuSliderRow("АНИМАЦИЯ ПАПКИ (0 = ВЫКЛ)", settings.folderAnimMs.toFloat(), 0f..450f, " МС", tokens) { v ->
            vm.updateSettings { it.copy(folderAnimMs = v.roundToInt()) }
        }

        // Icon size & grid
        NeuSliderRow("РАЗМЕР ИКОНОК", settings.iconSize.toFloat(), 44f..96f, "PX", tokens) { v ->
            vm.updateSettings { it.copy(iconSize = v.roundToInt()) }
        }
        NeuSectionLabel("КОЛОНОК В СЕТКЕ", tokens)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("auto" to "Авто", "3" to "3", "4" to "4", "5" to "5", "6" to "6").forEach { (k, lbl) ->
                NeuChoiceChip(lbl, settings.iconCols == k, tokens, Modifier.weight(1f)) {
                    vm.updateSettings(true) { it.copy(iconCols = k) }
                }
            }
        }
        NeuSliderRow("ОТСТУП ПО ГОРИЗОНТАЛИ", settings.iconGapX.toFloat(), 2f..32f, "PX", tokens) { v ->
            vm.updateSettings { it.copy(iconGapX = v.roundToInt()) }
        }
        NeuSliderRow("ОТСТУП ПО ВЕРТИКАЛИ", settings.iconGapY.toFloat(), 4f..36f, "PX", tokens) { v ->
            vm.updateSettings { it.copy(iconGapY = v.roundToInt()) }
        }
        NeuCheckRow("ПОКАЗЫВАТЬ ИКОНКИ В РЕЖИМЕ «СПИСОК»", settings.showIconsInList, tokens) { v ->
            vm.updateSettings(true) { it.copy(showIconsInList = v) }
        }

        // Mini-OS & Launcher toggles
        NeuSectionLabel("ЭЛЕМЕНТЫ МИНИ-ОС И ЛАУНЧЕР", tokens)
        NeuCheckRow("ВЕРХНИЙ СТАТУС-БАР (ЧАСЫ, СЕТЬ, ЗАРЯД)", settings.showStatusBar, tokens) { v ->
            vm.updateSettings(true) { it.copy(showStatusBar = v) }
        }
        NeuCheckRow("НИЖНИЙ ДОК (ЗАКРЕПЛЁННЫЕ И ЗАПУЩЕННЫЕ)", settings.showDock, tokens) { v ->
            vm.updateSettings(true) { it.copy(showDock = v) }
        }
        NeuCheckRow("РЕЖИМ СИСТЕМНОГО ЛАУНЧЕРА (HOME ЭКРАН)", settings.systemLauncherEnabled, tokens) { v ->
            vm.toggleSystemLauncher(v)
        }

        // 7 Themes
        NeuSectionLabel("ТЕМА ОФОРМЛЕНИЯ (7 ТЕМ)", tokens)
        val themeEntries = remember { AppPresets.THEMES.entries.toList() }
        themeEntries.chunked(2).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { (key, pal) ->
                    val dotSurf = parseHexColor(pal.surfaceHex)
                    val dotAcc = parseHexColor(pal.defaultAccent)
                    NeuChoiceChip(
                        label = pal.name,
                        selected = settings.theme == key,
                        tokens = tokens,
                        modifier = Modifier.weight(1f),
                        leading = {
                            Box(
                                modifier = Modifier
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(dotSurf, dotAcc)))
                                    .border(1.dp, Color.Gray.copy(alpha = 0.5f), CircleShape)
                            )
                        }
                    ) {
                        vm.updateSettings(true) { it.copy(theme = key) }
                    }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        // Wallpapers & Glass
        NeuSectionLabel("ОБОИ РАБОЧЕГО СТОЛА И СТЕКЛО", tokens)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neuInset(tokens)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppPresets.WALLPAPERS.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { wp ->
                        NeuChoiceChip(
                            label = wp.name,
                            selected = settings.wallpaper == wp.key,
                            tokens = tokens,
                            modifier = Modifier.weight(1f),
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .size(13.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (wp.colors.isEmpty()) Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                                            else Brush.linearGradient(wp.colors)
                                        )
                                        .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                )
                            }
                        ) {
                            vm.updateSettings(true) { it.copy(wallpaper = wp.key) }
                        }
                    }
                }
            }
            NeuActionPill("🖼 Загрузить свои обои", tokens, modifier = Modifier.fillMaxWidth(), onClick = onPickWallpaper)
            NeuSliderRow("НЕПРОЗРАЧНОСТЬ ПАНЕЛЕЙ (СТЕКЛО)", settings.glassOpacity.toFloat(), 40f..100f, "%", tokens) { v ->
                vm.updateSettings { it.copy(glassOpacity = v.roundToInt()) }
            }
            NeuSliderRow("ЗАТЕМНЕНИЕ ОБОЕВ", settings.wallpaperDim.toFloat(), 0f..75f, "%", tokens) { v ->
                vm.updateSettings { it.copy(wallpaperDim = v.roundToInt()) }
            }
        }

        // Neon Glow
        NeuSectionLabel("НЕОНОВАЯ ПОДСВЕТКА ТЕНИ", tokens)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neuInset(tokens)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppPresets.NEON_PRESETS.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { np ->
                        val dotCol = when {
                            np.rgb != null -> Color(np.rgb.first, np.rgb.second, np.rgb.third)
                            np.key == "custom" -> {
                                val (r, g, b) = hslToRgb(settings.neonHue, 100, 52)
                                Color(r, g, b)
                            }
                            else -> Color.Transparent
                        }
                        NeuChoiceChip(
                            label = np.name,
                            selected = settings.neonPreset == np.key,
                            tokens = tokens,
                            modifier = Modifier.weight(1f),
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(dotCol)
                                        .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                )
                            }
                        ) {
                            vm.updateSettings(true) {
                                it.copy(
                                    neonPreset = np.key,
                                    neonHue = if (np.key != "none" && np.key != "custom") np.hue else it.neonHue
                                )
                            }
                        }
                    }
                }
            }
            val (hr, hg, hb) = hslToRgb(settings.neonHue, 100, 52)
            NeuSectionLabel("ОТТЕНОК НЕОНА", tokens, "${settings.neonHue}°")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(hr, hg, hb))
                        .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                )
                Slider(
                    value = settings.neonHue.toFloat(),
                    onValueChange = { v ->
                        vm.updateSettings { it.copy(neonHue = v.roundToInt(), neonPreset = "custom") }
                    },
                    valueRange = 0f..360f,
                    colors = SliderDefaults.colors(thumbColor = Color(hr, hg, hb), activeTrackColor = Color(hr, hg, hb)),
                    modifier = Modifier.weight(1f)
                )
            }
            NeuSliderRow("ЯРКОСТЬ НЕОНА", settings.neonStrength.toFloat(), 20f..160f, "%", tokens) { v ->
                vm.updateSettings {
                    it.copy(
                        neonStrength = v.roundToInt(),
                        neonPreset = if (it.neonPreset == "none") "custom" else it.neonPreset
                    )
                }
            }
        }

        // Title & Accent
        NeuSectionLabel("ЗАГОЛОВОК ГЛАВНОГО МЕНЮ", tokens)
        NeuInputField(settings.menuTitle, { v -> vm.updateSettings { it.copy(menuTitle = v) } }, "МЕНЮ", tokens)

        NeuSectionLabel("АКЦЕНТНЫЙ ЦВЕТ", tokens, settings.accent.uppercase())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            accentSwatches.forEach { hex ->
                val col = parseHexColor(hex)
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(col)
                        .border(2.dp, if (settings.accent.equals(hex, true)) Color.White else Color.Transparent, CircleShape)
                        .clickable {
                            accentHexInput = hex.uppercase()
                            vm.updateSettings(true) { it.copy(accent = hex) }
                        }
                )
            }
        }
        NeuInputField(
            value = accentHexInput,
            onValueChange = { v ->
                accentHexInput = v
                if (v.matches(Regex("^#[0-9a-fA-F]{6}$"))) {
                    vm.updateSettings(true) { it.copy(accent = v.lowercase()) }
                }
            },
            placeholder = "#007AFF",
            tokens = tokens
        )

        // Geometry & Typography
        NeuSliderRow("СКРУГЛИТЬ УГЛЫ", settings.radius.toFloat(), 0f..28f, "DP", tokens) { v ->
            vm.updateSettings { it.copy(radius = v.roundToInt()) }
        }
        NeuSliderRow("ГЛУБИНА 3D ТЕНИ", settings.shadowDepth.toFloat(), 0f..14f, "DP", tokens) { v ->
            vm.updateSettings { it.copy(shadowDepth = v.roundToInt()) }
        }
        NeuSliderRow("ИНТЕНСИВНОСТЬ ТЕНИ", settings.shadowIntensity.toFloat(), 0f..150f, "%", tokens) { v ->
            vm.updateSettings { it.copy(shadowIntensity = v.roundToInt()) }
        }

        NeuSectionLabel("ШРИФТ", tokens)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("system" to "System", "roboto" to "Roboto", "serif" to "Serif", "monospace" to "Mono").forEach { (k, lbl) ->
                NeuChoiceChip(lbl, settings.fontFamily == k, tokens, Modifier.weight(1f)) {
                    vm.updateSettings(true) { it.copy(fontFamily = k) }
                }
            }
        }
        NeuSliderRow("РАЗМЕР ТЕКСТА", settings.fontSize.toFloat(), 12f..26f, "SP", tokens) { v ->
            vm.updateSettings { it.copy(fontSize = v.roundToInt()) }
        }
        NeuSliderRow("ИНТЕРВАЛ БУКВ", settings.letterSpacing, 0f..4f, "SP", tokens, stepDecimals = 1) { v ->
            vm.updateSettings { it.copy(letterSpacing = (v * 2f).roundToInt() / 2f) }
        }
        NeuSliderRow("ВЫСОТА ПУНКТОВ (СПИСОК)", settings.itemPadY.toFloat(), 8f..26f, "DP", tokens) { v ->
            vm.updateSettings { it.copy(itemPadY = v.roundToInt()) }
        }

        NeuCheckRow("3D ТЕНЬ ТЕКСТА", settings.textShadow, tokens) { v ->
            vm.updateSettings(true) { it.copy(textShadow = v) }
        }
        NeuCheckRow("ЗАГЛАВНЫЕ БУКВЫ (CAPS)", settings.uppercase, tokens) { v ->
            vm.updateSettings(true) { it.copy(uppercase = v) }
        }
        NeuCheckRow("РАЗМЫТИЕ ФОНА (BLUR)", settings.backdropBlur, tokens) { v ->
            vm.updateSettings(true) { it.copy(backdropBlur = v) }
        }

        // Storage, Backup, Reset
        NeuSectionLabel("ХРАНИЛИЩЕ, БЭКАП И СБРОС", tokens)
        val catsCount = allItems.count { it.type == "category" }
        val appsCount = allItems.count { it.type == "app" }
        val blocksCount = allItems.size - catsCount - appsCount
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .neuInset(tokens)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("SQLite: $storageSizeLabel", color = tokens.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("$catsCount пап. • $blocksCount бл. • $appsCount прил.", color = tokens.textMuted, fontSize = 11.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NeuActionPill("Экспорт JSON", tokens, modifier = Modifier.weight(1f), onClick = onOpenExportFull)
            NeuActionPill("Импорт", tokens, modifier = Modifier.weight(1f)) {
                vm.showImportModal.value = true
            }
            NeuActionPill("Сброс вида", tokens, isDanger = true, modifier = Modifier.weight(1f)) {
                run {
                    vm.updateSettings(true) { cur ->
                        MenuSettings(
                            pinnedIds = cur.pinnedIds,
                            lockMode = cur.lockMode,
                            autoLockMode = cur.autoLockMode,
                            biometricEnabled = cur.biometricEnabled,
                            flagSecure = cur.flagSecure,
                            systemLauncherEnabled = cur.systemLauncherEnabled
                        )
                    }
                    vm.showToast("Оформление сброшено")
                }
            }
        }
    }
}

@Composable
private fun ManageItemsTab(
    vm: MenuViewModel,
    tokens: NeuThemeTokens,
    allItems: List<MenuItem>
) {
    val parentId by vm.manageParentId.collectAsState()
    var filterQuery by remember { mutableStateOf("") }

    val path = remember(parentId, allItems) { vm.getCategoryPath(parentId) }
    val currentItems = remember(allItems, parentId, filterQuery) {
        val q = filterQuery.trim().lowercase()
        allItems.filter { it.parentId == parentId && (q.isEmpty() || it.title.lowercase().contains(q)) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NeuActionPill("+ Папка", tokens, modifier = Modifier.weight(1f)) {
                vm.editingCategoryId.value = null
                vm.categoryEditorParentId.value = parentId
                vm.showCategoryEditor.value = true
            }
            NeuActionPill("+ Блок", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                vm.editingBlockId.value = null
                vm.blockEditorParentId.value = parentId
                vm.prefillBlockCode.value = null
                vm.showBlockEditor.value = true
            }
            NeuActionPill("+ Прил.", tokens, modifier = Modifier.weight(1f)) {
                vm.appPickerParentId.value = parentId
                vm.loadInstalledAppsAsync()
                vm.showAppPicker.value = true
            }
        }

        NeuInputField(filterQuery, { filterQuery = it }, "🔍 Быстрый фильтр в текущей папке...", tokens)

        // Breadcrumbs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .neuInset(tokens)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "🏠 Главная",
                color = if (path.isEmpty()) tokens.text else tokens.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(enabled = path.isNotEmpty()) { vm.manageParentId.value = null }
            )
            path.forEachIndexed { idx, cat ->
                Text("›", color = tokens.textMuted, fontSize = 12.sp)
                val isLast = idx == path.lastIndex
                Text(
                    text = "📁 ${cat.title}",
                    color = if (isLast) tokens.text else tokens.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(enabled = !isLast) { vm.manageParentId.value = cat.id }
                )
            }
        }

        if (currentItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuInset(tokens)
                    .padding(22.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (filterQuery.isNotBlank()) "Совпадений не найдено" else "Здесь пока пусто",
                    color = tokens.textMuted,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(currentItems, key = { _, it -> it.id }) { idx, item ->
                    val isCat = item.type == "category"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .neuInset(tokens)
                                .clickable {
                                    if (isCat) {
                                        filterQuery = ""
                                        vm.manageParentId.value = item.id
                                    } else if (item.type == "block") {
                                        vm.editingBlockId.value = item.id
                                        vm.blockEditorParentId.value = item.parentId
                                        vm.prefillBlockCode.value = null
                                        vm.showBlockEditor.value = true
                                    } else {
                                        vm.actionSheetItemId.value = item.id
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MenuItemIconBox(item.icon, item.type, item.packageName, 24.dp, tokens)
                            Text(
                                text = (if (item.locked) "🔒 " else "") + item.title.ifBlank { "БЕЗ НАЗВАНИЯ" },
                                color = tokens.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isCat) {
                                val count = allItems.count { it.parentId == item.id }
                                Text(
                                    text = "$count",
                                    color = tokens.accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Visible checkbox
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (item.visible) tokens.accent else tokens.inputBg)
                                .border(1.dp, tokens.borderColor, RoundedCornerShape(6.dp))
                                .clickable { vm.toggleVisibleItem(item.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.visible) Icon(Icons.Rounded.Check, null, tint = tokens.accentContrast, modifier = Modifier.size(14.dp))
                        }

                        MiniSquareBtn("⋮", tokens) { vm.actionSheetItemId.value = item.id }
                        MiniSquareBtn("✎", tokens, color = tokens.accent) {
                            if (isCat) {
                                vm.editingCategoryId.value = item.id
                                vm.categoryEditorParentId.value = item.parentId
                                vm.showCategoryEditor.value = true
                            } else if (item.type == "block") {
                                vm.editingBlockId.value = item.id
                                vm.blockEditorParentId.value = item.parentId
                                vm.prefillBlockCode.value = null
                                vm.showBlockEditor.value = true
                            } else {
                                vm.actionSheetItemId.value = item.id
                            }
                        }
                        MiniSquareBtn("▲", tokens, enabled = idx > 0 && filterQuery.isBlank()) {
                            vm.moveSiblingOrder(item.id, parentId, -1)
                        }
                        MiniSquareBtn("▼", tokens, enabled = idx < currentItems.lastIndex && filterQuery.isBlank()) {
                            vm.moveSiblingOrder(item.id, parentId, 1)
                        }
                        MiniSquareBtn("✕", tokens, color = tokens.danger) {
                            vm.deleteItemById(item.id)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniSquareBtn(
    label: String,
    tokens: NeuThemeTokens,
    color: Color = tokens.text,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .neuRaised(tokens, cornerRadius = 8.dp, depthScale = 0.55f)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) color else tokens.textMuted.copy(alpha = 0.35f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
