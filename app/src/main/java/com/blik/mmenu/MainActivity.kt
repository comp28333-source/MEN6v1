package com.blik.mmenu

import android.Manifest
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.provider.OpenableColumns
import android.view.View
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.blik.mmenu.model.InstalledAppInfo
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.WidgetProviderItem
import com.blik.mmenu.ui.components.ToastOverlay
import com.blik.mmenu.ui.dialogs.*
import com.blik.mmenu.ui.screens.AppDrawerOverlay
import com.blik.mmenu.ui.screens.DesktopScreen
import com.blik.mmenu.ui.screens.FolderPopupOverlay
import com.blik.mmenu.ui.screens.PythonConsoleOverlay
import com.blik.mmenu.ui.screens.WorkspaceOverlay
import com.blik.mmenu.ui.theme.DesktopWallpaperLayer
import com.blik.mmenu.ui.theme.ProvideNeuTheme
import com.blik.mmenu.util.BlNotificationListenerService
import com.blik.mmenu.util.DeviceStatsUtils
import com.blik.mmenu.util.ImageAndFileUtils
import com.blik.mmenu.util.LauncherAppWidgetHostView
import com.blik.mmenu.util.SecurityUtils
import com.blik.mmenu.util.SystemBarsUtils
import com.blik.mmenu.viewmodel.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : FragmentActivity() {
    private val vm: MenuViewModel by viewModels()
    private var lastBackTapTime = 0L

    private val appWidgetManager by lazy { AppWidgetManager.getInstance(this) }
    private val appWidgetHost by lazy {
        object : AppWidgetHost(this, 1024) {
            override fun onCreateView(
                context: Context,
                appWidgetId: Int,
                appWidget: AppWidgetProviderInfo?
            ): AppWidgetHostView = LauncherAppWidgetHostView(context)
        }
    }
    private val widgetHostViews = mutableMapOf<Int, AppWidgetHostView>()

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val pkg = intent?.data?.schemeSpecificPart
            val replacing = intent?.getBooleanExtra(Intent.EXTRA_REPLACING, false) ?: false
            if (!pkg.isNullOrBlank() && !replacing) {
                when (intent?.action) {
                    Intent.ACTION_PACKAGE_ADDED -> vm.onNewAppInstalled(pkg)
                    Intent.ACTION_PACKAGE_REMOVED, Intent.ACTION_PACKAGE_FULLY_REMOVED -> vm.onAppUninstalled(pkg)
                    else -> vm.loadInstalledAppsAsync()
                }
            } else {
                vm.loadInstalledAppsAsync()
            }
            vm.loadInstalledWidgetsAsync()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SystemBarsUtils.applyImmersiveMode(this)

        vm.onDeleteWidgetHostId = { wId ->
            widgetHostViews.remove(wId)
            runCatching { appWidgetHost.deleteAppWidgetId(wId) }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        val pkgFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageChangeReceiver, pkgFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(packageChangeReceiver, pkgFilter)
        }

        handleIncomingIntent(intent)

        setContent {
            BlLauncherRoot()
        }

        // Фоновый прогрев одного WebView после отрисовки рабочего стола для мгновенного открытия первого блока
        Looper.myQueue().addIdleHandler {
            if (vm.spareWebView == null) {
                runCatching { vm.spareWebView = WebView(this) }
            }
            false
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(packageChangeReceiver) }
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        vm.isWallpaperPaused.value = false
        vm.syncRemovedApps()
        runCatching { appWidgetHost.startListening() }
    }

    override fun onStop() {
        super.onStop()
        vm.isWallpaperPaused.value = true
        runCatching { appWidgetHost.stopListening() }
        vm.onAppBackgrounded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) SystemBarsUtils.applyImmersiveMode(this)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            vm.goToHomeDesktopPage()
            return
        }
        if (intent?.action == LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT) {
            runCatching {
                val la = getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return
                val req = la.getPinItemRequest(intent)
                if (req != null && req.isValid && req.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT) {
                    val sc = req.shortcutInfo
                    if (sc != null) {
                        val label = (sc.shortLabel ?: sc.longLabel ?: "Ярлык").toString()
                        val webUrl = sc.intent?.dataString
                        if (!webUrl.isNullOrBlank() && (webUrl.startsWith("http://") || webUrl.startsWith("https://"))) {
                            val clean = webUrl.replace("\"", "&quot;")
                            val code = """<iframe src="$clean" style="width:100vw;height:100vh;border:none;margin:-14px;"></iframe>"""
                            vm.saveBlock(null, label, null, "", code, adaptTheme = false, fullscreen = false, pinned = false, locked = false)
                        } else {
                            vm.addAndroidApps(listOf(InstalledAppInfo(sc.`package`, label)), null)
                        }
                        req.accept()
                    }
                }
            }
            return
        }

        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
            if (sharedText.contains("\"blLauncherTheme\"")) {
                vm.importRawContent(sharedText, null)
                return
            }
            vm.editingBlockId.value = null
            vm.blockEditorParentId.value = vm.getActiveCategory()?.id
            vm.prefillBlockCode.value = if (sharedText.trim().startsWith("http")) {
                """<div class="card"><a href="${sharedText.trim()}" target="_blank">${sharedText.trim()}</a></div>"""
            } else {
                sharedText
            }
            vm.showBlockEditor.value = true
        }
    }

    private fun getFileNameFromUri(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) return c.getString(idx) ?: "backup.json"
        }
        return "backup.json"
    }

    private fun getOrCreateWidgetView(item: MenuItem, cols: Int, rows: Int): View? {
        if (item.appWidgetId <= 0) return null
        val dm = resources.displayMetrics
        val screenWdp = (dm.widthPixels / dm.density).toInt()
        val screenHdp = (dm.heightPixels / dm.density).toInt()
        val wDp = ((screenWdp / cols.coerceAtLeast(2)) * item.spanCols).coerceAtLeast(60)
        val hDp = ((screenHdp / rows.coerceAtLeast(3)) * item.spanRows).coerceAtLeast(60)

        val existing = widgetHostViews[item.appWidgetId]
        if (existing != null) {
            runCatching { existing.updateAppWidgetSize(null, wDp, hDp, wDp, hDp) }
            if (existing is LauncherAppWidgetHostView) {
                existing.onLongPressTrigger = {
                    DeviceStatsUtils.vibrate(this, 24)
                    vm.activeWidgetEditId.value = item.id
                }
            }
            return existing
        }

        return runCatching {
            val info = appWidgetManager.getAppWidgetInfo(item.appWidgetId) ?: return null
            val v = appWidgetHost.createView(this, item.appWidgetId, info)
            v.setAppWidget(item.appWidgetId, info)
            v.updateAppWidgetSize(null, wDp, hDp, wDp, hDp)
            if (v is LauncherAppWidgetHostView) {
                v.onLongPressTrigger = {
                    DeviceStatsUtils.vibrate(this, 24)
                    vm.activeWidgetEditId.value = item.id
                }
            }
            widgetHostViews[item.appWidgetId] = v
            v
        }.getOrNull()
    }

    @Composable
    private fun BlLauncherRoot() {
        val settings by vm.settings.collectAsState()
        val eff by vm.effectiveSettings.collectAsState()
        val tokens by vm.tokens.collectAsState()
        val allItems by vm.items.collectAsState()
        val navStack by vm.navStack.collectAsState()
        val folderOrigin by vm.folderOrigin.collectAsState()
        val isFolderClosing by vm.isFolderClosing.collectAsState()
        val passwordHash by vm.passwordHash.collectAsState()
        val vaultPasswordHash by vm.vaultPasswordHash.collectAsState()
        val isLockedScreen by vm.isLockedScreen.collectAsState()
        val vaultItem by vm.vaultPromptItem.collectAsState()
        val openWindows by vm.openWindows.collectAsState()
        val activeWindowId by vm.activeWindowId.collectAsState()
        val isWorkspaceOpen by vm.isWorkspaceOpen.collectAsState()
        val splitMode by vm.splitMode.collectAsState()
        val splitSecondId by vm.splitSecondId.collectAsState()
        val storageSizeLabel by vm.storageSizeLabel.collectAsState()
        val toastMsg by vm.toastMessage.collectAsState()
        val installedApps by vm.installedApps.collectAsState()
        val appsLoading by vm.appsLoading.collectAsState()
        val installedWidgets by vm.installedWidgets.collectAsState()
        val widgetsLoading by vm.widgetsLoading.collectAsState()
        val isImporting by vm.isImporting.collectAsState()
        val isBgPaused by vm.isWallpaperPaused.collectAsState()
        val activeWidgetEditId by vm.activeWidgetEditId.collectAsState()
        val unreadCounts by BlNotificationListenerService.unreadByPackage.collectAsState()

        val showSettings by vm.showSettingsModal.collectAsState()
        val showCatEditor by vm.showCategoryEditor.collectAsState()
        val editCatId by vm.editingCategoryId.collectAsState()
        val catEditorParentId by vm.categoryEditorParentId.collectAsState()
        val showBlockEditor by vm.showBlockEditor.collectAsState()
        val showPythonEditor by vm.showPythonEditor.collectAsState()
        val editPythonId by vm.editingPythonId.collectAsState()
        val pythonEditorParentId by vm.pythonEditorParentId.collectAsState()
        val activePythonItemId by vm.activePythonItemId.collectAsState()
        val pythonOutput by vm.pythonOutput.collectAsState()
        val pythonIsRunning by vm.pythonIsRunning.collectAsState()
        val pythonWaitingInput by vm.pythonWaitingInput.collectAsState()
        val editBlockId by vm.editingBlockId.collectAsState()
        val blockEditorParentId by vm.blockEditorParentId.collectAsState()
        val prefillCode by vm.prefillBlockCode.collectAsState()
        val showAppPicker by vm.showAppPicker.collectAsState()
        val appPickerParentId by vm.appPickerParentId.collectAsState()
        val showAppDrawer by vm.showAppDrawer.collectAsState()
        val showAppEditor by vm.showAppEditor.collectAsState()
        val editAppId by vm.editingAppId.collectAsState()
        val showWidgetPicker by vm.showWidgetPicker.collectAsState()
        val editWidgetId by vm.editingWidgetId.collectAsState()
        val showSearch by vm.showSearchModal.collectAsState()
        val showTasks by vm.showTaskSwitcher.collectAsState()
        val showPwdModal by vm.showPasswordModal.collectAsState()
        val showVaultSetup by vm.showVaultSetupModal.collectAsState()
        val showGuide by vm.showGuideModal.collectAsState()
        val showErrConsole by vm.showErrorConsole.collectAsState()
        val actionSheetId by vm.actionSheetItemId.collectAsState()
        val moveTargetId by vm.moveTargetItemId.collectAsState()
        val exportData by vm.exportModalData.collectAsState()
        val showImport by vm.showImportModal.collectAsState()

        val scope = rememberCoroutineScope()

        var pickedCatIconUrl by remember { mutableStateOf<String?>(null) }
        var pickedBlockIconUrl by remember { mutableStateOf<String?>(null) }
        var pickedAppIconUrl by remember { mutableStateOf<String?>(null) }
        var pickedDrawerIconUrl by remember { mutableStateOf<String?>(null) }
        var pickedPyIconUrl by remember { mutableStateOf<String?>(null) }
        var pickedBlockHtml by remember { mutableStateOf<Pair<String, String>?>(null) }
        var pickedPyContent by remember { mutableStateOf<Pair<String, String>?>(null) }
        var pickedImportPayload by remember { mutableStateOf<Pair<String, String>?>(null) }
        var pendingSaveContent by remember { mutableStateOf<String?>(null) }
        var pendingWebFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
        var pendingWebPermRequest by remember { mutableStateOf<PermissionRequest?>(null) }
        var iconPickTarget by remember { mutableStateOf("block") }
        var pendingWidget by remember { mutableStateOf<Pair<Int, WidgetProviderItem>?>(null) }
        var cropTargetUri by remember { mutableStateOf<Uri?>(null) }
        var cropTargetPath by remember { mutableStateOf<String?>(null) }

        val activeItemLocked = activeWindowId?.let { id -> allItems.find { it.id == id }?.locked == true } == true
        LaunchedEffect(settings.flagSecure, isLockedScreen, vaultItem, activeItemLocked) {
            val shouldBlockScreenshots = settings.flagSecure && (isLockedScreen || vaultItem != null || activeItemLocked)
            SystemBarsUtils.setFlagSecure(this@MainActivity, shouldBlockScreenshots)
        }
        LaunchedEffect(settings.screenOrientation) {
            SystemBarsUtils.applyScreenOrientation(this@MainActivity, settings.screenOrientation)
        }
        LaunchedEffect(pickedDrawerIconUrl) {
            if (!pickedDrawerIconUrl.isNullOrBlank()) {
                vm.updateDrawerIconEverywhere(pickedDrawerIconUrl!!)
                pickedDrawerIconUrl = null
            }
        }

        val webPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            val req = pendingWebPermRequest
            pendingWebPermRequest = null
            if (req != null) {
                runCatching { req.grant(req.resources) }
            }
        }

        val widgetConfigLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val pw = pendingWidget
            pendingWidget = null
            if (pw != null) {
                val (wId, pItem) = pw
                if (res.resultCode == RESULT_OK) vm.addWidgetItem(wId, pItem.label, pItem.minCols, pItem.minRows)
                else runCatching { appWidgetHost.deleteAppWidgetId(wId) }
            }
        }

        val finishWidgetBind: (Int, WidgetProviderItem) -> Unit = { wId, pItem ->
            val info = appWidgetManager.getAppWidgetInfo(wId)
            if (info?.configure != null) {
                pendingWidget = wId to pItem
                val cfgIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                    component = info.configure
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wId)
                }
                runCatching { widgetConfigLauncher.launch(cfgIntent) }.onFailure {
                    pendingWidget = null
                    vm.addWidgetItem(wId, pItem.label, pItem.minCols, pItem.minRows)
                }
            } else {
                vm.addWidgetItem(wId, pItem.label, pItem.minCols, pItem.minRows)
            }
        }

        val widgetBindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val pw = pendingWidget
            pendingWidget = null
            if (pw != null) {
                val (wId, pItem) = pw
                if (res.resultCode == RESULT_OK) finishWidgetBind(wId, pItem)
                else runCatching { appWidgetHost.deleteAppWidgetId(wId) }
            }
        }

        val startAddWidget: (WidgetProviderItem) -> Unit = { pItem ->
            vm.showWidgetPicker.value = false
            val wId = appWidgetHost.allocateAppWidgetId()
            val comp = ComponentName(pItem.providerPackage, pItem.providerClass)
            val bound = runCatching { appWidgetManager.bindAppWidgetIdIfAllowed(wId, comp) }.getOrDefault(false)
            if (bound) finishWidgetBind(wId, pItem)
            else {
                pendingWidget = wId to pItem
                val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wId)
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, comp)
                }
                runCatching { widgetBindLauncher.launch(bindIntent) }.onFailure {
                    pendingWidget = null
                    runCatching { appWidgetHost.deleteAppWidgetId(wId) }
                    vm.showToast("Не удалось добавить виджет")
                }
            }
        }

        val videoWallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                vm.showToast("Копирование видео...")
                scope.launch(Dispatchers.IO) {
                    val vPath = ImageAndFileUtils.saveVideoUriToMediaFile(this@MainActivity, uri)
                    withContext(Dispatchers.Main) {
                        if (vPath != null) {
                            vm.updateSettings(true) { it.copy(wallpaperVideoPath = vPath, wallpaper = "video") }
                            vm.showToast("Видеообои установлены")
                        } else vm.showToast("Не удалось загрузить видео")
                    }
                }
            }
        }

        val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                scope.launch(Dispatchers.IO) {
                    val mediaUrl = ImageAndFileUtils.saveImageUriToMediaFile(this@MainActivity, uri, 1280, true)
                    withContext(Dispatchers.Main) {
                        if (mediaUrl != null) {
                            vm.updateSettings(true) { it.copy(wallpaperImage = mediaUrl, wallpaper = "custom") }
                            vm.showToast("Обои установлены")
                        } else vm.showToast("Не удалось загрузить фото")
                    }
                }
            }
        }

        val iconPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                cropTargetPath = null
                cropTargetUri = uri
            }
        }

        val pyFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch(Dispatchers.IO) {
                    val txt = ImageAndFileUtils.readTextFromUri(this@MainActivity, uri)
                    val fname = getFileNameFromUri(uri)
                    withContext(Dispatchers.Main) {
                        if (txt != null) { pickedPyContent = fname to txt; vm.showToast(".py файл загружен") }
                        else vm.showToast("Ошибка чтения файла")
                    }
                }
            }
        }

        val htmlFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch(Dispatchers.IO) {
                    val txt = ImageAndFileUtils.readTextFromUri(this@MainActivity, uri)
                    val fname = getFileNameFromUri(uri)
                    withContext(Dispatchers.Main) {
                        if (txt != null) { pickedBlockHtml = fname to txt; vm.showToast("HTML-файл загружен") }
                        else vm.showToast("Ошибка чтения файла")
                    }
                }
            }
        }

        val importFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch(Dispatchers.IO) {
                    val txt = ImageAndFileUtils.readTextFromUri(this@MainActivity, uri)
                    val fname = getFileNameFromUri(uri)
                    withContext(Dispatchers.Main) {
                        if (txt != null) pickedImportPayload = fname to txt
                        else vm.showToast("Ошибка чтения файла")
                    }
                }
            }
        }

        val webFileChooserLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            pendingWebFileCallback?.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
            pendingWebFileCallback = null
        }

        val exportDocumentSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            val content = pendingSaveContent
            pendingSaveContent = null
            if (uri != null && content != null) {
                scope.launch(Dispatchers.IO) {
                    val ok = ImageAndFileUtils.writeTextToUri(this@MainActivity, uri, content)
                    withContext(Dispatchers.Main) {
                        vm.showToast(if (ok) "Файл сохранён" else "Ошибка сохранения")
                        activeWindowId?.let { id ->
                            vm.webViewPool[id]?.evaluateJavascript(
                                "if(window.__onAndroidSaveDone) window.__onAndroidSaveDone($ok, '${if (ok) "Файл сохранён" else "Ошибка сохранения"}');",
                                null
                            )
                        }
                    }
                }
            }
        }

        val saveFileViaSaf: (String, String) -> Unit = { fname, content ->
            pendingSaveContent = content
            exportDocumentSaver.launch(fname)
        }

        val openFullExport: () -> Unit = {
            lifecycleScope.launch {
                val json = vm.buildFullBackupJson()
                val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                vm.exportModalData.value = "blLauncher-backup-$dateStr.json" to json
            }
        }

        val openSingleBlockJson: (String) -> Unit = { blockId ->
            lifecycleScope.launch {
                val json = vm.buildSingleBlockJson(blockId) ?: return@launch
                val title = allItems.find { it.id == blockId }?.title?.lowercase()?.replace(Regex("[^a-zа-я0-9_-]+"), "_") ?: "block"
                vm.exportModalData.value = "block-$title.json" to json
            }
        }

        BackHandler(enabled = !isLockedScreen) {
            vm.resetAutoLockTimer()
            when {
                showErrConsole -> vm.showErrorConsole.value = false
                showBlockEditor -> vm.showBlockEditor.value = false
                showPythonEditor -> vm.showPythonEditor.value = false
                showCatEditor -> vm.showCategoryEditor.value = false
                showAppEditor -> vm.showAppEditor.value = false
                editWidgetId != null -> vm.editingWidgetId.value = null
                showWidgetPicker -> vm.showWidgetPicker.value = false
                showAppPicker -> vm.showAppPicker.value = false
                moveTargetId != null -> vm.moveTargetItemId.value = null
                actionSheetId != null -> vm.actionSheetItemId.value = null
                showTasks -> vm.showTaskSwitcher.value = false
                showSearch -> vm.showSearchModal.value = false
                exportData != null -> vm.exportModalData.value = null
                showImport -> if (!isImporting) vm.showImportModal.value = false
                vaultItem != null -> vm.dismissVaultPrompt()
                showGuide -> vm.showGuideModal.value = false
                showVaultSetup -> vm.showVaultSetupModal.value = false
                showPwdModal -> vm.showPasswordModal.value = false
                showSettings -> vm.showSettingsModal.value = false
                showAppDrawer -> vm.showAppDrawer.value = false
                activeWidgetEditId != null -> vm.activeWidgetEditId.value = null
                activePythonItemId != null -> vm.closePythonConsole()
                isWorkspaceOpen -> {
                    val activeWv = activeWindowId?.let { vm.webViewPool[it] }
                    if (!splitMode && activeWv != null) {
                        activeWv.evaluateJavascript("(function(){ return window.__neuDispatchBack ? window.__neuDispatchBack() : false; })()") { res ->
                            if (res != "true") vm.minimizeWorkspace()
                        }
                    } else vm.minimizeWorkspace()
                }
                navStack.isNotEmpty() -> vm.exitCategory()
                !SystemBarsUtils.isDefaultLauncher(this@MainActivity) -> {
                    val now = System.currentTimeMillis()
                    if (now - lastBackTapTime < 2000L) {
                        vm.flushAllOpenBlocks()
                        finish()
                    } else {
                        lastBackTapTime = now
                        vm.showToast("Нажмите «Назад» ещё раз для выхода")
                    }
                }
            }
        }

        ProvideNeuTheme(tokens) {
            Box(modifier = Modifier.fillMaxSize().imePadding()) {
                val wpEffectivePaused = isBgPaused || isWorkspaceOpen || showAppDrawer || isLockedScreen || activePythonItemId != null
                DesktopWallpaperLayer(
                    settings = settings,
                    tokens = tokens,
                    isPaused = wpEffectivePaused
                )

                DesktopScreen(
                    vm = vm,
                    settings = settings,
                    eff = eff,
                    tokens = tokens,
                    allItems = allItems,
                    navStack = navStack,
                    openWindowIds = remember(openWindows) { openWindows.map { it.itemId }.toSet() },
                    passwordHash = passwordHash,
                    storageSizeLabel = storageSizeLabel,
                    unreadCounts = unreadCounts,
                    onRequestPickDrawerPhoto = { iconPickTarget = "drawer"; iconPhotoPicker.launch("image/*") },
                    onRequestCropDrawerIcon = { cur -> iconPickTarget = "drawer"; cropTargetUri = null; cropTargetPath = cur },
                    widgetViewFactory = { item -> getOrCreateWidgetView(item, settings.desktopCols, settings.desktopRows) }
                )

                if (navStack.isNotEmpty()) {
                    FolderPopupOverlay(
                        vm = vm, settings = settings, eff = eff, tokens = tokens, allItems = allItems,
                        navStack = navStack, openWindowIds = remember(openWindows) { openWindows.map { it.itemId }.toSet() },
                        originInRoot = folderOrigin, isClosing = isFolderClosing, unreadCounts = unreadCounts
                    )
                }

                if (showAppDrawer) {
                    AppDrawerOverlay(
                        vm = vm, settings = settings, tokens = tokens, apps = installedApps,
                        isLoading = appsLoading, targetParentId = navStack.lastOrNull(),
                        onDismiss = { vm.showAppDrawer.value = false }
                    )
                }

                activePythonItemId?.let { pyId ->
                    allItems.find { it.id == pyId && it.type == "python" }?.let { pyItem ->
                        PythonConsoleOverlay(
                            vm = vm, tokens = tokens, item = pyItem,
                            output = pythonOutput, isRunning = pythonIsRunning, waitingInput = pythonWaitingInput
                        )
                    }
                }

                if (isWorkspaceOpen && openWindows.isNotEmpty()) {
                    WorkspaceOverlay(
                        vm = vm, tokens = tokens, openWindows = openWindows, activeWindowId = activeWindowId,
                        splitMode = splitMode, splitSecondId = splitSecondId, allItems = allItems,
                        onRequestSaveFile = saveFileViaSaf,
                        onRequestWebFileChooser = { cb, types ->
                            pendingWebFileCallback?.onReceiveValue(null)
                            pendingWebFileCallback = cb
                            webFileChooserLauncher.launch(if (types.isNotEmpty()) types else arrayOf("*/*"))
                        },
                        onRequestWebPermissions = { req ->
                            pendingWebPermRequest = req
                            webPermLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                        }
                    )
                }

                if (showSettings) {
                    SettingsModal(
                        vm = vm, settings = settings, tokens = tokens, allItems = allItems,
                        storageSizeLabel = storageSizeLabel, pickedDrawerIconUrl = pickedDrawerIconUrl,
                        onClearPickedDrawerIcon = { pickedDrawerIconUrl = null },
                        onPickWallpaper = { wallpaperPicker.launch("image/*") },
                        onPickVideoWallpaper = { videoWallpaperPicker.launch("video/*") },
                        onPickDrawerIconPhoto = { iconPickTarget = "drawer"; iconPhotoPicker.launch("image/*") },
                        onCropDrawerIcon = { cur -> iconPickTarget = "drawer"; cropTargetUri = null; cropTargetPath = cur },
                        onOpenExportFull = openFullExport
                    )
                }

                if (showCatEditor) {
                    CategoryEditorDialog(
                        vm = vm, settings = settings, tokens = tokens, allItems = allItems,
                        editCatId = editCatId, defaultParentId = catEditorParentId,
                        pickedIconDataUrl = pickedCatIconUrl, onClearPickedIcon = { pickedCatIconUrl = null },
                        onRequestPickPhoto = { iconPickTarget = "category"; iconPhotoPicker.launch("image/*") },
                        onRequestCropIcon = { cur -> iconPickTarget = "category"; cropTargetUri = null; cropTargetPath = cur }
                    )
                }

                if (showPythonEditor) {
                    PythonEditorDialog(
                        vm = vm, settings = settings, tokens = tokens, allItems = allItems,
                        editPythonId = editPythonId, defaultParentId = pythonEditorParentId,
                        pickedIconDataUrl = pickedPyIconUrl, pickedPyContent = pickedPyContent,
                        onClearPickedIcon = { pickedPyIconUrl = null }, onClearPickedPy = { pickedPyContent = null },
                        onRequestPickPhoto = { iconPickTarget = "python"; iconPhotoPicker.launch("image/*") },
                        onRequestCropIcon = { cur -> iconPickTarget = "python"; cropTargetUri = null; cropTargetPath = cur },
                        onRequestPickPyFile = { pyFilePicker.launch(arrayOf("text/x-python", "text/plain", "*/*")) },
                        onExportSinglePy = { title, pyCode ->
                            val safe = title.lowercase().replace(Regex("[^a-zа-я0-9_-]+"), "_")
                            saveFileViaSaf("$safe.py", pyCode)
                        }
                    )
                }

                if (showBlockEditor) {
                    BlockEditorDialog(
                        vm = vm, settings = settings, tokens = tokens, allItems = allItems,
                        editBlockId = editBlockId, defaultParentId = blockEditorParentId, prefillCode = prefillCode,
                        pickedIconDataUrl = pickedBlockIconUrl, pickedHtmlContent = pickedBlockHtml,
                        onClearPickedIcon = { pickedBlockIconUrl = null }, onClearPickedHtml = { pickedBlockHtml = null },
                        onRequestPickPhoto = { iconPickTarget = "block"; iconPhotoPicker.launch("image/*") },
                        onRequestCropIcon = { cur -> iconPickTarget = "block"; cropTargetUri = null; cropTargetPath = cur },
                        onRequestPickHtml = { htmlFilePicker.launch(arrayOf("text/html", "text/plain", "*/*")) },
                        onExportSingleJson = openSingleBlockJson,
                        onExportSingleHtml = { title, htmlCode ->
                            val safe = title.lowercase().replace(Regex("[^a-zа-я0-9_-]+"), "_")
                            saveFileViaSaf("$safe.html", htmlCode)
                        }
                    )
                }

                if (showAppEditor && editAppId != null) {
                    AppItemEditorDialog(
                        vm = vm, settings = settings, tokens = tokens, allItems = allItems,
                        editAppId = editAppId!!, pickedIconDataUrl = pickedAppIconUrl,
                        onClearPickedIcon = { pickedAppIconUrl = null },
                        onRequestPickPhoto = { iconPickTarget = "app"; iconPhotoPicker.launch("image/*") },
                        onRequestCropIcon = { cur -> iconPickTarget = "app"; cropTargetUri = null; cropTargetPath = cur },
                        onDismiss = { vm.showAppEditor.value = false }
                    )
                }

                if (showWidgetPicker) {
                    WidgetPickerDialog(
                        tokens = tokens, widgets = installedWidgets, isLoading = widgetsLoading,
                        onSelectWidget = startAddWidget, onDismiss = { vm.showWidgetPicker.value = false }
                    )
                }

                editWidgetId?.let { wItemId ->
                    allItems.find { it.id == wItemId && it.type == "widget" }?.let { wItem ->
                        WidgetResizeDialog(vm = vm, settings = settings, tokens = tokens, item = wItem) {
                            vm.editingWidgetId.value = null
                        }
                    }
                }

                if (showAppPicker) {
                    AppPickerDialog(
                        vm = vm, tokens = tokens, apps = installedApps, isLoading = appsLoading,
                        targetParentId = appPickerParentId, onDismiss = { vm.showAppPicker.value = false }
                    )
                }

                if (showSearch) SearchModal(vm = vm, tokens = tokens) { vm.showSearchModal.value = false }

                if (showTasks) {
                    TaskSwitcherModal(
                        vm = vm, tokens = tokens, openWindows = openWindows, activeWindowId = activeWindowId,
                        splitMode = splitMode, isWorkspaceOpen = isWorkspaceOpen, allItems = allItems
                    ) { vm.showTaskSwitcher.value = false }
                }

                actionSheetId?.let { targetId ->
                    allItems.find { it.id == targetId }?.let { item ->
                        ActionSheetModal(
                            vm = vm, tokens = tokens, item = item, settings = settings,
                            isRunning = openWindows.any { it.itemId == item.id },
                            onExportSingleJson = openSingleBlockJson,
                            onExportSingleHtml = { title, htmlCode ->
                                val safe = title.lowercase().replace(Regex("[^a-zа-я0-9_-]+"), "_")
                                saveFileViaSaf("$safe.html", htmlCode)
                            }
                        ) { vm.actionSheetItemId.value = null }
                    }
                }

                moveTargetId?.let { targetId ->
                    allItems.find { it.id == targetId }?.let { item ->
                        MoveTargetModal(vm = vm, tokens = tokens, item = item, allItems = allItems) {
                            vm.moveTargetItemId.value = null
                        }
                    }
                }

                exportData?.let { (fname, jsonStr) ->
                    ExportModal(
                        filename = fname, jsonContent = jsonStr, tokens = tokens,
                        onDownload = saveFileViaSaf, onCopied = { vm.showToast("JSON скопирован") }
                    ) { vm.exportModalData.value = null }
                }

                if (showImport) {
                    ImportModal(
                        vm = vm, tokens = tokens, pickedFilePayload = pickedImportPayload,
                        isImporting = isImporting, onClearPickedFile = { pickedImportPayload = null },
                        onRequestPickFile = { importFilePicker.launch(arrayOf("application/json", "text/html", "text/plain", "*/*")) }
                    ) { vm.showImportModal.value = false }
                }

                if (showErrConsole) {
                    val errs = openWindows.find { it.itemId == activeWindowId }?.errors ?: emptyList()
                    ErrorConsoleModal(
                        tokens = tokens, errors = errs,
                        onClear = { activeWindowId?.let { vm.clearBlockErrors(it) }; vm.showErrorConsole.value = false }
                    ) { vm.showErrorConsole.value = false }
                }

                if (showPwdModal) {
                    PasswordSetupModal(vm = vm, settings = settings, hasPassword = passwordHash.isNotBlank(), tokens = tokens) {
                        vm.showPasswordModal.value = false
                    }
                }

                if (showGuide) {
                    GuideViewerModal(tokens = tokens) { vm.showGuideModal.value = false }
                }

                if (showVaultSetup) {
                    VaultSetupModal(vm = vm, settings = settings, hasVaultPassword = vaultPasswordHash.isNotBlank(), tokens = tokens) {
                        vm.showVaultSetupModal.value = false
                    }
                }

                vaultItem?.let { lockedTarget ->
                    VaultPromptModal(
                        vm = vm, item = lockedTarget, settings = settings, vaultPasswordHash = vaultPasswordHash, tokens = tokens,
                        onRequestBiometric = {
                            SecurityUtils.showBiometricPrompt(
                                activity = this@MainActivity, title = "Личный Сейф",
                                subtitle = "Разблокировка «${lockedTarget.title}»",
                                onSuccess = { vm.unlockVaultBiometric() }, onError = { vm.showToast(it) }
                            )
                        }
                    )
                }

                if (isLockedScreen) {
                    FullLockScreenOverlay(
                        vm = vm, settings = settings, tokens = tokens,
                        onRequestBiometric = {
                            SecurityUtils.showBiometricPrompt(
                                activity = this@MainActivity, title = "blLauncher",
                                subtitle = "Подтвердите вход",
                                onSuccess = { vm.unlockAppWithBiometric() }, onError = { vm.showToast(it) }
                            )
                        }
                    )
                }


                if (cropTargetUri != null || cropTargetPath != null) {
                    IconCropDialog(
                        sourceUri = cropTargetUri,
                        sourcePath = cropTargetPath,
                        onCancel = { cropTargetUri = null; cropTargetPath = null },
                        onSaved = { savedUrl ->
                            cropTargetUri = null
                            cropTargetPath = null
                            when (iconPickTarget) {
                                "category" -> pickedCatIconUrl = savedUrl
                                "app" -> pickedAppIconUrl = savedUrl
                                "drawer" -> pickedDrawerIconUrl = savedUrl
                                "python" -> pickedPyIconUrl = savedUrl
                                else -> pickedBlockIconUrl = savedUrl
                            }
                            vm.showToast("Иконка применена")
                        }
                    )
                }

                ToastOverlay(
                    message = toastMsg,
                    tokens = tokens,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp)
                )
            }
        }
    }
}
