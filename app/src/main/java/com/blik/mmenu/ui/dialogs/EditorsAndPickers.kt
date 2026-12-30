package com.blik.mmenu.ui.dialogs

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blik.mmenu.model.AppPresets
import com.blik.mmenu.model.CategorySettings
import com.blik.mmenu.model.InstalledAppInfo
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.ui.components.MenuItemIconBox
import com.blik.mmenu.ui.components.NeuActionPill
import com.blik.mmenu.ui.components.catalogKeyToVector
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.neuInset
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.ui.theme.parseHexColor
import com.blik.mmenu.util.AppLauncherUtils
import com.blik.mmenu.util.ImageAndFileUtils
import com.blik.mmenu.viewmodel.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun CategoryParentSelector(
    selectedParentId: String?,
    allItems: List<MenuItem>,
    excludeCatId: String?,
    tokens: NeuThemeTokens,
    onSelect: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val excluded = remember(excludeCatId, allItems) {
        if (excludeCatId == null) emptySet()
        else {
            val res = mutableSetOf(excludeCatId)
            val stack = ArrayDeque<String>().apply { add(excludeCatId) }
            while (stack.isNotEmpty()) {
                val id = stack.removeLast()
                allItems.filter { it.parentId == id }.forEach { ch ->
                    if (res.add(ch.id) && ch.type == "category") stack.add(ch.id)
                }
            }
            res
        }
    }

    val flatOptions = remember(allItems, excluded) {
        val out = mutableListOf<Pair<String?, String>>(null to "🏠 Рабочий стол (корень)", MenuViewModel.DOCK_PARENT_ID to "📌 Нижний док")
        fun walk(pid: String?, depth: Int) {
            allItems.filter { it.type == "category" && it.parentId == pid && !excluded.contains(it.id) }.forEach { cat ->
                val prefix = if (depth > 0) "  ".repeat(depth) + "↳ " else ""
                out.add(cat.id to "${prefix}📁 ${cat.title}")
                walk(cat.id, depth + 1)
            }
        }
        walk(null, 0)
        out
    }

    val currentLabel = flatOptions.find { it.first == selectedParentId }?.second ?: "🏠 Главное меню (корень)"

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .neuInset(tokens)
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(currentLabel, color = tokens.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("▾", color = tokens.textMuted, fontSize = 14.sp)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(tokens.surfaceAlt)
        ) {
            flatOptions.forEach { (id, lbl) ->
                DropdownMenuItem(
                    text = { Text(lbl, color = tokens.text, fontSize = 13.sp) },
                    onClick = {
                        onSelect(id)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun CategoryEditorDialog(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    allItems: List<MenuItem>,
    editCatId: String?,
    defaultParentId: String?,
    pickedIconDataUrl: String?,
    onClearPickedIcon: () -> Unit,
    onRequestPickPhoto: () -> Unit,
    onRequestCropIcon: (String) -> Unit = {},
) {
    val existing = remember(editCatId, allItems) {
        editCatId?.let { id -> allItems.find { it.id == id && it.type == "category" } }
    }
    val cs = existing?.catSettings

    var title by remember(editCatId) { mutableStateOf(existing?.title ?: "") }
    var parentId by remember(editCatId, defaultParentId) { mutableStateOf(existing?.parentId ?: defaultParentId) }
    var iconValue by remember(editCatId) { mutableStateOf(existing?.icon ?: "") }
    var iconInputText by remember(editCatId) {
        mutableStateOf(if ((existing?.icon?.startsWith("data:image/") == true || existing?.icon?.startsWith("file://") == true)) "" else (existing?.icon ?: ""))
    }
    var pinned by remember(editCatId) { mutableStateOf(existing != null && settings.pinnedIds.contains(existing.id)) }
    var locked by remember(editCatId) { mutableStateOf(existing?.locked ?: false) }

    var catStyle by remember(editCatId) { mutableStateOf(cs?.style ?: "inherit") }
    var catCols by remember(editCatId) { mutableStateOf(cs?.iconCols ?: "inherit") }
    var catShowIconsList by remember(editCatId) { mutableStateOf(cs?.showIconsInList ?: "inherit") }
    var customSizeOn by remember(editCatId) { mutableStateOf(cs?.iconSize != null) }
    var customSize by remember(editCatId) { mutableFloatStateOf((cs?.iconSize ?: settings.iconSize).toFloat()) }
    var customGapsOn by remember(editCatId) { mutableStateOf(cs?.iconGapX != null || cs?.iconGapY != null) }
    var customGapX by remember(editCatId) { mutableFloatStateOf((cs?.iconGapX ?: settings.iconGapX).toFloat()) }
    var customGapY by remember(editCatId) { mutableFloatStateOf((cs?.iconGapY ?: settings.iconGapY).toFloat()) }
    var catTheme by remember(editCatId) { mutableStateOf(cs?.theme ?: "inherit") }
    var customAccentOn by remember(editCatId) { mutableStateOf(!cs?.accent.isNullOrBlank()) }
    var customAccentHex by remember(editCatId) { mutableStateOf(cs?.accent?.takeIf { it.isNotBlank() } ?: settings.accent) }

    var showSvgPicker by remember { mutableStateOf(false) }

    LaunchedEffect(pickedIconDataUrl) {
        if (!pickedIconDataUrl.isNullOrBlank()) {
            iconValue = pickedIconDataUrl
            iconInputText = ""
            onClearPickedIcon()
        }
    }

    NeuModalDialog(
        title = if (existing != null) "НАСТРОЙКА КАТЕГОРИИ" else "НОВАЯ КАТЕГОРИЯ",
        tokens = tokens,
        onDismiss = { vm.showCategoryEditor.value = false }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            NeuSectionLabel("НАЗВАНИЕ КАТЕГОРИИ", tokens)
            NeuInputField(title, { title = it }, "Например: ИНСТРУМЕНТЫ", tokens)

            NeuSectionLabel("РАСПОЛОЖЕНИЕ", tokens)
            CategoryParentSelector(parentId, allItems, existing?.id, tokens) { parentId = it }

            NeuSectionLabel("ИКОНКА КАТЕГОРИИ", tokens)
            Row(
                modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MenuItemIconBox(iconValue, "category", "", 56.dp, tokens)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NeuActionPill("✨ Иконки", tokens) { showSvgPicker = true }
                        NeuActionPill("🖼 Фото", tokens, onClick = onRequestPickPhoto)
                        if (iconValue.startsWith("file://") || iconValue.startsWith("data:image/")) {
                            NeuActionPill("✂", tokens) { onRequestCropIcon(iconValue) }
                        }
                        NeuActionPill("Сброс", tokens) { iconValue = ""; iconInputText = "" }
                    }
                    NeuInputField(iconInputText, {
                        iconInputText = it
                        iconValue = it.trim()
                    }, "URL, <svg> или эмодзи", tokens)
                }
            }

            NeuCheckRow("📌 ЗАКРЕПИТЬ В НИЖНЕМ ДОКЕ", pinned, tokens) { pinned = it }
            NeuCheckRow("🔒 ЛИЧНЫЙ СЕЙФ (ТРЕБУЕТ КОД)", locked, tokens) { locked = it }

            NeuSectionLabel("НАСТРОЙКИ ОКНА ЭТОЙ КАТЕГОРИИ", tokens)
            Column(
                modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NeuSectionLabel("СТИЛЬ ВНУТРИ КАТЕГОРИИ", tokens)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("inherit" to "Авто", "free" to "Свободно", "icons" to "Сетка", "list" to "Список").forEach { (k, lbl) ->
                        NeuChoiceChip(lbl, catStyle == k, tokens, Modifier.weight(1f)) { catStyle = k }
                    }
                }

                NeuSectionLabel("КОЛОНОК В СЕТКЕ", tokens)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("inherit" to "По ум.", "auto" to "Авто", "3" to "3", "4" to "4", "5" to "5").forEach { (k, lbl) ->
                        NeuChoiceChip(lbl, catCols == k, tokens, Modifier.weight(1f)) { catCols = k }
                    }
                }

                NeuSectionLabel("ИКОНКИ В РЕЖИМЕ «СПИСОК»", tokens)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("inherit" to "По ум.", "yes" to "Показ.", "no" to "Скрыть").forEach { (k, lbl) ->
                        NeuChoiceChip(lbl, catShowIconsList == k, tokens, Modifier.weight(1f)) { catShowIconsList = k }
                    }
                }

                NeuCheckRow("СВОЙ РАЗМЕР ИКОНОК", customSizeOn, tokens) { customSizeOn = it }
                if (customSizeOn) {
                    NeuSliderRow("РАЗМЕР", customSize, 44f..96f, "DP", tokens) { customSize = it }
                }

                NeuCheckRow("СВОИ ОТСТУПЫ СЕТКИ", customGapsOn, tokens) { customGapsOn = it }
                if (customGapsOn) {
                    NeuSliderRow("ГОРИЗОНТАЛЬ", customGapX, 2f..32f, "DP", tokens) { customGapX = it }
                    NeuSliderRow("ВЕРТИКАЛЬ", customGapY, 4f..36f, "DP", tokens) { customGapY = it }
                }

                NeuSectionLabel("ТЕМА КАТЕГОРИИ", tokens)
                NeuChoiceChip("Общая (как в настройках)", catTheme == "inherit", tokens, Modifier.fillMaxWidth()) { catTheme = "inherit" }
                AppPresets.THEMES.entries.toList().chunked(2).forEach { rowEntries ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        rowEntries.forEach { (k, pal) ->
                            val dotSurf = parseHexColor(pal.surfaceHex)
                            val dotAcc = parseHexColor(pal.defaultAccent)
                            NeuChoiceChip(
                                label = pal.name,
                                selected = catTheme == k,
                                tokens = tokens,
                                modifier = Modifier.weight(1f),
                                leading = {
                                    Box(
                                        modifier = Modifier
                                            .size(13.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(dotSurf, dotAcc)))
                                            .border(1.dp, Color.Gray.copy(alpha = 0.5f), CircleShape)
                                    )
                                }
                            ) { catTheme = k }
                        }
                        if (rowEntries.size == 1) Spacer(Modifier.weight(1f))
                    }
                }

                NeuCheckRow("СВОЙ АКЦЕНТНЫЙ ЦВЕТ", customAccentOn, tokens) { customAccentOn = it }
                if (customAccentOn) {
                    NeuInputField(customAccentHex, { customAccentHex = it }, "#007AFF", tokens)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("СОХРАНИТЬ", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                    vm.saveCategory(
                        editId = existing?.id,
                        title = title,
                        parentId = parentId,
                        icon = iconValue,
                        pinned = pinned,
                        locked = locked,
                        catSettings = CategorySettings(
                            style = catStyle,
                            iconCols = catCols,
                            showIconsInList = catShowIconsList,
                            iconSize = if (customSizeOn) customSize.roundToInt() else null,
                            iconGapX = if (customGapsOn) customGapX.roundToInt() else null,
                            iconGapY = if (customGapsOn) customGapY.roundToInt() else null,
                            theme = catTheme,
                            accent = if (customAccentOn && customAccentHex.matches(Regex("^#[0-9a-fA-F]{6}$"))) customAccentHex else ""
                        )
                    )
                    vm.showCategoryEditor.value = false
                }
                NeuActionPill("ОТМЕНА", tokens, modifier = Modifier.weight(1f)) {
                    vm.showCategoryEditor.value = false
                }
            }
        }
    }

    if (showSvgPicker) {
        IconPickerDialog(tokens = tokens, onDismiss = { showSvgPicker = false }) { chosenVec ->
            iconValue = chosenVec
            iconInputText = ""
            showSvgPicker = false
        }
    }
}

@Composable
fun BlockEditorDialog(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    allItems: List<MenuItem>,
    editBlockId: String?,
    defaultParentId: String?,
    prefillCode: String?,
    pickedIconDataUrl: String?,
    pickedHtmlContent: Pair<String, String>?, // filename, content
    onClearPickedIcon: () -> Unit,
    onClearPickedHtml: () -> Unit,
    onRequestPickPhoto: () -> Unit,
    onRequestCropIcon: (String) -> Unit = {},
    onRequestPickHtml: () -> Unit,
    onExportSingleJson: (String) -> Unit,
    onExportSingleHtml: (String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val existing = remember(editBlockId, allItems) {
        editBlockId?.let { id -> allItems.find { it.id == id && it.type == "block" } }
    }

    var title by remember(editBlockId) { mutableStateOf(existing?.title ?: "") }
    var parentId by remember(editBlockId, defaultParentId) { mutableStateOf(existing?.parentId ?: defaultParentId) }
    var iconValue by remember(editBlockId) { mutableStateOf(existing?.icon ?: "") }
    var iconInputText by remember(editBlockId) {
        mutableStateOf(if ((existing?.icon?.startsWith("data:image/") == true || existing?.icon?.startsWith("file://") == true)) "" else (existing?.icon ?: ""))
    }
    var code by remember(editBlockId, prefillCode) { mutableStateOf(existing?.code ?: prefillCode ?: "") }
    var adaptTheme by remember(editBlockId) { mutableStateOf(existing?.adaptTheme ?: true) }
    var fullscreen by remember(editBlockId) { mutableStateOf(existing?.fullscreen ?: false) }
    var pinned by remember(editBlockId) { mutableStateOf(existing != null && settings.pinnedIds.contains(existing.id)) }
    var locked by remember(editBlockId) { mutableStateOf(existing?.locked ?: false) }
    var keepAliveInBg by remember(editBlockId) { mutableStateOf(existing?.keepAliveInBg ?: false) }

    var hasSavedData by remember(editBlockId) { mutableStateOf(false) }
    var showSvgPicker by remember { mutableStateOf(false) }
    var showWebLinkPrompt by remember { mutableStateOf(false) }
    var webLinkDraft by remember { mutableStateOf("https://") }

    LaunchedEffect(editBlockId) {
        if (editBlockId != null) {
            val loadedCode = withContext(Dispatchers.IO) { vm.db.loadItemCode(editBlockId) }
            if (code.isEmpty() && loadedCode.isNotEmpty()) code = loadedCode
            hasSavedData = withContext(Dispatchers.IO) { vm.db.hasBlockData(editBlockId) }
        }
    }
    LaunchedEffect(pickedIconDataUrl) {
        if (!pickedIconDataUrl.isNullOrBlank()) {
            iconValue = pickedIconDataUrl
            iconInputText = ""
            onClearPickedIcon()
        }
    }
    LaunchedEffect(pickedHtmlContent) {
        if (pickedHtmlContent != null) {
            val (fname, html) = pickedHtmlContent
            code = html
            if (title.isBlank()) {
                val m = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE).find(html)
                title = m?.groupValues?.getOrNull(1)?.trim() ?: fname.replace(Regex("\\.(html?|txt)$", RegexOption.IGNORE_CASE), "")
            }
            onClearPickedHtml()
        }
    }

    NeuModalDialog(
        title = if (existing != null) "РЕДАКТИРОВАТЬ БЛОК" else "НОВЫЙ БЛОК",
        tokens = tokens,
        wide = true,
        onDismiss = { vm.showBlockEditor.value = false }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NeuSectionLabel("НАЗВАНИЕ БЛОКА", tokens)
            NeuInputField(title, { title = it }, "Например: КАЛЬКУЛЯТОР или БЛОКНОТ", tokens)

            NeuSectionLabel("РАСПОЛОЖЕНИЕ (КАТЕГОРИЯ)", tokens)
            CategoryParentSelector(parentId, allItems, null, tokens) { parentId = it }

            NeuSectionLabel("ИКОНКА БЛОКА", tokens)
            Row(
                modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MenuItemIconBox(iconValue, "block", "", 56.dp, tokens)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NeuActionPill("✨ Иконки", tokens) { showSvgPicker = true }
                        NeuActionPill("🖼 Фото", tokens, onClick = onRequestPickPhoto)
                        if (iconValue.startsWith("file://") || iconValue.startsWith("data:image/")) {
                            NeuActionPill("✂", tokens) { onRequestCropIcon(iconValue) }
                        }
                        NeuActionPill("Сброс", tokens) { iconValue = ""; iconInputText = "" }
                    }
                    NeuInputField(iconInputText, {
                        iconInputText = it
                        iconValue = it.trim()
                    }, "URL, <svg> или эмодзи", tokens)
                }
            }

            NeuSectionLabel("КОД БЛОКА (HTML / CSS / JS)", tokens)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("📄 Шаблон", tokens, modifier = Modifier.weight(1f)) {
                    code = AppPresets.BLOCK_TEMPLATE
                    vm.showToast("Шаблон вставлен")
                }
                NeuActionPill("🌐 Ссылка", tokens, modifier = Modifier.weight(1f)) {
                    webLinkDraft = "https://"
                    showWebLinkPrompt = true
                }
                NeuActionPill("📁 HTML", tokens, modifier = Modifier.weight(1f), onClick = onRequestPickHtml)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("📋 Вставить", tokens, modifier = Modifier.weight(1f)) {
                    val clip = ImageAndFileUtils.readFromClipboard(context)
                    if (!clip.isNullOrBlank()) {
                        code = clip
                        vm.showToast("Код вставлен из буфера")
                    } else {
                        vm.showToast("Буфер обмена пуст")
                    }
                }
                NeuActionPill("Очистить", tokens, modifier = Modifier.weight(1f)) { code = "" }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 260.dp)
                    .neuInset(tokens)
                    .padding(12.dp)
            ) {
                if (code.isEmpty()) {
                    Text("Вставьте готовый HTML-файл или фрагмент кода (HTML + <style> + <script>)...", color = tokens.textMuted.copy(alpha = 0.6f), fontSize = 12.sp)
                }
                BasicTextField(
                    value = code,
                    onValueChange = { code = it },
                    textStyle = TextStyle(
                        color = tokens.text,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    ),
                    cursorBrush = SolidColor(tokens.accent),
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                )
            }

            NeuCheckRow("ПРИМЕНЯТЬ ТЕМУ И СТИЛЬ МЕНЮ ВНУТРИ БЛОКА", adaptTheme, tokens) { adaptTheme = it }
            NeuCheckRow("ПОЛНОЭКРАННЫЙ РЕЖИМ (СКРЫТЬ ПАНЕЛЬ)", fullscreen, tokens) { fullscreen = it }
            NeuCheckRow("⚡ НЕ УСЫПЛЯТЬ В ФОНЕ (ЧАТ / ТАЙМЕРЫ)", keepAliveInBg, tokens) { keepAliveInBg = it }
            NeuCheckRow("📌 ЗАКРЕПИТЬ В НИЖНЕМ ДОКЕ", pinned, tokens) { pinned = it }
            NeuCheckRow("🔒 ЛИЧНЫЙ СЕЙФ (ТРЕБУЕТ КОД)", locked, tokens) { locked = it }

            if (existing != null && hasSavedData) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Есть автосохранённые данные", color = tokens.textMuted, fontSize = 12.sp)
                    NeuActionPill("Сбросить данные", tokens, isDanger = true) {
                        scope.launch(Dispatchers.IO) { vm.db.deleteBlockData(existing.id) }
                        hasSavedData = false
                        vm.showToast("Данные блока очищены")
                    }
                }
            }

            if (existing != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    NeuActionPill("📤 Экспорт (.json)", tokens, modifier = Modifier.weight(1f)) {
                        onExportSingleJson(existing.id)
                    }
                    NeuActionPill("⬇ Скачать (.html)", tokens, modifier = Modifier.weight(1f)) {
                        onExportSingleHtml(existing.title.ifBlank { "block" }, code)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("СОХРАНИТЬ", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                    if (code.isBlank()) {
                        vm.showToast("Вставьте код блока")
                        return@NeuActionPill
                    }
                    vm.saveBlock(existing?.id, title, parentId, iconValue, code, adaptTheme, fullscreen, pinned, locked, keepAliveInBg)
                    vm.showBlockEditor.value = false
                }
                NeuActionPill("ОТМЕНА", tokens, modifier = Modifier.weight(1f)) {
                    vm.showBlockEditor.value = false
                }
            }
        }
    }

    if (showSvgPicker) {
        IconPickerDialog(tokens = tokens, onDismiss = { showSvgPicker = false }) { chosenVec ->
            iconValue = chosenVec
            iconInputText = ""
            showSvgPicker = false
        }
    }

    if (showWebLinkPrompt) {
        NeuModalDialog("ВСТАВИТЬ ССЫЛКУ", tokens, onDismiss = { showWebLinkPrompt = false }) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NeuInputField(webLinkDraft, { webLinkDraft = it }, "https://example.com", tokens)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeuActionPill("ВСТАВИТЬ", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                        val url = webLinkDraft.trim()
                        if (url.startsWith("http://") || url.startsWith("https://")) {
                            if (title.isBlank()) {
                                runCatching { title = java.net.URL(url).host.removePrefix("www.") }
                            }
                            code = """<div style="display:flex;flex-direction:column;height:100vh;margin:-14px;"><div style="padding:8px 12px;display:flex;justify-content:space-between;align-items:center;gap:8px;border-bottom:1px solid var(--border-subtle);"><span style="font-size:12px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">$url</span><a href="$url" target="_blank" style="font-size:12px;font-weight:700;">Открыть ↗</a></div><iframe src="$url" style="flex:1;width:100%;border:none;background:#fff;"></iframe></div>"""
                            showWebLinkPrompt = false
                        } else {
                            vm.showToast("Введите ссылку с https://")
                        }
                    }
                    NeuActionPill("ОТМЕНА", tokens, modifier = Modifier.weight(1f)) { showWebLinkPrompt = false }
                }
            }
        }
    }
}

@Composable
fun IconPickerDialog(
    tokens: NeuThemeTokens,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val swatches = remember { listOf("#007aff", "#10b981", "#eab308", "#f43f5e", "#a855f7", "#00b4d8", "#ffffff", "#8d99ab") }
    var selectedHex by remember { mutableStateOf(tokens.accentHex) }

    NeuModalDialog("БИБЛИОТЕКА ИКОНОК", tokens, onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                swatches.forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(hex))
                            .border(2.dp, if (selectedHex.equals(hex, true)) tokens.text else Color.Transparent, CircleShape)
                            .clickable { selectedHex = hex }
                    )
                }
            }
            val tint = parseHexColor(selectedHex, tokens.accent)
            LazyVerticalGrid(
                columns = GridCells.Adaptive(54.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 360.dp)
            ) {
                items(AppPresets.SVG_CATALOG) { (key, _) ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.8f, depthScale = 0.65f)
                            .clickable { onSelect("vec:$key|$selectedHex") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(catalogKeyToVector(key), key, tint = tint, modifier = Modifier.size(26.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun AppPickerDialog(
    vm: MenuViewModel,
    tokens: NeuThemeTokens,
    apps: List<InstalledAppInfo>,
    isLoading: Boolean,
    targetParentId: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selectedPkgs by remember { mutableStateOf<Set<String>>(emptySet()) }

    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    NeuModalDialog("ПРИЛОЖЕНИЯ ANDROID", tokens, onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NeuInputField(query, { query = it }, "🔍 Поиск установленных приложений...", tokens)

            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    Text("Сканирование приложений...", color = tokens.textMuted, fontSize = 13.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val isSelected = selectedPkgs.contains(app.packageName)
                        val bmp = remember(app.packageName) {
                            AppLauncherUtils.getAppIconBitmap(context, app.packageName)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .neuRaised(
                                    tokens,
                                    cornerRadius = tokens.radiusDp * 0.85f,
                                    depthScale = 0.65f,
                                    customBorder = if (isSelected) tokens.accent else null
                                )
                                .clickable {
                                    selectedPkgs = if (isSelected) selectedPkgs - app.packageName else selectedPkgs + app.packageName
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, color = tokens.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.packageName, color = tokens.textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) tokens.accent else tokens.inputBg)
                                    .border(1.dp, tokens.borderColor, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) Icon(Icons.Rounded.Check, null, tint = tokens.accentContrast, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill(
                    text = if (selectedPkgs.isEmpty()) "ВЫБЕРИТЕ" else "ДОБАВИТЬ (${selectedPkgs.size})",
                    tokens = tokens,
                    isPrimary = selectedPkgs.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    if (selectedPkgs.isNotEmpty()) {
                        val chosen = apps.filter { selectedPkgs.contains(it.packageName) }
                        vm.addAndroidApps(chosen, targetParentId)
                        onDismiss()
                    }
                }
                NeuActionPill("ОТМЕНА", tokens, modifier = Modifier.weight(1f), onClick = onDismiss)
            }
        }
    }
}

@Composable
fun AppItemEditorDialog(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    allItems: List<MenuItem>,
    editAppId: String,
    pickedIconDataUrl: String?,
    onClearPickedIcon: () -> Unit,
    onRequestPickPhoto: () -> Unit,
    onRequestCropIcon: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val existing = remember(editAppId, allItems) {
        allItems.find { it.id == editAppId && (it.type == "app" || it.type == "drawer" || it.type == "settings" || it.type == "ram_boost" || it.type == "ram_boost") }
    } ?: return

    var title by remember(editAppId) { mutableStateOf(existing.title) }
    var parentId by remember(editAppId) { mutableStateOf(existing.parentId) }
    var iconValue by remember(editAppId) { mutableStateOf(existing.icon) }
    var iconInputText by remember(editAppId) {
        mutableStateOf(if (existing.icon.startsWith("data:image/") || existing.icon.startsWith("file://")) "" else existing.icon)
    }
    var pinned by remember(editAppId) { mutableStateOf(settings.pinnedIds.contains(existing.id)) }
    var locked by remember(editAppId) { mutableStateOf(existing.locked) }
    var showSvgPicker by remember { mutableStateOf(false) }

    LaunchedEffect(pickedIconDataUrl) {
        if (!pickedIconDataUrl.isNullOrBlank()) {
            iconValue = pickedIconDataUrl
            iconInputText = ""
            onClearPickedIcon()
        }
    }

    NeuModalDialog("НАСТРОЙКА ЯРЛЫКА ПРИЛОЖЕНИЯ", tokens, onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            NeuSectionLabel("НАЗВАНИЕ", tokens)
            NeuInputField(title, { title = it }, existing.title, tokens)

            NeuSectionLabel("РАСПОЛОЖЕНИЕ (ПАПКА)", tokens)
            CategoryParentSelector(parentId, allItems, null, tokens) { parentId = it }

            NeuSectionLabel("СВОЯ ИКОНКА (ПУСТО = РОДНАЯ ИКОНКА ANDROID)", tokens)
            Row(
                modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MenuItemIconBox(iconValue, existing.type, existing.packageName, 56.dp, tokens)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NeuActionPill("✨ Иконки", tokens) { showSvgPicker = true }
                        NeuActionPill("🖼 Фото", tokens, onClick = onRequestPickPhoto)
                        if (iconValue.startsWith("file://") || iconValue.startsWith("data:image/")) {
                            NeuActionPill("✂", tokens) { onRequestCropIcon(iconValue) }
                        }
                        NeuActionPill("Сброс", tokens) { iconValue = ""; iconInputText = "" }
                    }
                    NeuInputField(iconInputText, {
                        iconInputText = it
                        iconValue = it.trim()
                    }, "URL, <svg> или эмодзи", tokens)
                }
            }

            NeuCheckRow("📌 ЗАКРЕПИТЬ В НИЖНЕМ ДОКЕ", pinned, tokens) { pinned = it }
            NeuCheckRow("🔒 ЛИЧНЫЙ СЕЙФ (ТРЕБУЕТ КОД)", locked, tokens) { locked = it }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("СОХРАНИТЬ", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                    vm.saveAndroidAppItem(existing.id, title, parentId, iconValue, pinned, locked)
                    onDismiss()
                }
                NeuActionPill("ОТМЕНА", tokens, modifier = Modifier.weight(1f), onClick = onDismiss)
            }
        }
    }

    if (showSvgPicker) {
        IconPickerDialog(tokens = tokens, onDismiss = { showSvgPicker = false }) { chosenVec ->
            iconValue = chosenVec
            iconInputText = ""
            showSvgPicker = false
        }
    }
}

@Composable
fun WidgetPickerDialog(
    tokens: NeuThemeTokens,
    widgets: List<com.blik.mmenu.model.WidgetProviderItem>,
    isLoading: Boolean,
    onSelectWidget: (com.blik.mmenu.model.WidgetProviderItem) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var expandedPkg by remember { mutableStateOf<String?>(null) }

    val grouped = remember(widgets, query) {
        val q = query.trim().lowercase()
        val filtered = if (q.isEmpty()) widgets
        else widgets.filter { it.label.lowercase().contains(q) || it.appLabel.lowercase().contains(q) }
        filtered.groupBy { it.providerPackage }.entries.map { (pkg, list) ->
            Triple(pkg, list.first().appLabel, list)
        }
    }

    NeuModalDialog("ВИДЖЕТЫ", tokens, onDismiss = onDismiss, wide = true) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NeuInputField(query, { query = it }, "🔍 Виджеты...", tokens)

            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                    Text("Поиск виджетов...", color = tokens.textMuted, fontSize = 14.sp)
                }
            } else if (grouped.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    Text("Виджеты не найдены", color = tokens.textMuted, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(grouped, key = { it.first }) { (pkg, appLabel, wList) ->
                        val isExpanded = expandedPkg == pkg || query.isNotBlank()
                        val cachedAppIcon = remember(pkg) { AppLauncherUtils.getCachedAppIcon(pkg) }
                        val appIconBmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = cachedAppIcon, pkg) {
                            if (value == null) {
                                value = withContext(Dispatchers.IO) { AppLauncherUtils.getAppIconBitmap(context, pkg) }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .neuRaised(tokens, cornerRadius = tokens.radiusDp * 1.15f, depthScale = 0.65f)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Шапка группы приложения (иконка + название + кол-во виджетов + стрелка ⌄/⌃)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedPkg = if (expandedPkg == pkg) null else pkg },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (appIconBmp != null) {
                                    Image(
                                        bitmap = appIconBmp!!,
                                        contentDescription = appLabel,
                                        modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.size(42.dp).neuInset(tokens),
                                        contentAlignment = Alignment.Center
                                    ) { Text("⊞", color = tokens.accent, fontSize = 18.sp) }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = appLabel,
                                        color = tokens.text,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val cnt = wList.size
                                    val word = when {
                                        cnt % 10 == 1 && cnt % 100 != 11 -> "виджет"
                                        cnt % 10 in 2..4 && cnt % 100 !in 12..14 -> "виджета"
                                        else -> "виджетов"
                                    }
                                    Text("$cnt $word", color = tokens.textMuted, fontSize = 12.sp)
                                }

                                Text(
                                    text = if (isExpanded) "⌃" else "⌄",
                                    color = tokens.textMuted,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Развёрнутый список виджетов этого приложения с превью и размерами
                            if (isExpanded) {
                                wList.forEach { w ->
                                    val pKey = "${w.providerPackage}/${w.providerClass}"
                                    val cachedPrev = remember(pKey) { com.blik.mmenu.util.WidgetUtils.getCachedPreview(pKey) }
                                    val prevBmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = cachedPrev, pKey) {
                                        if (value == null) {
                                            value = withContext(Dispatchers.IO) {
                                                com.blik.mmenu.util.WidgetUtils.loadWidgetPreviewBitmap(context, w.providerPackage, w.providerClass)
                                            }
                                        }
                                    }

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(tokens.radiusDp))
                                            .background(tokens.inputBg.copy(alpha = 0.55f))
                                            .clickable { onSelectWidget(w) }
                                            .padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (prevBmp != null) {
                                            Image(
                                                bitmap = prevBmp!!,
                                                contentDescription = w.label,
                                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 72.dp, max = 160.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                        }
                                        Text(
                                            text = w.label,
                                            color = tokens.text,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${w.minCols} × ${w.minRows}",
                                            color = tokens.textMuted,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WidgetResizeDialog(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    item: MenuItem,
    onDismiss: () -> Unit
) {
    val maxC = settings.desktopCols.coerceIn(2, 12)
    val maxR = settings.desktopRows.coerceIn(3, 16)
    var cols by remember(item.id) { mutableFloatStateOf(item.spanCols.coerceIn(1, maxC).toFloat()) }
    var rows by remember(item.id) { mutableFloatStateOf(item.spanRows.coerceIn(1, maxR).toFloat()) }

    NeuModalDialog("РАЗМЕР ВИДЖЕТА: ${item.title}", tokens, onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            NeuSliderRow("ШИРИНА (СТОЛБЦОВ)", cols, 1f..maxC.toFloat(), "", tokens) { cols = it }
            NeuSliderRow("ВЫСОТА (СТРОК)", rows, 1f..maxR.toFloat(), "", tokens) { rows = it }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("ПРИМЕНИТЬ", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                    vm.updateWidgetSpan(item.id, cols.roundToInt(), rows.roundToInt())
                    onDismiss()
                }
                NeuActionPill("ОТМЕНА", tokens, modifier = Modifier.weight(1f), onClick = onDismiss)
            }
        }
    }
}

@Composable
fun PythonEditorDialog(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    allItems: List<MenuItem>,
    editPythonId: String?,
    defaultParentId: String?,
    pickedIconDataUrl: String?,
    pickedPyContent: Pair<String, String>?,
    onClearPickedIcon: () -> Unit,
    onClearPickedPy: () -> Unit,
    onRequestPickPhoto: () -> Unit,
    onRequestCropIcon: (String) -> Unit = {},
    onRequestPickPyFile: () -> Unit,
    onExportSinglePy: (String, String) -> Unit
) {
    val context = LocalContext.current
    val existing = remember(editPythonId, allItems) {
        editPythonId?.let { id -> allItems.find { it.id == id && it.type == "python" } }
    }

    var title by remember(editPythonId) { mutableStateOf(existing?.title ?: "") }
    var parentId by remember(editPythonId, defaultParentId) { mutableStateOf(existing?.parentId ?: defaultParentId) }
    var iconValue by remember(editPythonId) { mutableStateOf(existing?.icon ?: "") }
    var iconInputText by remember(editPythonId) {
        mutableStateOf(if ((existing?.icon?.startsWith("data:image/") == true || existing?.icon?.startsWith("file://") == true)) "" else (existing?.icon ?: ""))
    }
    var code by remember(editPythonId) { mutableStateOf(existing?.code ?: "") }
    var pythonMode by remember(editPythonId) { mutableStateOf(existing?.pythonMode ?: "builtin") }
    var pinned by remember(editPythonId) { mutableStateOf(existing != null && settings.pinnedIds.contains(existing.id)) }
    var locked by remember(editPythonId) { mutableStateOf(existing?.locked ?: false) }
    var showSvgPicker by remember { mutableStateOf(false) }

    LaunchedEffect(editPythonId) {
        if (editPythonId != null) {
            val loadedCode = withContext(Dispatchers.IO) { vm.db.loadItemCode(editPythonId) }
            if (code.isEmpty() && loadedCode.isNotEmpty()) code = loadedCode
        }
    }

    LaunchedEffect(pickedIconDataUrl) {
        if (!pickedIconDataUrl.isNullOrBlank()) {
            iconValue = pickedIconDataUrl
            iconInputText = ""
            onClearPickedIcon()
        }
    }
    LaunchedEffect(pickedPyContent) {
        if (pickedPyContent != null) {
            val (fname, pyCode) = pickedPyContent
            code = pyCode
            if (title.isBlank()) title = fname.replace(Regex("\\.py$", RegexOption.IGNORE_CASE), "")
            onClearPickedPy()
        }
    }

    NeuModalDialog(
        title = if (existing != null) "РЕДАКТИРОВАТЬ PYTHON (.PY)" else "НОВЫЙ PYTHON-БЛОК",
        tokens = tokens,
        wide = true,
        onDismiss = { vm.showPythonEditor.value = false }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NeuSectionLabel("НАЗВАНИЕ БЛОКА", tokens)
            NeuInputField(title, { title = it }, "Например: ПАРСЕР или КАЛЬКУЛЯТОР", tokens)

            NeuSectionLabel("РАСПОЛОЖЕНИЕ (ПАПКА)", tokens)
            CategoryParentSelector(parentId, allItems, null, tokens) { parentId = it }

            NeuSectionLabel("ИКОНКА БЛОКА", tokens)
            Row(
                modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MenuItemIconBox(iconValue, "python", "", 56.dp, tokens)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NeuActionPill("✨ Иконки", tokens) { showSvgPicker = true }
                        NeuActionPill("🖼 Фото", tokens, onClick = onRequestPickPhoto)
                        if (iconValue.startsWith("file://") || iconValue.startsWith("data:image/")) {
                            NeuActionPill("✂", tokens) { onRequestCropIcon(iconValue) }
                        }
                        NeuActionPill("Сброс", tokens) { iconValue = ""; iconInputText = "" }
                    }
                    NeuInputField(iconInputText, { iconInputText = it; iconValue = it.trim() }, "URL, <svg> или эмодзи", tokens)
                }
            }

            NeuSectionLabel("РЕЖИМ ЗАПУСКА PYTHON", tokens)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                NeuChoiceChip("🐍 Встроенный", pythonMode == "builtin", tokens, Modifier.weight(1f)) { pythonMode = "builtin" }
                NeuChoiceChip("💻 Termux (окно)", pythonMode == "termux_bg", tokens, Modifier.weight(1f)) { pythonMode = "termux_bg" }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                NeuChoiceChip("🖥 Termux (терм.)", pythonMode == "termux_ui", tokens, Modifier.weight(1f)) { pythonMode = "termux_ui" }
                NeuChoiceChip("📱 Pydroid 3", pythonMode == "pydroid3", tokens, Modifier.weight(1f)) { pythonMode = "pydroid3" }
            }
            if (pythonMode == "termux_bg") {
                NeuActionPill("📋 Скопировать команду сервера для Termux", tokens, modifier = Modifier.fillMaxWidth()) {
                    ImageAndFileUtils.copyToClipboard(context, AppPresets.TERMUX_HTTP_RUNNER_CMD)
                    vm.showToast("Команда скопирована — запустите в Termux")
                }
            }

            NeuSectionLabel("КОД PYTHON (.PY)", tokens)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("📄 Шаблон", tokens, modifier = Modifier.weight(1f)) {
                    code = AppPresets.PYTHON_TEMPLATE
                    vm.showToast("Шаблон Python вставлен")
                }
                NeuActionPill("📁 .py файл", tokens, modifier = Modifier.weight(1f), onClick = onRequestPickPyFile)
                NeuActionPill("📋 Вставить", tokens, modifier = Modifier.weight(1f)) {
                    val clip = ImageAndFileUtils.readFromClipboard(context)
                    if (!clip.isNullOrBlank()) { code = clip; vm.showToast("Вставлено из буфера") }
                    else vm.showToast("Буфер пуст")
                }
                NeuActionPill("✕", tokens) { code = "" }
            }

            Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 260.dp).neuInset(tokens).padding(12.dp)
            ) {
                if (code.isEmpty()) {
                    Text("print('Hello from blLauncher Python!')", color = tokens.textMuted.copy(alpha = 0.6f), fontSize = 12.sp)
                }
                BasicTextField(
                    value = code,
                    onValueChange = { code = it },
                    textStyle = TextStyle(color = tokens.text, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(tokens.accent),
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                )
            }

            NeuCheckRow("📌 ЗАКРЕПИТЬ В НИЖНЕМ ДОКЕ", pinned, tokens) { pinned = it }
            NeuCheckRow("🔒 ЛИЧНЫЙ СЕЙФ (ТРЕБУЕТ КОД)", locked, tokens) { locked = it }

            if (existing != null) {
                NeuActionPill("⬇ Скачать скрипт (.py)", tokens, modifier = Modifier.fillMaxWidth()) {
                    onExportSinglePy(existing.title.ifBlank { "script" }, code)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("СОХРАНИТЬ", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                    if (code.isBlank()) {
                        vm.showToast("Введите код Python")
                        return@NeuActionPill
                    }
                    vm.savePythonBlock(existing?.id, title, parentId, iconValue, code, pythonMode, pinned, locked)
                    vm.showPythonEditor.value = false
                }
                NeuActionPill("ОТМЕНА", tokens, modifier = Modifier.weight(1f)) {
                    vm.showPythonEditor.value = false
                }
            }
        }
    }

    if (showSvgPicker) {
        IconPickerDialog(tokens = tokens, onDismiss = { showSvgPicker = false }) { chosenVec ->
            iconValue = chosenVec
            iconInputText = ""
            showSvgPicker = false
        }
    }
}
