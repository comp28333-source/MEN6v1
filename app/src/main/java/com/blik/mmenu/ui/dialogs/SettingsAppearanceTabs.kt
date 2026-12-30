package com.blik.mmenu.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlin.math.roundToInt

@Composable
internal fun StartMenuSettingsTab(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        NeuSectionLabel("ВИД МЕНЮ ПРИЛОЖЕНИЙ (КНОПКА МЕНЮ / ПУСК)", tokens)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            NeuChoiceChip("📱 Android", settings.appMenuStyle == "android", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(appMenuStyle = "android") }
            }
            NeuChoiceChip("🪟 Win 7", settings.appMenuStyle == "win7", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(appMenuStyle = "win7") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            NeuChoiceChip("🪟 Win 10", settings.appMenuStyle == "win10", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(appMenuStyle = "win10") }
            }
            NeuChoiceChip("✨ Win 11", settings.appMenuStyle == "win11", tokens, Modifier.weight(1f)) {
                vm.updateSettings(true) { it.copy(appMenuStyle = "win11") }
            }
        }

        NeuSectionLabel("ОБЩИЕ НАСТРОЙКИ МЕНЮ", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NeuSliderRow("ПРОЗРАЧНОСТЬ МЕНЮ (0% = ПРОЗРАЧ.)", settings.appMenuOpacity.toFloat(), 0f..100f, "%", tokens) { v ->
                vm.updateSettings { it.copy(appMenuOpacity = v.roundToInt()) }
            }
            NeuSliderRow("РАЗМЕР ШРИФТА В МЕНЮ", settings.appMenuFontSize.toFloat(), 9f..18f, "SP", tokens) { v ->
                vm.updateSettings { it.copy(appMenuFontSize = v.roundToInt()) }
            }
            NeuCheckRow("Показывать блоки, Python и папки внутри меню", settings.appMenuIncludeBlocks, tokens) { v ->
                vm.updateSettings(true) { it.copy(appMenuIncludeBlocks = v) }
            }
            NeuCheckRow("Показывать строку поиска", settings.appMenuShowSearch, tokens) { v ->
                vm.updateSettings(true) { it.copy(appMenuShowSearch = v) }
            }
            NeuCheckRow("Свайп снизу вверх открывает меню", settings.appDrawerSwipeUp, tokens) { v ->
                vm.updateSettings(true) { it.copy(appDrawerSwipeUp = v) }
            }
        }

        when (settings.appMenuStyle) {
            "android" -> {
                NeuSectionLabel("НАСТРОЙКИ ANDROID-ШТОРКИ", tokens)
                Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeuSliderRow("КОЛОНОК", settings.appDrawerCols.toFloat(), 3f..7f, "", tokens) { v -> vm.updateSettings { it.copy(appDrawerCols = v.roundToInt()) } }
                    NeuSliderRow("РАЗМЕР ИКОНОК", settings.appDrawerIconSize.toFloat(), 40f..84f, "DP", tokens) { v -> vm.updateSettings { it.copy(appDrawerIconSize = v.roundToInt()) } }
                    NeuCheckRow("Строка поиска снизу (удобнее для одной руки)", settings.androidMenuBottomSearch, tokens) { v ->
                        vm.updateSettings(true) { it.copy(androidMenuBottomSearch = v) }
                    }
                }
            }
            "win7" -> {
                NeuSectionLabel("НАСТРОЙКИ WINDOWS 7 ПУСК", tokens)
                Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeuSliderRow("ШИРИНА ОКНА", settings.appMenuWidthDp.toFloat(), 270f..560f, "DP", tokens) { v -> vm.updateSettings { it.copy(appMenuWidthDp = v.roundToInt()) } }
                    NeuSliderRow("ВЫСОТА ОКНА", settings.appMenuHeightDp.toFloat(), 300f..680f, "DP", tokens) { v -> vm.updateSettings { it.copy(appMenuHeightDp = v.roundToInt()) } }
                    NeuSliderRow("РАЗМЕР ИКОНОК В СПИСКЕ", settings.win7IconSize.toFloat(), 22f..48f, "DP", tokens) { v -> vm.updateSettings { it.copy(win7IconSize = v.roundToInt()) } }
                    NeuCheckRow("Правая панель быстрых переходов (Wi-Fi/Звук/Настр.)", settings.win7ShowSidebar, tokens) { v ->
                        vm.updateSettings(true) { it.copy(win7ShowSidebar = v) }
                    }
                }
            }
            "win10" -> {
                NeuSectionLabel("НАСТРОЙКИ WINDOWS 10 ПУСК", tokens)
                Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeuSliderRow("ШИРИНА ОКНА", settings.appMenuWidthDp.toFloat(), 300f..680f, "DP", tokens) { v -> vm.updateSettings { it.copy(appMenuWidthDp = v.roundToInt()) } }
                    NeuSliderRow("ВЫСОТА ОКНА", settings.appMenuHeightDp.toFloat(), 320f..680f, "DP", tokens) { v -> vm.updateSettings { it.copy(appMenuHeightDp = v.roundToInt()) } }
                    NeuSliderRow("КОЛОНОК ЖИВЫХ ПЛИТОК", settings.win10TileCols.toFloat(), 2f..5f, "", tokens) { v -> vm.updateSettings { it.copy(win10TileCols = v.roundToInt()) } }
                    NeuCheckRow("Боковая панель иконок (слева)", settings.win10ShowRail, tokens) { v -> vm.updateSettings(true) { it.copy(win10ShowRail = v) } }
                    NeuCheckRow("Разделители по буквам (А, Б, A, B...)", settings.win10AlphaHeaders, tokens) { v -> vm.updateSettings(true) { it.copy(win10AlphaHeaders = v) } }
                }
            }
            "win11" -> {
                NeuSectionLabel("НАСТРОЙКИ WINDOWS 11 ПУСК", tokens)
                Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeuSliderRow("ШИРИНА ПАНЕЛИ", settings.appMenuWidthDp.toFloat(), 290f..620f, "DP", tokens) { v -> vm.updateSettings { it.copy(appMenuWidthDp = v.roundToInt()) } }
                    NeuSliderRow("ВЫСОТА ПАНЕЛИ", settings.appMenuHeightDp.toFloat(), 340f..680f, "DP", tokens) { v -> vm.updateSettings { it.copy(appMenuHeightDp = v.roundToInt()) } }
                    NeuSliderRow("КОЛОНОК В СЕТКЕ", settings.win11Cols.toFloat(), 4f..7f, "", tokens) { v -> vm.updateSettings { it.copy(win11Cols = v.roundToInt()) } }
                    NeuSliderRow("РАЗМЕР ИКОНОК", settings.appDrawerIconSize.toFloat(), 34f..64f, "DP", tokens) { v -> vm.updateSettings { it.copy(appDrawerIconSize = v.roundToInt()) } }
                    NeuSliderRow("СКРУГЛЕНИЕ ОКНА", settings.win11RadiusDp.toFloat(), 8f..32f, "DP", tokens) { v -> vm.updateSettings { it.copy(win11RadiusDp = v.roundToInt()) } }
                    NeuCheckRow("Показывать блок «Недавние»", settings.win11ShowRecent, tokens) { v -> vm.updateSettings(true) { it.copy(win11ShowRecent = v) } }
                }
            }
        }
    }
}

@Composable
internal fun ThemesAndStyleSettingsTab(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens
) {
    val importedThemes by vm.importedThemes.collectAsState()
    var manageThemesMode by remember { mutableStateOf(false) }
    val hiddenThemes = remember(settings.hiddenBuiltinThemes) { settings.hiddenBuiltinThemes.toSet() }
    val visibleBuiltinEntries = remember(hiddenThemes) {
        AppPresets.THEMES.entries.filterNot { hiddenThemes.contains(it.key) }
    }

    val accentSwatches = remember {
        listOf("#007aff", "#00b4d8", "#10b981", "#a855f7", "#f43f5e", "#d97706", "#eab308", "#ec4899")
    }
    var accentHexInput by remember(settings.accent) { mutableStateOf(settings.accent.uppercase()) }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        NeuSectionLabel("ШРИФТ И РАЗМЕРЫ ТЕКСТА (ДЛЯ ВСЕГО)", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("system" to "System", "roboto" to "Roboto", "serif" to "Serif", "monospace" to "Mono").forEach { (k, lbl) ->
                    NeuChoiceChip(lbl, settings.fontFamily == k, tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(fontFamily = k) } }
                }
            }
            NeuSliderRow("РАЗМЕР ВСЕХ МЕНЮ, НАСТРОЕК И ДИАЛОГОВ", settings.uiFontScale.toFloat(), 80f..180f, "%", tokens) { v ->
                vm.updateSettings { it.copy(uiFontScale = v.roundToInt()) }
            }
            NeuSliderRow("ПОДПИСИ ИКОНОК (СТОЛ / ПАПКИ / ДОК / ПРИЛ.)", settings.desktopFontSize.toFloat(), 9f..24f, "SP", tokens) { v ->
                vm.updateSettings { it.copy(desktopFontSize = v.roundToInt()) }
            }
            NeuSliderRow("РАЗМЕР ТЕКСТА СПИСКОВ И HTML-БЛОКОВ", settings.fontSize.toFloat(), 10f..28f, "SP", tokens) { v ->
                vm.updateSettings { it.copy(fontSize = v.roundToInt()) }
            }
            NeuSliderRow("РАЗМЕР ТЕКСТА СТАТУС-БАРА", settings.statusBarFontSize.toFloat(), 8f..18f, "SP", tokens) { v ->
                vm.updateSettings { it.copy(statusBarFontSize = v.roundToInt()) }
            }
            NeuSliderRow("ИНТЕРВАЛ БУКВ", settings.letterSpacing, 0f..4f, "SP", tokens, stepDecimals = 1) { v ->
                vm.updateSettings { it.copy(letterSpacing = (v * 2f).roundToInt() / 2f) }
            }
            NeuSliderRow("ВЫСОТА ПУНКТОВ (СПИСОК)", settings.itemPadY.toFloat(), 8f..26f, "DP", tokens) { v ->
                vm.updateSettings { it.copy(itemPadY = v.roundToInt()) }
            }
            NeuCheckRow("ЗАГЛАВНЫЕ БУКВЫ (CAPS)", settings.uppercase, tokens) { v -> vm.updateSettings(true) { it.copy(uppercase = v) } }
            NeuCheckRow("3D ТЕНЬ ТЕКСТА", settings.textShadow, tokens) { v -> vm.updateSettings(true) { it.copy(textShadow = v) } }
        }

        NeuSectionLabel("УПРАВЛЕНИЕ ТЕМАМИ", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("📥 Импорт темы", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                    vm.showImportModal.value = true
                }
                NeuActionPill("📤 Экспорт текущей", tokens, modifier = Modifier.weight(1f)) {
                    val json = vm.buildCurrentThemePackJson()
                    vm.exportModalData.value = "theme-${System.currentTimeMillis()}.bltheme.json" to json
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill(
                    text = if (manageThemesMode) "✓ Готово (удаление)" else "🗑 Удалить ненужные",
                    tokens = tokens,
                    isDanger = manageThemesMode,
                    modifier = Modifier.weight(1f)
                ) { manageThemesMode = !manageThemesMode }
                NeuActionPill("✨ Только простые", tokens, modifier = Modifier.weight(1f)) {
                    vm.keepOnlySimpleThemes()
                }
            }
            if (hiddenThemes.isNotEmpty()) {
                NeuActionPill("↺ Восстановить скрытые темы (${hiddenThemes.size})", tokens, modifier = Modifier.fillMaxWidth()) {
                    vm.restoreAllBuiltinThemes()
                }
            }
        }

        if (importedThemes.isNotEmpty()) {
            NeuSectionLabel("ЗАГРУЖЕННЫЕ ТЕМЫ (${importedThemes.size})", tokens)
            importedThemes.forEach { pack ->
                val active = settings.theme == "imported" && settings.activeCustomThemeId == pack.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neuRaised(tokens, depthScale = 0.55f, customBorder = if (active) tokens.accent else null)
                        .clickable { vm.applyCustomThemePack(pack) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(parseHexColor(pack.surfaceHex), parseHexColor(pack.accentHex))))
                                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                        )
                        Text(
                            text = pack.name + (if (pack.author.isNotBlank()) " (${pack.author})" else ""),
                            color = if (active) tokens.accent else tokens.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "✕",
                        color = tokens.danger,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { vm.deleteCustomThemePack(pack.id) }.padding(horizontal = 6.dp)
                    )
                }
            }
        }

        NeuSectionLabel("СТАНДАРТНЫЕ И СТИЛЕВЫЕ ТЕМЫ (${visibleBuiltinEntries.size})", tokens)
        visibleBuiltinEntries.chunked(2).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { (key, pal) ->
                    val dotSurf = parseHexColor(pal.surfaceHex)
                    val dotAcc = parseHexColor(pal.defaultAccent)
                    val selected = !settings.customThemeColors && settings.theme == key
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.8f, depthScale = 0.65f, customBorder = if (selected) tokens.accent else null)
                            .clickable {
                                if (pal.renderStyle == "flat") {
                                    vm.updateSettings(true) {
                                        it.copy(
                                            theme = key, activeCustomThemeId = "", customThemeColors = false,
                                            neonPreset = "none", shadowDepth = 0, textShadow = false
                                        )
                                    }
                                } else {
                                    vm.updateSettings(true) { it.copy(theme = key, activeCustomThemeId = "", customThemeColors = false) }
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.weight(1f)) {
                            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Brush.linearGradient(listOf(dotSurf, dotAcc))).border(1.dp, Color.Gray.copy(alpha = 0.5f), CircleShape))
                            Text(pal.name, color = if (selected) tokens.accent else tokens.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (manageThemesMode) {
                            Text(
                                text = "✕",
                                color = tokens.danger,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { vm.hideBuiltinTheme(key) }.padding(start = 6.dp)
                            )
                        }
                    }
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

        NeuSectionLabel("АКЦЕНТНЫЙ ЦВЕТ", tokens, settings.accent.uppercase())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            accentSwatches.forEach { hex ->
                Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(parseHexColor(hex)).border(2.dp, if (settings.accent.equals(hex, true)) Color.White else Color.Transparent, CircleShape).clickable {
                    accentHexInput = hex.uppercase(); vm.updateSettings(true) { it.copy(accent = hex) }
                })
            }
        }
        NeuInputField(accentHexInput, { v -> accentHexInput = v; if (v.matches(Regex("^#[0-9a-fA-F]{6}$"))) vm.updateSettings(true) { it.copy(accent = v.lowercase()) } }, "#007AFF", tokens)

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

        NeuSectionLabel("3D ГЕОМЕТРИЯ И ТЕНИ", tokens)
        NeuSliderRow("СКРУГЛИТЬ УГЛЫ", settings.radius.toFloat(), 0f..28f, "DP", tokens) { v -> vm.updateSettings { it.copy(radius = v.roundToInt()) } }
        NeuSliderRow("ГЛУБИНА 3D ТЕНИ", settings.shadowDepth.toFloat(), 0f..14f, "DP", tokens) { v -> vm.updateSettings { it.copy(shadowDepth = v.roundToInt()) } }
        NeuSliderRow("ИНТЕНСИВНОСТЬ ТЕНИ", settings.shadowIntensity.toFloat(), 0f..150f, "%", tokens) { v -> vm.updateSettings { it.copy(shadowIntensity = v.roundToInt()) } }
    }
}

@Composable
internal fun WallpapersSettingsTab(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    onPickWallpaper: () -> Unit,
    onPickVideoWallpaper: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        NeuSectionLabel("СТАНДАРТНЫЕ ОБОИ", tokens)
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
        }

        NeuSectionLabel("ФОТО, ВИДЕО И 3D ОБОИ", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("🖼 Фото-обои", tokens, isPrimary = settings.wallpaper == "custom", modifier = Modifier.weight(1f), onClick = onPickWallpaper)
                NeuActionPill("🎬 Видео (MP4)", tokens, isPrimary = settings.wallpaper == "video", modifier = Modifier.weight(1f), onClick = onPickVideoWallpaper)
            }
        }

        NeuSectionLabel("ПРОЗРАЧНОСТЬ СТЕКЛА И ЗАТЕМНЕНИЕ", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NeuSliderRow("НЕПРОЗРАЧНОСТЬ ИКОНОК И ПАНЕЛЕЙ", settings.glassOpacity.toFloat(), 0f..100f, "%", tokens) { v -> vm.updateSettings { it.copy(glassOpacity = v.roundToInt()) } }
            NeuSliderRow("НЕПРОЗРАЧНОСТЬ ОКОН ПАПОК", settings.folderOpacity.toFloat(), 0f..100f, "%", tokens) { v -> vm.updateSettings { it.copy(folderOpacity = v.roundToInt()) } }
            NeuSliderRow("ЗАТЕМНЕНИЕ ОБОЕВ", settings.wallpaperDim.toFloat(), 0f..75f, "%", tokens) { v -> vm.updateSettings { it.copy(wallpaperDim = v.roundToInt()) } }
        }
    }
}

@Composable
internal fun StatusBarSettingsTab(vm: MenuViewModel, settings: MenuSettings, tokens: NeuThemeTokens) {
    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        NeuSectionLabel("ВЕРХНИЙ СТАТУС-БАР", tokens)
        NeuCheckRow("ПОКАЗЫВАТЬ ВЕРХНИЙ СТАТУС-БАР", settings.showStatusBar, tokens) { v -> vm.updateSettings(true) { it.copy(showStatusBar = v) } }
        NeuActionPill("✨ 100% Прозрачный (без фона и рамки)", tokens, isPrimary = settings.statusBarStyle == "transparent" || settings.statusBarOpacity == 0, modifier = Modifier.fillMaxWidth()) {
            vm.updateSettings(true) { it.copy(statusBarStyle = "transparent", statusBarOpacity = 0) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            NeuChoiceChip("Пилюля", settings.statusBarStyle == "pill", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(statusBarStyle = "pill", statusBarOpacity = if (it.statusBarOpacity == 0) 90 else it.statusBarOpacity) } }
            NeuChoiceChip("Полоса", settings.statusBarStyle == "bar", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(statusBarStyle = "bar", statusBarOpacity = if (it.statusBarOpacity == 0) 90 else it.statusBarOpacity) } }
            NeuChoiceChip("Прозрач.", settings.statusBarStyle == "transparent", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(statusBarStyle = "transparent", statusBarOpacity = 0) } }
        }
        NeuSliderRow("ПРОЗРАЧНОСТЬ ФОНА (0% = БЕЗ ФОНА)", settings.statusBarOpacity.toFloat(), 0f..100f, "%", tokens) { v ->
            val pVal = v.roundToInt()
            vm.updateSettings { it.copy(statusBarOpacity = pVal, statusBarStyle = if (pVal == 0) "transparent" else if (it.statusBarStyle == "transparent") "pill" else it.statusBarStyle) }
        }
        NeuSliderRow("ВЫСОТА СТАТУС-БАРА", settings.statusBarHeightDp.toFloat(), 22f..56f, "DP", tokens) { v -> vm.updateSettings { it.copy(statusBarHeightDp = v.roundToInt()) } }
        NeuSliderRow("ОТСТУП СВЕРХУ", settings.statusBarPadTopDp.toFloat(), 0f..32f, "DP", tokens) { v -> vm.updateSettings { it.copy(statusBarPadTopDp = v.roundToInt()) } }
        NeuSliderRow("РАЗМЕР ШРИФТА И ИКОНОК", settings.statusBarFontSize.toFloat(), 9f..16f, "SP", tokens) { v -> vm.updateSettings { it.copy(statusBarFontSize = v.roundToInt()) } }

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
            NeuCheckRow("Скорость интернета (↓ / ↑)", settings.statusBarShowSpeed, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowSpeed = v) } }
            NeuCheckRow("Свободная память (RAM)", settings.statusBarShowRam, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowRam = v) } }
            NeuCheckRow("Температура батареи (°C)", settings.statusBarShowTemp, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowTemp = v) } }
            NeuCheckRow("Размер базы данных", settings.statusBarShowStorage, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowStorage = v) } }
            NeuCheckRow("Счётчик открытых окон ⧉", settings.statusBarShowTasks, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarShowTasks = v) } }
        }

        NeuSectionLabel("ФОРМАТ ДАТЫ В СТАТУС-БАРЕ", tokens)
        val dateFormats = listOf(
            "dd/MM/yy" to "30/12/26",
            "dd.MM.yy" to "30.12.26",
            "dd.MM.yyyy" to "30.12.2026",
            "dd.MM" to "30.12",
            "EE, dd.MM" to "ср, 30.12",
            "yyyy-MM-dd" to "2026-12-30"
        )
        dateFormats.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (fmt, sample) ->
                    NeuChoiceChip(sample, settings.statusBarDateFormat == fmt, tokens, Modifier.weight(1f)) {
                        vm.updateSettings(true) { it.copy(statusBarDateFormat = fmt) }
                    }
                }
            }
        }

        NeuSectionLabel("ИКОНКИ И ЦВЕТА СТАТУС-БАРА", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                NeuChoiceChip("Округлые", settings.statusBarIconStyle == "rounded", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(statusBarIconStyle = "rounded") } }
                NeuChoiceChip("Чёткие", settings.statusBarIconStyle == "sharp", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(statusBarIconStyle = "sharp") } }
                NeuChoiceChip("Текст/Симв.", settings.statusBarIconStyle == "minimal", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(statusBarIconStyle = "minimal") } }
            }
            NeuSliderRow("РАЗМЕР ИКОНОК СТАТУС-БАРА", settings.statusBarIconSize.toFloat(), 10f..24f, "DP", tokens) { v -> vm.updateSettings { it.copy(statusBarIconSize = v.roundToInt()) } }
            NeuSliderRow("РАССТОЯНИЕ МЕЖДУ ИКОНКАМИ", settings.statusBarIconSpacing.toFloat(), 2f..16f, "DP", tokens) { v -> vm.updateSettings { it.copy(statusBarIconSpacing = v.roundToInt()) } }
            NeuCheckRow("СВОИ ЦВЕТА ТЕКСТА И ИКОНОК", settings.statusBarCustomColors, tokens) { v -> vm.updateSettings(true) { it.copy(statusBarCustomColors = v) } }
            if (settings.statusBarCustomColors) {
                val sbSwatches = remember { listOf("#FFFFFF", "#EEF2F7", "#111827", "#007AFF", "#10B981", "#FACC15", "#F43F5E", "#38BDF8") }
                var tHex by remember(settings.statusBarTextColorHex) { mutableStateOf(settings.statusBarTextColorHex) }
                var iHex by remember(settings.statusBarIconColorHex) { mutableStateOf(settings.statusBarIconColorHex) }
                var aHex by remember(settings.statusBarActiveColorHex) { mutableStateOf(settings.statusBarActiveColorHex) }
                var bHex by remember(settings.statusBarBoltColorHex) { mutableStateOf(settings.statusBarBoltColorHex) }

                NeuSectionLabel("Цвет текста (Часы/Дата/Заряд)", tokens, tHex)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sbSwatches.forEach { hex ->
                        Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(parseHexColor(hex)).border(1.dp, Color.Gray, CircleShape).clickable {
                            tHex = hex; vm.updateSettings(true) { it.copy(statusBarTextColorHex = hex) }
                        })
                    }
                }
                NeuInputField(tHex, { v -> tHex = v; if (v.matches(Regex("^#[0-9a-fA-F]{6}$"))) vm.updateSettings(true) { it.copy(statusBarTextColorHex = v) } }, "#EEF2F7", tokens)

                NeuSectionLabel("Цвет неактивных иконок", tokens, iHex)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sbSwatches.forEach { hex ->
                        Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(parseHexColor(hex)).border(1.dp, Color.Gray, CircleShape).clickable {
                            iHex = hex; vm.updateSettings(true) { it.copy(statusBarIconColorHex = hex) }
                        })
                    }
                }
                NeuInputField(iHex, { v -> iHex = v; if (v.matches(Regex("^#[0-9a-fA-F]{6}$"))) vm.updateSettings(true) { it.copy(statusBarIconColorHex = v) } }, "#EEF2F7", tokens)

                NeuSectionLabel("Цвет активных (Wi-Fi/Сеть/BT/Заряд)", tokens, aHex)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sbSwatches.forEach { hex ->
                        Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(parseHexColor(hex)).border(1.dp, Color.Gray, CircleShape).clickable {
                            aHex = hex; vm.updateSettings(true) { it.copy(statusBarActiveColorHex = hex) }
                        })
                    }
                }
                NeuInputField(aHex, { v -> aHex = v; if (v.matches(Regex("^#[0-9a-fA-F]{6}$"))) vm.updateSettings(true) { it.copy(statusBarActiveColorHex = v) } }, "#7BD88F", tokens)

                NeuSectionLabel("Цвет молнии ⚡ и скорости сети", tokens, bHex)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sbSwatches.forEach { hex ->
                        Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(parseHexColor(hex)).border(1.dp, Color.Gray, CircleShape).clickable {
                            bHex = hex; vm.updateSettings(true) { it.copy(statusBarBoltColorHex = hex, statusBarSpeedColorHex = hex) }
                        })
                    }
                }
                NeuInputField(bHex, { v -> bHex = v; if (v.matches(Regex("^#[0-9a-fA-F]{6}$"))) vm.updateSettings(true) { it.copy(statusBarBoltColorHex = v, statusBarSpeedColorHex = v) } }, "#FACC15", tokens)
            }
        }
    }
}

@Composable
internal fun DockSettingsTab(vm: MenuViewModel, settings: MenuSettings, tokens: NeuThemeTokens, onPickDrawerIconPhoto: () -> Unit, onCropDrawerIcon: (String) -> Unit = {}) {
    var showDrawerSvgPicker by remember { mutableStateOf(false) }
    var drawerIconInput by remember(settings.appDrawerIcon) {
        mutableStateOf(if (settings.appDrawerIcon.startsWith("data:image/") || settings.appDrawerIcon.startsWith("file://")) "" else settings.appDrawerIcon)
    }
    var dockBgInput by remember(settings.dockBgHex) { mutableStateOf(settings.dockBgHex.uppercase()) }
    var dockBorderInput by remember(settings.dockBorderHex) { mutableStateOf(settings.dockBorderHex.uppercase()) }

    val dockStyles = listOf(
        "pill" to "Пилюля",
        "bar" to "Полоса",
        "transparent" to "100% Прозр.",
        "glass" to "Стекло",
        "aero" to "Aero Блик",
        "macos" to "macOS Док",
        "neon" to "Неон-рамка",
        "win11" to "Win 11",
        "minimal" to "Минимал"
    )
    val colorSwatches = remember {
        listOf("#181C23", "#202630", "#FFFFFF", "#000000", "#0F172A", "#007AFF", "#10B981", "#A855F7", "#F43F5E", "#38BDF8")
    }

    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        NeuSectionLabel("НИЖНИЙ ДОК", tokens)
        NeuCheckRow("ПОКАЗЫВАТЬ НИЖНИЙ ДОК", settings.showDock, tokens) { v -> vm.updateSettings(true) { it.copy(showDock = v) } }
        NeuCheckRow("УБРАТЬ КВАДРАТЫ ВОКРУГ ИКОНОК", settings.dockNoIconBg, tokens) { v -> vm.updateSettings(true) { it.copy(dockNoIconBg = v) } }
        NeuCheckRow("УБРАТЬ КВАДРАТ ВОКРУГ КНОПКИ ПРИЛОЖЕНИЙ", settings.dockDrawerNoIconBg, tokens) { v -> vm.updateSettings(true) { it.copy(dockDrawerNoIconBg = v) } }

        NeuActionPill("✨ 100% Прозрачный Док (без фона и рамки)", tokens, isPrimary = settings.dockStyle == "transparent" || settings.dockOpacity == 0, modifier = Modifier.fillMaxWidth()) {
            vm.updateSettings(true) { it.copy(dockStyle = "transparent", dockOpacity = 0, dockNoIconBg = true, dockDrawerNoIconBg = true) }
        }

        NeuSectionLabel("ТЕМА И СТИЛЬ ОФОРМЛЕНИЯ ДОКА (9 СТИЛЕЙ)", tokens)
        dockStyles.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (k, lbl) ->
                    NeuChoiceChip(lbl, settings.dockStyle == k, tokens, Modifier.weight(1f)) {
                        vm.updateSettings(true) {
                            it.copy(
                                dockStyle = k,
                                dockOpacity = if (k == "transparent") 0 else if (it.dockOpacity == 0) 88 else it.dockOpacity
                            )
                        }
                    }
                }
            }
        }

        NeuSectionLabel("ФОРМА ЯЧЕЕК (КОГДА КВАДРАТЫ ВКЛЮЧЕНЫ)", tokens)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            NeuChoiceChip("Скругл.", settings.dockTileShape == "rounded", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(dockTileShape = "rounded") } }
            NeuChoiceChip("Круг", settings.dockTileShape == "circle", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(dockTileShape = "circle") } }
            NeuChoiceChip("Квадрат", settings.dockTileShape == "square", tokens, Modifier.weight(1f)) { vm.updateSettings(true) { it.copy(dockTileShape = "square") } }
        }

        NeuCheckRow("СВОИ ЦВЕТА ФОНА И РАМКИ ДОКА", settings.dockCustomColors, tokens) { v -> vm.updateSettings(true) { it.copy(dockCustomColors = v) } }
        if (settings.dockCustomColors) {
            Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NeuSectionLabel("Цвет фона Дока", tokens, dockBgInput)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    colorSwatches.take(6).forEach { hex ->
                        Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(parseHexColor(hex)).border(1.5.dp, Color.Gray, CircleShape).clickable {
                            dockBgInput = hex; vm.updateSettings(true) { it.copy(dockBgHex = hex) }
                        })
                    }
                }
                NeuInputField(dockBgInput, { v -> dockBgInput = v; if (v.matches(Regex("^#[0-9a-fA-F]{6}$"))) vm.updateSettings(true) { it.copy(dockBgHex = v) } }, "#202630", tokens)

                NeuSectionLabel("Цвет рамки / неона Дока", tokens, dockBorderInput)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    colorSwatches.drop(4).forEach { hex ->
                        Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(parseHexColor(hex)).border(1.5.dp, Color.Gray, CircleShape).clickable {
                            dockBorderInput = hex; vm.updateSettings(true) { it.copy(dockBorderHex = hex) }
                        })
                    }
                }
                NeuInputField(dockBorderInput, { v -> dockBorderInput = v; if (v.matches(Regex("^#[0-9a-fA-F]{6}$"))) vm.updateSettings(true) { it.copy(dockBorderHex = v) } }, "#007AFF", tokens)
            }
        }

        NeuSectionLabel("ГЕОМЕТРИЯ И СЕТКА ДОКА", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NeuSliderRow("ПРОЗРАЧНОСТЬ ДОКА (0% = БЕЗ ФОНА)", settings.dockOpacity.toFloat(), 0f..100f, "%", tokens) { v ->
                val pVal = v.roundToInt()
                vm.updateSettings { it.copy(dockOpacity = pVal, dockStyle = if (pVal == 0) "transparent" else if (it.dockStyle == "transparent") "pill" else it.dockStyle) }
            }
            NeuSliderRow("СТОЛБЦОВ В СЕТКЕ ДОКА", settings.dockCols.toFloat(), 3f..17f, "", tokens) { v -> vm.updateSettings { it.copy(dockCols = v.roundToInt()) } }
            NeuSliderRow("СТРОК В СЕТКЕ ДОКА", settings.dockRows.toFloat(), 1f..2f, "", tokens) { v -> vm.updateSettings { it.copy(dockRows = v.roundToInt()) } }
            NeuSliderRow("РАЗМЕР ИКОНОК В ДОКЕ", settings.dockIconSize.toFloat(), 16f..64f, "DP", tokens) { v -> vm.updateSettings { it.copy(dockIconSize = v.roundToInt()) } }
            NeuSliderRow("ИНТЕРВАЛ МЕЖДУ ИКОНКАМИ", settings.dockIconSpacing.toFloat(), 0f..20f, "DP", tokens) { v -> vm.updateSettings { it.copy(dockIconSpacing = v.roundToInt()) } }
            NeuSliderRow("СКРУГЛЕНИЕ ДОКА", settings.dockCornerRadiusDp.toFloat(), 0f..36f, "DP", tokens) { v -> vm.updateSettings { it.copy(dockCornerRadiusDp = v.roundToInt()) } }
            NeuSliderRow("ОТСТУП СЛЕВА/СПРАВА (ШИРИНА)", settings.dockMarginX.toFloat(), 0f..48f, "DP", tokens) { v -> vm.updateSettings { it.copy(dockMarginX = v.roundToInt()) } }
            NeuSliderRow("ВНУТРЕННЯЯ ВЫСОТА (ОТСТУП ВЕРХ/НИЗ)", settings.dockPaddingY.toFloat(), 2f..20f, "DP", tokens) { v -> vm.updateSettings { it.copy(dockPaddingY = v.roundToInt()) } }
            NeuSliderRow("ОТСТУП СНИЗУ ЭКРАНА", settings.dockPadBottomDp.toFloat(), 0f..40f, "DP", tokens) { v -> vm.updateSettings { it.copy(dockPadBottomDp = v.roundToInt()) } }
            NeuSliderRow("РАЗМЕР ШРИФТА ПОДПИСЕЙ ДОКА", settings.dockLabelFontSize.toFloat(), 8f..15f, "SP", tokens) { v -> vm.updateSettings { it.copy(dockLabelFontSize = v.roundToInt()) } }
        }

        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NeuCheckRow("Показывать рамку вокруг Дока", settings.dockShowBorder, tokens) { v -> vm.updateSettings(true) { it.copy(dockShowBorder = v) } }
            NeuCheckRow("Показывать подписи под иконками", settings.dockShowLabels, tokens) { v -> vm.updateSettings(true) { it.copy(dockShowLabels = v) } }
            NeuCheckRow("Показывать пустые ячейки «+» для добавления", settings.dockShowEmptyAdd, tokens) { v -> vm.updateSettings(true) { it.copy(dockShowEmptyAdd = v) } }
            NeuCheckRow("Показывать фоновые запущенные блоки", settings.dockShowRunning, tokens) { v -> vm.updateSettings(true) { it.copy(dockShowRunning = v) } }
            NeuCheckRow("Показывать кнопку диспетчера окон ⧉", settings.dockShowTasksBtn, tokens) { v -> vm.updateSettings(true) { it.copy(dockShowTasksBtn = v) } }
        }

        NeuSectionLabel("РАЗДЕЛИТЕЛЬНЫЕ ПОЛОСЫ МЕЖДУ ИКОНКАМИ", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val dCols = settings.dockCols.coerceIn(3, 17)
            val dRows = settings.dockRows.coerceIn(1, 2)
            val curDivs = settings.dockDividers.toSet()
            Text("Нажмите на промежуток «|» между ячейками:", color = tokens.textMuted, fontSize = 12.sp)
            for (r in 0 until dRows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (c in 0 until dCols) {
                        val slot = r * dCols + c
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(tokens.surfaceAlt.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${slot + 1}", color = tokens.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        if (c < dCols - 1) {
                            val active = curDivs.contains(slot)
                            Box(
                                modifier = Modifier
                                    .width(16.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) tokens.accent else tokens.inputBg)
                                    .border(1.dp, if (active) tokens.accent else tokens.borderColor, RoundedCornerShape(4.dp))
                                    .clickable {
                                        val next = if (active) curDivs - slot else curDivs + slot
                                        vm.updateSettings(true) { it.copy(dockDividers = next.toList().sorted()) }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("|", color = if (active) tokens.accentContrast else tokens.textMuted, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }

            NeuSectionLabel("ВИД ПОЛОСЫ", tokens)
            val divStyles = listOf("solid" to "Сплошная", "dashed" to "Пунктир", "dotted" to "Точки", "gradient" to "Градиент", "glow" to "Неон")
            divStyles.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { (k, lbl) ->
                        NeuChoiceChip(lbl, settings.dockDividerStyle == k, tokens, Modifier.weight(1f)) {
                            vm.updateSettings(true) { it.copy(dockDividerStyle = k) }
                        }
                    }
                    if (row.size == 2) Spacer(Modifier.weight(1f))
                }
            }

            NeuSliderRow("ВЫСОТА ПОЛОСЫ (% ОТ ИКОНКИ)", settings.dockDividerHeightPct.toFloat(), 20f..100f, "%", tokens) { v ->
                vm.updateSettings { it.copy(dockDividerHeightPct = v.roundToInt()) }
            }
            NeuSliderRow("ТОЛЩИНА ПОЛОСЫ", settings.dockDividerWidthDp.toFloat(), 1f..8f, "DP", tokens) { v ->
                vm.updateSettings { it.copy(dockDividerWidthDp = v.roundToInt()) }
            }
            NeuSliderRow("ПРОЗРАЧНОСТЬ ПОЛОСЫ", settings.dockDividerOpacity.toFloat(), 10f..100f, "%", tokens) { v ->
                vm.updateSettings { it.copy(dockDividerOpacity = v.roundToInt()) }
            }

            var divHexInput by remember(settings.dockDividerColorHex) { mutableStateOf(settings.dockDividerColorHex.uppercase()) }
            NeuSectionLabel("ЦВЕТ ПОЛОСЫ (ПУСТО = АВТО)", tokens, divHexInput.ifBlank { "АВТО" })
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                NeuActionPill("Авто", tokens) {
                    divHexInput = ""
                    vm.updateSettings(true) { it.copy(dockDividerColorHex = "") }
                }
                listOf("#FFFFFF", "#000000", "#007AFF", "#10B981", "#F43F5E", "#EAB308").forEach { hex ->
                    Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(parseHexColor(hex)).border(1.dp, Color.Gray, CircleShape).clickable {
                        divHexInput = hex
                        vm.updateSettings(true) { it.copy(dockDividerColorHex = hex) }
                    })
                }
            }
            NeuInputField(divHexInput, { v ->
                divHexInput = v
                if (v.isBlank() || v.matches(Regex("^#[0-9a-fA-F]{6}$"))) {
                    vm.updateSettings(true) { it.copy(dockDividerColorHex = v.trim()) }
                }
            }, "#FFFFFF или пусто", tokens)
        }

        NeuSectionLabel("КНОПКА ПРИЛОЖЕНИЙ (ПЕРЕМЕЩАЕМАЯ)", tokens)
        Column(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NeuCheckRow("ПОКАЗЫВАТЬ КНОПКУ ПРИЛОЖЕНИЙ", settings.appDrawerDockBtn, tokens) { v -> vm.setAppDrawerButtonVisible(v) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MenuItemIconBox(settings.appDrawerIcon, "drawer", "", 50.dp, tokens, bareIcon = settings.dockDrawerNoIconBg)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NeuActionPill("✨ Иконки", tokens, modifier = Modifier.weight(1f)) { showDrawerSvgPicker = true }
                        NeuActionPill("🖼 Фото", tokens, modifier = Modifier.weight(1f), onClick = onPickDrawerIconPhoto)
                        if (settings.appDrawerIcon.startsWith("file://") || settings.appDrawerIcon.startsWith("data:image/")) {
                            NeuActionPill("✂", tokens) { onCropDrawerIcon(settings.appDrawerIcon) }
                        }
                        NeuActionPill("Сброс", tokens) { drawerIconInput = ""; vm.updateDrawerIconEverywhere("") }
                    }
                    NeuInputField(drawerIconInput, { v -> drawerIconInput = v; vm.updateDrawerIconEverywhere(v.trim()) }, "URL, <svg> или эмодзи", tokens)
                }
            }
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
internal fun ManageItemsTab(vm: MenuViewModel, tokens: NeuThemeTokens, allItems: List<MenuItem>) {
    val parentId by vm.manageParentId.collectAsState()
    var filterQuery by remember { mutableStateOf("") }
    val path = remember(parentId, allItems) { vm.getCategoryPath(parentId) }
    val currentItems = remember(allItems, parentId, filterQuery) {
        val q = filterQuery.trim().lowercase()
        allItems.filter { it.parentId == parentId && (q.isEmpty() || it.title.lowercase().contains(q)) }
    }

    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            NeuActionPill("+ Папка", tokens, modifier = Modifier.weight(1f)) { vm.editingCategoryId.value = null; vm.categoryEditorParentId.value = parentId; vm.showCategoryEditor.value = true }
            NeuActionPill("+ .py", tokens, modifier = Modifier.weight(1f)) { vm.editingPythonId.value = null; vm.pythonEditorParentId.value = parentId; vm.showPythonEditor.value = true }
            NeuActionPill("+ Блок", tokens, isPrimary = true, modifier = Modifier.weight(1f)) { vm.editingBlockId.value = null; vm.blockEditorParentId.value = parentId; vm.prefillBlockCode.value = null; vm.showBlockEditor.value = true }
            NeuActionPill("+ Прил.", tokens, modifier = Modifier.weight(1f)) { vm.appPickerParentId.value = parentId; if (vm.installedApps.value.isEmpty()) vm.loadInstalledAppsAsync(); vm.showAppPicker.value = true }
            NeuActionPill("+ Виджет", tokens, modifier = Modifier.weight(1f)) { vm.loadInstalledWidgetsAsync(); vm.showWidgetPicker.value = true }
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
                            if (isCat) Text("${allItems.count { it.parentId == item.id }}", color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
    ) { Text(label, color = if (enabled) color else tokens.textMuted.copy(alpha = 0.35f), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
}
