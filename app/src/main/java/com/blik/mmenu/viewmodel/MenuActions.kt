package com.blik.mmenu.viewmodel

import androidx.lifecycle.viewModelScope
import com.blik.mmenu.model.AppPresets
import com.blik.mmenu.model.BackupPayload
import com.blik.mmenu.model.BlockDataPayload
import com.blik.mmenu.model.CategorySettings
import com.blik.mmenu.model.CustomThemePack
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.model.SingleBlockExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.roundToInt

fun MenuViewModel.getDescendantIds(catId: String): Set<String> {
    val all = _items.value
    val result = mutableSetOf<String>()
    val stack = ArrayDeque<String>()
    stack.add(catId)
    while (stack.isNotEmpty()) {
        val id = stack.removeLast()
        all.forEach { it ->
            if (it.parentId == id && result.add(it.id)) {
                if (it.type == "category") stack.add(it.id)
            }
        }
    }
    return result
}

private fun buildOccupiedCellSet(
    items: List<MenuItem>,
    cols: Int,
    rows: Int,
    page: Int = 0,
    excludeId: String? = null
): MutableSet<Pair<Int, Int>> {
    val occupied = mutableSetOf<Pair<Int, Int>>()
    val stepX = 1f / cols
    val stepY = 1f / rows
    items.filter { it.visible && it.parentId == null && it.page == page && it.id != excludeId && it.posX >= 0f && it.posY >= 0f }.forEach { s ->
        val c0 = (s.posX / stepX).roundToInt().coerceIn(0, cols - 1)
        val r0 = (s.posY / stepY).roundToInt().coerceIn(0, rows - 1)
        if (s.type == "widget") {
            val sc = s.spanCols.coerceIn(1, cols)
            val sr = s.spanRows.coerceIn(1, rows)
            for (r in r0 until (r0 + sr).coerceAtMost(rows)) {
                for (c in c0 until (c0 + sc).coerceAtMost(cols)) {
                    occupied.add(c to r)
                }
            }
        } else {
            occupied.add(c0 to r0)
        }
    }
    return occupied
}

private fun findNearestFreeCell(
    prefCol: Int,
    prefRow: Int,
    cols: Int,
    rows: Int,
    occupied: Set<Pair<Int, Int>>
): Pair<Int, Int> {
    var best: Pair<Int, Int>? = null
    var bestDist = Int.MAX_VALUE
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            if (!occupied.contains(c to r)) {
                val dist = kotlin.math.abs(c - prefCol) + kotlin.math.abs(r - prefRow)
                if (dist < bestDist) {
                    bestDist = dist
                    best = c to r
                }
            }
        }
    }
    return best ?: (prefCol.coerceIn(0, cols - 1) to prefRow.coerceIn(0, rows - 1))
}

fun MenuViewModel.findFreeDesktopSlot(parentId: String?): Pair<Float, Float> {
    val cols = _settings.value.desktopCols.coerceIn(2, 12)
    val rows = _settings.value.desktopRows.coerceIn(3, 16)
    val stepX = 1f / cols
    val stepY = 1f / rows
    if (parentId == null) {
        val curPage = currentDesktopPage.value
        val occupied = buildOccupiedCellSet(_items.value, cols, rows, page = curPage)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (!occupied.contains(c to r)) return (c * stepX) to (r * stepY)
            }
        }
        return 0f to 0f
    }
    val siblings = _items.value.filter { it.visible && it.parentId == parentId }
    for (row in 0 until rows) {
        for (col in 0 until cols) {
            val cx = col * stepX
            val cy = row * stepY
            val used = siblings.any { s ->
                s.posX >= 0f && s.posY >= 0f &&
                    kotlin.math.abs(s.posX - cx) < stepX * 0.55f &&
                    kotlin.math.abs(s.posY - cy) < stepY * 0.55f
            }
            if (!used) return cx to cy
        }
    }
    return 0f to 0f
}

fun MenuViewModel.updateItemPosition(itemId: String, normX: Float, normY: Float, snap: Boolean, targetPage: Int = currentDesktopPage.value) {
    val cols = _settings.value.desktopCols.coerceIn(2, 12)
    val rows = _settings.value.desktopRows.coerceIn(3, 16)
    val stepX = 1f / cols
    val stepY = 1f / rows
    val targetItem = _items.value.find { it.id == itemId } ?: return

    if (!snap) {
        val fx = normX.coerceIn(0f, 1f - stepX * 0.7f)
        val fy = normY.coerceIn(0f, 1f - stepY * 0.7f)
        val updated = targetItem.copy(posX = fx, posY = fy, page = if (targetItem.parentId == null) targetPage else targetItem.page)
        _items.value = _items.value.map { if (it.id == itemId) updated else it }
        viewModelScope.launch(Dispatchers.IO) { db.upsertItem(updated) }
        return
    }

    var c = (normX / stepX).roundToInt().coerceIn(0, cols - 1)
    var r = (normY / stepY).roundToInt().coerceIn(0, rows - 1)

    if (targetItem.parentId == null && targetItem.type != "widget") {
        val widgetCells = buildOccupiedCellSet(_items.value.filter { it.type == "widget" }, cols, rows, page = targetPage, excludeId = itemId)
        if (widgetCells.contains(c to r)) {
            val allOccupied = buildOccupiedCellSet(_items.value, cols, rows, page = targetPage, excludeId = itemId)
            val free = findNearestFreeCell(c, r, cols, rows, allOccupied)
            c = free.first
            r = free.second
        } else {
            // Если на целевой ячейке уже стоит другая иконка — аккуратно меняем их местами (или сдвигаем её на свободное место)
            val occupant = _items.value.firstOrNull { other ->
                other.visible && other.parentId == null && other.page == targetPage && other.id != itemId && other.type != "widget" &&
                    other.posX >= 0f && other.posY >= 0f &&
                    (other.posX / stepX).roundToInt().coerceIn(0, cols - 1) == c &&
                    (other.posY / stepY).roundToInt().coerceIn(0, rows - 1) == r
            }
            if (occupant != null) {
                val allOcc = buildOccupiedCellSet(_items.value, cols, rows, page = targetPage, excludeId = targetItem.id)
                allOcc.add(c to r)
                val (oc, or) = findNearestFreeCell(c, r, cols, rows, allOcc)
                val movedTarget = targetItem.copy(posX = c * stepX, posY = r * stepY, page = targetPage)
                val movedOccupant = occupant.copy(posX = oc * stepX, posY = or * stepY, page = targetPage)
                _items.value = _items.value.map {
                    when (it.id) {
                        movedTarget.id -> movedTarget
                        movedOccupant.id -> movedOccupant
                        else -> it
                    }
                }
                viewModelScope.launch(Dispatchers.IO) { db.upsertItemsBatch(listOf(movedTarget, movedOccupant)) }
                return
            }
        }
    }

    val updated = targetItem.copy(posX = c * stepX, posY = r * stepY, page = if (targetItem.parentId == null) targetPage else targetItem.page)
    _items.value = _items.value.map { if (it.id == itemId) updated else it }
    viewModelScope.launch(Dispatchers.IO) { db.upsertItem(updated) }
}

fun MenuViewModel.updateWidgetGeometryAndShiftIcons(
    widgetId: String,
    newCol: Int,
    newRow: Int,
    newSpanCols: Int,
    newSpanRows: Int,
    targetPage: Int = currentDesktopPage.value
) {
    val cols = _settings.value.desktopCols.coerceIn(2, 12)
    val rows = _settings.value.desktopRows.coerceIn(3, 16)
    val sc = newSpanCols.coerceIn(1, cols)
    val sr = newSpanRows.coerceIn(1, rows)
    val c0 = newCol.coerceIn(0, (cols - sc).coerceAtLeast(0))
    val r0 = newRow.coerceIn(0, (rows - sr).coerceAtLeast(0))
    val stepX = 1f / cols
    val stepY = 1f / rows

    val updatedList = _items.value.toMutableList()
    val wIdx = updatedList.indexOfFirst { it.id == widgetId }
    if (wIdx == -1) return
    updatedList[wIdx] = updatedList[wIdx].copy(
        posX = c0 * stepX,
        posY = r0 * stepY,
        page = targetPage,
        spanCols = sc,
        spanRows = sr
    )

    // Клетки, занятые всеми виджетами после перемещения/ресайза
    val occupied = buildOccupiedCellSet(updatedList.filter { it.type == "widget" }, cols, rows, page = targetPage)
    val changedItems = mutableListOf(updatedList[wIdx])

    // Сначала фиксируем незатронутые иконки, затем сдвигаем те, что попали под виджет
    val collidingIndices = mutableListOf<Int>()
    for (i in updatedList.indices) {
        val it = updatedList[i]
        if (!it.visible || it.parentId != null || it.page != targetPage || it.type == "widget") continue
        val ic = (it.posX / stepX).roundToInt().coerceIn(0, cols - 1)
        val ir = (it.posY / stepY).roundToInt().coerceIn(0, rows - 1)
        if (occupied.contains(ic to ir)) {
            collidingIndices.add(i)
        } else {
            occupied.add(ic to ir)
        }
    }

    for (i in collidingIndices) {
        val it = updatedList[i]
        val ic = (it.posX / stepX).roundToInt().coerceIn(0, cols - 1)
        val ir = (it.posY / stepY).roundToInt().coerceIn(0, rows - 1)
        val (fc, fr) = findNearestFreeCell(ic, ir, cols, rows, occupied)
        occupied.add(fc to fr)
        val moved = it.copy(posX = fc * stepX, posY = fr * stepY)
        updatedList[i] = moved
        changedItems.add(moved)
    }

    _items.value = updatedList
    viewModelScope.launch(Dispatchers.IO) {
        db.upsertItemsBatch(changedItems)
    }
}

fun MenuViewModel.renameActiveTitle(newTitle: String) {
    val clean = newTitle.trim()
    val activeCat = getActiveCategory()
    if (activeCat != null) {
        val finalName = clean.ifBlank { "КАТЕГОРИЯ" }
        var updated: MenuItem? = null
        _items.value = _items.value.map {
            if (it.id == activeCat.id) {
                updated = it.copy(title = finalName)
                updated!!
            } else it
        }
        updated?.let { item -> viewModelScope.launch(Dispatchers.IO) { db.upsertItem(item) } }
    } else {
        updateSettings(persistNow = true) { it.copy(menuTitle = clean.ifBlank { "МЕНЮ" }) }
    }
}

fun MenuViewModel.cycleTheme() {
    val hidden = _settings.value.hiddenBuiltinThemes.toSet()
    val keys = AppPresets.THEMES.keys.filterNot { hidden.contains(it) }.ifEmpty { AppPresets.THEMES.keys.toList() }
    val activeCat = getActiveCategory()
    if (activeCat?.catSettings?.theme != null && activeCat.catSettings.theme != "inherit") {
        val idx = keys.indexOf(activeCat.catSettings.theme).coerceAtLeast(0)
        val next = keys[(idx + 1) % keys.size]
        var updated: MenuItem? = null
        _items.value = _items.value.map {
            if (it.id == activeCat.id) {
                updated = it.copy(catSettings = it.catSettings?.copy(theme = next))
                updated!!
            } else it
        }
        updated?.let { item -> viewModelScope.launch(Dispatchers.IO) { db.upsertItem(item) } }
        showToast("Тема категории: ${AppPresets.THEMES[next]?.name}")
        return
    }
    val curIdx = keys.indexOf(_settings.value.theme).coerceAtLeast(0)
    val nextKey = keys[(curIdx + 1) % keys.size]
    updateSettings(persistNow = true) { it.copy(theme = nextKey) }
    showToast("Тема: ${AppPresets.THEMES[nextKey]?.name}")
}

fun MenuViewModel.saveCategory(
    editId: String?,
    title: String,
    parentId: String?,
    icon: String,
    pinned: Boolean,
    locked: Boolean,
    catSettings: CategorySettings
) {
    if (locked && _vaultPasswordHash.value.isBlank() && _passwordHash.value.isBlank()) {
        showToast("Задайте отдельный пароль Сейфа")
        showVaultSetupModal.value = true
    }
    val cleanTitle = title.trim().ifBlank { "НОВАЯ КАТЕГОРИЯ" }
    val all = _items.value.toMutableList()
    val targetId: String
    val savedItem: MenuItem

    if (editId != null) {
        val existing = all.find { it.id == editId && it.type == "category" }
        val excluded = getDescendantIds(editId)
        val safeParent = if (parentId != editId && !excluded.contains(parentId)) parentId else null
        targetId = editId
        savedItem = (existing ?: MenuItem(id = editId, type = "category")).copy(
            parentId = safeParent,
            title = cleanTitle,
            icon = icon,
            locked = locked,
            catSettings = catSettings
        )
        val idx = all.indexOfFirst { it.id == editId }
        if (idx >= 0) all[idx] = savedItem else all.add(savedItem)
        showToast("Категория обновлена")
    } else {
        targetId = "cat_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        val (px, py) = findFreeDesktopSlot(parentId)
        val nextSort = (all.maxOfOrNull { it.sortOrder } ?: 0) + 1
        savedItem = MenuItem(
            id = targetId,
            type = "category",
            parentId = parentId,
            title = cleanTitle,
            icon = icon,
            visible = true,
            locked = locked,
            page = if (parentId == null) currentDesktopPage.value else 0,
            dockSlot = if (parentId == MenuViewModel.DOCK_PARENT_ID) (dockTargetSlot.value ?: findFreeDockSlot()) else -1,
            posX = px,
            posY = py,
            sortOrder = nextSort,
            catSettings = catSettings
        )
        all.add(savedItem)
        showToast("Категория создана")
    }

    _items.value = all
    updatePinState(targetId, pinned)
    viewModelScope.launch(Dispatchers.IO) {
        db.upsertItem(savedItem)
        refreshStorageStats()
    }
    if (parentId == MenuViewModel.DOCK_PARENT_ID) dockTargetSlot.value = null
}

fun MenuViewModel.saveBlock(
    editId: String?,
    title: String,
    parentId: String?,
    icon: String,
    code: String,
    adaptTheme: Boolean,
    fullscreen: Boolean,
    pinned: Boolean,
    locked: Boolean,
    keepAliveInBg: Boolean = false
) {
    val cleanTitle = title.trim().ifBlank { "НОВЫЙ БЛОК" }
    val all = _items.value.toMutableList()
    val targetId: String
    val savedItem: MenuItem

    if (locked && _vaultPasswordHash.value.isBlank() && _passwordHash.value.isBlank()) {
        showToast("Задайте отдельный пароль Сейфа")
        showVaultSetupModal.value = true
    }

    if (editId != null) {
        val existing = all.find { it.id == editId }
        targetId = editId
        savedItem = (existing ?: MenuItem(id = editId, type = "block")).copy(
            type = "block",
            parentId = parentId,
            title = cleanTitle,
            icon = icon,
            code = code,
            adaptTheme = adaptTheme,
            fullscreen = fullscreen,
            locked = locked,
            keepAliveInBg = keepAliveInBg
        )
        val idx = all.indexOfFirst { it.id == editId }
        if (idx >= 0) all[idx] = savedItem else all.add(savedItem)
        showToast("Блок обновлён")
    } else {
        targetId = "blk_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        val (px, py) = findFreeDesktopSlot(parentId)
        val nextSort = (all.maxOfOrNull { it.sortOrder } ?: 0) + 1
        savedItem = MenuItem(
            id = targetId,
            type = "block",
            parentId = parentId,
            title = cleanTitle,
            icon = icon,
            code = code,
            visible = true,
            adaptTheme = adaptTheme,
            fullscreen = fullscreen,
            locked = locked,
            keepAliveInBg = keepAliveInBg,
            page = if (parentId == null) currentDesktopPage.value else 0,
            dockSlot = if (parentId == MenuViewModel.DOCK_PARENT_ID) (dockTargetSlot.value ?: findFreeDockSlot()) else -1,
            posX = px,
            posY = py,
            sortOrder = nextSort
        )
        all.add(savedItem)
        showToast("Блок добавлен")
    }

    _items.value = all
    updatePinState(targetId, pinned)
    viewModelScope.launch(Dispatchers.IO) {
        db.upsertItem(savedItem)
        refreshStorageStats()
    }
    if (parentId == MenuViewModel.DOCK_PARENT_ID) dockTargetSlot.value = null
    if (_openWindows.value.any { it.itemId == targetId }) {
        reloadBlockWindow(targetId)
    }
}

fun MenuViewModel.addAndroidApps(apps: List<com.blik.mmenu.model.InstalledAppInfo>, parentId: String?) {
    if (apps.isEmpty()) return
    val all = _items.value.toMutableList()
    val newItems = mutableListOf<MenuItem>()
    var nextSort = (all.maxOfOrNull { it.sortOrder } ?: 0) + 1
    apps.forEach { app ->
        val (px, py) = findFreeDesktopSlotForBatch(all, parentId)
        val item = MenuItem(
            id = "app_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
            type = "app",
            parentId = parentId,
            title = app.label,
            packageName = app.packageName,
            visible = true,
            page = if (parentId == null) currentDesktopPage.value else 0,
            dockSlot = if (parentId == MenuViewModel.DOCK_PARENT_ID) (dockTargetSlot.value ?: findFreeDockSlot()) else -1,
            posX = px,
            posY = py,
            sortOrder = nextSort++
        )
        all.add(item)
        newItems.add(item)
    }
    _items.value = all
    viewModelScope.launch(Dispatchers.IO) {
        db.upsertItemsBatch(newItems)
        refreshStorageStats()
    }
    if (parentId == MenuViewModel.DOCK_PARENT_ID) dockTargetSlot.value = null
    showToast(if (apps.size == 1) "Добавлено: ${apps.first().label}" else "Добавлено приложений: ${apps.size}")
}

private fun findFreeDesktopSlotForBatch(list: List<MenuItem>, parentId: String?): Pair<Float, Float> {
    val siblings = list.filter { it.visible && it.parentId == parentId }
    val stepX = 0.25f
    val stepY = 0.145f
    for (row in 0 until 14) {
        for (col in 0 until 4) {
            val cx = (col * stepX + 0.02f).coerceIn(0f, 0.85f)
            val cy = (row * stepY + 0.02f).coerceIn(0f, 0.86f)
            val occupied = siblings.any { s ->
                s.posX >= 0f && s.posY >= 0f && hypot((s.posX - cx).toDouble(), (s.posY - cy).toDouble()) < 0.09
            }
            if (!occupied) return cx to cy
        }
    }
    return 0.05f to 0.05f
}

fun MenuViewModel.duplicateBlock(itemId: String) {
    val origMeta = _items.value.find { it.id == itemId && it.type == "block" } ?: return
    val orig = origMeta.copy(code = origMeta.code.ifEmpty { db.loadItemCode(origMeta.id) })
    val (px, py) = findFreeDesktopSlot(orig.parentId)
    val copy = orig.copy(
        id = "blk_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
        title = "${orig.title} (копия)",
        badge = "",
        statusText = "",
        page = if (orig.parentId == null) currentDesktopPage.value else 0,
            posX = px,
        posY = py,
        sortOrder = (_items.value.maxOfOrNull { it.sortOrder } ?: 0) + 1,
        lastOpenedAt = 0L,
        openCount = 0
    )
    _items.value = _items.value + copy
    viewModelScope.launch(Dispatchers.IO) {
        db.upsertItem(copy)
        refreshStorageStats()
    }
    showToast("Блок дублирован")
}

fun MenuViewModel.moveItemToParent(itemId: String, newParentId: String?, toastLabel: String? = null) {
    val item = _items.value.find { it.id == itemId } ?: return
    if (item.type == "category") {
        val desc = getDescendantIds(item.id)
        if (newParentId == item.id || (newParentId != null && desc.contains(newParentId))) {
            showToast("Нельзя переместить папку саму в себя")
            return
        }
    }
    val (px, py) = findFreeDesktopSlot(newParentId)
    val updated = item.copy(parentId = newParentId, posX = px, posY = py)
    _items.value = _items.value.map { if (it.id == itemId) updated else it }
    viewModelScope.launch(Dispatchers.IO) { db.upsertItem(updated) }
    showToast(toastLabel ?: "Перемещено")
}

fun MenuViewModel.moveSiblingOrder(itemId: String, parentId: String?, delta: Int) {
    val all = _items.value
    val siblings = all.filter { it.parentId == parentId }.toMutableList()
    val idx = siblings.indexOfFirst { it.id == itemId }
    val target = idx + delta
    if (idx < 0 || target < 0 || target >= siblings.size) return
    val tmp = siblings[idx]
    siblings[idx] = siblings[target]
    siblings[target] = tmp

    val reindexed = siblings.mapIndexed { i, it -> it.copy(sortOrder = i) }
    var cursor = 0
    _items.value = all.map { if (it.parentId == parentId) reindexed[cursor++] else it }
    viewModelScope.launch(Dispatchers.IO) { db.upsertItemsBatch(reindexed) }
}

fun MenuViewModel.reorderFolderItems(parentId: String?, draggedId: String, targetId: String) {
    if (draggedId == targetId) return
    val all = _items.value
    val siblings = all.filter { it.parentId == parentId }.toMutableList()
    val fromIdx = siblings.indexOfFirst { it.id == draggedId }
    val toIdx = siblings.indexOfFirst { it.id == targetId }
    if (fromIdx < 0 || toIdx < 0) return
    val moved = siblings.removeAt(fromIdx)
    siblings.add(toIdx, moved)

    val reindexed = siblings.mapIndexed { i, it -> it.copy(sortOrder = i) }
    var cursor = 0
    _items.value = all.map { if (it.parentId == parentId) reindexed[cursor++] else it }
    viewModelScope.launch(Dispatchers.IO) { db.upsertItemsBatch(reindexed) }
}

fun MenuViewModel.deleteItemById(itemId: String) {
    val item = _items.value.find { it.id == itemId } ?: return
    val toRemove = if (item.type == "category") {
        getDescendantIds(item.id) + item.id
    } else {
        setOf(item.id)
    }
    toRemove.forEach { id ->
        closeBlockWindow(id, silent = true)
        _items.value.find { it.id == id && it.type == "widget" && it.appWidgetId > 0 }?.let { w ->
            onDeleteWidgetHostId?.invoke(w.appWidgetId)
        }
    }
    _items.value = _items.value.filterNot { toRemove.contains(it.id) }
    _navStack.value = _navStack.value.filterNot { toRemove.contains(it) }
    if (toRemove.contains(activeWidgetEditId.value)) activeWidgetEditId.value = null
    if (toRemove.contains(editingWidgetId.value)) editingWidgetId.value = null
    if (toRemove.contains(actionSheetItemId.value)) actionSheetItemId.value = null
    if (toRemove.contains(manageParentId.value)) {
        manageParentId.value = item.parentId
    }
    updateSettings(persistNow = true) { s ->
        s.copy(pinnedIds = s.pinnedIds.filterNot { toRemove.contains(it) })
    }
    viewModelScope.launch(Dispatchers.IO) {
        db.deleteItems(toRemove)
        refreshStorageStats()
    }
    showToast("Удалено")
}

fun MenuViewModel.togglePinItem(itemId: String) {
    val cur = _settings.value.pinnedIds
    val willPin = !cur.contains(itemId)
    updatePinState(itemId, willPin)
    showToast(if (willPin) "Закреплено в Доке" else "Убрано из Дока")
}

private fun MenuViewModel.updatePinState(itemId: String, pinned: Boolean) {
    val cur = _settings.value.pinnedIds
    if (pinned && !cur.contains(itemId)) {
        updateSettings(persistNow = true) { it.copy(pinnedIds = it.pinnedIds + itemId) }
    } else if (!pinned && cur.contains(itemId)) {
        updateSettings(persistNow = true) { it.copy(pinnedIds = it.pinnedIds.filterNot { id -> id == itemId }) }
    }
}

fun MenuViewModel.toggleLockItem(itemId: String) {
    val item = _items.value.find { it.id == itemId } ?: return
    val next = !item.locked
    if (next && _vaultPasswordHash.value.isBlank() && _passwordHash.value.isBlank()) {
        showToast("Задайте отдельный пароль Сейфа")
        showVaultSetupModal.value = true
    }
    val updated = item.copy(locked = next)
    _items.value = _items.value.map { if (it.id == itemId) updated else it }
    if (!next) _unlockedVaultIds.value = _unlockedVaultIds.value - itemId
    viewModelScope.launch(Dispatchers.IO) { db.upsertItem(updated) }
    showToast(if (next) "Помещено в Сейф" else "Защита снята")
}

fun MenuViewModel.toggleVisibleItem(itemId: String) {
    val item = _items.value.find { it.id == itemId } ?: return
    val updated = item.copy(visible = !item.visible)
    _items.value = _items.value.map { if (it.id == itemId) updated else it }
    viewModelScope.launch(Dispatchers.IO) { db.upsertItem(updated) }
}

// --- Search ---

suspend fun MenuViewModel.searchItems(query: String): List<MenuItem> = withContext(Dispatchers.IO) {
    val q = query.trim().lowercase()
    val all = _items.value
    if (q.isBlank()) {
        val recent = all.filter { it.type != "category" && it.lastOpenedAt > 0L }
            .sortedByDescending { it.lastOpenedAt }
            .take(8)
        return@withContext recent.ifEmpty { all.take(15) }
    }
    val dataHitIds = db.searchBlockIdsByContent(q)
    all.filter {
        it.title.lowercase().contains(q) ||
            it.statusText.lowercase().contains(q) ||
            it.packageName.lowercase().contains(q) ||
            dataHitIds.contains(it.id)
    }.take(35)
}

// --- JS Bridge callbacks ---

fun MenuViewModel.saveBlockDataFromJs(blockId: String, jsonStr: String) {
    viewModelScope.launch(Dispatchers.IO) {
        db.saveBlockDataJson(blockId, jsonStr)
        refreshStorageStats()
    }
}

fun MenuViewModel.updateBlockBadge(blockId: String, badge: String) {
    var updated: MenuItem? = null
    _items.value = _items.value.map {
        if (it.id == blockId) {
            updated = it.copy(badge = badge)
            updated!!
        } else it
    }
    updated?.let { item -> viewModelScope.launch(Dispatchers.IO) { db.upsertItem(item) } }
}

fun MenuViewModel.updateBlockStatus(blockId: String, statusText: String) {
    var updated: MenuItem? = null
    _items.value = _items.value.map {
        if (it.id == blockId) {
            updated = it.copy(statusText = statusText)
            updated!!
        } else it
    }
    updated?.let { item -> viewModelScope.launch(Dispatchers.IO) { db.upsertItem(item) } }
}

fun MenuViewModel.setSharedStateValue(key: String, valStr: String) {
    val next = _sharedData.value.toMutableMap().apply { put(key, valStr) }
    _sharedData.value = next
    viewModelScope.launch(Dispatchers.IO) { db.saveSharedData(next) }
    syncSharedStateToWebViews(next)
}

fun MenuViewModel.removeSharedStateValue(key: String) {
    val next = _sharedData.value.toMutableMap().apply { remove(key) }
    _sharedData.value = next
    viewModelScope.launch(Dispatchers.IO) { db.saveSharedData(next) }
    syncSharedStateToWebViews(next)
}

private fun MenuViewModel.syncSharedStateToWebViews(shared: Map<String, String>) {
    val jsonStr = db.json.encodeToString(shared)
    val safeJs = "if(window.__neuSyncShared) window.__neuSyncShared($jsonStr);"
    webViewPool.values.forEach { wv ->
        wv.post { wv.evaluateJavascript(safeJs, null) }
    }
}

// --- Export & Import ---

suspend fun MenuViewModel.buildFullBackupJson(): String = withContext(Dispatchers.IO) {
    flushAllOpenBlocks()
    val payload = BackupPayload(
        settings = _settings.value,
        items = db.loadAllItems(),
        blockData = db.loadAllBlockData(),
        sharedData = _sharedData.value,
        passwordHash = _passwordHash.value,
        vaultPasswordHash = _vaultPasswordHash.value
    )
    db.json.encodeToString(payload)
}

suspend fun MenuViewModel.buildSingleBlockJson(itemId: String): String? = withContext(Dispatchers.IO) {
    val meta = _items.value.find { it.id == itemId && (it.type == "block" || it.type == "python") } ?: return@withContext null
    val item = meta.copy(code = meta.code.ifEmpty { db.loadItemCode(meta.id) })
    val rawData = db.loadBlockDataJson(item.id)
    val payload = db.parseBlockDataCompat(rawData)
    db.json.encodeToString(SingleBlockExport(item = item, blockData = payload))
}

fun MenuViewModel.importRawContent(rawInput: String, targetParentId: String?) {
    if (isImporting.value) return
    val raw = rawInput.trim()
    if (raw.isBlank()) {
        showToast("Нет данных для импорта")
        return
    }
    if (raw.startsWith("<!doctype", ignoreCase = true) || raw.startsWith("<html", ignoreCase = true)) {
        val titleMatch = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE).find(raw)
        val title = titleMatch?.groupValues?.getOrNull(1)?.trim().takeUnless { it.isNullOrBlank() } ?: "HTML-БЛОК"
        saveBlock(null, title, targetParentId, "", raw, adaptTheme = true, fullscreen = false, pinned = false, locked = false)
        showImportModal.value = false
        return
    }

    isImporting.value = true
    viewModelScope.launch(Dispatchers.IO) {
        try {
            val rootObj = db.json.parseToJsonElement(raw).jsonObject
            if (rootObj.containsKey("blLauncherTheme")) {
                val pack = db.json.decodeFromJsonElement(CustomThemePack.serializer(), rootObj)
                withContext(Dispatchers.Main) {
                    applyCustomThemePack(pack)
                    isImporting.value = false
                    showImportModal.value = false
                }
                return@launch
            }
            if (rootObj.containsKey("menuBlockExport") && rootObj.containsKey("item")) {
                val single = db.json.decodeFromJsonElement(SingleBlockExport.serializer(), rootObj)
                val newId = "blk_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
                val (px, py) = findFreeDesktopSlot(targetParentId)
                val newItem = single.item.copy(
                    id = newId,
                    type = "block",
                    parentId = targetParentId,
                    posX = px,
                    posY = py
                )
                db.upsertItem(newItem)
                single.blockData?.let { db.saveBlockDataJson(newId, db.json.encodeToString(it)) }
                withContext(Dispatchers.Main) {
                    _items.value = _items.value + newItem
                    isImporting.value = false
                    showImportModal.value = false
                    showToast("Блок «${newItem.title}» импортирован")
                }
                refreshStorageStats()
                return@launch
            }

            // Быстрый однопроходный разбор JSON-бэкапа без двойной сериализации
            val settingsEl = rootObj["settings"]?.let { db.json.decodeFromJsonElement(MenuSettings.serializer(), it) }
            val itemsEl = rootObj["items"]?.let {
                db.json.decodeFromJsonElement(kotlinx.serialization.builtins.ListSerializer(MenuItem.serializer()), it)
            } ?: emptyList()

            val blockDataRawMap = linkedMapOf<String, String>()
            (rootObj["blockData"] as? JsonObject)?.forEach { (bId, el) ->
                blockDataRawMap[bId] = el.toString()
            }

            val sharedMap = linkedMapOf<String, String>()
            (rootObj["sharedData"] as? JsonObject)?.forEach { (k, v) ->
                sharedMap[k] = v.toString().trim('"')
            }
            val pwd = rootObj["passwordHash"]?.toString()?.trim('"') ?: ""
            val vPwd = rootObj["vaultPasswordHash"]?.toString()?.trim('"') ?: ""

            val cols = (settingsEl?.desktopCols ?: _settings.value.desktopCols).coerceIn(2, 12)
            val rows = (settingsEl?.desktopRows ?: _settings.value.desktopRows).coerceIn(3, 16)
            val stepX = 1f / cols
            val stepY = 1f / rows
            val normalized = normalizeItems(itemsEl).mapIndexed { idx, it ->
                if (it.posX < 0f || it.posY < 0f) {
                    val col = idx % cols
                    val row = (idx / cols) % rows
                    it.copy(posX = col * stepX, posY = row * stepY)
                } else it
            }

            val backup = BackupPayload(
                settings = settingsEl,
                items = normalized,
                blockData = emptyMap(),
                sharedData = sharedMap,
                passwordHash = pwd,
                vaultPasswordHash = vPwd
            )
            db.replaceAllState(backup)
            blockDataRawMap.forEach { (bId, dataJson) ->
                db.saveBlockDataJson(bId, dataJson)
            }

            withContext(Dispatchers.Main) {
                closeAllBlockWindows()
                if (settingsEl != null) _settings.value = settingsEl
                _items.value = normalized.map { it.copy(code = "") }
                _sharedData.value = sharedMap
                _passwordHash.value = pwd
                _vaultPasswordHash.value = vPwd
                _navStack.value = emptyList()
                _unlockedVaultIds.value = emptySet()
                isImporting.value = false
                showImportModal.value = false
                showToast("Конфигурация загружена (${normalized.size} шт.)")
            }
            refreshStorageStats()
        } catch (e: Throwable) {
            withContext(Dispatchers.Main) {
                isImporting.value = false
                showToast("Ошибка: некорректный JSON")
            }
        }
    }
}

fun MenuViewModel.saveAndroidAppItem(
    itemId: String,
    title: String,
    parentId: String?,
    icon: String,
    pinned: Boolean,
    locked: Boolean,
    keepAliveInBg: Boolean = false
) {
    val existing = _items.value.find { it.id == itemId && (it.type == "app" || it.type == "drawer" || it.type == "settings" || it.type == "ram_boost" || it.type == "ram_boost") } ?: return
    if (locked && _vaultPasswordHash.value.isBlank() && _passwordHash.value.isBlank()) {
        showToast("Задайте отдельный пароль Сейфа")
        showVaultSetupModal.value = true
    }
    val updated = existing.copy(
        title = title.trim().ifBlank { existing.title },
        parentId = parentId,
        icon = icon,
        locked = locked
    )
    _items.value = _items.value.map { if (it.id == itemId) updated else it }
    val curPins = _settings.value.pinnedIds
    if (pinned && !curPins.contains(itemId)) {
        updateSettings(true) { it.copy(pinnedIds = it.pinnedIds + itemId) }
    } else if (!pinned && curPins.contains(itemId)) {
        updateSettings(true) { it.copy(pinnedIds = it.pinnedIds.filterNot { id -> id == itemId }) }
    }
    viewModelScope.launch(Dispatchers.IO) { db.upsertItem(updated) }
    showToast("Ярлык обновлён")
}

fun MenuViewModel.addSpecialShortcut(type: String, title: String, defaultVec: String, parentId: String?) {
    val (px, py) = findFreeDesktopSlot(parentId)
    val item = MenuItem(
        id = "${type}_${System.currentTimeMillis()}",
        type = type,
        parentId = parentId,
        title = title,
        icon = defaultVec,
        visible = true,
        page = if (parentId == null) currentDesktopPage.value else 0,
            dockSlot = if (parentId == MenuViewModel.DOCK_PARENT_ID) (dockTargetSlot.value ?: findFreeDockSlot()) else -1,
            posX = px,
        posY = py,
        sortOrder = (_items.value.maxOfOrNull { it.sortOrder } ?: 0) + 1
    )
    _items.value = _items.value + item
    viewModelScope.launch(Dispatchers.IO) {
        db.upsertItem(item)
        refreshStorageStats()
    }
    showToast("Добавлено: $title")
}

fun MenuViewModel.addWidgetItem(appWidgetId: Int, label: String, spanCols: Int, spanRows: Int) {
    val cols = _settings.value.desktopCols.coerceIn(2, 12)
    val rows = _settings.value.desktopRows.coerceIn(3, 16)
    val sCols = spanCols.coerceIn(1, cols)
    val sRows = spanRows.coerceIn(1, rows)
    val stepX = 1f / cols
    val stepY = 1f / rows
    val curPage = currentDesktopPage.value
    val occupied = buildOccupiedCellSet(_items.value, cols, rows, page = curPage)

    var targetCol = 0
    var targetRow = 0
    var foundFreeRect = false
    outer@ for (r in 0..(rows - sRows).coerceAtLeast(0)) {
        for (c in 0..(cols - sCols).coerceAtLeast(0)) {
            var fits = true
            for (dr in 0 until sRows) {
                for (dc in 0 until sCols) {
                    if (occupied.contains((c + dc) to (r + dr))) { fits = false; break }
                }
                if (!fits) break
            }
            if (fits) { targetCol = c; targetRow = r; foundFreeRect = true; break@outer }
        }
    }
    if (!foundFreeRect) {
        val (px, py) = findFreeDesktopSlot(null)
        targetCol = (px / stepX).roundToInt().coerceIn(0, (cols - sCols).coerceAtLeast(0))
        targetRow = (py / stepY).roundToInt().coerceIn(0, (rows - sRows).coerceAtLeast(0))
    }

    val newId = "wgt_${appWidgetId}_${System.currentTimeMillis()}"
    val item = MenuItem(
        id = newId,
        type = "widget",
        parentId = null,
        title = label,
        appWidgetId = appWidgetId,
        spanCols = sCols,
        spanRows = sRows,
        visible = true,
        page = curPage,
        posX = targetCol * stepX,
        posY = targetRow * stepY,
        sortOrder = (_items.value.maxOfOrNull { it.sortOrder } ?: 0) + 1
    )
    _items.value = _items.value + item
    updateWidgetGeometryAndShiftIcons(newId, targetCol, targetRow, sCols, sRows, curPage)
    viewModelScope.launch(Dispatchers.IO) { refreshStorageStats() }
    showToast("Виджет добавлен (удерживайте его для перемещения/размера)")
}

fun MenuViewModel.updateWidgetSpan(itemId: String, spanCols: Int, spanRows: Int) {
    val item = _items.value.find { it.id == itemId && it.type == "widget" } ?: return
    val cols = _settings.value.desktopCols.coerceIn(2, 12)
    val rows = _settings.value.desktopRows.coerceIn(3, 16)
    val curCol = ((item.posX * cols).roundToInt()).coerceIn(0, cols - 1)
    val curRow = ((item.posY * rows).roundToInt()).coerceIn(0, rows - 1)
    updateWidgetGeometryAndShiftIcons(itemId, curCol, curRow, spanCols, spanRows, item.page)
}


fun MenuViewModel.savePythonBlock(
    editId: String?,
    title: String,
    parentId: String?,
    icon: String,
    code: String,
    pythonMode: String,
    pinned: Boolean,
    locked: Boolean,
    keepAliveInBg: Boolean = false
) {
    val cleanTitle = title.trim().ifBlank { "PYTHON СКРИПТ" }
    val all = _items.value.toMutableList()
    val targetId: String
    val savedItem: MenuItem

    if (locked && _vaultPasswordHash.value.isBlank() && _passwordHash.value.isBlank()) {
        showToast("Задайте отдельный пароль Сейфа")
        showVaultSetupModal.value = true
    }

    if (editId != null) {
        val existing = all.find { it.id == editId }
        targetId = editId
        savedItem = (existing ?: MenuItem(id = editId, type = "python")).copy(
            type = "python",
            parentId = parentId,
            title = cleanTitle,
            icon = icon,
            code = code,
            pythonMode = pythonMode,
            locked = locked
        )
        val idx = all.indexOfFirst { it.id == editId }
        if (idx >= 0) all[idx] = savedItem else all.add(savedItem)
        showToast("Python-блок обновлён")
    } else {
        targetId = "py_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        val (px, py) = findFreeDesktopSlot(parentId)
        val nextSort = (all.maxOfOrNull { it.sortOrder } ?: 0) + 1
        savedItem = MenuItem(
            id = targetId,
            type = "python",
            parentId = parentId,
            title = cleanTitle,
            icon = icon,
            code = code,
            pythonMode = pythonMode,
            visible = true,
            locked = locked,
            page = if (parentId == null) currentDesktopPage.value else 0,
            dockSlot = if (parentId == MenuViewModel.DOCK_PARENT_ID) (dockTargetSlot.value ?: findFreeDockSlot()) else -1,
            posX = px,
            posY = py,
            sortOrder = nextSort
        )
        all.add(savedItem)
        showToast("Python-блок добавлен")
    }

    _items.value = all
    updatePinState(targetId, pinned)
    viewModelScope.launch(Dispatchers.IO) {
        db.upsertItem(savedItem)
        refreshStorageStats()
    }
    if (parentId == MenuViewModel.DOCK_PARENT_ID) dockTargetSlot.value = null
}

fun MenuViewModel.addAndroidAppAt(app: com.blik.mmenu.model.InstalledAppInfo, normX: Float, normY: Float) {
    val cols = _settings.value.desktopCols.coerceIn(2, 12)
    val rows = _settings.value.desktopRows.coerceIn(3, 16)
    val stepX = 1f / cols
    val stepY = 1f / rows
    var c = (normX / stepX).roundToInt().coerceIn(0, cols - 1)
    var r = (normY / stepY).roundToInt().coerceIn(0, rows - 1)

    val curPage = currentDesktopPage.value
    val occupied = buildOccupiedCellSet(_items.value, cols, rows, page = curPage)
    if (occupied.contains(c to r)) {
        val free = findNearestFreeCell(c, r, cols, rows, occupied)
        c = free.first
        r = free.second
    }

    val item = MenuItem(
        id = "app_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
        type = "app",
        parentId = null,
        title = app.label,
        packageName = app.packageName,
        visible = true,
        page = curPage,
        posX = c * stepX,
        posY = r * stepY,
        sortOrder = (_items.value.maxOfOrNull { it.sortOrder } ?: 0) + 1
    )
    _items.value = _items.value + item
    viewModelScope.launch(Dispatchers.IO) {
        db.upsertItem(item)
        refreshStorageStats()
    }
    showToast("Добавлено на стол: ${app.label}")
}

fun MenuViewModel.onNewAppInstalled(packageName: String) {
    loadInstalledAppsAsync()
    if (!_settings.value.autoAddNewApps) return
    val ctx = getApplication<android.app.Application>()
    if (packageName == ctx.packageName) return
    if (_items.value.any { it.type == "app" && it.packageName == packageName }) return

    viewModelScope.launch(Dispatchers.IO) {
        val pm = ctx.packageManager
        if (pm.getLaunchIntentForPackage(packageName) == null) return@launch
        val label = runCatching {
            val ai = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(ai).toString().trim()
        }.getOrDefault("").ifBlank { packageName }
        withContext(Dispatchers.Main) {
            if (_items.value.none { it.type == "app" && it.packageName == packageName }) {
                addAndroidApps(listOf(com.blik.mmenu.model.InstalledAppInfo(packageName, label)), null)
            }
        }
    }
}

fun MenuViewModel.onAppUninstalled(packageName: String) {
    com.blik.mmenu.util.AppLauncherUtils.evictAppIcon(packageName)
    loadInstalledAppsAsync()
    val toRemove = _items.value.filter { it.type == "app" && it.packageName == packageName }.map { it.id }.toSet()
    if (toRemove.isEmpty()) return
    _items.value = _items.value.filterNot { toRemove.contains(it.id) }
    updateSettings(true) { s -> s.copy(pinnedIds = s.pinnedIds.filterNot { toRemove.contains(it) }) }
    viewModelScope.launch(Dispatchers.IO) {
        db.deleteItems(toRemove)
        refreshStorageStats()
    }
}


fun MenuViewModel.addDesktopPage() {
    val curCount = _settings.value.desktopPageCount.coerceIn(1, 20)
    if (curCount >= 20) { showToast("Максимум 20 экранов"); return }
    val newCount = curCount + 1
    updateSettings(true) { it.copy(desktopPageCount = newCount) }
    currentDesktopPage.value = newCount - 1
    showToast("Добавлен экран №$newCount")
}

fun MenuViewModel.setHomeDesktopPage(pageIdx: Int) {
    val maxIdx = (_settings.value.desktopPageCount - 1).coerceAtLeast(0)
    val safe = pageIdx.coerceIn(0, maxIdx)
    updateSettings(true) { it.copy(homePageIndex = safe) }
    showToast("Экран №${safe + 1} назначен основным")
}

fun MenuViewModel.removeDesktopPage(pageIdx: Int) {
    val curCount = _settings.value.desktopPageCount.coerceIn(1, 20)
    if (curCount <= 1) { showToast("Нельзя удалить единственный экран"); return }
    val safeDel = pageIdx.coerceIn(0, curCount - 1)
    val movedItems = mutableListOf<MenuItem>()
    _items.value = _items.value.map { it ->
        if (it.parentId == null) {
            val newPage = when {
                it.page == safeDel -> (safeDel - 1).coerceAtLeast(0)
                it.page > safeDel -> it.page - 1
                else -> it.page
            }
            if (newPage != it.page) {
                val m = it.copy(page = newPage)
                movedItems.add(m)
                m
            } else it
        } else it
    }
    if (movedItems.isNotEmpty()) {
        viewModelScope.launch(Dispatchers.IO) { db.upsertItemsBatch(movedItems) }
    }
    val newCount = curCount - 1
    val curHome = _settings.value.homePageIndex
    val newHome = when {
        curHome == safeDel -> (safeDel - 1).coerceAtLeast(0)
        curHome > safeDel -> curHome - 1
        else -> curHome
    }.coerceIn(0, newCount - 1)
    updateSettings(true) { it.copy(desktopPageCount = newCount, homePageIndex = newHome) }
    if (currentDesktopPage.value >= newCount) currentDesktopPage.value = newCount - 1
    showToast("Экран удалён")
}


fun MenuViewModel.moveItemToDockSlot(itemId: String, targetSlot: Int) {
    val item = _items.value.find { it.id == itemId } ?: return
    if (item.type == "widget") return
    val maxSlots = (_settings.value.dockCols.coerceIn(3, 17) * _settings.value.dockRows.coerceIn(1, 2)).coerceAtLeast(1)
    val safeSlot = targetSlot.coerceIn(0, maxSlots - 1)
    val occupant = _items.value.firstOrNull {
        it.id != itemId && it.parentId == MenuViewModel.DOCK_PARENT_ID && it.dockSlot == safeSlot
    }
    val oldSlot = if (item.parentId == MenuViewModel.DOCK_PARENT_ID) item.dockSlot else -1
    val changed = mutableListOf<MenuItem>()
    val updatedTarget = item.copy(parentId = MenuViewModel.DOCK_PARENT_ID, dockSlot = safeSlot)
    changed.add(updatedTarget)

    val updatedOcc = if (occupant != null) {
        val nextSlot = if (oldSlot >= 0) oldSlot else {
            val used = _items.value.filter { it.parentId == MenuViewModel.DOCK_PARENT_ID }.map { it.dockSlot }.toSet()
            (0 until maxSlots).firstOrNull { !used.contains(it) } ?: -1
        }
        val o = if (nextSlot >= 0) occupant.copy(dockSlot = nextSlot)
        else occupant.copy(parentId = null, dockSlot = -1, page = currentDesktopPage.value)
        changed.add(o)
        o
    } else null

    _items.value = _items.value.map {
        when (it.id) {
            updatedTarget.id -> updatedTarget
            updatedOcc?.id -> updatedOcc
            else -> it
        }
    }
    updatePinState(itemId, false)
    viewModelScope.launch(Dispatchers.IO) { db.upsertItemsBatch(changed) }
    showToast("Добавлено в Док")
}

fun MenuViewModel.moveDockItemToDesktop(itemId: String, normX: Float, normY: Float, targetPage: Int = currentDesktopPage.value) {
    val item = _items.value.find { it.id == itemId && it.parentId == MenuViewModel.DOCK_PARENT_ID } ?: return
    val moved = item.copy(parentId = null, dockSlot = -1, page = targetPage)
    _items.value = _items.value.map { if (it.id == itemId) moved else it }
    updateItemPosition(itemId, normX, normY, _settings.value.snapToGrid, targetPage)
    showToast("Перенесено на рабочий стол")
}

fun MenuViewModel.findFreeDockSlot(): Int {
    val maxSlots = (_settings.value.dockCols.coerceIn(3, 17) * _settings.value.dockRows.coerceIn(1, 2)).coerceAtLeast(1)
    val used = _items.value.filter { it.visible && it.parentId == MenuViewModel.DOCK_PARENT_ID }.map { it.dockSlot }.toSet()
    return (0 until maxSlots).firstOrNull { !used.contains(it) } ?: 0
}


fun MenuViewModel.setAppDrawerButtonVisible(enabled: Boolean) {
    updateSettings(true) { it.copy(appDrawerDockBtn = enabled) }
    val existing = _items.value.find { it.id == "builtin_drawer" } ?: _items.value.find { it.type == "drawer" }
    if (enabled) {
        if (existing == null) {
            val slot = findFreeDockSlot()
            val item = MenuItem(
                id = "builtin_drawer",
                type = "drawer",
                parentId = MenuViewModel.DOCK_PARENT_ID,
                dockSlot = slot,
                title = "ПРИЛОЖЕНИЯ",
                icon = _settings.value.appDrawerIcon,
                visible = true,
                sortOrder = (_items.value.maxOfOrNull { it.sortOrder } ?: 0) + 1
            )
            _items.value = _items.value + item
            viewModelScope.launch(Dispatchers.IO) { db.upsertItem(item) }
        } else if (!existing.visible) {
            val upd = existing.copy(visible = true)
            _items.value = _items.value.map { if (it.id == upd.id) upd else it }
            viewModelScope.launch(Dispatchers.IO) { db.upsertItem(upd) }
        }
    } else if (existing != null && existing.parentId == MenuViewModel.DOCK_PARENT_ID) {
        val upd = existing.copy(visible = false)
        _items.value = _items.value.map { if (it.id == upd.id) upd else it }
        viewModelScope.launch(Dispatchers.IO) { db.upsertItem(upd) }
    }
}

fun MenuViewModel.updateDrawerIconEverywhere(newIcon: String) {
    updateSettings(true) { it.copy(appDrawerIcon = newIcon) }
    val target = _items.value.find { it.id == "builtin_drawer" } ?: _items.value.find { it.type == "drawer" }
    if (target != null) {
        val upd = target.copy(icon = newIcon)
        _items.value = _items.value.map { if (it.id == upd.id) upd else it }
        viewModelScope.launch(Dispatchers.IO) { db.upsertItem(upd) }
    }
}


fun MenuViewModel.applyCustomThemePack(pack: CustomThemePack) {
    val cleanId = pack.id.ifBlank { "theme_${System.currentTimeMillis()}" }
    val normalized = pack.copy(id = cleanId)
    val nextList = (_importedThemes.value.filterNot { it.id == cleanId } + normalized)
    _importedThemes.value = nextList
    viewModelScope.launch(Dispatchers.IO) {
        db.saveImportedThemes(nextList)
    }

    var nextWallpaper = normalized.wallpaper
    var nextWpImage = _settings.value.wallpaperImage
    if (normalized.wallpaperImageBase64.isNotBlank()) {
        nextWallpaper = "custom"
        nextWpImage = normalized.wallpaperImageBase64
    }

    updateSettings(true) { cur ->
        cur.copy(
            theme = "imported",
            activeCustomThemeId = cleanId,
            customThemeColors = false,
            accent = normalized.accentHex.ifBlank { cur.accent },
            neonPreset = normalized.neonPreset,
            neonHue = normalized.neonHue,
            neonStrength = normalized.neonStrength,
            radius = normalized.radius,
            shadowDepth = normalized.shadowDepth,
            shadowIntensity = normalized.shadowIntensity,
            glassOpacity = normalized.glassOpacity,
            folderOpacity = normalized.folderOpacity,
            statusBarOpacity = normalized.statusBarOpacity,
            statusBarStyle = normalized.statusBarStyle,
            dockOpacity = normalized.dockOpacity,
            dockStyle = normalized.dockStyle,
            dockNoIconBg = normalized.dockNoIconBg,
            fontFamily = normalized.fontFamily,
            uppercase = normalized.uppercase,
            textShadow = normalized.textShadow,
            wallpaper = nextWallpaper,
            wallpaperImage = nextWpImage,
        )
    }
    showToast("Тема «${normalized.name}» применена!")
}

fun MenuViewModel.deleteCustomThemePack(themeId: String) {
    val nextList = _importedThemes.value.filterNot { it.id == themeId }
    _importedThemes.value = nextList
    if (_settings.value.theme == "imported" && _settings.value.activeCustomThemeId == themeId) {
        updateSettings(true) { it.copy(theme = "dark", activeCustomThemeId = "") }
    }
    viewModelScope.launch(Dispatchers.IO) {
        db.saveImportedThemes(nextList)
    }
    showToast("Тема удалена")
}

fun MenuViewModel.buildCurrentThemePackJson(): String {
    val s = _settings.value
    val t = tokens.value
    val activePack = if (s.theme == "imported") _importedThemes.value.find { it.id == s.activeCustomThemeId } else null
    val pal = AppPresets.THEMES[s.theme]
    val pack = CustomThemePack(
        blLauncherTheme = true,
        version = 1,
        id = activePack?.id ?: "theme_${System.currentTimeMillis()}",
        name = activePack?.name ?: (pal?.name ?: "Моя тема"),
        isDark = t.isDark,
        renderStyle = t.renderStyle,
        bgHex = t.bgHex,
        surfaceHex = if (s.customThemeColors) s.customSurfaceColor else (pal?.surfaceHex ?: "#202630"),
        surfaceAltHex = if (s.customThemeColors) s.customSurfaceAltColor else (pal?.surfaceAltHex ?: "#262D39"),
        inputBgHex = t.inputBgHex,
        textHex = t.textHex,
        textMutedHex = t.textMutedHex,
        accentHex = t.accentHex,
        neonPreset = s.neonPreset,
        neonHue = s.neonHue,
        neonStrength = s.neonStrength,
        radius = s.radius,
        shadowDepth = s.shadowDepth,
        shadowIntensity = s.shadowIntensity,
        glassOpacity = s.glassOpacity,
        folderOpacity = s.folderOpacity,
        statusBarOpacity = s.statusBarOpacity,
        statusBarStyle = s.statusBarStyle,
        dockOpacity = s.dockOpacity,
        dockStyle = s.dockStyle,
        dockNoIconBg = s.dockNoIconBg,
        fontFamily = s.fontFamily,
        uppercase = s.uppercase,
        textShadow = s.textShadow,
        wallpaper = s.wallpaper
    )
    return db.json.encodeToString(pack)
}


fun MenuViewModel.hideBuiltinTheme(themeKey: String) {
    val curHidden = _settings.value.hiddenBuiltinThemes.toSet()
    val visibleRemaining = AppPresets.THEMES.keys.filterNot { curHidden.contains(it) || it == themeKey }
    if (visibleRemaining.isEmpty() && _importedThemes.value.isEmpty()) {
        showToast("Должна остаться хотя бы одна тема")
        return
    }
    val nextHidden = (curHidden + themeKey).toList()
    val fallbackKey = visibleRemaining.firstOrNull()
    updateSettings(true) { cur ->
        val switchedTheme = if (cur.theme == themeKey) {
            if (fallbackKey != null) fallbackKey else "imported"
        } else cur.theme
        val switchedId = if (cur.theme == themeKey && fallbackKey == null) {
            _importedThemes.value.firstOrNull()?.id ?: ""
        } else cur.activeCustomThemeId
        cur.copy(hiddenBuiltinThemes = nextHidden, theme = switchedTheme, activeCustomThemeId = switchedId)
    }
    showToast("Тема удалена из списка")
}

fun MenuViewModel.keepOnlySimpleThemes() {
    val simpleKeys = setOf("flat_dark", "flat_light", "flat_amoled")
    val toHide = AppPresets.THEMES.keys.filterNot { simpleKeys.contains(it) }
    updateSettings(true) { cur ->
        val nextTheme = if (simpleKeys.contains(cur.theme) || cur.theme == "imported") cur.theme else "flat_dark"
        cur.copy(
            hiddenBuiltinThemes = toHide,
            theme = nextTheme,
            neonPreset = "none",
            shadowDepth = 0,
            textShadow = false
        )
    }
    showToast("Оставлены только простые темы")
}

fun MenuViewModel.restoreAllBuiltinThemes() {
    updateSettings(true) { it.copy(hiddenBuiltinThemes = emptyList()) }
    showToast("Все стандартные темы восстановлены")
}


fun MenuViewModel.moveItemToDesktopPage(itemId: String, targetPage: Int) {
    val pageCount = _settings.value.desktopPageCount.coerceIn(1, 20)
    val safePage = targetPage.coerceIn(0, pageCount - 1)
    val item = _items.value.find { it.id == itemId } ?: return
    if (item.type == "widget") {
        val cols = _settings.value.desktopCols.coerceIn(2, 12)
        val rows = _settings.value.desktopRows.coerceIn(3, 16)
        val c0 = (item.posX * cols).roundToInt().coerceIn(0, (cols - item.spanCols).coerceAtLeast(0))
        val r0 = (item.posY * rows).roundToInt().coerceIn(0, (rows - item.spanRows).coerceAtLeast(0))
        updateWidgetGeometryAndShiftIcons(item.id, c0, r0, item.spanCols, item.spanRows, safePage)
    } else {
        val cols = _settings.value.desktopCols.coerceIn(2, 12)
        val rows = _settings.value.desktopRows.coerceIn(3, 16)
        val stepX = 1f / cols
        val stepY = 1f / rows
        val occ = buildOccupiedCellSet(_items.value, cols, rows, page = safePage, excludeId = item.id)
        val prefC = if (item.posX >= 0f) (item.posX / stepX).roundToInt().coerceIn(0, cols - 1) else 0
        val prefR = if (item.posY >= 0f) (item.posY / stepY).roundToInt().coerceIn(0, rows - 1) else 0
        val (fc, fr) = if (!occ.contains(prefC to prefR)) prefC to prefR else findNearestFreeCell(prefC, prefR, cols, rows, occ)
        val upd = item.copy(parentId = null, dockSlot = -1, page = safePage, posX = fc * stepX, posY = fr * stepY)
        _items.value = _items.value.map { if (it.id == item.id) upd else it }
        viewModelScope.launch(Dispatchers.IO) { db.upsertItem(upd) }
    }
    currentDesktopPage.value = safePage
    showToast("Перенесено на экран №${safePage + 1}")
}


fun MenuViewModel.uninstallAppCompletely(packageName: String) {
    if (packageName.isBlank()) return
    val ok = com.blik.mmenu.util.AppLauncherUtils.uninstallAndroidApp(getApplication(), packageName)
    if (!ok) showToast("Не удалось запустить удаление")
}

fun MenuViewModel.syncRemovedApps() {
    val ctx = getApplication<android.app.Application>()
    val appItems = _items.value.filter { it.type == "app" && it.packageName.isNotBlank() }
    if (appItems.isEmpty()) return
    viewModelScope.launch(Dispatchers.IO) {
        val pm = ctx.packageManager
        val gonePkgs = appItems.map { it.packageName }.distinct().filter { pkg ->
            runCatching { pm.getApplicationInfo(pkg, 0); false }.getOrDefault(true)
        }
        if (gonePkgs.isNotEmpty()) {
            withContext(Dispatchers.Main) {
                gonePkgs.forEach { onAppUninstalled(it) }
            }
        }
    }
}

fun MenuViewModel.insertDesktopPageAt(insertIdx: Int) {
    val curCount = _settings.value.desktopPageCount.coerceIn(1, 20)
    if (curCount >= 20) { showToast("Максимум 20 экранов"); return }
    val safeIdx = insertIdx.coerceIn(0, curCount)
    val shifted = mutableListOf<MenuItem>()
    _items.value = _items.value.map { it ->
        if (it.parentId == null && it.page >= safeIdx) {
            val m = it.copy(page = it.page + 1)
            shifted.add(m)
            m
        } else it
    }
    if (shifted.isNotEmpty()) {
        viewModelScope.launch(Dispatchers.IO) { db.upsertItemsBatch(shifted) }
    }
    val oldHome = _settings.value.homePageIndex
    val newHome = if (oldHome >= safeIdx) oldHome + 1 else oldHome
    updateSettings(true) { it.copy(desktopPageCount = curCount + 1, homePageIndex = newHome) }
    currentDesktopPage.value = safeIdx
    showToast("Добавлен экран №${safeIdx + 1}")
}

fun MenuViewModel.swapDesktopPages(idxA: Int, idxB: Int) {
    val curCount = _settings.value.desktopPageCount.coerceIn(1, 20)
    if (idxA !in 0 until curCount || idxB !in 0 until curCount || idxA == idxB) return
    val changed = mutableListOf<MenuItem>()
    _items.value = _items.value.map { it ->
        if (it.parentId == null) {
            val np = when (it.page) {
                idxA -> idxB
                idxB -> idxA
                else -> it.page
            }
            if (np != it.page) {
                val m = it.copy(page = np)
                changed.add(m)
                m
            } else it
        } else it
    }
    if (changed.isNotEmpty()) {
        viewModelScope.launch(Dispatchers.IO) { db.upsertItemsBatch(changed) }
    }
    val oldHome = _settings.value.homePageIndex
    val newHome = when (oldHome) {
        idxA -> idxB
        idxB -> idxA
        else -> oldHome
    }
    updateSettings(true) { it.copy(homePageIndex = newHome) }
    if (currentDesktopPage.value == idxA) currentDesktopPage.value = idxB
    else if (currentDesktopPage.value == idxB) currentDesktopPage.value = idxA
    showToast("Экраны переставлены")
}
