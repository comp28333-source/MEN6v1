package com.blik.mmenu.viewmodel

import android.app.Application
import android.webkit.WebView
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blik.mmenu.data.DatabaseHelper
import com.blik.mmenu.model.AppPresets
import com.blik.mmenu.model.CustomThemePack
import com.blik.mmenu.model.EffectiveSettings
import com.blik.mmenu.model.InstalledAppInfo
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.model.OpenWindowState
import com.blik.mmenu.model.WidgetProviderItem
import com.blik.mmenu.util.WidgetUtils
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.resolveThemeTokens
import com.blik.mmenu.util.AppLauncherUtils
import com.blik.mmenu.util.ImageAndFileUtils
import com.blik.mmenu.util.HardwareBridgeUtils
import com.blik.mmenu.util.PythonRunner
import java.util.concurrent.LinkedBlockingQueue
import com.blik.mmenu.util.SecurityUtils
import com.blik.mmenu.util.SystemBarsUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class MenuViewModel(application: Application) : AndroidViewModel(application) {
    val db = DatabaseHelper(application)

    internal val _settings = MutableStateFlow(MenuSettings())
    val settings: StateFlow<MenuSettings> = _settings.asStateFlow()

    internal val _items = MutableStateFlow<List<MenuItem>>(emptyList())
    val items: StateFlow<List<MenuItem>> = _items.asStateFlow()

    internal val _navStack = MutableStateFlow<List<String>>(emptyList())
    val navStack: StateFlow<List<String>> = _navStack.asStateFlow()

    val currentDesktopPage = MutableStateFlow(0)
    val homeJumpNonce = MutableStateFlow(0)
    val dockTargetSlot = MutableStateFlow<Int?>(null)
    val isWallpaperPaused = MutableStateFlow(false)

    internal val _passwordHash = MutableStateFlow("")
    val passwordHash: StateFlow<String> = _passwordHash.asStateFlow()

    internal val _vaultPasswordHash = MutableStateFlow("")
    val vaultPasswordHash: StateFlow<String> = _vaultPasswordHash.asStateFlow()

    internal val _sharedData = MutableStateFlow<Map<String, String>>(emptyMap())
    internal val _importedThemes = MutableStateFlow<List<CustomThemePack>>(emptyList())
    val importedThemes: StateFlow<List<CustomThemePack>> = _importedThemes.asStateFlow()
    val sharedData: StateFlow<Map<String, String>> = _sharedData.asStateFlow()

    internal val _unlockedVaultIds = MutableStateFlow<Set<String>>(emptySet())
    val unlockedVaultIds: StateFlow<Set<String>> = _unlockedVaultIds.asStateFlow()

    internal val _isLockedScreen = MutableStateFlow(false)
    val isLockedScreen: StateFlow<Boolean> = _isLockedScreen.asStateFlow()

    internal val _vaultPromptItem = MutableStateFlow<MenuItem?>(null)
    val vaultPromptItem: StateFlow<MenuItem?> = _vaultPromptItem.asStateFlow()
    internal var pendingVaultCallback: (() -> Unit)? = null

    internal val _openWindows = MutableStateFlow<List<OpenWindowState>>(emptyList())
    val openWindows: StateFlow<List<OpenWindowState>> = _openWindows.asStateFlow()

    internal val _activeWindowId = MutableStateFlow<String?>(null)
    val activeWindowId: StateFlow<String?> = _activeWindowId.asStateFlow()

    internal val _isWorkspaceOpen = MutableStateFlow(false)
    val isWorkspaceOpen: StateFlow<Boolean> = _isWorkspaceOpen.asStateFlow()

    internal val _splitMode = MutableStateFlow(false)
    val splitMode: StateFlow<Boolean> = _splitMode.asStateFlow()

    internal val _splitSecondId = MutableStateFlow<String?>(null)
    val splitSecondId: StateFlow<String?> = _splitSecondId.asStateFlow()

    internal val _storageSizeLabel = MutableStateFlow("1 КБ")
    val storageSizeLabel: StateFlow<String> = _storageSizeLabel.asStateFlow()

    internal val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    internal val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    internal val _appsLoading = MutableStateFlow(false)
    val appsLoading: StateFlow<Boolean> = _appsLoading.asStateFlow()

    // Dialog & overlay states
    val showSettingsModal = MutableStateFlow(false)
    val settingsTab = MutableStateFlow(0)
    val manageParentId = MutableStateFlow<String?>(null)

    val showCategoryEditor = MutableStateFlow(false)
    val editingCategoryId = MutableStateFlow<String?>(null)
    val categoryEditorParentId = MutableStateFlow<String?>(null)

    val showBlockEditor = MutableStateFlow(false)
    val showPythonEditor = MutableStateFlow(false)
    val editingPythonId = MutableStateFlow<String?>(null)
    val pythonEditorParentId = MutableStateFlow<String?>(null)
    val activePythonItemId = MutableStateFlow<String?>(null)
    val pythonOutput = MutableStateFlow("")
    val pythonIsRunning = MutableStateFlow(false)
    val pythonWaitingInput = MutableStateFlow(false)
    private var pythonInputQueue = LinkedBlockingQueue<String>(4)
    private var pythonRunJob: Job? = null
    val editingBlockId = MutableStateFlow<String?>(null)
    val blockEditorParentId = MutableStateFlow<String?>(null)
    val prefillBlockCode = MutableStateFlow<String?>(null)

    val showAppPicker = MutableStateFlow(false)
    val showAppDrawer = MutableStateFlow(false)
    val showAppEditor = MutableStateFlow(false)
    val editingAppId = MutableStateFlow<String?>(null)
    val showWidgetPicker = MutableStateFlow(false)
    val editingWidgetId = MutableStateFlow<String?>(null)
    val installedWidgets = MutableStateFlow<List<WidgetProviderItem>>(emptyList())
    val widgetsLoading = MutableStateFlow(false)
    var onDeleteWidgetHostId: ((Int) -> Unit)? = null
    val appPickerParentId = MutableStateFlow<String?>(null)

    val showSearchModal = MutableStateFlow(false)
    val showTaskSwitcher = MutableStateFlow(false)
    val showPasswordModal = MutableStateFlow(false)
    val showVaultSetupModal = MutableStateFlow(false)
    val showGuideModal = MutableStateFlow(false)
    val showErrorConsole = MutableStateFlow(false)
    val actionSheetItemId = MutableStateFlow<String?>(null)
    val moveTargetItemId = MutableStateFlow<String?>(null)
    val exportModalData = MutableStateFlow<Pair<String, String>?>(null)
    val showImportModal = MutableStateFlow(false)
    val isImporting = MutableStateFlow(false)
    val activeWidgetEditId = MutableStateFlow<String?>(null)
    val folderOrigin = MutableStateFlow<Offset?>(null)
    val isFolderClosing = MutableStateFlow(false)

    // Live WebView pool (kept alive across background switches and Split View)
    val webViewPool = mutableMapOf<String, WebView>()
    @Volatile
    var spareWebView: WebView? = null
    private var pythonPrewarmed = false
    val webViewBridgeCallbacks = mutableMapOf<String, () -> Unit>()

    private var toastJob: Job? = null
    private var autoLockJob: Job? = null
    private var vaultAutoLockJob: Job? = null
    private var settingsSaveJob: Job? = null

    val effectiveSettings: StateFlow<EffectiveSettings> =
        combine(_settings, _items, _navStack) { base, allItems, stack ->
            val cat = stack.lastOrNull()?.let { id ->
                allItems.find { it.id == id && it.type == "category" }
            }
            computeEffective(base, cat)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, computeEffective(MenuSettings(), null))

    val tokens: StateFlow<NeuThemeTokens> =
        combine(effectiveSettings, _settings, _importedThemes) { eff, s, packs ->
            val pack = if (eff.theme == "imported" && s.activeCustomThemeId.isNotBlank()) {
                packs.find { it.id == s.activeCustomThemeId }
            } else null
            resolveThemeTokens(eff, pack)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, resolveThemeTokens(computeEffective(MenuSettings(), null)))

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val loadedSettings = db.loadSettings()
            val loadedItems = normalizeItems(db.loadItemsMetadata())
            val loadedPwd = db.loadPasswordHash()
            val loadedVaultPwd = db.loadVaultPasswordHash()
            val loadedShared = db.loadSharedData()
            _importedThemes.value = db.loadImportedThemes()

            _settings.value = loadedSettings
            currentDesktopPage.value = loadedSettings.homePageIndex.coerceIn(0, (loadedSettings.desktopPageCount - 1).coerceAtLeast(0))
            val baseList = if (loadedItems.isEmpty()) {
                val settingsShortcut = MenuItem(
                    id = "builtin_settings",
                    type = "settings",
                    parentId = null,
                    title = "НАСТРОЙКИ",
                    icon = "vec:sliders|#007aff",
                    posX = 0f,
                    posY = 0f,
                    sortOrder = 0
                )
                db.upsertItem(settingsShortcut)
                mutableListOf(settingsShortcut)
            } else loadedItems.toMutableList()

            if (loadedSettings.appDrawerDockBtn && baseList.none { it.type == "drawer" }) {
                val lastDockSlot = (loadedSettings.dockCols.coerceIn(3, 17) - 1)
                val usedSlots = baseList.filter { it.parentId == DOCK_PARENT_ID }.map { it.dockSlot }.toSet()
                val freeSlot = if (!usedSlots.contains(lastDockSlot)) lastDockSlot
                else (0 until (loadedSettings.dockCols * loadedSettings.dockRows)).firstOrNull { !usedSlots.contains(it) } ?: 0
                val drawerItem = MenuItem(
                    id = "builtin_drawer",
                    type = "drawer",
                    parentId = DOCK_PARENT_ID,
                    dockSlot = freeSlot,
                    title = "ПРИЛОЖЕНИЯ",
                    icon = loadedSettings.appDrawerIcon,
                    visible = true,
                    sortOrder = (baseList.maxOfOrNull { it.sortOrder } ?: 0) + 1
                )
                db.upsertItem(drawerItem)
                baseList.add(drawerItem)
            }
            val guideDone = db.getMeta("builtin_guide_v1") == "1"
            if (!guideDone && baseList.none { it.id == "builtin_guide" }) {
                val guideHtml = runCatching {
                    getApplication<Application>().assets.open("guide.html").bufferedReader(Charsets.UTF_8).use { it.readText() }
                }.getOrDefault("")
                if (guideHtml.isNotBlank()) {
                    val cols = loadedSettings.desktopCols.coerceIn(2, 12)
                    val rows = loadedSettings.desktopRows.coerceIn(3, 16)
                    val stepX = 1f / cols
                    val stepY = 1f / rows
                    val targetPage = loadedSettings.homePageIndex.coerceIn(0, (loadedSettings.desktopPageCount - 1).coerceAtLeast(0))
                    val used = mutableSetOf<Pair<Int, Int>>()
                    baseList.filter { it.visible && it.parentId == null && it.page == targetPage && it.posX >= 0f && it.posY >= 0f }.forEach { it ->
                        val c0 = (it.posX / stepX).roundToInt().coerceIn(0, cols - 1)
                        val r0 = (it.posY / stepY).roundToInt().coerceIn(0, rows - 1)
                        if (it.type == "widget") {
                            for (dr in 0 until it.spanRows) for (dc in 0 until it.spanCols) {
                                used.add((c0 + dc).coerceAtMost(cols - 1) to (r0 + dr).coerceAtMost(rows - 1))
                            }
                        } else used.add(c0 to r0)
                    }
                    var gx = 0f
                    var gy = 0f
                    run {
                        for (r in 0 until rows) {
                            for (c in 0 until cols) {
                                if (!used.contains(c to r)) {
                                    gx = c * stepX
                                    gy = r * stepY
                                    return@run
                                }
                            }
                        }
                    }
                    val guideItem = MenuItem(
                        id = "builtin_guide",
                        type = "block",
                        parentId = null,
                        title = "ИНСТРУКЦИЯ",
                        icon = "vec:book|${loadedSettings.accent}",
                        code = guideHtml,
                        adaptTheme = true,
                        fullscreen = false,
                        visible = true,
                        page = targetPage,
                        posX = gx,
                        posY = gy,
                        sortOrder = (baseList.maxOfOrNull { it.sortOrder } ?: 0) + 1
                    )
                    db.upsertItem(guideItem)
                    db.setMeta("builtin_guide_v1", "1")
                    baseList.add(guideItem.copy(code = ""))
                }
            }
            val finalItems = baseList
            _items.value = finalItems
            _passwordHash.value = loadedPwd
            _vaultPasswordHash.value = loadedVaultPwd
            _sharedData.value = loadedShared
            if (loadedPwd.isNotBlank()) {
                _isLockedScreen.value = true
            }
            refreshStorageStats()
            runCatching {
                val apps = AppLauncherUtils.loadInstalledApps(getApplication())
                _installedApps.value = apps
                apps.take(120).forEach { AppLauncherUtils.getAppIconBitmap(getApplication(), it.packageName) }
                if (!pythonPrewarmed && finalItems.any { it.type == "python" && it.pythonMode == "builtin" }) {
                    pythonPrewarmed = true
                    runCatching {
                        if (!com.chaquo.python.Python.isStarted()) {
                            com.chaquo.python.Python.start(com.chaquo.python.android.AndroidPlatform(getApplication()))
                        }
                    }
                }
            }
        }
    }

    fun computeEffective(base: MenuSettings, cat: MenuItem?): EffectiveSettings {
        if (cat == null) {
            return EffectiveSettings(
                base = base,
                theme = if (base.theme == "imported" || AppPresets.THEMES.containsKey(base.theme)) base.theme else "dark",
                accent = base.accent,
                activeStyle = base.menuStyle.ifBlank { "free" },
                iconSize = base.iconSize,
                iconCols = base.iconCols,
                iconGapX = base.iconGapX,
                iconGapY = base.iconGapY,
                showIconsInList = base.showIconsInList,
                fontSizeSp = base.desktopFontSize
            )
        }
        val cs = cat.catSettings
        val catDefaultTheme = if (base.categoryTheme != "inherit" && (base.categoryTheme == "imported" || AppPresets.THEMES.containsKey(base.categoryTheme))) base.categoryTheme else base.theme
        val resolvedTheme = if (cs != null && cs.theme != "inherit" && (cs.theme == "imported" || AppPresets.THEMES.containsKey(cs.theme))) cs.theme else catDefaultTheme
        val catDefaultAccent = if (base.categoryAccent.matches(Regex("^#[0-9a-fA-F]{6}$"))) base.categoryAccent else base.accent
        val resolvedAccent = if (cs != null && cs.accent.matches(Regex("^#[0-9a-fA-F]{6}$"))) cs.accent else catDefaultAccent
        val resolvedStyle = if (cs != null && cs.style != "inherit") cs.style else base.categoryStyle.ifBlank { "icons" }
        val resolvedCols = if (cs != null && cs.iconCols != "inherit") cs.iconCols else base.folderCols.toString()
        val resolvedShowIcons = when (cs?.showIconsInList) {
            "yes" -> true
            "no" -> false
            else -> base.categoryShowIconsInList
        }
        return EffectiveSettings(
            base = base,
            theme = resolvedTheme,
            accent = resolvedAccent,
            activeStyle = resolvedStyle,
            iconSize = cs?.iconSize ?: base.categoryIconSize,
            iconCols = resolvedCols,
            iconGapX = cs?.iconGapX ?: base.categoryIconGapX,
            iconGapY = cs?.iconGapY ?: base.categoryIconGapY,
            showIconsInList = resolvedShowIcons,
            fontSizeSp = base.categoryFontSize
        )
    }

    fun getActiveCategory(): MenuItem? {
        val stack = _navStack.value
        val all = _items.value
        val topId = stack.lastOrNull() ?: return null
        return all.find { it.id == topId && it.type == "category" }
    }

    fun getEffectiveForItem(item: MenuItem): EffectiveSettings {
        val parentCat = item.parentId?.let { pid -> _items.value.find { it.id == pid && it.type == "category" } }
            ?: getActiveCategory()
        return computeEffective(_settings.value, parentCat)
    }

    fun normalizeItems(raw: List<MenuItem>): List<MenuItem> {
        val catIds = raw.filter { it.type == "category" }.map { it.id }.toSet()
        return raw.map { it ->
            val validParent = if (it.parentId == DOCK_PARENT_ID || (it.parentId != null && it.parentId != it.id && catIds.contains(it.parentId))) it.parentId else null
            it.copy(parentId = validParent)
        }
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(2400)
            _toastMessage.value = null
        }
    }

    fun updateSettings(persistNow: Boolean = false, transform: (MenuSettings) -> MenuSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        if (updated.systemLauncherEnabled != settings.value.systemLauncherEnabled) {
            // handled explicitly in toggleSystemLauncher
        }
        settingsSaveJob?.cancel()
        settingsSaveJob = viewModelScope.launch(Dispatchers.IO) {
            if (!persistNow) delay(250)
            db.saveSettings(updated)
            refreshStorageStats()
        }
    }

    fun openSystemLauncherSettings() {
        SystemBarsUtils.openHomeLauncherSettings(getApplication())
    }

    fun loadInstalledWidgetsAsync() {
        if (widgetsLoading.value) return
        widgetsLoading.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val list = WidgetUtils.loadInstalledWidgets(getApplication())
            withContext(Dispatchers.Main) {
                installedWidgets.value = list
                widgetsLoading.value = false
            }
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = db.getDbSizeBytes()
            _storageSizeLabel.value = ImageAndFileUtils.formatBytes(bytes)
        }
    }

    // --- Security & Vault ---

    fun isItemLocked(item: MenuItem): Boolean {
        val effectiveHash = _vaultPasswordHash.value.ifBlank { _passwordHash.value }
        return item.locked && effectiveHash.isNotBlank() && !_unlockedVaultIds.value.contains(item.id)
    }

    fun unlockAppWithCode(code: String): Boolean {
        if (SecurityUtils.verifyPassword(code, _passwordHash.value)) {
            _isLockedScreen.value = false
            resetAutoLockTimer()
            return true
        }
        return false
    }

    fun unlockAppWithBiometric() {
        _isLockedScreen.value = false
        resetAutoLockTimer()
    }

    fun lockAppNow() {
        if (_passwordHash.value.isBlank()) return
        _unlockedVaultIds.value = emptySet()
        _isLockedScreen.value = true
    }

    fun setPassword(newCode: String, mode: String, autoLock: String, biometric: Boolean, flagSecure: Boolean) {
        val hash = if (newCode.isNotBlank()) SecurityUtils.hashPassword(newCode) else _passwordHash.value
        _passwordHash.value = hash
        updateSettings(persistNow = true) {
            it.copy(lockMode = mode, autoLockMode = autoLock, biometricEnabled = biometric, flagSecure = flagSecure)
        }
        viewModelScope.launch(Dispatchers.IO) { db.savePasswordHash(hash) }
        resetAutoLockTimer()
    }

    fun removePassword() {
        _passwordHash.value = ""
        updateSettings(true) { it.copy(flagSecure = false) }
        _unlockedVaultIds.value = emptySet()
        _isLockedScreen.value = false
        viewModelScope.launch(Dispatchers.IO) { db.savePasswordHash("") }
        showToast("Защита удалена")
    }

    fun requestVaultUnlock(item: MenuItem, onUnlocked: () -> Unit) {
        if (!isItemLocked(item)) {
            onUnlocked()
            return
        }
        pendingVaultCallback = {
            _unlockedVaultIds.value = _unlockedVaultIds.value + item.id
            onUnlocked()
        }
        _vaultPromptItem.value = item
    }

    fun setVaultPassword(newCode: String, mode: String, autoLock: String, biometric: Boolean) {
        val hash = if (newCode.isNotBlank()) SecurityUtils.hashPassword(newCode) else _vaultPasswordHash.value
        _vaultPasswordHash.value = hash
        updateSettings(persistNow = true) {
            it.copy(vaultLockMode = mode, vaultAutoLockMode = autoLock, vaultBiometricEnabled = biometric)
        }
        viewModelScope.launch(Dispatchers.IO) { db.saveVaultPasswordHash(hash) }
        resetVaultAutoLockTimer()
    }

    fun removeVaultPassword() {
        _vaultPasswordHash.value = ""
        _unlockedVaultIds.value = emptySet()
        vaultAutoLockJob?.cancel()
        viewModelScope.launch(Dispatchers.IO) { db.saveVaultPasswordHash("") }
        showToast("Отдельная защита Сейфа удалена")
    }

    fun lockVaultNow() {
        _unlockedVaultIds.value = emptySet()
        vaultAutoLockJob?.cancel()
        showToast("Сейф заблокирован")
    }

    fun resetVaultAutoLockTimer() {
        vaultAutoLockJob?.cancel()
        if (_vaultPasswordHash.value.isBlank() && _passwordHash.value.isBlank()) return
        val mins = _settings.value.vaultAutoLockMode.toIntOrNull() ?: 0
        if (mins > 0) {
            vaultAutoLockJob = viewModelScope.launch {
                delay(mins * 60_000L)
                _unlockedVaultIds.value = emptySet()
            }
        }
    }

    fun tryVaultUnlock(code: String): Boolean {
        _vaultPromptItem.value ?: return false
        val effectiveHash = _vaultPasswordHash.value.ifBlank { _passwordHash.value }
        if (SecurityUtils.verifyPassword(code, effectiveHash)) {
            _vaultPromptItem.value = null
            val cb = pendingVaultCallback
            pendingVaultCallback = null
            cb?.invoke()
            resetVaultAutoLockTimer()
            return true
        }
        return false
    }

    fun unlockVaultBiometric() {
        _vaultPromptItem.value = null
        val cb = pendingVaultCallback
        pendingVaultCallback = null
        cb?.invoke()
        resetVaultAutoLockTimer()
    }

    fun dismissVaultPrompt() {
        _vaultPromptItem.value = null
        pendingVaultCallback = null
    }

    fun resetAutoLockTimer() {
        autoLockJob?.cancel()
        if (_passwordHash.value.isBlank() || _isLockedScreen.value) return
        val mins = _settings.value.autoLockMode.toIntOrNull() ?: 0
        if (mins > 0) {
            autoLockJob = viewModelScope.launch {
                delay(mins * 60_000L)
                lockAppNow()
            }
        }
    }

    fun onAppBackgrounded() {
        flushAllOpenBlocks()
        if (_settings.value.vaultAutoLockMode == "bg") {
            _unlockedVaultIds.value = emptySet()
        }
        if (_passwordHash.value.isNotBlank() && _settings.value.autoLockMode == "bg") {
            lockAppNow()
        }
    }

    // --- Navigation & Launch ---

    fun getCategoryPath(catId: String?): List<MenuItem> {
        if (catId == null) return emptyList()
        val all = _items.value
        val path = mutableListOf<MenuItem>()
        val visited = mutableSetOf<String>()
        var cur: String? = catId
        while (cur != null && visited.add(cur)) {
            val cat = all.find { it.id == cur && it.type == "category" } ?: break
            path.add(0, cat)
            cur = cat.parentId
        }
        return path
    }

    fun enterCategory(catId: String, originInRoot: Offset? = null) {
        val cat = _items.value.find { it.id == catId && it.type == "category" } ?: return
        requestVaultUnlock(cat) {
            if (_navStack.value.isEmpty() && originInRoot != null) {
                folderOrigin.value = originInRoot
            }
            isFolderClosing.value = false
            _navStack.value = _navStack.value + catId
        }
    }

    fun closeFolderPopup() {
        if (_navStack.value.isEmpty()) return
        if (_settings.value.folderAnimMs > 0 && folderOrigin.value != null) {
            isFolderClosing.value = true
        } else {
            _navStack.value = emptyList()
            folderOrigin.value = null
            isFolderClosing.value = false
        }
    }

    fun finishCloseFolder() {
        _navStack.value = emptyList()
        folderOrigin.value = null
        isFolderClosing.value = false
    }

    fun openCategoryFromAnywhere(catId: String) {
        val path = getCategoryPath(catId)
        if (path.isEmpty()) return
        val locked = path.firstOrNull { isItemLocked(it) }
        if (locked != null) {
            requestVaultUnlock(locked) { openCategoryFromAnywhere(catId) }
            return
        }
        _navStack.value = path.map { it.id }
    }

    fun goToHomeDesktopPage() {
        activeWidgetEditId.value = null
        actionSheetItemId.value = null
        val homeIdx = _settings.value.homePageIndex.coerceIn(0, (_settings.value.desktopPageCount - 1).coerceAtLeast(0))
        currentDesktopPage.value = homeIdx
        homeJumpNonce.value += 1
        if (_navStack.value.isNotEmpty()) closeFolderPopup()
    }

    fun exitCategory() {
        val cur = _navStack.value
        if (cur.size > 1) {
            _navStack.value = cur.dropLast(1)
        } else if (cur.size == 1) {
            closeFolderPopup()
        }
    }


    val ramPulseNonce = MutableStateFlow(0)

    fun runRamOptimization(triggerItemId: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                spareWebView?.destroy()
                spareWebView = null
                webViewPool.forEach { (id, wv) ->
                    val keepAlive = _items.value.find { it.id == id }?.keepAliveInBg == true
                    if (!keepAlive && (!_isWorkspaceOpen.value || _activeWindowId.value != id)) {
                        wv.freeMemory()
                        wv.clearCache(false)
                    }
                }
            }
            val (freedMb, availMb, usedPct) = com.blik.mmenu.util.DeviceStatsUtils.optimizeDeviceMemory(getApplication())
            val availLabel = if (availMb >= 1024) String.format("%.1f ГБ", availMb / 1024.0) else "$availMb МБ"
            withContext(Dispatchers.Main) {
                ramPulseNonce.value += 1
                com.blik.mmenu.util.DeviceStatsUtils.vibrate(getApplication(), 25)
                val freedTxt = if (freedMb > 0) "Освобождено +$freedMb МБ • " else ""
                showToast("⚡ Оптимизировано! ${freedTxt}Свободно: $availLabel (занято $usedPct%)")
            }
        }
    }

    fun openItem(itemId: String, originInRoot: Offset? = null) {
        val item = _items.value.find { it.id == itemId } ?: return
        when (item.type) {
            "category" -> enterCategory(item.id, originInRoot)
            "settings" -> requestVaultUnlock(item) { showSettingsModal.value = true }
            "guide" -> showGuideModal.value = true
            "ram_boost" -> runRamOptimization(item.id)
            "drawer" -> requestVaultUnlock(item) {
                if (_installedApps.value.isEmpty()) loadInstalledAppsAsync()
                showAppDrawer.value = true
            }
            "widget" -> Unit
            "python" -> launchPythonBlock(item.id)
            "app" -> {
                requestVaultUnlock(item) {
                    recordItemOpen(item.id)
                    val ok = AppLauncherUtils.launchAndroidApp(getApplication(), item.packageName)
                    if (!ok) showToast("Приложение не найдено: ${item.title}")
                }
            }
            else -> launchBlock(item.id)
        }
    }

    private fun recordItemOpen(itemId: String) {
        val updated = _items.value.map {
            if (it.id == itemId) it.copy(lastOpenedAt = System.currentTimeMillis(), openCount = it.openCount + 1)
            else it
        }
        _items.value = updated
        val target = updated.find { it.id == itemId } ?: return
        viewModelScope.launch(Dispatchers.IO) { db.upsertItem(target) }
    }

    // --- Windows & Split View ---


    fun launchPythonBlock(itemId: String) {
        val meta = _items.value.find { it.id == itemId && it.type == "python" } ?: return
        val fullCode = meta.code.ifEmpty { db.loadItemCode(meta.id) }
        val item = meta.copy(code = fullCode)
        requestVaultUnlock(item) {
            recordItemOpen(item.id)
            when (item.pythonMode) {
                "pydroid3" -> {
                    PythonRunner.openInPydroid3(getApplication(), item.title, item.code)
                        .onFailure { showToast("Pydroid 3 не найден: ${it.message}") }
                }
                "termux_ui" -> {
                    PythonRunner.openInTermuxTerminal(getApplication(), item.title, item.code)
                        .onSuccess { showToast("Запуск в Termux...") }
                        .onFailure { showToast("Не удалось открыть Termux (разрешите allow-external-apps)") }
                }
                else -> {
                    activePythonItemId.value = item.id
                    runPythonConsoleScript(item)
                }
            }
        }
    }

    fun runPythonConsoleScript(item: MenuItem) {
        pythonRunJob?.cancel()
        pythonInputQueue.clear()
        val modeLabel = if (item.pythonMode == "termux_bg") "Termux" else "Python 3.11"
        pythonOutput.value = ">>> Запуск ($modeLabel)...\n"
        pythonIsRunning.value = true
        pythonWaitingInput.value = false

        pythonRunJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                if (item.pythonMode == "termux_bg") {
                    PythonRunner.runTermuxHttp(item.code) { chunk ->
                        pythonOutput.value = (pythonOutput.value + chunk).takeLast(60_000)
                    }
                } else {
                    PythonRunner.runBuiltIn(
                        context = getApplication(),
                        code = item.code,
                        inputQueue = pythonInputQueue,
                        onWaitingInput = { waiting -> pythonWaitingInput.value = waiting },
                        onOutput = { chunk -> pythonOutput.value = (pythonOutput.value + chunk).takeLast(60_000) }
                    )
                }
            } finally {
                pythonWaitingInput.value = false
                pythonIsRunning.value = false
                pythonOutput.value = (pythonOutput.value + "\n[Завершено]").takeLast(60_000)
            }
        }
    }

    fun submitPythonInput(line: String) {
        pythonOutput.value = pythonOutput.value + line + "\n"
        pythonInputQueue.offer(line)
    }

    fun closePythonConsole() {
        pythonInputQueue.offer("__CANCEL__")
        pythonRunJob?.cancel()
        pythonWaitingInput.value = false
        pythonIsRunning.value = false
        activePythonItemId.value = null
    }

    fun launchBlock(itemId: String) {
        val item = _items.value.find { it.id == itemId && it.type == "block" } ?: return
        requestVaultUnlock(item) {
            recordItemOpen(item.id)
            val currentWins = _openWindows.value.toMutableList()
            val existing = currentWins.find { it.itemId == item.id }
            if (existing == null) {
                if (currentWins.size >= MAX_OPEN_WINDOWS) {
                    closeBlockWindow(currentWins.first().itemId, silent = true)
                }
                _openWindows.value = _openWindows.value + OpenWindowState(
                    itemId = item.id,
                    title = item.title.ifBlank { "БЛОК" },
                    isFullscreen = item.fullscreen
                )
            }
            activateWindow(item.id)
        }
    }

    fun activateWindow(itemId: String) {
        val prev = _activeWindowId.value
        if (_splitMode.value && prev != null && prev != itemId) {
            _splitSecondId.value = prev
        }
        _activeWindowId.value = itemId
        _isWorkspaceOpen.value = true
        webViewPool.forEach { (id, wv) ->
            if (id == itemId || (_splitMode.value && id == _splitSecondId.value)) {
                wv.onResume()
            } else {
                val keepAlive = _items.value.find { it.id == id }?.keepAliveInBg == true
                if (!keepAlive) wv.onPause()
            }
        }
    }

    fun minimizeWorkspace() {
        flushAllOpenBlocks()
        _isWorkspaceOpen.value = false
        webViewPool.forEach { (id, wv) ->
            val keepAlive = _items.value.find { it.id == id }?.keepAliveInBg == true
            if (!keepAlive) wv.onPause()
        }
    }

    fun takeSpareWebView(): WebView? {
        val wv = spareWebView
        spareWebView = null
        return wv
    }

    fun toggleSplitView(fromSwitcher: Boolean = false) {
        val wins = _openWindows.value
        if (wins.size < 2) {
            showToast("Откройте хотя бы 2 блока для разделения экрана")
            return
        }
        if (fromSwitcher && !_isWorkspaceOpen.value) {
            _splitMode.value = true
            _activeWindowId.value = wins.last().itemId
            _splitSecondId.value = wins[wins.size - 2].itemId
            _isWorkspaceOpen.value = true
            showToast("Открыто 2 окна рядом")
            return
        }
        val next = !_splitMode.value
        _splitMode.value = next
        if (next) {
            val active = _activeWindowId.value
            val other = wins.firstOrNull { it.itemId != active }?.itemId
            _splitSecondId.value = other
        }
        showToast(if (next) "Разделение экрана включено" else "Обычный режим окна")
    }

    fun reloadBlockWindow(itemId: String) {
        flushBlockWindow(itemId)
        _openWindows.value = _openWindows.value.map {
            if (it.itemId == itemId) it.copy(errors = emptyList(), reloadVersion = it.reloadVersion + 1) else it
        }
        webViewPool.remove(itemId)?.destroy()
    }

    fun closeBlockWindow(itemId: String, silent: Boolean = false) {
        flushBlockWindow(itemId)
        webViewPool.remove(itemId)?.let { wv ->
            wv.postDelayed({
                (wv.parent as? android.view.ViewGroup)?.removeView(wv)
                wv.stopLoading()
                wv.destroy()
            }, 160L)
        }
        webViewBridgeCallbacks.remove(itemId)
        val remaining = _openWindows.value.filterNot { it.itemId == itemId }
        _openWindows.value = remaining
        if (_splitSecondId.value == itemId) {
            _splitSecondId.value = remaining.firstOrNull { it.itemId != _activeWindowId.value }?.itemId
        }
        if (remaining.size < 2) {
            _splitMode.value = false
            _splitSecondId.value = null
        }
        if (_activeWindowId.value == itemId) {
            if (remaining.isNotEmpty() && !silent) {
                _activeWindowId.value = remaining.last().itemId
            } else {
                _activeWindowId.value = null
                _isWorkspaceOpen.value = false
            }
        }
    }

    fun closeAllBlockWindows() {
        _openWindows.value.map { it.itemId }.forEach { closeBlockWindow(it, silent = true) }
        _splitMode.value = false
        _splitSecondId.value = null
        _isWorkspaceOpen.value = false
    }

    fun flushBlockWindow(itemId: String) {
        webViewPool[itemId]?.evaluateJavascript(
            "if(window.__neuFlushAutosave) window.__neuFlushAutosave();",
            null
        )
    }

    fun flushAllOpenBlocks() {
        webViewPool.keys.toList().forEach { flushBlockWindow(it) }
    }

    fun appendBlockError(itemId: String, msg: String) {
        _openWindows.value = _openWindows.value.map { w ->
            if (w.itemId == itemId) {
                val nextErrs = (w.errors + msg).takeLast(30)
                w.copy(errors = nextErrs)
            } else w
        }
    }

    fun clearBlockErrors(itemId: String) {
        _openWindows.value = _openWindows.value.map { w ->
            if (w.itemId == itemId) w.copy(errors = emptyList()) else w
        }
    }

    fun loadInstalledAppsAsync() {
        if (_appsLoading.value) return
        _appsLoading.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val apps = AppLauncherUtils.loadInstalledApps(getApplication())
            withContext(Dispatchers.Main) {
                _installedApps.value = apps
                _appsLoading.value = false
            }
            apps.forEach { AppLauncherUtils.getAppIconBitmap(getApplication(), it.packageName) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        spareWebView?.destroy()
        spareWebView = null
        webViewPool.values.forEach { it.destroy() }
        webViewPool.clear()
    }

    companion object {
        const val MAX_OPEN_WINDOWS = 5
        const val DOCK_PARENT_ID = "__DOCK__"
    }
}
