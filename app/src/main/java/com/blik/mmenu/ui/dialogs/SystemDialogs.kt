package com.blik.mmenu.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.model.OpenWindowState
import com.blik.mmenu.ui.components.MenuItemIconBox
import com.blik.mmenu.ui.components.NeuActionPill
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.neuInset
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.util.AppShortcutsUtils
import com.blik.mmenu.util.ImageAndFileUtils
import com.blik.mmenu.util.SecurityUtils
import com.blik.mmenu.viewmodel.*
import kotlinx.coroutines.delay

@Composable
fun SearchModal(
    vm: MenuViewModel,
    tokens: NeuThemeTokens,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<MenuItem>>(emptyList()) }

    LaunchedEffect(query) {
        delay(100L)
        results = vm.searchItems(query)
    }

    NeuModalDialog("ПОИСК ПО МЕНЮ", tokens, onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NeuInputField(query, { query = it }, "Название блока, папки, приложения или текст...", tokens)

            if (query.isBlank() && results.isNotEmpty()) {
                NeuSectionLabel("НЕДАВНИЕ / БЫСТРЫЙ ДОСТУП", tokens)
            }

            if (results.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(20.dp), contentAlignment = Alignment.Center) {
                    Text("Ничего не найдено", color = tokens.textMuted, fontSize = 13.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(results, key = { it.id }) { item ->
                        val isCat = item.type == "category"
                        val pathNames = remember(item.parentId) {
                            vm.getCategoryPath(item.parentId).joinToString(" › ") { it.title }.ifBlank { "Рабочий стол" }
                        }
                        val kindLabel = when (item.type) {
                            "category" -> "📁 Папка"
                            "app" -> "📱 Приложение"
                            "python" -> "🐍 Python"
                            else -> "🧩 Блок"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.85f, depthScale = 0.65f)
                                .clickable {
                                    onDismiss()
                                    if (isCat) {
                                        vm.openCategoryFromAnywhere(item.id)
                                    } else {
                                        val lockedParent = vm.getCategoryPath(item.parentId).firstOrNull { vm.isItemLocked(it) }
                                        if (lockedParent != null) {
                                            vm.requestVaultUnlock(lockedParent) { vm.openItem(item.id) }
                                        } else {
                                            vm.openItem(item.id)
                                        }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MenuItemIconBox(item.icon, item.type, item.packageName, 30.dp, tokens)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = (if (vm.isItemLocked(item)) "🔒 " else "") + item.title,
                                    color = tokens.text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$kindLabel • $pathNames",
                                    color = tokens.textMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TaskSwitcherModal(
    vm: MenuViewModel,
    tokens: NeuThemeTokens,
    openWindows: List<OpenWindowState>,
    activeWindowId: String?,
    splitMode: Boolean,
    isWorkspaceOpen: Boolean,
    allItems: List<MenuItem>,
    onDismiss: () -> Unit
) {
    NeuModalDialog("ОТКРЫТЫЕ ОКНА", tokens, onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (openWindows.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(22.dp), contentAlignment = Alignment.Center) {
                    Text("Нет открытых окон", color = tokens.textMuted, fontSize = 13.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(openWindows, key = { it.itemId }) { win ->
                        val item = allItems.find { it.id == win.itemId } ?: return@items
                        val isActive = win.itemId == activeWindowId && isWorkspaceOpen
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .neuRaised(
                                    tokens,
                                    cornerRadius = tokens.radiusDp * 0.85f,
                                    depthScale = 0.65f,
                                    customBorder = if (isActive) tokens.accent else null
                                )
                                .clickable {
                                    onDismiss()
                                    vm.launchBlock(item.id)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MenuItemIconBox(item.icon, item.type, item.packageName, 28.dp, tokens)
                            Text(
                                text = item.title.ifBlank { "БЛОК" },
                                color = tokens.text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .neuRaised(tokens, cornerRadius = 8.dp, depthScale = 0.55f)
                                    .clickable { vm.closeBlockWindow(item.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("✕", color = tokens.danger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (openWindows.size >= 2) {
                    val splitLabel = if (splitMode && isWorkspaceOpen) "Отключить разделение экрана" else "Открыть 2 окна рядом (Split View)"
                    NeuActionPill("⧉ $splitLabel", tokens, isPrimary = true, modifier = Modifier.fillMaxWidth()) {
                        onDismiss()
                        vm.toggleSplitView(fromSwitcher = true)
                    }
                }
                NeuActionPill("✕ Закрыть все окна", tokens, isDanger = true, modifier = Modifier.fillMaxWidth()) {
                    vm.closeAllBlockWindows()
                    onDismiss()
                }
            }
        }
    }
}

@Composable
fun ActionSheetModal(
    vm: MenuViewModel,
    tokens: NeuThemeTokens,
    item: MenuItem,
    settings: MenuSettings,
    isRunning: Boolean,
    onExportSingleJson: (String) -> Unit,
    onExportSingleHtml: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val isCat = item.type == "category"
    val isApp = item.type == "app"
    val isPinned = settings.pinnedIds.contains(item.id)
    var showRenameApp by remember { mutableStateOf(false) }
    var renameDraft by remember(item.id) { mutableStateOf(item.title) }

    NeuModalDialog(item.title.ifBlank { "ДЕЙСТВИЯ" }, tokens, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SheetActionBtn(
                label = when {
                    isCat -> "📂 Открыть папку"
                    isApp -> "▶ Запустить приложение"
                    else -> "▶ Запустить блок"
                },
                tokens = tokens
            ) {
                onDismiss()
                vm.openItem(item.id)
            }

            if (isApp && item.packageName.isNotBlank()) {
                val ctx = LocalContext.current
                val shortcuts = remember(item.packageName) { AppShortcutsUtils.getAppShortcuts(ctx, item.packageName) }
                shortcuts.forEach { sc ->
                    SheetActionBtn("⚡ ${sc.label}", tokens) {
                        onDismiss()
                        AppShortcutsUtils.launchShortcut(ctx, item.packageName, sc.id)
                    }
                }
            }

            if (isRunning) {
                SheetActionBtn("✕ Закрыть фоновое окно", tokens) {
                    vm.closeBlockWindow(item.id)
                    onDismiss()
                }
            }

            if (item.type == "widget") {
                SheetActionBtn("✋ Переместить / Растянуть на экране", tokens) {
                    onDismiss()
                    vm.activeWidgetEditId.value = item.id
                }
                SheetActionBtn("📐 Задать размер цифрами", tokens) {
                    onDismiss()
                    vm.editingWidgetId.value = item.id
                }
            } else if (isApp || item.type == "settings" || item.type == "drawer" || item.type == "ram_boost" || item.type == "ram_boost") {
                SheetActionBtn("✎ Иконка, название и настройки", tokens) {
                    onDismiss()
                    vm.editingAppId.value = item.id
                    vm.showAppEditor.value = true
                }
            } else {
                SheetActionBtn("✎ Редактировать", tokens) {
                    onDismiss()
                    if (isCat) {
                        vm.editingCategoryId.value = item.id
                        vm.categoryEditorParentId.value = item.parentId
                        vm.showCategoryEditor.value = true
                    } else if (item.type == "python") {
                        vm.editingPythonId.value = item.id
                        vm.pythonEditorParentId.value = item.parentId
                        vm.showPythonEditor.value = true
                    } else {
                        vm.editingBlockId.value = item.id
                        vm.blockEditorParentId.value = item.parentId
                        vm.prefillBlockCode.value = null
                        vm.showBlockEditor.value = true
                    }
                }
            }

            if (item.type == "block") {
                SheetActionBtn("⧉ Дублировать блок", tokens) {
                    vm.duplicateBlock(item.id)
                    onDismiss()
                }
            }

            if (item.parentId == null && settings.desktopPageCount > 1) {
                val curP = item.page.coerceIn(0, settings.desktopPageCount - 1)
                if (curP > 0) {
                    SheetActionBtn("◀ Перенести на экран №${curP}", tokens) {
                        onDismiss()
                        vm.moveItemToDesktopPage(item.id, curP - 1)
                    }
                }
                if (curP < settings.desktopPageCount - 1) {
                    SheetActionBtn("▶ Перенести на экран №${curP + 2}", tokens) {
                        onDismiss()
                        vm.moveItemToDesktopPage(item.id, curP + 1)
                    }
                }
            }
            SheetActionBtn("📁 Переместить в папку...", tokens) {
                onDismiss()
                vm.moveTargetItemId.value = item.id
            }

            if (item.parentId == MenuViewModel.DOCK_PARENT_ID && item.dockSlot >= 0) {
                val dCols = settings.dockCols.coerceIn(3, 17)
                val colInRow = item.dockSlot % dCols
                val divs = settings.dockDividers.toSet()
                if (colInRow < dCols - 1) {
                    val hasRight = divs.contains(item.dockSlot)
                    SheetActionBtn(if (hasRight) "| Убрать разделитель справа" else "| Добавить разделитель справа", tokens) {
                        val next = if (hasRight) divs - item.dockSlot else divs + item.dockSlot
                        vm.updateSettings(true) { it.copy(dockDividers = next.toList().sorted()) }
                        onDismiss()
                    }
                }
                if (colInRow > 0) {
                    val leftSlot = item.dockSlot - 1
                    val hasLeft = divs.contains(leftSlot)
                    SheetActionBtn(if (hasLeft) "| Убрать разделитель слева" else "| Добавить разделитель слева", tokens) {
                        val next = if (hasLeft) divs - leftSlot else divs + leftSlot
                        vm.updateSettings(true) { it.copy(dockDividers = next.toList().sorted()) }
                        onDismiss()
                    }
                }
            }
            SheetActionBtn(if (isPinned) "📌 Убрать из Дока" else "📌 Закрепить в Док", tokens) {
                vm.togglePinItem(item.id)
                onDismiss()
            }

            SheetActionBtn(if (item.locked) "🔓 Снять защиту Сейфа" else "🔒 Поместить в Сейф", tokens) {
                vm.toggleLockItem(item.id)
                onDismiss()
            }

            SheetActionBtn(if (item.visible) "🙈 Скрыть с рабочего стола" else "👁 Показать на рабочем столе", tokens) {
                vm.toggleVisibleItem(item.id)
                onDismiss()
            }

            if (item.type == "block") {
                SheetActionBtn("📤 Экспорт блока (.json)", tokens) {
                    onDismiss()
                    onExportSingleJson(item.id)
                }
                SheetActionBtn("⬇ Скачать код (.html)", tokens) {
                    onDismiss()
                    onExportSingleHtml(item.title.ifBlank { "block" }, item.code)
                }
            }

            if (isApp && item.packageName.isNotBlank()) {
                val ctxDel = LocalContext.current
                val isSysOnly = remember(item.packageName) {
                    com.blik.mmenu.util.AppLauncherUtils.isSystemOnlyApp(ctxDel, item.packageName)
                }
                SheetActionBtn("🙈 Убрать только ярлык с экрана", tokens) {
                    vm.deleteItemById(item.id)
                    onDismiss()
                }
                if (!isSysOnly) {
                    SheetActionBtn("🗑 Удалить приложение полностью", tokens, danger = true) {
                        onDismiss()
                        vm.uninstallAppCompletely(item.packageName)
                    }
                }
                SheetActionBtn("ℹ О приложении (кэш / данные / отключить)", tokens) {
                    onDismiss()
                    com.blik.mmenu.util.AppLauncherUtils.openAppInfo(ctxDel, item.packageName)
                }
            } else {
                SheetActionBtn("🗑 Удалить", tokens, danger = true) {
                    vm.deleteItemById(item.id)
                    onDismiss()
                }
            }
        }
    }

    if (showRenameApp) {
        NeuModalDialog("ПЕРЕИМЕНОВАТЬ ЯРЛЫК", tokens, onDismiss = { showRenameApp = false }) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NeuInputField(renameDraft, { renameDraft = it }, "Название ярлыка", tokens)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeuActionPill("СОХРАНИТЬ", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                        val updated = item.copy(title = renameDraft.trim().ifBlank { item.title })
                        vm._items.value = vm._items.value.map { if (it.id == item.id) updated else it }
                        vm.db.upsertItem(updated)
                        showRenameApp = false
                        onDismiss()
                    }
                    NeuActionPill("ОТМЕНА", tokens, modifier = Modifier.weight(1f)) { showRenameApp = false }
                }
            }
        }
    }
}

@Composable
private fun SheetActionBtn(
    label: String,
    tokens: NeuThemeTokens,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.85f, depthScale = 0.65f)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            color = if (danger) tokens.danger else tokens.text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = tokens.fontFamily
        )
    }
}

@Composable
fun MoveTargetModal(
    vm: MenuViewModel,
    tokens: NeuThemeTokens,
    item: MenuItem,
    allItems: List<MenuItem>,
    onDismiss: () -> Unit
) {
    var selectedTarget by remember(item.id) { mutableStateOf(item.parentId) }

    NeuModalDialog("ПЕРЕМЕСТИТЬ В...", tokens, onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            NeuSectionLabel("ЦЕЛЕВАЯ КАТЕГОРИЯ", tokens)
            CategoryParentSelector(
                selectedParentId = selectedTarget,
                allItems = allItems,
                excludeCatId = if (item.type == "category") item.id else null,
                tokens = tokens
            ) { selectedTarget = it }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("ПЕРЕМЕСТИТЬ", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                    vm.moveItemToParent(item.id, selectedTarget)
                    onDismiss()
                }
                NeuActionPill("ОТМЕНА", tokens, modifier = Modifier.weight(1f), onClick = onDismiss)
            }
        }
    }
}

@Composable
fun ExportModal(
    filename: String,
    jsonContent: String,
    tokens: NeuThemeTokens,
    onDownload: (String, String) -> Unit,
    onCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var nameDraft by remember(filename) { mutableStateOf(filename) }

    NeuModalDialog("ЭКСПОРТ КОНФИГУРАЦИИ", tokens, onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NeuSectionLabel("ИМЯ ФАЙЛА", tokens)
            NeuInputField(nameDraft, { nameDraft = it }, "mmenu6-backup.json", tokens)

            NeuSectionLabel("JSON ДАННЫЕ", tokens)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 110.dp, max = 200.dp)
                    .neuInset(tokens)
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp)
            ) {
                Text(
                    text = jsonContent.take(8000) + if (jsonContent.length > 8000) "\n... (${jsonContent.length} байт)" else "",
                    color = tokens.textMuted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("⬇ СОХРАНИТЬ ФАЙЛ", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                    val safe = nameDraft.trim().ifBlank { "mmenu6-backup.json" }
                    onDownload(safe, jsonContent)
                }
                NeuActionPill("📋 КОПИРОВАТЬ", tokens, modifier = Modifier.weight(1f)) {
                    ImageAndFileUtils.copyToClipboard(context, jsonContent)
                    onCopied()
                }
            }
        }
    }
}

@Composable
fun ImportModal(
    vm: MenuViewModel,
    tokens: NeuThemeTokens,
    pickedFilePayload: Pair<String, String>?,
    isImporting: Boolean,
    onClearPickedFile: () -> Unit,
    onRequestPickFile: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var manualText by remember { mutableStateOf("") }
    var largeBufferPayload by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(pickedFilePayload) {
        if (pickedFilePayload != null) {
            largeBufferPayload = pickedFilePayload
            manualText = ""
            onClearPickedFile()
        }
    }

    val activeLarge = largeBufferPayload

    NeuModalDialog("ИМПОРТ КОНФИГУРАЦИИ / БЛОКА", tokens, onDismiss = { if (!isImporting) onDismiss() }) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("📁 Выбрать файл", tokens, modifier = Modifier.weight(1f), onClick = {
                    if (!isImporting) onRequestPickFile()
                })
                NeuActionPill("📋 Из буфера", tokens, modifier = Modifier.weight(1f)) {
                    if (!isImporting) {
                        val clip = ImageAndFileUtils.readFromClipboard(context)
                        if (clip.isNullOrBlank()) {
                            vm.showToast("Буфер обмена пуст")
                        } else if (clip.length > 6000) {
                            largeBufferPayload = "Буфер обмена" to clip
                            manualText = ""
                        } else {
                            largeBufferPayload = null
                            manualText = clip
                        }
                    }
                }
            }

            if (activeLarge != null) {
                val (srcLabel, contentStr) = activeLarge
                val kbSize = ImageAndFileUtils.formatBytes(contentStr.toByteArray(Charsets.UTF_8).size.toLong())
                Row(
                    modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("📄 $srcLabel", color = tokens.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Размер: $kbSize • готово к загрузке", color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    NeuActionPill("✕", tokens) { largeBufferPayload = null }
                }
            } else {
                NeuSectionLabel("ИЛИ ВВЕДИТЕ JSON / HTML ВРУЧНУЮ", tokens)
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 180.dp).neuInset(tokens).padding(10.dp)
                ) {
                    if (manualText.isEmpty()) {
                        Text("{\"settings\": ...} или <!DOCTYPE html>...", color = tokens.textMuted.copy(alpha = 0.6f), fontSize = 12.sp)
                    }
                    BasicTextField(
                        value = manualText,
                        onValueChange = { manualText = it },
                        textStyle = TextStyle(color = tokens.text, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                        cursorBrush = SolidColor(tokens.accent),
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill(
                    text = if (isImporting) "⏳ ЗАГРУЗКА..." else "ЗАГРУЗИТЬ",
                    tokens = tokens,
                    isPrimary = true,
                    modifier = Modifier.weight(1f)
                ) {
                    if (!isImporting) {
                        val payload = activeLarge?.second ?: manualText
                        val targetParent = if (vm.showSettingsModal.value) vm.manageParentId.value else vm.getActiveCategory()?.id
                        vm.importRawContent(payload, targetParent)
                    }
                }
                NeuActionPill("ОТМЕНА", tokens, modifier = Modifier.weight(1f)) {
                    if (!isImporting) onDismiss()
                }
            }
        }
    }
}

@Composable
fun ErrorConsoleModal(
    tokens: NeuThemeTokens,
    errors: List<String>,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    NeuModalDialog("ОШИБКИ JS В БЛОКЕ", tokens, onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (errors.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(20.dp), contentAlignment = Alignment.Center) {
                    Text("Ошибок нет", color = tokens.textMuted, fontSize = 13.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(errors) { err ->
                        Box(modifier = Modifier.fillMaxWidth().neuInset(tokens).padding(10.dp)) {
                            Text(err, color = tokens.danger, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
            NeuActionPill("Очистить лог", tokens, modifier = Modifier.fillMaxWidth(), onClick = onClear)
        }
    }
}

@Composable
fun PasswordSetupModal(
    vm: MenuViewModel,
    settings: MenuSettings,
    hasPassword: Boolean,
    tokens: NeuThemeTokens,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val bioAvailable = remember { SecurityUtils.canUseBiometric(context) }

    var lockMode by remember { mutableStateOf(settings.lockMode) }
    var pwd1 by remember { mutableStateOf("") }
    var pwd2 by remember { mutableStateOf("") }
    var autoLock by remember { mutableStateOf(settings.autoLockMode) }
    var bioEnabled by remember { mutableStateOf(settings.biometricEnabled) }
    var flagSecure by remember { mutableStateOf(settings.flagSecure) }
    var errorMsg by remember { mutableStateOf("") }

    NeuModalDialog("ЗАЩИТА ЛАУНЧЕРА (ВХОД)", tokens, onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeuChoiceChip("🔤 Пароль", lockMode == "password", tokens, Modifier.weight(1f)) { lockMode = "password" }
                NeuChoiceChip("🔢 PIN (4–8)", lockMode == "pin", tokens, Modifier.weight(1f)) { lockMode = "pin" }
            }

            NeuMaskedField(pwd1, { pwd1 = it; errorMsg = "" }, if (lockMode == "pin") "PIN-код (4–8 цифр)" else "Новый пароль (пусто — без смены)", tokens)
            NeuMaskedField(pwd2, { pwd2 = it; errorMsg = "" }, if (lockMode == "pin") "Повторите PIN-код" else "Повторите пароль", tokens)

            NeuSectionLabel("АВТОБЛОКИРОВКА", tokens)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("0" to "Выкл", "1" to "1 мин", "5" to "5 мин", "bg" to "Сворач.").forEach { (k, lbl) ->
                    NeuChoiceChip(lbl, autoLock == k, tokens, Modifier.weight(1f)) { autoLock = k }
                }
            }

            if (bioAvailable) {
                NeuCheckRow("ВХОД ПО ОТПЕЧАТКУ / FACE ID", bioEnabled, tokens) { bioEnabled = it }
            }
            NeuCheckRow("ЗАПРЕТ СКРИНШОТОВ (FLAG_SECURE)", flagSecure, tokens) { flagSecure = it }

            if (errorMsg.isNotEmpty()) {
                Text(errorMsg, color = tokens.danger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("OK", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                    if (pwd1.isNotEmpty() || pwd2.isNotEmpty()) {
                        if (lockMode == "pin" && !pwd1.matches(Regex("^\\d{4,8}$"))) {
                            errorMsg = "PIN должен содержать 4–8 цифр"
                            return@NeuActionPill
                        }
                        if (pwd1 != pwd2) {
                            errorMsg = "Коды не совпадают"
                            return@NeuActionPill
                        }
                    }
                    vm.setPassword(pwd1, lockMode, autoLock, bioEnabled, flagSecure)
                    vm.showToast("Настройки защиты сохранены")
                    onDismiss()
                }
                NeuActionPill("ОТМЕНА", tokens, modifier = Modifier.weight(1f), onClick = onDismiss)
            }

            NeuActionPill("🛡 Настроить отдельную защиту Сейфа", tokens, modifier = Modifier.fillMaxWidth()) {
                onDismiss()
                vm.showVaultSetupModal.value = true
            }

            if (hasPassword) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    NeuActionPill("🔒 Заблокировать", tokens, modifier = Modifier.weight(1f)) {
                        onDismiss()
                        vm.showSettingsModal.value = false
                        vm.lockAppNow()
                    }
                    NeuActionPill("Удалить защиту", tokens, isDanger = true, modifier = Modifier.weight(1f)) {
                        vm.removePassword()
                        onDismiss()
                    }
                }
            }
        }
    }
}

@Composable
fun VaultSetupModal(
    vm: MenuViewModel,
    settings: MenuSettings,
    hasVaultPassword: Boolean,
    tokens: NeuThemeTokens,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val bioAvailable = remember { SecurityUtils.canUseBiometric(context) }

    var lockMode by remember { mutableStateOf(settings.vaultLockMode) }
    var pwd1 by remember { mutableStateOf("") }
    var pwd2 by remember { mutableStateOf("") }
    var autoLock by remember { mutableStateOf(settings.vaultAutoLockMode) }
    var bioEnabled by remember { mutableStateOf(settings.vaultBiometricEnabled) }
    var errorMsg by remember { mutableStateOf("") }

    NeuModalDialog("🛡 ОТДЕЛЬНАЯ ЗАЩИТА СЕЙФА", tokens, onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Работает только для папок и блоков с замком 🔒, независимо от блокировки самого лаунчера.",
                color = tokens.textMuted,
                fontSize = 12.sp
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeuChoiceChip("🔢 PIN (4–8)", lockMode == "pin", tokens, Modifier.weight(1f)) { lockMode = "pin" }
                NeuChoiceChip("🔤 Пароль", lockMode == "password", tokens, Modifier.weight(1f)) { lockMode = "password" }
            }

            NeuMaskedField(
                pwd1,
                { pwd1 = it; errorMsg = "" },
                if (hasVaultPassword) {
                    if (lockMode == "pin") "Новый PIN Сейфа (пусто — без смены)" else "Новый пароль Сейфа (пусто — без смены)"
                } else {
                    if (lockMode == "pin") "PIN-код для Сейфа (4–8 цифр)" else "Пароль для Сейфа"
                },
                tokens
            )
            NeuMaskedField(
                pwd2,
                { pwd2 = it; errorMsg = "" },
                if (lockMode == "pin") "Повторите PIN-код" else "Повторите пароль",
                tokens
            )

            NeuSectionLabel("АВТОБЛОКИРОВКА СЕЙФА", tokens)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("0" to "Выкл", "1" to "1 мин", "5" to "5 мин", "bg" to "Сворач.").forEach { (k, lbl) ->
                    NeuChoiceChip(lbl, autoLock == k, tokens, Modifier.weight(1f)) { autoLock = k }
                }
            }

            if (bioAvailable) {
                NeuCheckRow("ОТКРЫВАТЬ СЕЙФ ПО ОТПЕЧАТКУ / FACE ID", bioEnabled, tokens) { bioEnabled = it }
            }

            if (errorMsg.isNotEmpty()) {
                Text(errorMsg, color = tokens.danger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NeuActionPill("СОХРАНИТЬ", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                    if (!hasVaultPassword && pwd1.isEmpty()) {
                        errorMsg = if (lockMode == "pin") "Введите PIN-код (4–8 цифр)" else "Введите пароль для Сейфа"
                        return@NeuActionPill
                    }
                    if (pwd1.isNotEmpty() || pwd2.isNotEmpty()) {
                        if (lockMode == "pin" && !pwd1.matches(Regex("^\\d{4,8}$"))) {
                            errorMsg = "PIN должен содержать 4–8 цифр"
                            return@NeuActionPill
                        }
                        if (pwd1 != pwd2) {
                            errorMsg = "Коды не совпадают"
                            return@NeuActionPill
                        }
                    }
                    vm.setVaultPassword(pwd1, lockMode, autoLock, bioEnabled)
                    vm.showToast("Защита Сейфа сохранена")
                    onDismiss()
                }
                NeuActionPill("ОТМЕНА", tokens, modifier = Modifier.weight(1f), onClick = onDismiss)
            }

            if (hasVaultPassword) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    NeuActionPill("🔒 Закрыть Сейф", tokens, modifier = Modifier.weight(1f)) {
                        vm.lockVaultNow()
                        onDismiss()
                    }
                    NeuActionPill("Удалить защиту", tokens, isDanger = true, modifier = Modifier.weight(1f)) {
                        vm.removeVaultPassword()
                        onDismiss()
                    }
                }
            }
        }
    }
}

@Composable
fun VaultPromptModal(
    vm: MenuViewModel,
    item: MenuItem,
    settings: MenuSettings,
    vaultPasswordHash: String,
    tokens: NeuThemeTokens,
    onRequestBiometric: () -> Unit
) {
    val useSeparate = vaultPasswordHash.isNotBlank()
    val isPin = (if (useSeparate) settings.vaultLockMode else settings.lockMode) == "pin"
    val bioEnabled = if (useSeparate) settings.vaultBiometricEnabled else settings.biometricEnabled
    var code by remember(item.id) { mutableStateOf("") }
    var err by remember(item.id) { mutableStateOf("") }

    LaunchedEffect(item.id) {
        if (bioEnabled) onRequestBiometric()
    }

    NeuModalDialog("🔒 ЛИЧНЫЙ СЕЙФ", tokens, onDismiss = { vm.dismissVaultPrompt() }) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "РАЗДЕЛ «${item.title}» ЗАЩИЩЁН",
                color = tokens.textMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            if (isPin) {
                PinDotsRow(code.length, tokens)
                PinPadGrid(
                    tokens = tokens,
                    onDigit = { d -> if (code.length < 8) { code += d; err = "" } },
                    onBackspace = { if (code.isNotEmpty()) code = code.dropLast(1) },
                    onOk = {
                        if (!vm.tryVaultUnlock(code)) {
                            err = "Неверный PIN-код"
                            code = ""
                        }
                    }
                )
            } else {
                NeuMaskedField(code, { code = it; err = "" }, "Введите пароль", tokens)
            }

            if (err.isNotEmpty()) {
                Text(err, color = tokens.danger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (!isPin) {
                    NeuActionPill("ОТКРЫТЬ", tokens, isPrimary = true, modifier = Modifier.weight(1f)) {
                        if (!vm.tryVaultUnlock(code)) err = "Неверный пароль"
                    }
                }
                if (bioEnabled) {
                    NeuActionPill("🫆 Биометрия", tokens, modifier = Modifier.weight(1f), onClick = onRequestBiometric)
                }
                NeuActionPill("ОТМЕНА", tokens, modifier = Modifier.weight(1f)) { vm.dismissVaultPrompt() }
            }
        }
    }
}

@Composable
fun FullLockScreenOverlay(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    onRequestBiometric: () -> Unit
) {
    val isPin = settings.lockMode == "pin"
    var code by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (settings.biometricEnabled) onRequestBiometric()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(18.dp)
                .neuRaised(tokens, cornerRadius = tokens.radiusDp * 1.45f)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "МЕНЮ ЗАЩИЩЕНО",
                color = tokens.text,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                fontFamily = tokens.fontFamily
            )
            Text(
                text = if (isPin) "ВВЕДИТЕ PIN-КОД ДЛЯ ДОСТУПА" else "ВВЕДИТЕ ПАРОЛЬ ДЛЯ ДОСТУПА",
                color = tokens.textMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )

            if (isPin) {
                PinDotsRow(code.length, tokens)
                PinPadGrid(
                    tokens = tokens,
                    onDigit = { d -> if (code.length < 8) { code += d; err = "" } },
                    onBackspace = { if (code.isNotEmpty()) code = code.dropLast(1) },
                    onOk = {
                        if (!vm.unlockAppWithCode(code)) {
                            err = "Неверный PIN-код"
                            code = ""
                        }
                    }
                )
            } else {
                NeuMaskedField(code, { code = it; err = "" }, "Пароль", tokens)
                NeuActionPill("ВОЙТИ", tokens, isPrimary = true, modifier = Modifier.fillMaxWidth()) {
                    if (!vm.unlockAppWithCode(code)) err = "Неверный пароль"
                }
            }

            if (err.isNotEmpty()) {
                Text(err, color = tokens.danger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            if (settings.biometricEnabled) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .neuRaised(tokens, cornerRadius = 26.dp, depthScale = 0.75f)
                        .clickable(onClick = onRequestBiometric),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Fingerprint, "Биометрия", tint = tokens.accent, modifier = Modifier.size(30.dp))
                }
            }
        }
    }
}

@Composable
private fun NeuMaskedField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    tokens: NeuThemeTokens
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .neuInset(tokens)
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = tokens.textMuted.copy(alpha = 0.7f), fontSize = 13.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            textStyle = TextStyle(color = tokens.text, fontSize = 15.sp, fontFamily = tokens.fontFamily),
            cursorBrush = SolidColor(tokens.accent),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PinDotsRow(filledCount: Int, tokens: NeuThemeTokens) {
    val count = filledCount.coerceIn(4, 8)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until count) {
            val filled = i < filledCount
            Box(
                modifier = Modifier
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(if (filled) tokens.accent else Color.Transparent)
                    .border(2.dp, if (filled) tokens.accent else tokens.textMuted, CircleShape)
            )
        }
    }
}

@Composable
private fun PinPadGrid(
    tokens: NeuThemeTokens,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onOk: () -> Unit
) {
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "✓")
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.widthIn(max = 260.dp).fillMaxWidth()
    ) {
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { k ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.9f, depthScale = 0.7f)
                            .clickable {
                                when (k) {
                                    "⌫" -> onBackspace()
                                    "✓" -> onOk()
                                    else -> onDigit(k)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = k,
                            color = if (k == "✓") tokens.success else tokens.text,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}


@Composable
fun GuideViewerModal(tokens: NeuThemeTokens, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val guideRaw = remember {
        runCatching {
            context.assets.open("bl_guide.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("Инструкция не найдена")
    }
    var gQuery by remember { mutableStateOf("") }
    val displayedGuide = remember(guideRaw, gQuery) {
        val q = gQuery.trim().lowercase()
        if (q.isEmpty()) guideRaw
        else guideRaw.split("\n\n").filter { it.lowercase().contains(q) }.joinToString("\n\n")
            .ifBlank { "По запросу «$gQuery» ничего не найдено" }
    }
    NeuModalDialog("📖 ИНСТРУКЦИЯ", tokens, wide = true, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NeuInputField(gQuery, { gQuery = it }, "🔍 Поиск по инструкции...", tokens)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 240.dp, max = 520.dp)
                    .neuInset(tokens)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(displayedGuide, color = tokens.text, fontSize = 13.sp, lineHeight = 19.sp, fontFamily = tokens.fontFamily)
            }
        }
    }
}
