package com.blik.mmenu.ui.components

import android.media.AudioManager
import android.net.TrafficStats
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.blik.mmenu.model.AppPresets
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.ui.theme.parseHexColor
import com.blik.mmenu.util.AppLauncherUtils
import com.blik.mmenu.util.DeviceStatsUtils
import com.blik.mmenu.util.HardwareBridgeUtils
import com.blik.mmenu.util.ImageAndFileUtils
import com.blik.mmenu.util.SystemLiveStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun catalogKeyToVector(key: String): ImageVector = when (key) {
    "grid" -> Icons.Rounded.GridView
    "folder" -> Icons.Rounded.Folder
    "note" -> Icons.Rounded.Description
    "check" -> Icons.Rounded.CheckBox
    "calc" -> Icons.Rounded.Calculate
    "clock" -> Icons.Rounded.Schedule
    "calendar" -> Icons.Rounded.CalendarMonth
    "shield" -> Icons.Rounded.Shield
    "lock" -> Icons.Rounded.Lock
    "key" -> Icons.Rounded.Key
    "wrench" -> Icons.Rounded.Build
    "sliders" -> Icons.Rounded.Tune
    "chart" -> Icons.Rounded.BarChart
    "wallet" -> Icons.Rounded.AccountBalanceWallet
    "map" -> Icons.Rounded.Map
    "phone" -> Icons.Rounded.Phone
    "msg" -> Icons.Rounded.ChatBubble
    "user" -> Icons.Rounded.Person
    "star" -> Icons.Rounded.Star
    "heart" -> Icons.Rounded.Favorite
    "bolt" -> Icons.Rounded.Bolt
    "music" -> Icons.Rounded.MusicNote
    "camera" -> Icons.Rounded.CameraAlt
    "book" -> Icons.Rounded.MenuBook
    "code" -> Icons.Rounded.Code
    "terminal" -> Icons.Rounded.Terminal
    "globe" -> Icons.Rounded.Public
    "bell" -> Icons.Rounded.Notifications
    "home" -> Icons.Rounded.Home
    "briefcase" -> Icons.Rounded.Work
    "car" -> Icons.Rounded.DirectionsCar
    "med" -> Icons.Rounded.MonitorHeart
    else -> Icons.Rounded.Widgets
}

private fun resolveSvgInfo(rawIcon: String, defaultAccent: Color): Pair<ImageVector, Color>? {
    val trimmed = rawIcon.trim()
    if (trimmed.startsWith("vec:")) {
        val parts = trimmed.removePrefix("vec:").split("|")
        val key = parts.getOrNull(0) ?: "grid"
        val col = parts.getOrNull(1)?.let { parseHexColor(it, defaultAccent) } ?: defaultAccent
        return catalogKeyToVector(key) to col
    }
    if (trimmed.startsWith("<svg", ignoreCase = true)) {
        val strokeMatch = Regex("""stroke=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(trimmed)
        val col = strokeMatch?.groupValues?.getOrNull(1)?.let { parseHexColor(it, defaultAccent) } ?: defaultAccent
        val matchedEntry = AppPresets.SVG_CATALOG.firstOrNull { (_, paths) -> trimmed.contains(paths.take(24)) }
        val vec = if (matchedEntry != null) catalogKeyToVector(matchedEntry.first) else Icons.Rounded.Widgets
        return vec to col
    }
    return null
}

@Composable
fun MenuItemIconBox(
    iconRaw: String,
    itemType: String,
    packageName: String,
    size: Dp,
    tokens: NeuThemeTokens,
    modifier: Modifier = Modifier,
    bareIcon: Boolean = false
) {
    val context = LocalContext.current
    val corner = (tokens.radiusDp * 1.15f).coerceAtLeast(8.dp)
    val trimmed = iconRaw.trim()

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        when {
            trimmed.startsWith("data:image/") || trimmed.startsWith("file://") -> {
                val bmp by produceState<ImageBitmap?>(initialValue = null, trimmed) {
                    value = withContext(Dispatchers.IO) { ImageAndFileUtils.decodeBase64ToImageBitmap(trimmed) }
                }
                if (bmp != null) {
                    Image(
                        bitmap = bmp!!,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(corner))
                    )
                } else {
                    DefaultTileIcon(itemType, size, corner, tokens, bareIcon)
                }
            }
            trimmed.startsWith("vec:") || trimmed.startsWith("<svg", ignoreCase = true) -> {
                val svgPair = remember(trimmed, tokens.accent) { resolveSvgInfo(trimmed, tokens.accent) }
                if (svgPair != null) {
                    Box(
                        modifier = if (bareIcon) Modifier.fillMaxSize() else Modifier.fillMaxSize().neuRaised(tokens, cornerRadius = corner, depthScale = 0.6f),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(svgPair.first, null, tint = svgPair.second, modifier = Modifier.size(if (bareIcon) size * 0.82f else size * 0.56f))
                    }
                } else {
                    DefaultTileIcon(itemType, size, corner, tokens, bareIcon)
                }
            }
            trimmed.isNotEmpty() -> {
                Box(
                    modifier = if (bareIcon) Modifier.fillMaxSize() else Modifier.fillMaxSize().neuRaised(tokens, cornerRadius = corner, depthScale = 0.6f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(trimmed, fontSize = (size.value * (if (bareIcon) 0.72f else 0.52f)).sp, textAlign = TextAlign.Center, maxLines = 1)
                }
            }
            itemType == "app" && packageName.isNotBlank() -> {
                val cachedAppBmp = remember(packageName) { AppLauncherUtils.getCachedAppIcon(packageName) }
                val appBmp by produceState<ImageBitmap?>(initialValue = cachedAppBmp, packageName) {
                    if (value == null) {
                        value = withContext(Dispatchers.IO) { AppLauncherUtils.getAppIconBitmap(context, packageName) }
                    }
                }
                if (appBmp != null) {
                    Image(
                        bitmap = appBmp!!,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(corner))
                    )
                } else {
                    DefaultTileIcon(itemType, size, corner, tokens, bareIcon)
                }
            }
            else -> DefaultTileIcon(itemType, size, corner, tokens, bareIcon)
        }
    }
}

@Composable
private fun DefaultTileIcon(itemType: String, size: Dp, corner: Dp, tokens: NeuThemeTokens, bareIcon: Boolean = false) {
    val bgBrush = Brush.linearGradient(
        colors = listOf(tokens.surfaceAlt.copy(alpha = 0.95f), tokens.surface),
        start = Offset.Zero,
        end = Offset(100f, 100f)
    )
    val vec = when (itemType) {
        "category" -> Icons.Rounded.Folder
        "settings" -> Icons.Rounded.Settings
        "drawer" -> Icons.Rounded.Apps
        "python" -> Icons.Rounded.Terminal
        else -> Icons.Rounded.GridView
    }
    Box(
        modifier = if (bareIcon) Modifier.fillMaxSize() else Modifier
            .fillMaxSize()
            .neuRaised(tokens, cornerRadius = corner, depthScale = 0.65f)
            .background(bgBrush, RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center
    ) {
        Icon(vec, null, tint = tokens.accent, modifier = Modifier.size(if (bareIcon) size * 0.80f else size * 0.54f))
    }
}

@Composable
fun NeuCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    tokens: NeuThemeTokens,
    tint: Color = tokens.text,
    badgeDotColor: Color? = null,
    size: Dp = 36.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .neuRaised(tokens, cornerRadius = size / 2, depthScale = 0.72f)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(size * 0.5f))
        if (badgeDotColor != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(badgeDotColor)
            )
        }
    }
}

@Composable
fun NeuActionPill(
    text: String,
    tokens: NeuThemeTokens,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
    isDanger: Boolean = false,
    onClick: () -> Unit
) {
    val bgColor = if (isPrimary) tokens.accent else tokens.surface
    val fgColor = when {
        isPrimary -> tokens.accentContrast
        isDanger -> tokens.danger
        else -> tokens.text
    }
    Box(
        modifier = modifier
            .neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.85f, depthScale = 0.75f, surfaceColor = bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fgColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = tokens.fontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OsStatusBar(
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    openWindowCount: Int,
    storageSizeLabel: String,
    hasPassword: Boolean,
    onTasksClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var clockText by remember { mutableStateOf("12:00") }
    var dateText by remember { mutableStateOf("--.--") }
    var live by remember { mutableStateOf(SystemLiveStatus()) }
    var rxSpeed by remember { mutableLongStateOf(0L) }
    var txSpeed by remember { mutableLongStateOf(0L) }

    LaunchedEffect(settings.statusBarShowSeconds) {
        val timeFmt = SimpleDateFormat(if (settings.statusBarShowSeconds) "HH:mm:ss" else "HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("dd.MM", Locale.getDefault())
        var prevRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        var prevTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
        var prevTime = System.currentTimeMillis()

        while (true) {
            val nowDate = Date()
            clockText = timeFmt.format(nowDate)
            dateText = dateFmt.format(nowDate)
            live = withContext(Dispatchers.IO) { DeviceStatsUtils.collectLiveStatus(context) }

            val curRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
            val curTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
            val nowMs = System.currentTimeMillis()
            val dtSec = ((nowMs - prevTime).coerceAtLeast(500L)) / 1000.0
            rxSpeed = ((curRx - prevRx).coerceAtLeast(0L) / dtSec).toLong()
            txSpeed = ((curTx - prevTx).coerceAtLeast(0L) / dtSec).toLong()
            prevRx = curRx
            prevTx = curTx
            prevTime = nowMs

            delay(if (settings.statusBarShowSeconds || settings.statusBarShowSpeed) 1000L else 3000L)
        }
    }

    // Мигающая молния при зарядке аккумулятора
    val infiniteTransition = rememberInfiniteTransition(label = "charging")
    val boltAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (live.isCharging) 0.15f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "boltPulse"
    )

    val barAlpha = if (settings.statusBarStyle == "transparent") 0f else (settings.statusBarOpacity.coerceIn(0, 100) / 100f)
    val corner = if (settings.statusBarStyle == "bar") tokens.radiusDp * 0.7f else 999.dp
    val fs = settings.statusBarFontSize.coerceIn(9, 16)
    val iconSz = (fs + 3).dp
    val surfColor = tokens.surface.copy(alpha = barAlpha)
    val barMinH = settings.statusBarHeightDp.coerceIn(22, 56).dp

    val sbFullyTransparent = settings.statusBarStyle == "transparent" || settings.statusBarOpacity <= 0
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = settings.statusBarPadTopDp.coerceIn(0, 32).dp)
            .defaultMinSize(minHeight = barMinH)
            .then(
                if (sbFullyTransparent) Modifier
                else Modifier.neuRaised(tokens, cornerRadius = corner, depthScale = 0.55f, surfaceColor = surfColor)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Левая часть: Время, Дата, Сеть/Скорость
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            if (settings.statusBarShowClock) {
                Text(clockText, color = tokens.text, fontSize = fs.sp, fontWeight = FontWeight.Bold, fontFamily = tokens.fontFamily)
            }
            if (settings.statusBarShowDate) {
                Text(dateText, color = tokens.textMuted, fontSize = (fs - 1).coerceAtLeast(9).sp, fontWeight = FontWeight.SemiBold, fontFamily = tokens.fontFamily)
            }
            if (settings.statusBarShowSpeed) {
                Text(
                    text = "↓${DeviceStatsUtils.formatNetSpeed(rxSpeed)} ↑${DeviceStatsUtils.formatNetSpeed(txSpeed)}",
                    color = if (live.isOnline) tokens.accent else tokens.textMuted,
                    fontSize = (fs - 2).coerceAtLeast(8).sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            if (settings.statusBarShowRam && live.freeRamMb > 0) {
                val ramLabel = if (live.freeRamMb >= 1024) String.format("%.1fG", live.freeRamMb / 1024.0) else "${live.freeRamMb}M"
                Text("RAM:$ramLabel", color = tokens.textMuted, fontSize = (fs - 2).coerceAtLeast(8).sp)
            }
        }

        // Правая часть: Режим звука, BT, Wi-Fi, Мобильная сеть/Авиа, Окна, Аккумулятор + мигающая молния
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (settings.statusBarShowTasks && openWindowCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(tokens.accent.copy(alpha = 0.2f))
                        .border(1.dp, tokens.borderColor, RoundedCornerShape(999.dp))
                        .clickable(onClick = onTasksClick)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text("⧉$openWindowCount", color = tokens.accent, fontSize = (fs - 1).coerceAtLeast(9).sp, fontWeight = FontWeight.Bold)
                }
            }
            if (settings.statusBarShowRinger) {
                val rIcon = when (live.ringerMode) {
                    AudioManager.RINGER_MODE_SILENT -> Icons.Rounded.NotificationsOff
                    AudioManager.RINGER_MODE_VIBRATE -> Icons.Rounded.Vibration
                    else -> Icons.Rounded.NotificationsActive
                }
                Icon(
                    imageVector = rIcon,
                    contentDescription = "Режим звука",
                    tint = if (live.ringerMode == AudioManager.RINGER_MODE_NORMAL) tokens.textMuted else tokens.warning,
                    modifier = Modifier.size(iconSz).clickable { HardwareBridgeUtils.openSystemPanel(context, "sound") }
                )
            }
            if (settings.statusBarShowBt) {
                Icon(
                    imageVector = Icons.Rounded.Bluetooth,
                    contentDescription = "Bluetooth",
                    tint = if (live.isBluetoothOn) tokens.accent else tokens.textMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(iconSz).clickable { HardwareBridgeUtils.openSystemPanel(context, "bluetooth") }
                )
            }
            if (settings.statusBarShowWifi) {
                Icon(
                    imageVector = if (live.isWifi) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                    contentDescription = "Wi-Fi",
                    tint = if (live.isWifi) tokens.success else tokens.textMuted.copy(alpha = 0.38f),
                    modifier = Modifier.size(iconSz).clickable { HardwareBridgeUtils.openSystemPanel(context, "wifi") }
                )
            }
            if (settings.statusBarShowMobile) {
                Icon(
                    imageVector = when {
                        live.isAirplane -> Icons.Rounded.AirplanemodeActive
                        live.isCellular -> Icons.Rounded.SignalCellularAlt
                        else -> Icons.Rounded.SignalCellularNodata
                    },
                    contentDescription = "Мобильная сеть",
                    tint = when {
                        live.isAirplane -> tokens.warning
                        live.isCellular -> tokens.success
                        else -> tokens.textMuted.copy(alpha = 0.4f)
                    },
                    modifier = Modifier.size(iconSz)
                )
            }
            if (settings.statusBarShowNet && !settings.statusBarShowWifi && !settings.statusBarShowMobile) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(if (live.isOnline) tokens.success else tokens.danger))
            }
            if (settings.statusBarShowStorage) {
                Text(storageSizeLabel, color = tokens.textMuted, fontSize = (fs - 2).coerceAtLeast(8).sp)
            }
            if (settings.statusBarShowTemp && live.batteryTempC > 0f) {
                Text("${live.batteryTempC.toInt()}°", color = tokens.textMuted, fontSize = (fs - 1).coerceAtLeast(9).sp)
            }
            if (settings.statusBarShowBattery) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (live.isCharging) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Зарядка",
                            tint = Color(0xFFFACC15),
                            modifier = Modifier.size(iconSz).alpha(boltAlpha)
                        )
                    }
                    Text(
                        text = "${live.batteryPct}%",
                        color = when {
                            live.isCharging -> tokens.success
                            live.batteryPct <= 15 -> tokens.danger
                            else -> tokens.text
                        },
                        fontSize = fs.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (hasPassword) {
                Text("🔒", fontSize = (fs - 1).coerceAtLeast(9).sp)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OsDockBar(
    settings: MenuSettings,
    dockItems: List<MenuItem>,
    pinnedItems: List<MenuItem>,
    runningExtraItems: List<MenuItem>,
    openWindowIds: Set<String>,
    tokens: NeuThemeTokens,
    hoveredDockSlot: Int?,
    onDockBoundsChanged: (Rect) -> Unit,
    onSlotBoundsChanged: (Int, Rect) -> Unit,
    onItemClick: (MenuItem) -> Unit,
    onItemLongClick: (MenuItem) -> Unit,
    onEmptySlotClick: (Int) -> Unit,
    onMoveDockSlot: (String, Int) -> Unit,
    onDragDockToDesktop: (String, Offset) -> Unit,
    onOpenAppDrawer: () -> Unit,
    onDrawerBtnLongClick: () -> Unit = {},
    onTasksClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cols = settings.dockCols.coerceIn(3, 8)
    val rows = settings.dockRows.coerceIn(1, 2)
    val totalSlots = cols * rows

    val dockAlpha = if (settings.dockStyle == "transparent") 0f else (settings.dockOpacity.coerceIn(0, 100) / 100f)
    val dockCorner = if (settings.dockStyle == "bar") tokens.radiusDp * 0.85f else tokens.radiusDp * 1.4f
    val btnSize = settings.dockIconSize.coerceIn(28, 64).dp
    val iconInnerSize = (settings.dockIconSize * 0.74f).dp
    val surfColor = tokens.surface.copy(alpha = dockAlpha)

    val slotMap = remember(dockItems, pinnedItems, totalSlots) {
        val m = mutableMapOf<Int, MenuItem>()
        val overflow = mutableListOf<MenuItem>()
        dockItems.forEach { it ->
            if (it.dockSlot in 0 until totalSlots && !m.containsKey(it.dockSlot)) {
                m[it.dockSlot] = it
            } else {
                overflow.add(it)
            }
        }
        overflow.addAll(pinnedItems)
        overflow.forEach { it ->
            val free = (0 until totalSlots).firstOrNull { !m.containsKey(it) }
            if (free != null) m[free] = it
        }
        m
    }

    var myDockBounds by remember { mutableStateOf<Rect?>(null) }
    val slotBounds = remember { mutableStateMapOf<Int, Rect>() }
    var internalHoverSlot by remember { mutableStateOf<Int?>(null) }
    val curHover = hoveredDockSlot ?: internalHoverSlot

    val effectiveRunning = if (settings.dockShowRunning) runningExtraItems else emptyList()

    val dockFullyTransparent = settings.dockStyle == "transparent" || settings.dockOpacity <= 0
    val noIconBg = settings.dockNoIconBg
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = settings.dockPadBottomDp.coerceIn(0, 36).dp)
            .onGloballyPositioned { coords ->
                val r = coords.boundsInRoot()
                myDockBounds = r
                onDockBoundsChanged(r)
            }
            .then(
                if (dockFullyTransparent) Modifier
                else Modifier.neuRaised(tokens, cornerRadius = dockCorner, depthScale = 0.78f, surfaceColor = surfColor)
            )
            .padding(horizontal = 8.dp, vertical = if (dockFullyTransparent) 2.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        for (r in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (c in 0 until cols) {
                    val slotIdx = r * cols + c
                    val item = slotMap[slotIdx]
                    val isHover = curHover == slotIdx

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned { coords ->
                                val rect = coords.boundsInRoot()
                                slotBounds[slotIdx] = rect
                                onSlotBoundsChanged(slotIdx, rect)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (item != null) {
                            var dragOffset by remember(item.id) { mutableStateOf(Offset.Zero) }
                            var isDraggingThis by remember(item.id) { mutableStateOf(false) }
                            var suppressTap by remember(item.id) { mutableStateOf(false) }
                            var cellCenter by remember { mutableStateOf(Offset.Zero) }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .zIndex(if (isDraggingThis) 12f else 1f)
                                    .onGloballyPositioned { cellCenter = it.boundsInRoot().center }
                                    .pointerInput(item.id) {
                                        detectTapGestures(onTap = { if (!suppressTap) onItemClick(item) })
                                    }
                                    .pointerInput(item.id, slotIdx) {
                                        val slop = viewConfiguration.touchSlop
                                        var totalDrag = 0f
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                suppressTap = true
                                                totalDrag = 0f
                                                isDraggingThis = true
                                                DeviceStatsUtils.vibrate(context, 16)
                                            },
                                            onDrag = { ch, amt ->
                                                ch.consume()
                                                dragOffset += amt
                                                totalDrag += amt.getDistance()
                                                val rootPt = cellCenter + dragOffset
                                                val inDock = myDockBounds?.contains(rootPt) == true
                                                internalHoverSlot = if (inDock) {
                                                    slotBounds.entries.minByOrNull { (_, b) ->
                                                        kotlin.math.hypot((rootPt.x - b.center.x).toDouble(), (rootPt.y - b.center.y).toDouble())
                                                    }?.key
                                                } else null
                                            },
                                            onDragEnd = {
                                                val rootPt = cellCenter + dragOffset
                                                val outOfDock = myDockBounds != null && rootPt.y < (myDockBounds!!.top - 24f)
                                                val dropSlot = internalHoverSlot
                                                val moved = totalDrag >= slop * 1.2f

                                                isDraggingThis = false
                                                dragOffset = Offset.Zero
                                                internalHoverSlot = null
                                                scope.launch { delay(90L); suppressTap = false }

                                                when {
                                                    outOfDock -> onDragDockToDesktop(item.id, rootPt)
                                                    moved && dropSlot != null && dropSlot != slotIdx -> onMoveDockSlot(item.id, dropSlot)
                                                    !moved -> onItemLongClick(item)
                                                }
                                            },
                                            onDragCancel = {
                                                isDraggingThis = false
                                                dragOffset = Offset.Zero
                                                internalHoverSlot = null
                                                scope.launch { delay(90L); suppressTap = false }
                                            }
                                        )
                                    }
                                    .graphicsLayer {
                                        translationX = dragOffset.x
                                        translationY = dragOffset.y
                                        val sc = if (isDraggingThis) 1.14f else if (isHover) 1.08f else 1f
                                        scaleX = sc
                                        scaleY = sc
                                    }
                            ) {
                                DockTileBox(
                                    item = item,
                                    btnSize = btnSize,
                                    iconInnerSize = iconInnerSize,
                                    dockAlpha = dockAlpha,
                                    isRunning = openWindowIds.contains(item.id),
                                    isHighlighted = isHover,
                                    noIconBg = noIconBg,
                                    tokens = tokens
                                )
                                if (settings.dockShowLabels) {
                                    Text(
                                        text = tokens.formatText(item.title),
                                        color = tokens.text,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else if (settings.dockShowEmptyAdd || isHover) {
                            Box(
                                modifier = Modifier
                                    .size(btnSize)
                                    .clip(RoundedCornerShape(tokens.radiusDp * 0.9f))
                                    .border(
                                        1.dp,
                                        if (isHover) tokens.accent else tokens.borderColor.copy(alpha = 0.4f),
                                        RoundedCornerShape(tokens.radiusDp * 0.9f)
                                    )
                                    .background(if (isHover) tokens.accent.copy(alpha = 0.16f) else Color.Transparent)
                                    .clickable { onEmptySlotClick(slotIdx) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("+", color = if (isHover) tokens.accent else tokens.textMuted.copy(alpha = 0.45f), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Spacer(Modifier.size(btnSize))
                        }
                    }
                }

                // Служебные кнопки справа в первой строке (Шторка приложений + Фоновые блоки + Диспетчер окон)
                if (r == 0) {
                    effectiveRunning.forEach { runItem ->
                        Box(modifier = Modifier.clickable { onItemClick(runItem) }) {
                            DockTileBox(
                                item = runItem,
                                btnSize = btnSize,
                                iconInnerSize = iconInnerSize,
                                dockAlpha = dockAlpha,
                                isRunning = true,
                                isHighlighted = false,
                                noIconBg = noIconBg,
                                tokens = tokens
                            )
                        }
                    }
                    if (settings.appDrawerDockBtn) {
                        Box(
                            modifier = Modifier
                                .size(btnSize)
                                .then(
                                    if (noIconBg) Modifier
                                    else Modifier.neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.9f, depthScale = 0.6f, surfaceColor = surfColor)
                                )
                                .combinedClickable(onClick = onOpenAppDrawer, onLongClick = onDrawerBtnLongClick)
                                .padding(if (noIconBg) 2.dp else 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            MenuItemIconBox(settings.appDrawerIcon, "drawer", "", if (noIconBg) btnSize * 0.85f else iconInnerSize, tokens, bareIcon = noIconBg)
                        }
                    }
                    if (settings.dockShowTasksBtn && openWindowIds.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(btnSize)
                                .then(
                                    if (noIconBg) Modifier
                                    else Modifier.neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.9f, depthScale = 0.6f, surfaceColor = surfColor)
                                )
                                .clickable(onClick = onTasksClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("⧉", color = tokens.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockTileBox(
    item: MenuItem,
    btnSize: Dp,
    iconInnerSize: Dp,
    dockAlpha: Float,
    isRunning: Boolean,
    isHighlighted: Boolean,
    noIconBg: Boolean,
    tokens: NeuThemeTokens
) {
    val tileSurf = tokens.surface.copy(alpha = if (dockAlpha <= 0.05f) 0f else dockAlpha)
    Box(
        modifier = Modifier
            .size(btnSize)
            .then(
                if (noIconBg && !isHighlighted) Modifier
                else if (noIconBg && isHighlighted) Modifier.border(2.dp, tokens.accent, RoundedCornerShape(tokens.radiusDp * 0.9f))
                else Modifier.neuRaised(
                    tokens,
                    cornerRadius = tokens.radiusDp * 0.9f,
                    depthScale = 0.6f,
                    surfaceColor = tileSurf,
                    customBorder = if (isHighlighted) tokens.accent else null
                )
            )
            .padding(if (noIconBg) 2.dp else 4.dp),
        contentAlignment = Alignment.Center
    ) {
        MenuItemIconBox(item.icon, item.type, item.packageName, if (noIconBg) btnSize * 0.86f else iconInnerSize, tokens, bareIcon = noIconBg)
        if (item.badge.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
                    .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                    .clip(CircleShape)
                    .background(tokens.danger)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(item.badge, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        if (isRunning) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .width(12.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(tokens.accent)
            )
        }
    }
}

@Composable
fun ToastOverlay(message: String?, tokens: NeuThemeTokens, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .neuRaised(tokens, cornerRadius = 999.dp, depthScale = 0.8f, surfaceColor = tokens.surfaceAlt)
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Text(message ?: "", color = tokens.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = tokens.fontFamily, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun WatermarkBlik(tokens: NeuThemeTokens, modifier: Modifier = Modifier) {
    Text(
        text = "БЛiК",
        color = tokens.textMuted,
        fontSize = 12.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 2.5.sp,
        fontFamily = tokens.fontFamily,
        modifier = modifier.alpha(0.35f)
    )
}
