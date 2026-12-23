package com.blik.mmenu.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Message
import android.provider.Settings
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.OpenWindowState
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.ui.theme.resolveThemeTokens
import com.blik.mmenu.util.DeviceStatsUtils
import com.blik.mmenu.util.FloatingBlockService
import com.blik.mmenu.util.HardwareBridgeUtils
import com.blik.mmenu.util.ImageAndFileUtils
import com.blik.mmenu.viewmodel.*
import kotlinx.serialization.encodeToString
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import kotlin.math.roundToInt

private val bridgeHttpExecutor = Executors.newCachedThreadPool()

@Composable
fun WorkspaceOverlay(
    vm: MenuViewModel,
    tokens: NeuThemeTokens,
    openWindows: List<OpenWindowState>,
    activeWindowId: String?,
    splitMode: Boolean,
    splitSecondId: String?,
    allItems: List<MenuItem>,
    onRequestSaveFile: (filename: String, content: String) -> Unit,
    onRequestWebFileChooser: (ValueCallback<Array<Uri>>, Array<String>) -> Unit,
    onRequestWebPermissions: (PermissionRequest) -> Unit
) {
    val context = LocalContext.current
    val activeWin = remember(openWindows, activeWindowId) {
        openWindows.find { it.itemId == activeWindowId }
    }
    val secondWin = remember(openWindows, splitSecondId) {
        openWindows.find { it.itemId == splitSecondId }
    }
    val activeItem = remember(allItems, activeWindowId) {
        allItems.find { it.id == activeWindowId }
    }
    val isFullscreen = activeItem?.fullscreen == true
    val errCount = activeWin?.errors?.size ?: 0
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    LaunchedEffect(tokens, openWindows.size) {
        val tokensJson = vm.db.json.encodeToString(tokens.toCssVariablesMap())
        val js = "if(window.__neuApplyTheme) window.__neuApplyTheme($tokensJson);"
        vm.webViewPool.values.forEach { wv ->
            wv.post { wv.evaluateJavascript(js, null) }
        }
    }

    val popOutToFloating: () -> Unit = {
        val item = activeItem
        if (item != null) {
            if (!Settings.canDrawOverlays(context)) {
                vm.showToast("Разрешите показ поверх других окон")
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            } else {
                val fullCode = item.code.ifEmpty { vm.db.loadItemCode(item.id) }
                val eff = vm.getEffectiveForItem(item)
                val itemTokens = resolveThemeTokens(eff)
                val savedJson = vm.db.loadBlockDataJson(item.id)
                val sharedJson = vm.db.getMeta("shared_data_raw_json") ?: vm.db.json.encodeToString(vm.sharedData.value)
                val html = buildBlockHtml(
                    item = item.copy(code = fullCode),
                    tokens = itemTokens,
                    savedDataJson = savedJson,
                    sharedDataJson = sharedJson,
                    tokensJson = vm.db.json.encodeToString(itemTokens.toCssVariablesMap())
                )
                context.startService(
                    Intent(context, FloatingBlockService::class.java)
                        .putExtra("title", item.title)
                        .putExtra("html", html)
                )
                vm.minimizeWorkspace()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!isFullscreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tokens.surface)
                        .border(1.dp, tokens.borderColor)
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WorkspacePillBtn("← Меню", tokens) { vm.minimizeWorkspace() }

                    Text(
                        text = tokens.formatText(activeWin?.title ?: "БЛОК"),
                        color = tokens.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = tokens.fontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { vm.showTaskSwitcher.value = true }
                            .padding(horizontal = 4.dp)
                    )

                    if (errCount > 0) {
                        WorkspacePillBtn("⚠ $errCount", tokens, tint = tokens.warning) {
                            vm.showErrorConsole.value = true
                        }
                    }
                    if (openWindows.size >= 2) {
                        WorkspaceIconBtn(Icons.Rounded.ViewColumn, tokens, active = splitMode) {
                            vm.toggleSplitView(false)
                        }
                    }
                    WorkspaceIconBtn(Icons.Rounded.PictureInPictureAlt, tokens, onClick = popOutToFloating)
                    WorkspacePillBtn("⧉ ${openWindows.size}", tokens) {
                        vm.showTaskSwitcher.value = true
                    }
                    WorkspaceIconBtn(Icons.Rounded.Contrast, tokens) { vm.cycleTheme() }
                    WorkspaceIconBtn(Icons.Rounded.Edit, tokens) {
                        if (activeWindowId != null) {
                            vm.flushBlockWindow(activeWindowId)
                            vm.editingBlockId.value = activeWindowId
                            vm.blockEditorParentId.value = activeItem?.parentId
                            vm.prefillBlockCode.value = null
                            vm.showBlockEditor.value = true
                        }
                    }
                    WorkspaceIconBtn(Icons.Rounded.Refresh, tokens) {
                        if (activeWindowId != null) vm.reloadBlockWindow(activeWindowId)
                    }
                    WorkspaceIconBtn(Icons.Rounded.Close, tokens, tint = tokens.danger) {
                        if (activeWindowId != null) vm.closeBlockWindow(activeWindowId)
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val r1 = activeWin?.reloadVersion ?: 0
                val r2 = secondWin?.reloadVersion ?: 0
                if (splitMode && splitSecondId != null && activeWindowId != null && splitSecondId != activeWindowId) {
                    val secondItem = allItems.find { it.id == splitSecondId }
                    if (isLandscape) {
                        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (activeItem != null) {
                                Box(modifier = Modifier.weight(1f).fillMaxHeight().border(2.dp, tokens.accent.copy(alpha = 0.65f))) {
                                    BlockWebViewHost(vm, activeItem, r1, tokens, onRequestSaveFile, onRequestWebFileChooser, onRequestWebPermissions)
                                }
                            }
                            if (secondItem != null) {
                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    BlockWebViewHost(vm, secondItem, r2, tokens, onRequestSaveFile, onRequestWebFileChooser, onRequestWebPermissions)
                                }
                            }
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (activeItem != null) {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth().border(2.dp, tokens.accent.copy(alpha = 0.65f))) {
                                    BlockWebViewHost(vm, activeItem, r1, tokens, onRequestSaveFile, onRequestWebFileChooser, onRequestWebPermissions)
                                }
                            }
                            if (secondItem != null) {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    BlockWebViewHost(vm, secondItem, r2, tokens, onRequestSaveFile, onRequestWebFileChooser, onRequestWebPermissions)
                                }
                            }
                        }
                    }
                } else if (activeItem != null) {
                    BlockWebViewHost(vm, activeItem, r1, tokens, onRequestSaveFile, onRequestWebFileChooser, onRequestWebPermissions)
                }
            }
        }

        if (isFullscreen) {
            var pillOffset by remember { mutableStateOf(Offset.Zero) }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(14.dp)
                    .offset { IntOffset(pillOffset.x.roundToInt(), pillOffset.y.roundToInt()) }
                    .alpha(0.9f)
                    .neuRaised(tokens, cornerRadius = 999.dp, depthScale = 0.85f)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            pillOffset += dragAmount
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WorkspacePillBtn("←", tokens) { vm.minimizeWorkspace() }
                if (openWindows.size >= 2) {
                    WorkspaceIconBtn(Icons.Rounded.ViewColumn, tokens, active = splitMode) {
                        vm.toggleSplitView(false)
                    }
                }
                WorkspaceIconBtn(Icons.Rounded.PictureInPictureAlt, tokens, onClick = popOutToFloating)
                WorkspacePillBtn("⧉", tokens) { vm.showTaskSwitcher.value = true }
                WorkspaceIconBtn(Icons.Rounded.Close, tokens, tint = tokens.danger) {
                    if (activeWindowId != null) vm.closeBlockWindow(activeWindowId)
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BlockWebViewHost(
    vm: MenuViewModel,
    item: MenuItem,
    reloadVersion: Int,
    tokens: NeuThemeTokens,
    onRequestSaveFile: (filename: String, content: String) -> Unit,
    onRequestWebFileChooser: (ValueCallback<Array<Uri>>, Array<String>) -> Unit,
    onRequestWebPermissions: (PermissionRequest) -> Unit
) {
    key(item.id, reloadVersion) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val existing = vm.webViewPool[item.id]
                if (existing != null) {
                    (existing.parent as? ViewGroup)?.removeView(existing)
                    existing.layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    existing.onResume()
                    existing
                } else {
                    val wv = (vm.takeSpareWebView() ?: WebView(ctx)).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(tokens.bg.toArgb())
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.allowFileAccess = true
                        settings.allowContentAccess = true
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.setSupportMultipleWindows(true)
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = false
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            settings.safeBrowsingEnabled = false
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onShowFileChooser(
                                webView: WebView?,
                                filePathCallback: ValueCallback<Array<Uri>>?,
                                fileChooserParams: FileChooserParams?
                            ): Boolean {
                                if (filePathCallback == null) return false
                                val types = fileChooserParams?.acceptTypes?.filter { it.isNotBlank() }?.toTypedArray()
                                    ?: arrayOf("*/*")
                                onRequestWebFileChooser(filePathCallback, types)
                                return true
                            }

                            override fun onPermissionRequest(request: PermissionRequest?) {
                                if (request == null) return
                                val res = request.resources ?: emptyArray()
                                val needCam = res.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE) &&
                                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
                                val needMic = res.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE) &&
                                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
                                if (!needCam && !needMic) {
                                    request.grant(res)
                                } else {
                                    onRequestWebPermissions(request)
                                }
                            }

                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?
                            ): Boolean {
                                val hitUrl = view?.hitTestResult?.extra
                                if (!hitUrl.isNullOrBlank() && (hitUrl.startsWith("http://") || hitUrl.startsWith("https://"))) {
                                    runCatching {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(hitUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                    return false
                                }
                                val tempWv = WebView(ctx)
                                tempWv.webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(v: WebView?, request: WebResourceRequest?): Boolean {
                                        val u = request?.url?.toString()
                                        if (!u.isNullOrBlank()) {
                                            runCatching {
                                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                            }
                                        }
                                        tempWv.destroy()
                                        return true
                                    }
                                }
                                val transport = resultMsg?.obj as? WebView.WebViewTransport
                                transport?.webView = tempWv
                                resultMsg?.sendToTarget()
                                return true
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val url = request?.url?.toString() ?: return false
                                if (url.startsWith("http://") || url.startsWith("https://") ||
                                    url.startsWith("about:") || url.startsWith("data:") || url.startsWith("blob:")
                                ) {
                                    return false
                                }
                                return runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    true
                                }.getOrDefault(false)
                            }
                        }

                        setDownloadListener { url, _, contentDisposition, _, _ ->
                            if (url.startsWith("blob:") || url.startsWith("data:")) {
                                val guessName = Regex("""filename[^;=\n]*=((['"]).*?\2|[^;\n]*)""")
                                    .find(contentDisposition ?: "")?.groupValues?.getOrNull(1)
                                    ?.trim('"', '\'', ' ') ?: "download.txt"
                                val jsFetch = """
                                    (function(){
                                      fetch(${JSONObject.quote(url)})
                                        .then(function(r){ return r.text(); })
                                        .then(function(t){ if(window.NativeMenuBridge) NativeMenuBridge.saveFile(${JSONObject.quote(guessName)}, t); })
                                        .catch(function(){});
                                    })();
                                """.trimIndent()
                                evaluateJavascript(jsFetch, null)
                            } else {
                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }
                        }
                    }

                    val bridge = NativeBlockJsBridge(blockId = item.id, vm = vm, onSaveFile = onRequestSaveFile)
                    wv.addJavascriptInterface(bridge, "NativeMenuBridge")

                    val fullCode = item.code.ifEmpty { vm.db.loadItemCode(item.id) }
                    val eff = vm.getEffectiveForItem(item)
                    val itemTokens = resolveThemeTokens(eff)
                    val savedJson = vm.db.loadBlockDataJson(item.id)
                    val sharedJson = vm.db.getMeta("shared_data_raw_json")
                        ?: vm.db.json.encodeToString(vm.sharedData.value)
                    val html = buildBlockHtml(
                        item = item.copy(code = fullCode),
                        tokens = itemTokens,
                        savedDataJson = savedJson,
                        sharedDataJson = sharedJson,
                        tokensJson = vm.db.json.encodeToString(itemTokens.toCssVariablesMap())
                    )
                    wv.loadDataWithBaseURL("https://mmenu6.local/", html, "text/html", "UTF-8", null)
                    vm.webViewPool[item.id] = wv
                    wv
                }
            }
        )
    }
}

private class NativeBlockJsBridge(
    private val blockId: String,
    private val vm: MenuViewModel,
    private val onSaveFile: (String, String) -> Unit
) {
    private val appCtx = vm.getApplication<android.app.Application>()

    @JavascriptInterface
    fun autosave(dataJson: String) {
        vm.saveBlockDataFromJs(blockId, dataJson)
    }

    @JavascriptInterface
    fun setBadge(badge: String) {
        vm.updateBlockBadge(blockId, badge)
    }

    @JavascriptInterface
    fun setStatus(statusText: String) {
        vm.updateBlockStatus(blockId, statusText)
    }

    @JavascriptInterface
    fun saveFile(filename: String, content: String) {
        vm.webViewPool[blockId]?.post {
            onSaveFile(filename.ifBlank { "export.txt" }, content)
        }
    }

    @JavascriptInterface
    fun sharedSyncAll(rawSharedJson: String) {
        vm.db.setMeta("shared_data_raw_json", rawSharedJson)
        val js = "if(window.__neuSyncShared) window.__neuSyncShared($rawSharedJson);"
        vm.webViewPool.forEach { (id, wv) ->
            if (id != blockId) wv.post { wv.evaluateJavascript(js, null) }
        }
    }

    @JavascriptInterface
    fun httpFetch(reqId: String, urlStr: String, method: String, headersJson: String, bodyStr: String) {
        bridgeHttpExecutor.execute {
            var status = 0
            var respBody = ""
            var respHeadersJson = "{}"
            var errMsg = ""
            try {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = method.uppercase().ifBlank { "GET" }
                    connectTimeout = 15000
                    readTimeout = 25000
                    instanceFollowRedirects = true
                    runCatching {
                        val hObj = JSONObject(headersJson.ifBlank { "{}" })
                        val keys = hObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            setRequestProperty(k, hObj.optString(k, ""))
                        }
                    }
                    if (bodyStr.isNotEmpty() && requestMethod != "GET" && requestMethod != "HEAD") {
                        doOutput = true
                        outputStream.use { it.write(bodyStr.toByteArray(Charsets.UTF_8)) }
                    }
                }
                status = conn.responseCode
                val stream = if (status in 200..399) conn.inputStream else conn.errorStream
                respBody = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                val outH = JSONObject()
                conn.headerFields?.forEach { (k, v) ->
                    if (k != null && !v.isNullOrEmpty()) outH.put(k.lowercase(), v.joinToString(", "))
                }
                respHeadersJson = outH.toString()
                conn.disconnect()
            } catch (e: Throwable) {
                errMsg = e.message ?: "Network error"
            }

            val cbJs = "if(window.__neuResolveFetch) window.__neuResolveFetch(" +
                "${JSONObject.quote(reqId)}, $status, $respHeadersJson, ${JSONObject.quote(respBody)}, ${JSONObject.quote(errMsg)});"
            vm.webViewPool[blockId]?.post {
                vm.webViewPool[blockId]?.evaluateJavascript(cbJs, null)
            }
        }
    }

    @JavascriptInterface
    fun reportError(msg: String) {
        vm.appendBlockError(blockId, msg)
    }

    @JavascriptInterface
    fun vibrate(ms: Long) {
        DeviceStatsUtils.vibrate(appCtx, ms)
    }

    @JavascriptInterface
    fun notify(title: String, text: String) {
        DeviceStatsUtils.sendNotification(appCtx, title, text)
    }

    @JavascriptInterface
    fun scheduleNotify(reqId: Int, title: String, text: String, triggerAtMs: Long) {
        HardwareBridgeUtils.scheduleNotification(appCtx, reqId, title, text, triggerAtMs)
    }

    @JavascriptInterface
    fun cancelNotify(reqId: Int) {
        HardwareBridgeUtils.cancelNotification(appCtx, reqId)
    }

    @JavascriptInterface
    fun setTorch(on: Boolean) {
        HardwareBridgeUtils.setTorch(appCtx, on)
    }

    @JavascriptInterface
    fun toggleTorch() {
        HardwareBridgeUtils.toggleTorch(appCtx)
    }

    @JavascriptInterface
    fun speak(text: String) {
        HardwareBridgeUtils.speak(appCtx, text)
    }

    @JavascriptInterface
    fun stopSpeak() {
        HardwareBridgeUtils.stopSpeak()
    }

    @JavascriptInterface
    fun getVolume(): Int = HardwareBridgeUtils.getMediaVolumePct(appCtx)

    @JavascriptInterface
    fun setVolume(pct: Int) {
        HardwareBridgeUtils.setMediaVolumePct(appCtx, pct)
    }

    @JavascriptInterface
    fun openSystemSettings(panel: String) {
        HardwareBridgeUtils.openSystemPanel(appCtx, panel)
    }

    @JavascriptInterface
    fun toast(msg: String) {
        vm.showToast(msg)
    }

    @JavascriptInterface
    fun copyText(text: String) {
        ImageAndFileUtils.copyToClipboard(appCtx, text)
        vm.showToast("Скопировано в буфер")
    }

    @JavascriptInterface
    fun minimizeWorkspace() {
        vm.webViewPool[blockId]?.post { vm.minimizeWorkspace() }
    }

    @JavascriptInterface
    fun closeBlock() {
        vm.webViewPool[blockId]?.post { vm.closeBlockWindow(blockId) }
    }
}

fun buildBlockHtml(
    item: MenuItem,
    tokens: NeuThemeTokens,
    savedDataJson: String,
    sharedDataJson: String,
    tokensJson: String
): String {
    val code = item.code
    val hasHtmlTag = Regex("<\\s*!doctype|<\\s*html[\\s>]", RegexOption.IGNORE_CASE).containsMatchIn(code)
    val hasOwnStyle = Regex("<\\s*style[\\s>]", RegexOption.IGNORE_CASE).containsMatchIn(code)
    val hasViewport = Regex("<\\s*meta[^>]*name=[\"']viewport", RegexOption.IGNORE_CASE).containsMatchIn(code)
    val cssVars = tokens.toCssVariablesMap().entries.joinToString("\n      ") { "${it.key}: ${it.value};" }
    val bodyPad = if (hasHtmlTag) "0" else "14px"

    val adaptCss = if (item.adaptTheme && !hasOwnStyle) {
        """
        :where(*, *::before, *::after) { box-sizing: border-box; }
        :where(html, body) {
          margin: 0; padding: $bodyPad; min-height: 100%;
          background: var(--bg); color: var(--text);
          font-family: var(--font-family); font-size: var(--font-size);
          letter-spacing: var(--letter-spacing);
        }
        :where(h1, h2, h3, h4) {
          color: var(--text); text-transform: var(--text-transform);
          text-shadow: var(--text-shadow); letter-spacing: var(--letter-spacing);
        }
        :where(a) { color: var(--accent); }
        :where(button, .btn, input[type="button"], input[type="submit"], input[type="reset"]) {
          background: var(--surface); color: var(--text);
          border: 1px solid var(--neon-border, var(--border-subtle));
          border-radius: var(--radius); padding: 10px 14px;
          font-family: var(--font-family); font-size: max(13px, calc(var(--font-size) * 0.85));
          letter-spacing: var(--letter-spacing); text-transform: var(--text-transform);
          cursor: pointer;
          box-shadow: calc(var(--shadow-depth) * -0.65) calc(var(--shadow-depth) * -0.65) calc(var(--shadow-blur) * 0.75) var(--shadow-light),
                      calc(var(--shadow-depth) * 0.75) calc(var(--shadow-depth) * 0.75) calc(var(--shadow-blur) * 0.8) var(--shadow-dark),
                      var(--neon-shadow, 0 0 0 transparent);
        }
        :where(input:not([type="checkbox"]):not([type="radio"]):not([type="range"]):not([type="color"]):not([type="button"]):not([type="submit"]), textarea, select) {
          background: var(--input-bg); color: var(--text);
          border: 1px solid var(--neon-border, var(--border-subtle));
          border-radius: calc(var(--radius) * 0.85); padding: 10px 12px;
          font-family: var(--font-family); font-size: max(14px, calc(var(--font-size) * 0.85));
          box-shadow: inset 3px 3px 6px var(--shadow-dark), inset -2px -2px 5px var(--shadow-light);
          outline: none;
        }
        :where(input[type="checkbox"], input[type="radio"], input[type="range"]) { accent-color: var(--accent); }
        :where(.card, .panel, .box) {
          background: var(--surface);
          border: 1px solid var(--neon-border, var(--border-subtle));
          border-radius: calc(var(--radius) * 1.25); padding: 16px;
          box-shadow: calc(var(--shadow-depth) * -0.8) calc(var(--shadow-depth) * -0.8) var(--shadow-blur) var(--shadow-light),
                      var(--shadow-depth) var(--shadow-depth) var(--shadow-blur) var(--shadow-dark),
                      var(--neon-shadow, 0 0 0 transparent);
        }
        """.trimIndent()
    } else ""

    val bridgeStyle = "<style id=\"menu-theme-bridge\">\n:root {\n$cssVars\n}\n$adaptCss\n</style>"
    val safeSaved = savedDataJson.ifBlank { "{}" }.replace("</script", "<\\/script")
    val safeShared = sharedDataJson.ifBlank { "{}" }.replace("</script", "<\\/script")
    val safeTokens = tokensJson.replace("</script", "<\\/script")

    val bridgeScript = """
      <script id="menu-autosave-bridge">
      (function(){
        var saved = $safeSaved;
        var shared = $safeShared;
        if (!saved || typeof saved !== 'object') saved = {};
        if (!saved.fields || typeof saved.fields !== 'object') saved.fields = {};
        if (!saved.custom || typeof saved.custom !== 'object') saved.custom = {};
        if (!shared || typeof shared !== 'object') shared = {};
        Object.keys(saved.custom).forEach(function(k) {
          if (saved.custom[k] === '[object Object]') delete saved.custom[k];
        });
        window.MENU_THEME = $safeTokens;

        window.onerror = function(msg, src, line, col) {
          if (window.NativeMenuBridge) NativeMenuBridge.reportError(String(msg) + (line ? ' (стр. ' + line + ')' : ''));
        };
        window.addEventListener('unhandledrejection', function(ev) {
          if (window.NativeMenuBridge) NativeMenuBridge.reportError((ev && ev.reason) ? String(ev.reason) : 'Promise rejected');
        });

        window.BlockState = {
          get: function(k, defVal) {
            if (!Object.prototype.hasOwnProperty.call(saved.custom, k)) return defVal;
            var v = saved.custom[k];
            return v === '[object Object]' ? defVal : v;
          },
          set: function(k, v) { saved.custom[k] = v; scheduleSave(); },
          remove: function(k) { delete saved.custom[k]; scheduleSave(); },
          all: function() { return saved.custom; },
          setBadge: function(t) { if (window.NativeMenuBridge) NativeMenuBridge.setBadge(t == null ? '' : String(t)); },
          setStatus: function(t) { if (window.NativeMenuBridge) NativeMenuBridge.setStatus(t == null ? '' : String(t)); },
          saveFile: function(name, content) { if (window.NativeMenuBridge) NativeMenuBridge.saveFile(name || 'file.txt', String(content || '')); },
          vibrate: function(ms) { if (window.NativeMenuBridge) NativeMenuBridge.vibrate(ms || 20); },
          notify: function(title, text) { if (window.NativeMenuBridge) NativeMenuBridge.notify(String(title || ''), String(text || '')); },
          scheduleNotify: function(id, title, text, ms) { if (window.NativeMenuBridge) NativeMenuBridge.scheduleNotify(Number(id)||1, String(title||''), String(text||''), Number(ms)||Date.now()+60000); },
          cancelNotify: function(id) { if (window.NativeMenuBridge) NativeMenuBridge.cancelNotify(Number(id)||1); },
          setTorch: function(on) { if (window.NativeMenuBridge) NativeMenuBridge.setTorch(!!on); },
          toggleTorch: function() { if (window.NativeMenuBridge) NativeMenuBridge.toggleTorch(); },
          speak: function(txt) { if (window.NativeMenuBridge) NativeMenuBridge.speak(String(txt||'')); },
          stopSpeak: function() { if (window.NativeMenuBridge) NativeMenuBridge.stopSpeak(); },
          getVolume: function() { return window.NativeMenuBridge ? NativeMenuBridge.getVolume() : 50; },
          setVolume: function(pct) { if (window.NativeMenuBridge) NativeMenuBridge.setVolume(Number(pct)||50); },
          openSystemSettings: function(panel) { if (window.NativeMenuBridge) NativeMenuBridge.openSystemSettings(String(panel||'')); },
          toast: function(msg) { if (window.NativeMenuBridge) NativeMenuBridge.toast(String(msg || '')); },
          copyText: function(txt) { if (window.NativeMenuBridge) NativeMenuBridge.copyText(String(txt || '')); }
        };

        window.AndroidExporter = {
          saveToDownloads: function(f, c) { window.BlockState.saveFile(f, c); return 'PICKER'; },
          saveWithPicker: function(f, c) { window.BlockState.saveFile(f, c); }
        };

        window.SharedState = {
          get: function(k, defVal) { return Object.prototype.hasOwnProperty.call(shared, k) ? shared[k] : defVal; },
          set: function(k, v) {
            shared[k] = v;
            if (window.NativeMenuBridge) NativeMenuBridge.sharedSyncAll(JSON.stringify(shared));
          },
          remove: function(k) {
            delete shared[k];
            if (window.NativeMenuBridge) NativeMenuBridge.sharedSyncAll(JSON.stringify(shared));
          },
          all: function() { return shared; }
        };

        var hasBackListener = false;
        var origDocAdd = document.addEventListener.bind(document);
        document.addEventListener = function(type, fn, opts) {
          if (type === 'backbutton') hasBackListener = true;
          return origDocAdd(type, fn, opts);
        };
        if (!navigator.app) navigator.app = {};
        navigator.app.exitApp = function() {
          if (window.NativeMenuBridge) NativeMenuBridge.minimizeWorkspace();
        };
        window.__neuDispatchBack = function() {
          if (hasBackListener) {
            document.dispatchEvent(new Event('backbutton', { cancelable: true }));
            return true;
          }
          return false;
        };

        var pendingFetches = {};
        var fetchSeq = 0;
        window.__neuResolveFetch = function(reqId, status, headersObj, bodyText, errMsg) {
          var cb = pendingFetches[reqId];
          if (!cb) return;
          delete pendingFetches[reqId];
          if (errMsg || status === 0) {
            cb.reject(new TypeError(errMsg || 'Network error'));
            return;
          }
          try {
            cb.resolve(new Response(bodyText, { status: status, headers: headersObj || {} }));
          } catch (e) {
            cb.resolve({
              ok: status >= 200 && status < 300,
              status: status,
              headers: { get: function(k){ return (headersObj || {})[String(k).toLowerCase()] || null; } },
              text: function(){ return Promise.resolve(bodyText); },
              json: function(){ return Promise.resolve(JSON.parse(bodyText)); }
            });
          }
        };

        if (typeof window.fetch === 'function') {
          var origFetch = window.fetch.bind(window);
          window.fetch = function(input, init) {
            var url = typeof input === 'string' ? input : (input && input.url ? input.url : '');
            return origFetch(input, init).catch(function(err) {
              if (!window.NativeMenuBridge || !/^https?:\/\//i.test(url) || (init && init.signal && init.signal.aborted)) {
                throw err;
              }
              var method = (init && init.method) ? String(init.method) : 'GET';
              var hdrs = {};
              if (init && init.headers) {
                if (typeof init.headers.forEach === 'function') init.headers.forEach(function(v, k){ hdrs[k] = v; });
                else hdrs = init.headers;
              }
              var body = (init && init.body != null && typeof init.body === 'string') ? init.body : '';
              if (init && init.body && typeof init.body !== 'string') throw err;
              return new Promise(function(resolve, reject) {
                var id = 'f_' + (++fetchSeq);
                pendingFetches[id] = { resolve: resolve, reject: reject };
                NativeMenuBridge.httpFetch(id, url, method, JSON.stringify(hdrs), body);
              });
            });
          };
        }

        if (window.URL && URL.revokeObjectURL) {
          var origRevoke = URL.revokeObjectURL.bind(URL);
          URL.revokeObjectURL = function(u) { setTimeout(function(){ origRevoke(u); }, 4000); };
        }
        document.addEventListener('click', function(e) {
          var a = e.target && e.target.closest ? e.target.closest('a[download]') : null;
          if (!a) return;
          var href = a.getAttribute('href') || '';
          if (href.indexOf('blob:') === 0 || href.indexOf('data:') === 0) {
            e.preventDefault();
            var fname = a.getAttribute('download') || 'export.txt';
            if (typeof origFetch === 'function') {
              origFetch(href).then(function(r){ return r.text(); }).then(function(t){
                if (window.NativeMenuBridge) NativeMenuBridge.saveFile(fname, t);
              }).catch(function(){});
            }
          }
        }, true);

        if (navigator.clipboard && navigator.clipboard.writeText) {
          var origClip = navigator.clipboard.writeText.bind(navigator.clipboard);
          navigator.clipboard.writeText = function(t) {
            return origClip(t).catch(function() { if (window.NativeMenuBridge) NativeMenuBridge.copyText(String(t)); });
          };
        }

        window.addEventListener('message', function(e) {
          if (!e.data) return;
          if (e.data.type === 'close-block' && window.NativeMenuBridge) NativeMenuBridge.closeBlock();
          else if (e.data.type === 'block-badge') window.BlockState.setBadge(e.data.badge);
          else if (e.data.type === 'block-status') window.BlockState.setStatus(e.data.statusText);
          else if (e.data.type === 'block-save-file' && e.data.filename) window.BlockState.saveFile(e.data.filename, e.data.content || '');
        });

        function getFieldKey(el, counters) {
          if (el.id) return 'id:' + el.id;
          if (el.type === 'radio' && el.name) return 'radio:' + el.name;
          if (el.name) { var nk = 'name:' + el.name; counters[nk] = (counters[nk] || 0) + 1; return nk + '#' + counters[nk]; }
          var tk = 'tag:' + el.tagName; counters[tk] = (counters[tk] || 0) + 1; return tk + '#' + counters[tk];
        }
        function isTrackable(el) {
          if (!el || (el.dataset && el.dataset.noAutosave !== undefined)) return false;
          if (el.isContentEditable) return true;
          var tag = el.tagName;
          if (tag === 'TEXTAREA' || tag === 'SELECT') return true;
          if (tag === 'INPUT') { var t = (el.type || 'text').toLowerCase(); return t !== 'password' && t !== 'file' && t !== 'button' && t !== 'submit' && t !== 'reset'; }
          return false;
        }
        function collectFields() {
          var counters = {}, fields = {}, nodes = document.querySelectorAll('input, textarea, select, [contenteditable="true"], [contenteditable=""]');
          for (var i = 0; i < nodes.length; i++) {
            var el = nodes[i]; if (!isTrackable(el)) continue;
            var key = getFieldKey(el, counters);
            if (el.isContentEditable) fields[key] = el.innerHTML;
            else if (el.type === 'checkbox') fields[key] = !!el.checked;
            else if (el.type === 'radio') { if (el.checked) fields[key] = el.value; }
            else fields[key] = el.value;
          }
          saved.fields = fields;
        }
        var restored = {};
        function restoreFields() {
          if (!saved.fields) return;
          var counters = {}, nodes = document.querySelectorAll('input, textarea, select, [contenteditable="true"], [contenteditable=""]');
          for (var i = 0; i < nodes.length; i++) {
            var el = nodes[i]; if (!isTrackable(el)) continue;
            var key = getFieldKey(el, counters);
            if (restored[key] || !Object.prototype.hasOwnProperty.call(saved.fields, key)) continue;
            restored[key] = true; var val = saved.fields[key];
            if (el.isContentEditable) { if (el.innerHTML !== val) el.innerHTML = val; }
            else if (el.type === 'checkbox') el.checked = (val === true || val === 'true');
            else if (el.type === 'radio') el.checked = (el.value === val);
            else el.value = val;
          }
        }
        var timer = null, lastSnap = '';
        function pushSave(force) {
          collectFields();
          var snap = JSON.stringify({ fields: saved.fields, custom: saved.custom, updatedAt: Date.now() });
          if (!force && snap === lastSnap) return;
          lastSnap = snap;
          if (window.NativeMenuBridge) NativeMenuBridge.autosave(snap);
        }
        function scheduleSave() { clearTimeout(timer); timer = setTimeout(function(){ pushSave(false); }, 260); }
        window.__neuFlushAutosave = function() { clearTimeout(timer); pushSave(true); };
        window.__neuApplyTheme = function(tokens) {
          window.MENU_THEME = tokens;
          var st = document.documentElement.style;
          Object.keys(tokens).forEach(function(k){ st.setProperty(k, tokens[k]); });
          if (typeof window.onMenuThemeChange === 'function') window.onMenuThemeChange(tokens);
        };
        window.__neuSyncShared = function(s) {
          shared = s || {};
          if (typeof window.onSharedStateChange === 'function') window.onSharedStateChange(shared);
        };

        origDocAdd('DOMContentLoaded', function() {
          restoreFields(); setTimeout(restoreFields, 80);
          var obs = new MutationObserver(function(muts) {
            for (var i = 0; i < muts.length; i++) { if (muts[i].target && muts[i].target.isContentEditable) { scheduleSave(); break; } }
          });
          if (document.body) obs.observe(document.body, { subtree: true, characterData: true, childList: true });
          setTimeout(function(){ origDocAdd && document.dispatchEvent(new Event('deviceready')); }, 40);
        });
        window.addEventListener('load', restoreFields);
        origDocAdd('input', scheduleSave, true);
        origDocAdd('change', scheduleSave, true);
        window.addEventListener('pagehide', window.__neuFlushAutosave);
      })();
      </script>
    """.trimIndent()

    val vpTag = if (hasViewport) "" else "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n"
    val injection = "\n$vpTag$bridgeStyle\n$bridgeScript\n"
    return if (hasHtmlTag) {
        val headMatch = Regex("<\\s*head[^>]*>", RegexOption.IGNORE_CASE).find(code)
        if (headMatch != null) {
            val insertAt = headMatch.range.last + 1
            code.substring(0, insertAt) + injection + code.substring(insertAt)
        } else {
            injection + code
        }
    } else {
        "<!DOCTYPE html><html lang=\"ru\"><head><meta charset=\"UTF-8\">$injection</head><body>$code</body></html>"
    }
}

@Composable
private fun WorkspacePillBtn(
    text: String,
    tokens: NeuThemeTokens,
    tint: Color = tokens.text,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .neuRaised(tokens, cornerRadius = 10.dp, depthScale = 0.6f)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = tokens.fontFamily, maxLines = 1)
    }
}

@Composable
private fun WorkspaceIconBtn(
    icon: ImageVector,
    tokens: NeuThemeTokens,
    tint: Color = tokens.text,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .neuRaised(tokens, cornerRadius = 10.dp, depthScale = 0.6f, customBorder = if (active) tokens.accent else null)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = if (active) tokens.accent else tint, modifier = Modifier.size(16.dp))
    }
}
