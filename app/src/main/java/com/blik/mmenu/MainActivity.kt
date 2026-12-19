package com.blik.mmenu

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.webkit.ValueCallback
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
import com.blik.mmenu.ui.components.ToastOverlay
import com.blik.mmenu.ui.dialogs.*
import com.blik.mmenu.ui.screens.DesktopScreen
import com.blik.mmenu.ui.screens.FolderPopupOverlay
import com.blik.mmenu.ui.screens.WorkspaceOverlay
import com.blik.mmenu.ui.theme.DesktopWallpaperLayer
import com.blik.mmenu.ui.theme.ProvideNeuTheme
import com.blik.mmenu.util.ImageAndFileUtils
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SystemBarsUtils.applyImmersiveMode(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        handleIncomingIntent(intent)

        setContent {
            BlLauncherRoot()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) SystemBarsUtils.applyImmersiveMode(this)
    }

    override fun onStop() {
        super.onStop()
        vm.onAppBackgrounded()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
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
            if (idx >= 0 && c.moveToFirst()) return c.getString(idx) ?: "block.html"
        }
        return "block.html"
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

        val showSettings by vm.showSettingsModal.collectAsState()
        val showCatEditor by vm.showCategoryEditor.collectAsState()
        val editCatId by vm.editingCategoryId.collectAsState()
        val catEditorParentId by vm.categoryEditorParentId.collectAsState()
        val showBlockEditor by vm.showBlockEditor.collectAsState()
        val editBlockId by vm.editingBlockId.collectAsState()
        val blockEditorParentId by vm.blockEditorParentId.collectAsState()
        val prefillCode by vm.prefillBlockCode.collectAsState()
        val showAppPicker by vm.showAppPicker.collectAsState()
        val appPickerParentId by vm.appPickerParentId.collectAsState()
        val showSearch by vm.showSearchModal.collectAsState()
        val showTasks by vm.showTaskSwitcher.collectAsState()
        val showPwdModal by vm.showPasswordModal.collectAsState()
        val showErrConsole by vm.showErrorConsole.collectAsState()
        val actionSheetId by vm.actionSheetItemId.collectAsState()
        val moveTargetId by vm.moveTargetItemId.collectAsState()
        val exportData by vm.exportModalData.collectAsState()
        val showImport by vm.showImportModal.collectAsState()

        val scope = rememberCoroutineScope()

        var pickedCatIconUrl by remember { mutableStateOf<String?>(null) }
        var pickedBlockIconUrl by remember { mutableStateOf<String?>(null) }
        var pickedBlockHtml by remember { mutableStateOf<Pair<String, String>?>(null) }
        var pickedImportText by remember { mutableStateOf<String?>(null) }
        var pendingSaveContent by remember { mutableStateOf<String?>(null) }
        var pendingWebFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
        var iconPickTarget by remember { mutableStateOf("block") }

        LaunchedEffect(settings.flagSecure) {
            SystemBarsUtils.setFlagSecure(this@MainActivity, settings.flagSecure)
        }

        val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                scope.launch(Dispatchers.IO) {
                    val dataUrl = ImageAndFileUtils.encodeUriToDataUrl(this@MainActivity, uri, 1280, true)
                    withContext(Dispatchers.Main) {
                        if (dataUrl != null) {
                            vm.updateSettings(true) { it.copy(wallpaperImage = dataUrl, wallpaper = "custom") }
                            vm.showToast("Обои установлены")
                        } else {
                            vm.showToast("Не удалось загрузить фото")
                        }
                    }
                }
            }
        }

        val iconPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                scope.launch(Dispatchers.IO) {
                    val dataUrl = ImageAndFileUtils.encodeUriToDataUrl(this@MainActivity, uri, 192, false)
                    withContext(Dispatchers.Main) {
                        if (dataUrl != null) {
                            if (iconPickTarget == "category") pickedCatIconUrl = dataUrl
                            else pickedBlockIconUrl = dataUrl
                            vm.showToast("Иконка загружена")
                        } else {
                            vm.showToast("Не удалось загрузить иконку")
                        }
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
                        if (txt != null) {
                            pickedBlockHtml = fname to txt
                            vm.showToast("HTML-файл загружен")
                        } else {
                            vm.showToast("Ошибка чтения файла")
                        }
                    }
                }
            }
        }

        val importFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch(Dispatchers.IO) {
                    val txt = ImageAndFileUtils.readTextFromUri(this@MainActivity, uri)
                    withContext(Dispatchers.Main) {
                        if (txt != null) pickedImportText = txt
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
                showCatEditor -> vm.showCategoryEditor.value = false
                showAppPicker -> vm.showAppPicker.value = false
                moveTargetId != null -> vm.moveTargetItemId.value = null
                actionSheetId != null -> vm.actionSheetItemId.value = null
                showTasks -> vm.showTaskSwitcher.value = false
                showSearch -> vm.showSearchModal.value = false
                exportData != null -> vm.exportModalData.value = null
                showImport -> vm.showImportModal.value = false
                vaultItem != null -> vm.dismissVaultPrompt()
                showPwdModal -> vm.showPasswordModal.value = false
                showSettings -> vm.showSettingsModal.value = false
                isWorkspaceOpen -> {
                    val activeWv = activeWindowId?.let { vm.webViewPool[it] }
                    if (!splitMode && activeWv != null) {
                        activeWv.evaluateJavascript("(function(){ return window.__neuDispatchBack ? window.__neuDispatchBack() : false; })()") { res ->
                            if (res != "true") vm.minimizeWorkspace()
                        }
                    } else {
                        vm.minimizeWorkspace()
                    }
                }
                navStack.isNotEmpty() -> vm.exitCategory()
                !settings.systemLauncherEnabled -> {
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
                DesktopWallpaperLayer(settings = settings, tokens = tokens)

                DesktopScreen(
                    vm = vm,
                    settings = settings,
                    eff = eff,
                    tokens = tokens,
                    allItems = allItems,
                    navStack = navStack,
                    openWindowIds = remember(openWindows) { openWindows.map { it.itemId }.toSet() },
                    passwordHash = passwordHash,
                    storageSizeLabel = storageSizeLabel
                )

                // Всплывающее окно открытой папки с анимацией из нажатой иконки
                if (navStack.isNotEmpty()) {
                    FolderPopupOverlay(
                        vm = vm,
                        settings = settings,
                        eff = eff,
                        tokens = tokens,
                        allItems = allItems,
                        navStack = navStack,
                        openWindowIds = remember(openWindows) { openWindows.map { it.itemId }.toSet() },
                        originInRoot = folderOrigin,
                        isClosing = isFolderClosing
                    )
                }

                if (isWorkspaceOpen && openWindows.isNotEmpty()) {
                    WorkspaceOverlay(
                        vm = vm,
                        tokens = tokens,
                        openWindows = openWindows,
                        activeWindowId = activeWindowId,
                        splitMode = splitMode,
                        splitSecondId = splitSecondId,
                        allItems = allItems,
                        onRequestSaveFile = saveFileViaSaf,
                        onRequestWebFileChooser = { cb, types ->
                            pendingWebFileCallback?.onReceiveValue(null)
                            pendingWebFileCallback = cb
                            webFileChooserLauncher.launch(if (types.isNotEmpty()) types else arrayOf("*/*"))
                        }
                    )
                }

                if (showSettings) {
                    SettingsModal(
                        vm = vm,
                        settings = settings,
                        tokens = tokens,
                        allItems = allItems,
                        storageSizeLabel = storageSizeLabel,
                        onPickWallpaper = { wallpaperPicker.launch("image/*") },
                        onOpenExportFull = openFullExport
                    )
                }

                if (showCatEditor) {
                    CategoryEditorDialog(
                        vm = vm,
                        settings = settings,
                        tokens = tokens,
                        allItems = allItems,
                        editCatId = editCatId,
                        defaultParentId = catEditorParentId,
                        pickedIconDataUrl = pickedCatIconUrl,
                        onClearPickedIcon = { pickedCatIconUrl = null },
                        onRequestPickPhoto = {
                            iconPickTarget = "category"
                            iconPhotoPicker.launch("image/*")
                        }
                    )
                }

                if (showBlockEditor) {
                    BlockEditorDialog(
                        vm = vm,
                        settings = settings,
                        tokens = tokens,
                        allItems = allItems,
                        editBlockId = editBlockId,
                        defaultParentId = blockEditorParentId,
                        prefillCode = prefillCode,
                        pickedIconDataUrl = pickedBlockIconUrl,
                        pickedHtmlContent = pickedBlockHtml,
                        onClearPickedIcon = { pickedBlockIconUrl = null },
                        onClearPickedHtml = { pickedBlockHtml = null },
                        onRequestPickPhoto = {
                            iconPickTarget = "block"
                            iconPhotoPicker.launch("image/*")
                        },
                        onRequestPickHtml = {
                            htmlFilePicker.launch(arrayOf("text/html", "text/plain", "*/*"))
                        },
                        onExportSingleJson = openSingleBlockJson,
                        onExportSingleHtml = { title, htmlCode ->
                            val safe = title.lowercase().replace(Regex("[^a-zа-я0-9_-]+"), "_")
                            saveFileViaSaf("$safe.html", htmlCode)
                        }
                    )
                }

                if (showAppPicker) {
                    AppPickerDialog(
                        vm = vm,
                        tokens = tokens,
                        apps = installedApps,
                        isLoading = appsLoading,
                        targetParentId = appPickerParentId,
                        onDismiss = { vm.showAppPicker.value = false }
                    )
                }

                if (showSearch) {
                    SearchModal(vm = vm, tokens = tokens) { vm.showSearchModal.value = false }
                }

                if (showTasks) {
                    TaskSwitcherModal(
                        vm = vm,
                        tokens = tokens,
                        openWindows = openWindows,
                        activeWindowId = activeWindowId,
                        splitMode = splitMode,
                        isWorkspaceOpen = isWorkspaceOpen,
                        allItems = allItems
                    ) { vm.showTaskSwitcher.value = false }
                }

                actionSheetId?.let { targetId ->
                    allItems.find { it.id == targetId }?.let { item ->
                        ActionSheetModal(
                            vm = vm,
                            tokens = tokens,
                            item = item,
                            settings = settings,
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
                        filename = fname,
                        jsonContent = jsonStr,
                        tokens = tokens,
                        onDownload = saveFileViaSaf,
                        onCopied = { vm.showToast("JSON скопирован") }
                    ) { vm.exportModalData.value = null }
                }

                if (showImport) {
                    ImportModal(
                        vm = vm,
                        tokens = tokens,
                        pickedFileText = pickedImportText,
                        onClearPickedText = { pickedImportText = null },
                        onRequestPickFile = {
                            importFilePicker.launch(arrayOf("application/json", "text/html", "text/plain", "*/*"))
                        }
                    ) { vm.showImportModal.value = false }
                }

                if (showErrConsole) {
                    val errs = openWindows.find { it.itemId == activeWindowId }?.errors ?: emptyList()
                    ErrorConsoleModal(
                        tokens = tokens,
                        errors = errs,
                        onClear = {
                            activeWindowId?.let { vm.clearBlockErrors(it) }
                            vm.showErrorConsole.value = false
                        }
                    ) { vm.showErrorConsole.value = false }
                }

                if (showPwdModal) {
                    PasswordSetupModal(
                        vm = vm,
                        settings = settings,
                        hasPassword = passwordHash.isNotBlank(),
                        tokens = tokens
                    ) { vm.showPasswordModal.value = false }
                }

                vaultItem?.let { lockedTarget ->
                    VaultPromptModal(
                        vm = vm,
                        item = lockedTarget,
                        settings = settings,
                        tokens = tokens,
                        onRequestBiometric = {
                            SecurityUtils.showBiometricPrompt(
                                activity = this@MainActivity,
                                title = "Личный Сейф",
                                subtitle = "Разблокировка «${lockedTarget.title}»",
                                onSuccess = { vm.unlockVaultBiometric() },
                                onError = { vm.showToast(it) }
                            )
                        }
                    )
                }

                if (isLockedScreen) {
                    FullLockScreenOverlay(
                        vm = vm,
                        settings = settings,
                        tokens = tokens,
                        onRequestBiometric = {
                            SecurityUtils.showBiometricPrompt(
                                activity = this@MainActivity,
                                title = "blLauncher",
                                subtitle = "Подтвердите вход",
                                onSuccess = { vm.unlockAppWithBiometric() },
                                onError = { vm.showToast(it) }
                            )
                        }
                    )
                }

                ToastOverlay(
                    message = toastMsg,
                    tokens = tokens,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 26.dp)
                )
            }
        }
    }
}
