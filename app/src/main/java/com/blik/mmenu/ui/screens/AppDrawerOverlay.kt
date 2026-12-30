package com.blik.mmenu.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.blik.mmenu.model.InstalledAppInfo
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.ui.components.MenuItemIconBox
import com.blik.mmenu.ui.components.NeuActionPill
import com.blik.mmenu.ui.components.NeuCircleIconButton
import com.blik.mmenu.ui.dialogs.NeuInputField
import com.blik.mmenu.ui.dialogs.NeuModalDialog
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.neuInset
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.util.AppLauncherUtils
import com.blik.mmenu.util.DeviceStatsUtils
import com.blik.mmenu.util.HardwareBridgeUtils
import com.blik.mmenu.viewmodel.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private sealed class StartEntry(val key: String, val label: String) {
    class App(val app: InstalledAppInfo) : StartEntry("app:${app.packageName}", app.label)
    class Item(val item: MenuItem) : StartEntry("item:${item.id}", item.title)
}

@Composable
fun AppDrawerOverlay(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    apps: List<InstalledAppInfo>,
    isLoading: Boolean,
    targetParentId: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val allItems by vm.items.collectAsState()

    var query by remember { mutableStateOf("") }
    var longPressedApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    var draggingApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var draggingRootPos by remember { mutableStateOf(Offset.Zero) }
    var isDraggingOntoDesktop by remember { mutableStateOf(false) }

    val blockAndCatItems = remember(allItems, settings.appMenuIncludeBlocks) {
        if (!settings.appMenuIncludeBlocks) emptyList()
        else allItems.filter { it.visible && (it.type == "block" || it.type == "python" || it.type == "category") }
    }

    val combinedEntries = remember(apps, blockAndCatItems, query) {
        val q = query.trim().lowercase()
        val fApps = if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
        val fItems = if (q.isEmpty()) blockAndCatItems else blockAndCatItems.filter { it.title.lowercase().contains(q) }
        (fItems.map { StartEntry.Item(it) } + fApps.map { StartEntry.App(it) }).sortedBy { it.label.lowercase() }
    }

    val filteredAppsOnly = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    val menuAlpha = (settings.appMenuOpacity.coerceIn(0, 100) / 100f)
    val menuFontSp = (settings.appMenuFontSize.coerceIn(9, 18) / tokens.uiScale).sp

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val rootW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val rootH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val onAppDragStart: (InstalledAppInfo, Offset) -> Unit = { app, rootPt ->
            draggingApp = app
            draggingRootPos = rootPt
            isDraggingOntoDesktop = false
            DeviceStatsUtils.vibrate(context, 18)
        }
        val onAppDragMove: (Offset, Float) -> Unit = { amt, slop ->
            draggingRootPos += amt
            if (!isDraggingOntoDesktop && amt.getDistance() > 0f) {
                isDraggingOntoDesktop = true
            }
        }
        val onAppDragEnd: (InstalledAppInfo, Boolean) -> Unit = { app, moved ->
            val pos = draggingRootPos
            draggingApp = null
            isDraggingOntoDesktop = false
            if (moved) {
                val nx = ((pos.x - with(density) { 28.dp.toPx() }) / rootW).coerceIn(0f, 0.94f)
                val ny = ((pos.y - with(density) { 56.dp.toPx() }) / rootH).coerceIn(0f, 0.94f)
                vm.addAndroidAppAt(app, nx, ny)
                onDismiss()
            } else {
                longPressedApp = app
            }
        }
        val onAppDragCancel: () -> Unit = {
            draggingApp = null
            isDraggingOntoDesktop = false
        }

        val launchEntry: (StartEntry) -> Unit = { entry ->
            onDismiss()
            when (entry) {
                is StartEntry.App -> AppLauncherUtils.launchAndroidApp(context, entry.app.packageName)
                is StartEntry.Item -> vm.openItem(entry.item.id)
            }
        }

        val longPressEntry: (StartEntry) -> Unit = { entry ->
            DeviceStatsUtils.vibrate(context, 18)
            when (entry) {
                is StartEntry.App -> longPressedApp = entry.app
                is StartEntry.Item -> { onDismiss(); vm.actionSheetItemId.value = entry.item.id }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (isDraggingOntoDesktop) 0f else 1f)
        ) {
            when (settings.appMenuStyle) {
                "win7" -> {
                    Win7StartMenu(
                        vm = vm, settings = settings, tokens = tokens,
                        entries = combinedEntries, isLoading = isLoading,
                        query = query, onQueryChange = { query = it },
                        menuAlpha = menuAlpha, fontSp = menuFontSp,
                        onLaunchEntry = launchEntry, onLongPressEntry = longPressEntry,
                        onAppDragStart = onAppDragStart, onAppDragMove = onAppDragMove,
                        onAppDragEnd = onAppDragEnd, onAppDragCancel = onAppDragCancel,
                        onDismiss = onDismiss
                    )
                }
                "win10" -> {
                    Win10StartMenu(
                        vm = vm, settings = settings, tokens = tokens,
                        entries = combinedEntries, allItems = allItems, isLoading = isLoading,
                        query = query, onQueryChange = { query = it },
                        menuAlpha = menuAlpha, fontSp = menuFontSp,
                        onLaunchEntry = launchEntry, onLongPressEntry = longPressEntry,
                        onAppDragStart = onAppDragStart, onAppDragMove = onAppDragMove,
                        onAppDragEnd = onAppDragEnd, onAppDragCancel = onAppDragCancel,
                        onDismiss = onDismiss
                    )
                }
                "win11" -> {
                    Win11StartMenu(
                        vm = vm, settings = settings, tokens = tokens,
                        entries = combinedEntries, allItems = allItems, isLoading = isLoading,
                        query = query, onQueryChange = { query = it },
                        menuAlpha = menuAlpha, fontSp = menuFontSp,
                        onLaunchEntry = launchEntry, onLongPressEntry = longPressEntry,
                        onAppDragStart = onAppDragStart, onAppDragMove = onAppDragMove,
                        onAppDragEnd = onAppDragEnd, onAppDragCancel = onAppDragCancel,
                        onDismiss = onDismiss
                    )
                }
                else -> {
                    AndroidClassicDrawer(
                        settings = settings, tokens = tokens,
                        entries = if (settings.appMenuIncludeBlocks) combinedEntries else filteredAppsOnly.map { StartEntry.App(it) },
                        isLoading = isLoading, query = query, onQueryChange = { query = it },
                        menuAlpha = menuAlpha, fontSp = menuFontSp,
                        onLaunchEntry = launchEntry, onLongPressEntry = longPressEntry,
                        onAppDragStart = onAppDragStart, onAppDragMove = onAppDragMove,
                        onAppDragEnd = onAppDragEnd, onAppDragCancel = onAppDragCancel,
                        onDismiss = onDismiss
                    )
                }
            }
        }

        draggingApp?.let { app ->
            if (isDraggingOntoDesktop) {
                val bmp = remember(app.packageName) { AppLauncherUtils.getCachedAppIcon(app.packageName) }
                val iconSz = settings.iconSize.dp
                val halfPx = with(density) { (iconSz / 2).toPx() }
                Box(
                    modifier = Modifier
                        .offset { IntOffset((draggingRootPos.x - halfPx).roundToInt(), (draggingRootPos.y - halfPx).roundToInt()) }
                        .size(iconSz)
                        .scale(1.15f)
                        .zIndex(20f),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(bitmap = bmp, contentDescription = null, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(tokens.radiusDp)))
                    } else {
                        Box(modifier = Modifier.fillMaxSize().neuRaised(tokens), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Apps, null, tint = tokens.accent, modifier = Modifier.size(iconSz * 0.6f))
                        }
                    }
                }
            }
        }
    }

    longPressedApp?.let { app ->
        NeuModalDialog(app.label, tokens, onDismiss = { longPressedApp = null }) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NeuActionPill("▶ Запустить", tokens, isPrimary = true, modifier = Modifier.fillMaxWidth()) {
                    longPressedApp = null; onDismiss()
                    AppLauncherUtils.launchAndroidApp(context, app.packageName)
                }
                NeuActionPill("➕ Добавить на рабочий стол", tokens, modifier = Modifier.fillMaxWidth()) {
                    vm.addAndroidApps(listOf(app), targetParentId)
                    longPressedApp = null
                }
                NeuActionPill("ℹ О приложении (кэш / данные)", tokens, modifier = Modifier.fillMaxWidth()) {
                    longPressedApp = null
                    AppLauncherUtils.openAppInfo(context, app.packageName)
                }
                val isSysOnly = remember(app.packageName) { AppLauncherUtils.isSystemOnlyApp(context, app.packageName) }
                if (!isSysOnly) {
                    NeuActionPill("🗑 Удалить приложение полностью", tokens, isDanger = true, modifier = Modifier.fillMaxWidth()) {
                        longPressedApp = null
                        onDismiss()
                        vm.uninstallAppCompletely(app.packageName)
                    }
                }
                NeuActionPill("Отмена", tokens, modifier = Modifier.fillMaxWidth()) { longPressedApp = null }
            }
        }
    }
}

@Composable
private fun AndroidClassicDrawer(
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    entries: List<StartEntry>,
    isLoading: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    menuAlpha: Float,
    fontSp: androidx.compose.ui.unit.TextUnit,
    onLaunchEntry: (StartEntry) -> Unit,
    onLongPressEntry: (StartEntry) -> Unit,
    onAppDragStart: (InstalledAppInfo, Offset) -> Unit,
    onAppDragMove: (Offset, Float) -> Unit,
    onAppDragEnd: (InstalledAppInfo, Boolean) -> Unit,
    onAppDragCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val cols = settings.appDrawerCols.coerceIn(3, 7)
    val iconDp = settings.appDrawerIconSize.coerceIn(40, 84).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bg.copy(alpha = menuAlpha))
            .pointerInput(Unit) {
                var downDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { downDrag = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        downDrag += dragAmount
                        if (downDrag > 140f) onDismiss()
                    }
                )
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (settings.appMenuShowSearch && !settings.androidMenuBottomSearch) {
                DrawerSearchBar(query, onQueryChange, entries.size, tokens, onDismiss)
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (isLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Загрузка...", color = tokens.textMuted, fontSize = fontSp)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(entries, key = { it.key }) { entry ->
                            EntryGridTile(
                                entry = entry, iconDp = iconDp, fontSp = fontSp, tokens = tokens,
                                onLaunch = { onLaunchEntry(entry) },
                                onLongPress = { onLongPressEntry(entry) },
                                onAppDragStart = onAppDragStart, onAppDragMove = onAppDragMove,
                                onAppDragEnd = onAppDragEnd, onAppDragCancel = onAppDragCancel
                            )
                        }
                    }
                }
            }

            if (settings.appMenuShowSearch && settings.androidMenuBottomSearch) {
                DrawerSearchBar(query, onQueryChange, entries.size, tokens, onDismiss)
            }
        }
    }
}

@Composable
private fun Win7StartMenu(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    entries: List<StartEntry>,
    isLoading: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    menuAlpha: Float,
    fontSp: androidx.compose.ui.unit.TextUnit,
    onLaunchEntry: (StartEntry) -> Unit,
    onLongPressEntry: (StartEntry) -> Unit,
    onAppDragStart: (InstalledAppInfo, Offset) -> Unit,
    onAppDragMove: (Offset, Float) -> Unit,
    onAppDragEnd: (InstalledAppInfo, Boolean) -> Unit,
    onAppDragCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val wDp = settings.appMenuWidthDp.coerceIn(270, 560).dp
    val hDp = settings.appMenuHeightDp.coerceIn(300, 680).dp
    val iconDp = settings.win7IconSize.coerceIn(22, 48).dp
    val surf = tokens.surface.copy(alpha = menuAlpha)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.25f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .padding(start = 10.dp, end = 10.dp, bottom = 76.dp, top = 40.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = wDp)
                .fillMaxWidth(0.95f)
                .heightIn(max = hDp)
                .neuRaised(tokens, cornerRadius = tokens.radiusDp * 1.15f, depthScale = 0.9f, surfaceColor = surf)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Левая колонка программ (белая/основная область как в Win 7)
                Column(
                    modifier = Modifier
                        .weight(1.45f)
                        .fillMaxHeight()
                        .neuInset(tokens)
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isLoading) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Загрузка...", color = tokens.textMuted, fontSize = fontSp)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(entries, key = { it.key }) { entry ->
                                EntryListRow(
                                    entry = entry, iconDp = iconDp, fontSp = fontSp, tokens = tokens,
                                    onLaunch = { onLaunchEntry(entry) },
                                    onLongPress = { onLongPressEntry(entry) },
                                    onAppDragStart = onAppDragStart, onAppDragMove = onAppDragMove,
                                    onAppDragEnd = onAppDragEnd, onAppDragCancel = onAppDragCancel
                                )
                            }
                        }
                    }
                    if (settings.appMenuShowSearch) {
                        NeuInputField(query, onQueryChange, "🔍 Найти программы и блоки...", tokens)
                    }
                }

                // Правая тёмная панель быстрого доступа (как в Windows 7)
                if (settings.win7ShowSidebar) {
                    Column(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Win7SideLink("🔍 Поиск", tokens, fontSp) { onDismiss(); vm.showSearchModal.value = true }
                            Win7SideLink("⧉ Окна", tokens, fontSp) { onDismiss(); vm.showTaskSwitcher.value = true }
                            Win7SideLink("⚙ Настройки", tokens, fontSp) { onDismiss(); vm.showSettingsModal.value = true }
                            Win7SideLink("📶 Wi-Fi", tokens, fontSp) { onDismiss(); HardwareBridgeUtils.openSystemPanel(context, "wifi") }
                            Win7SideLink("🔊 Звук", tokens, fontSp) { onDismiss(); HardwareBridgeUtils.openSystemPanel(context, "sound") }
                            Win7SideLink("📱 Приложения", tokens, fontSp) { onDismiss(); HardwareBridgeUtils.openSystemPanel(context, "apps") }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (vm.passwordHash.value.isNotBlank()) {
                                Win7SideLink("🔒 Заблокировать", tokens, fontSp, isDanger = true) { onDismiss(); vm.lockAppNow() }
                            }
                            Win7SideLink("✕ Закрыть меню", tokens, fontSp) { onDismiss() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Win7SideLink(label: String, tokens: NeuThemeTokens, fontSp: androidx.compose.ui.unit.TextUnit, isDanger: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(tokens.radiusDp * 0.6f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Text(label, color = if (isDanger) tokens.danger else tokens.text, fontSize = fontSp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Win10StartMenu(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    entries: List<StartEntry>,
    allItems: List<MenuItem>,
    isLoading: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    menuAlpha: Float,
    fontSp: androidx.compose.ui.unit.TextUnit,
    onLaunchEntry: (StartEntry) -> Unit,
    onLongPressEntry: (StartEntry) -> Unit,
    onAppDragStart: (InstalledAppInfo, Offset) -> Unit,
    onAppDragMove: (Offset, Float) -> Unit,
    onAppDragEnd: (InstalledAppInfo, Boolean) -> Unit,
    onAppDragCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val wDp = settings.appMenuWidthDp.coerceIn(300, 680).dp
    val hDp = settings.appMenuHeightDp.coerceIn(320, 680).dp
    val surf = tokens.surface.copy(alpha = menuAlpha)
    val tileCols = settings.win10TileCols.coerceIn(2, 5)

    val tileItems = remember(allItems, settings.pinnedIds) {
        val dockAndPins = allItems.filter {
            it.visible && it.type != "widget" &&
                (it.parentId == MenuViewModel.DOCK_PARENT_ID || settings.pinnedIds.contains(it.id) || it.type == "category" || it.type == "block" || it.type == "python")
        }
        dockAndPins.distinctBy { it.id }.take(18)
    }

    val groupedEntries = remember(entries, settings.win10AlphaHeaders) {
        if (!settings.win10AlphaHeaders) listOf("" to entries)
        else entries.groupBy { it.label.firstOrNull()?.uppercaseChar()?.toString() ?: "#" }.entries.map { it.key to it.value }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .padding(start = 8.dp, end = 8.dp, bottom = 74.dp, top = 36.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = wDp)
                .fillMaxWidth(0.96f)
                .heightIn(max = hDp)
                .neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.85f, depthScale = 0.85f, surfaceColor = surf)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (settings.appMenuShowSearch) {
                DrawerSearchBar(query, onQueryChange, entries.size, tokens, onDismiss)
            }

            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Левая полоса навигации (как в Win 10)
                if (settings.win10ShowRail) {
                    Column(
                        modifier = Modifier.fillMaxHeight().padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NeuCircleIconButton(Icons.Rounded.Search, "Поиск", tokens, size = 34.dp) { onDismiss(); vm.showSearchModal.value = true }
                            NeuCircleIconButton(Icons.Rounded.ViewModule, "Окна", tokens, size = 34.dp) { onDismiss(); vm.showTaskSwitcher.value = true }
                            NeuCircleIconButton(Icons.Rounded.Palette, "Тема", tokens, size = 34.dp) { vm.cycleTheme() }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NeuCircleIconButton(Icons.Rounded.Settings, "Настройки", tokens, size = 34.dp) { onDismiss(); vm.showSettingsModal.value = true }
                            if (vm.passwordHash.value.isNotBlank()) {
                                NeuCircleIconButton(Icons.Rounded.Lock, "Блокировка", tokens, tint = tokens.danger, size = 34.dp) { onDismiss(); vm.lockAppNow() }
                            }
                        }
                    }
                }

                // Средняя колонка: алфавитный список приложений
                LazyColumn(
                    modifier = Modifier.weight(1.1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (isLoading) {
                        item { Text("Загрузка...", color = tokens.textMuted, fontSize = fontSp) }
                    } else {
                        groupedEntries.forEach { (letter, list) ->
                            if (letter.isNotEmpty()) {
                                item(key = "hdr_$letter") {
                                    Text(
                                        text = letter,
                                        color = tokens.accent,
                                        fontSize = fontSp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp)
                                    )
                                }
                            }
                            items(list, key = { it.key }) { entry ->
                                EntryListRow(
                                    entry = entry, iconDp = 24.dp, fontSp = fontSp, tokens = tokens,
                                    onLaunch = { onLaunchEntry(entry) },
                                    onLongPress = { onLongPressEntry(entry) },
                                    onAppDragStart = onAppDragStart, onAppDragMove = onAppDragMove,
                                    onAppDragEnd = onAppDragEnd, onAppDragCancel = onAppDragCancel
                                )
                            }
                        }
                    }
                }

                // Правая область: живые плитки Win 10 (папки, блоки, закреплённые)
                if (tileItems.isNotEmpty()) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(tileCols),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1.25f).fillMaxHeight()
                    ) {
                        items(tileItems, key = { "w10_${it.id}" }) { item ->
                            Column(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .neuRaised(tokens, cornerRadius = 4.dp, depthScale = 0.4f, surfaceColor = tokens.surfaceAlt.copy(alpha = 0.9f))
                                    .clickable { onDismiss(); vm.openItem(item.id) }
                                    .padding(6.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                MenuItemIconBox(item.icon, item.type, item.packageName, 28.dp, tokens, bareIcon = true)
                                Text(
                                    text = item.title,
                                    color = tokens.text,
                                    fontSize = fontSp,
                                    fontWeight = FontWeight.SemiBold,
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
private fun Win11StartMenu(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    entries: List<StartEntry>,
    allItems: List<MenuItem>,
    isLoading: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    menuAlpha: Float,
    fontSp: androidx.compose.ui.unit.TextUnit,
    onLaunchEntry: (StartEntry) -> Unit,
    onLongPressEntry: (StartEntry) -> Unit,
    onAppDragStart: (InstalledAppInfo, Offset) -> Unit,
    onAppDragMove: (Offset, Float) -> Unit,
    onAppDragEnd: (InstalledAppInfo, Boolean) -> Unit,
    onAppDragCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    var showAllList by remember { mutableStateOf(false) }
    val wDp = settings.appMenuWidthDp.coerceIn(290, 620).dp
    val hDp = settings.appMenuHeightDp.coerceIn(340, 680).dp
    val corner = settings.win11RadiusDp.coerceIn(8, 32).dp
    val surf = tokens.surface.copy(alpha = menuAlpha)
    val cols = settings.win11Cols.coerceIn(4, 7)
    val iconDp = settings.appDrawerIconSize.coerceIn(34, 64).dp

    val recentItems = remember(allItems) {
        allItems.filter { it.visible && it.lastOpenedAt > 0L && it.type != "widget" }
            .sortedByDescending { it.lastOpenedAt }
            .take(4)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .padding(horizontal = 12.dp, vertical = 74.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = wDp)
                .fillMaxWidth(0.95f)
                .heightIn(max = hDp)
                .neuRaised(tokens, cornerRadius = corner, depthScale = 0.9f, surfaceColor = surf)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (settings.appMenuShowSearch) {
                DrawerSearchBar(query, onQueryChange, entries.size, tokens, onDismiss)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (showAllList || query.isNotBlank()) "Все приложения и блоки" else "Закреплено и меню",
                    color = tokens.text, fontSize = fontSp, fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(tokens.surfaceAlt.copy(alpha = 0.7f))
                        .clickable { showAllList = !showAllList }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(if (showAllList) "‹ Сетка" else "Все ›", color = tokens.accent, fontSize = fontSp, fontWeight = FontWeight.Bold)
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (isLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Загрузка...", color = tokens.textMuted, fontSize = fontSp)
                    }
                } else if (showAllList && query.isBlank()) {
                    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(entries, key = { it.key }) { entry ->
                            EntryListRow(
                                entry = entry, iconDp = 28.dp, fontSp = fontSp, tokens = tokens,
                                onLaunch = { onLaunchEntry(entry) },
                                onLongPress = { onLongPressEntry(entry) },
                                onAppDragStart = onAppDragStart, onAppDragMove = onAppDragMove,
                                onAppDragEnd = onAppDragEnd, onAppDragCancel = onAppDragCancel
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(entries, key = { it.key }) { entry ->
                            EntryGridTile(
                                entry = entry, iconDp = iconDp, fontSp = fontSp, tokens = tokens,
                                onLaunch = { onLaunchEntry(entry) },
                                onLongPress = { onLongPressEntry(entry) },
                                onAppDragStart = onAppDragStart, onAppDragMove = onAppDragMove,
                                onAppDragEnd = onAppDragEnd, onAppDragCancel = onAppDragCancel
                            )
                        }
                    }
                }
            }

            if (settings.win11ShowRecent && recentItems.isNotEmpty() && query.isBlank() && !showAllList) {
                Text("Недавние", color = tokens.textMuted, fontSize = fontSp, fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    recentItems.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            row.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onDismiss(); vm.openItem(item.id) }
                                        .padding(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MenuItemIconBox(item.icon, item.type, item.packageName, 24.dp, tokens, bareIcon = true)
                                    Text(item.title, color = tokens.text, fontSize = fontSp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().border(0.75.dp, tokens.borderColor, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("blLauncher", color = tokens.textMuted, fontSize = fontSp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeuCircleIconButton(Icons.Rounded.Settings, "Настройки", tokens, size = 32.dp) { onDismiss(); vm.showSettingsModal.value = true }
                    if (vm.passwordHash.value.isNotBlank()) {
                        NeuCircleIconButton(Icons.Rounded.Lock, "Замок", tokens, tint = tokens.danger, size = 32.dp) { onDismiss(); vm.lockAppNow() }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerSearchBar(query: String, onQueryChange: (String) -> Unit, count: Int, tokens: NeuThemeTokens, onDismiss: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.weight(1f)) {
            NeuInputField(query, onQueryChange, "🔍 Поиск ($count)...", tokens)
        }
        NeuCircleIconButton(Icons.Rounded.Close, "Закрыть", tokens, size = 36.dp, onClick = onDismiss)
    }
}

@Composable
private fun EntryGridTile(
    entry: StartEntry,
    iconDp: Dp,
    fontSp: androidx.compose.ui.unit.TextUnit,
    tokens: NeuThemeTokens,
    onLaunch: () -> Unit,
    onLongPress: () -> Unit,
    onAppDragStart: (InstalledAppInfo, Offset) -> Unit,
    onAppDragMove: (Offset, Float) -> Unit,
    onAppDragEnd: (InstalledAppInfo, Boolean) -> Unit,
    onAppDragCancel: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tileTopLeft by remember { mutableStateOf(Offset.Zero) }
    var suppressTap by remember(entry.key) { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { tileTopLeft = it.boundsInRoot().topLeft }
            .pointerInput(entry.key) {
                detectTapGestures(onTap = { if (!suppressTap) onLaunch() })
            }
            .pointerInput(entry.key) {
                val slop = viewConfiguration.touchSlop
                var totalDrag = 0f
                detectDragGesturesAfterLongPress(
                    onDragStart = { startOffset ->
                        suppressTap = true
                        totalDrag = 0f
                        if (entry is StartEntry.App) onAppDragStart(entry.app, tileTopLeft + startOffset)
                    },
                    onDrag = { ch, amt ->
                        ch.consume()
                        totalDrag += amt.getDistance()
                        if (entry is StartEntry.App && totalDrag > slop * 1.2f) onAppDragMove(amt, slop)
                    },
                    onDragEnd = {
                        val moved = totalDrag > slop * 1.2f
                        scope.launch { delay(90L); suppressTap = false }
                        if (entry is StartEntry.App) onAppDragEnd(entry.app, moved)
                        else if (!moved) onLongPress()
                    },
                    onDragCancel = {
                        scope.launch { delay(90L); suppressTap = false }
                        onAppDragCancel()
                    }
                )
            }
            .padding(2.dp)
    ) {
        when (entry) {
            is StartEntry.App -> {
                val cached = remember(entry.app.packageName) { AppLauncherUtils.getCachedAppIcon(entry.app.packageName) }
                val bmp by produceState<ImageBitmap?>(initialValue = cached, entry.app.packageName) {
                    if (value == null) value = withContext(Dispatchers.IO) { AppLauncherUtils.getAppIconBitmap(context, entry.app.packageName) }
                }
                Box(modifier = Modifier.size(iconDp), contentAlignment = Alignment.Center) {
                    if (bmp != null) {
                        Image(bitmap = bmp!!, contentDescription = entry.label, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(tokens.radiusDp)))
                    } else {
                        Icon(Icons.Rounded.Apps, null, tint = tokens.accent, modifier = Modifier.size(iconDp * 0.65f))
                    }
                }
            }
            is StartEntry.Item -> {
                MenuItemIconBox(entry.item.icon, entry.item.type, entry.item.packageName, iconDp, tokens, bareIcon = tokens.renderStyle == "flat")
            }
        }
        Text(
            text = tokens.formatText(entry.label),
            color = tokens.text,
            fontSize = fontSp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = tokens.fontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun EntryListRow(
    entry: StartEntry,
    iconDp: Dp,
    fontSp: androidx.compose.ui.unit.TextUnit,
    tokens: NeuThemeTokens,
    onLaunch: () -> Unit,
    onLongPress: () -> Unit,
    onAppDragStart: (InstalledAppInfo, Offset) -> Unit,
    onAppDragMove: (Offset, Float) -> Unit,
    onAppDragEnd: (InstalledAppInfo, Boolean) -> Unit,
    onAppDragCancel: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rowTopLeft by remember { mutableStateOf(Offset.Zero) }
    var suppressTap by remember(entry.key) { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .onGloballyPositioned { rowTopLeft = it.boundsInRoot().topLeft }
            .pointerInput(entry.key) {
                detectTapGestures(onTap = { if (!suppressTap) onLaunch() })
            }
            .pointerInput(entry.key) {
                val slop = viewConfiguration.touchSlop
                var totalDrag = 0f
                detectDragGesturesAfterLongPress(
                    onDragStart = { startOffset ->
                        suppressTap = true
                        totalDrag = 0f
                        if (entry is StartEntry.App) onAppDragStart(entry.app, rowTopLeft + startOffset)
                    },
                    onDrag = { ch, amt ->
                        ch.consume()
                        totalDrag += amt.getDistance()
                        if (entry is StartEntry.App && totalDrag > slop * 1.2f) onAppDragMove(amt, slop)
                    },
                    onDragEnd = {
                        val moved = totalDrag > slop * 1.2f
                        scope.launch { delay(90L); suppressTap = false }
                        if (entry is StartEntry.App) onAppDragEnd(entry.app, moved)
                        else if (!moved) onLongPress()
                    },
                    onDragCancel = {
                        scope.launch { delay(90L); suppressTap = false }
                        onAppDragCancel()
                    }
                )
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when (entry) {
            is StartEntry.App -> {
                val cached = remember(entry.app.packageName) { AppLauncherUtils.getCachedAppIcon(entry.app.packageName) }
                val bmp by produceState<ImageBitmap?>(initialValue = cached, entry.app.packageName) {
                    if (value == null) value = withContext(Dispatchers.IO) { AppLauncherUtils.getAppIconBitmap(context, entry.app.packageName) }
                }
                Box(modifier = Modifier.size(iconDp), contentAlignment = Alignment.Center) {
                    if (bmp != null) {
                        Image(bitmap = bmp!!, contentDescription = null, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)))
                    } else {
                        Icon(Icons.Rounded.Apps, null, tint = tokens.accent, modifier = Modifier.size(iconDp * 0.7f))
                    }
                }
            }
            is StartEntry.Item -> {
                MenuItemIconBox(entry.item.icon, entry.item.type, entry.item.packageName, iconDp, tokens, bareIcon = true)
            }
        }
        Text(
            text = entry.label,
            color = tokens.text,
            fontSize = fontSp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
