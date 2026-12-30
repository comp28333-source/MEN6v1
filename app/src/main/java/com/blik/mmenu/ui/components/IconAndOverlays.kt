package com.blik.mmenu.ui.components

import android.graphics.BlurMaskFilter
import android.media.AudioManager
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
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
    if (itemType == "ram_boost") {
        val ctx = LocalContext.current
        var usedPct by remember { mutableIntStateOf(0) }
        var availMb by remember { mutableIntStateOf(0) }
        LaunchedEffect(Unit) {
            while (true) {
                val (av, _, pct) = withContext(Dispatchers.IO) { DeviceStatsUtils.getRamUsageSummary(ctx) }
                availMb = av
                usedPct = pct
                delay(4000L)
            }
        }
        val ringColor = when {
            usedPct >= 82 -> tokens.danger
            usedPct >= 65 -> tokens.warning
            else -> tokens.success
        }
        Box(
            modifier = if (bareIcon) Modifier.fillMaxSize() else Modifier
                .fillMaxSize()
                .neuRaised(tokens, cornerRadius = corner, depthScale = 0.65f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(size * 0.86f)) {
                val strokeW = (size.toPx() * 0.09f).coerceAtLeast(3f)
                drawArc(
                    color = tokens.textMuted.copy(alpha = 0.25f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeW)
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = (usedPct / 100f) * 360f,
                    useCenter = false,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeW, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${usedPct}%",
                    color = tokens.text,
                    fontSize = (size.value * 0.24f).coerceIn(9f, 16f).sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "⚡",
                    fontSize = (size.value * 0.16f).coerceIn(7f, 11f).sp
                )
            }
        }
        return
    }
    val isFlat = tokens.renderStyle == "flat"
    val bgBrush = if (isFlat) Brush.linearGradient(listOf(tokens.surface, tokens.surface))
    else Brush.linearGradient(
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
    var dateText by remember { mutableStateOf("--/--/--") }
    var live by remember { mutableStateOf(SystemLiveStatus()) }
    var rxSpeed by remember { mutableLongStateOf(0L) }
    var txSpeed by remember { mutableLongStateOf(0L) }

    LaunchedEffect(settings.statusBarShowSeconds, settings.statusBarDateFormat) {
        val timeFmt = SimpleDateFormat(if (settings.statusBarShowSeconds) "HH:mm:ss" else "HH:mm", Locale.getDefault())
        val safeDatePattern = when (settings.statusBarDateFormat) {
            "dd.MM.yy", "dd.MM.yyyy", "dd.MM", "MM/dd/yy", "yyyy-MM-dd", "EE, dd.MM" -> settings.statusBarDateFormat
            else -> "dd/MM/yy"
        }
        val dateFmt = SimpleDateFormat(safeDatePattern, Locale.getDefault())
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
    val fs = (settings.statusBarFontSize.coerceIn(8, 18) / tokens.uiScale)
    val iconSz = settings.statusBarIconSize.coerceIn(10, 24).dp
    val iconGap = settings.statusBarIconSpacing.coerceIn(2, 16).dp
    val surfColor = tokens.surface.copy(alpha = barAlpha)
    val barMinH = settings.statusBarHeightDp.coerceIn(22, 56).dp
    val sbFullyTransparent = settings.statusBarStyle == "transparent" || settings.statusBarOpacity <= 0

    val sbTextCol = if (settings.statusBarCustomColors) parseHexColor(settings.statusBarTextColorHex, tokens.text) else tokens.text
    val sbMutedCol = if (settings.statusBarCustomColors) sbTextCol.copy(alpha = 0.75f) else tokens.textMuted
    val sbIconCol = if (settings.statusBarCustomColors) parseHexColor(settings.statusBarIconColorHex, tokens.textMuted) else tokens.textMuted
    val sbActiveCol = if (settings.statusBarCustomColors) parseHexColor(settings.statusBarActiveColorHex, tokens.success) else tokens.success
    val sbBoltCol = if (settings.statusBarCustomColors) parseHexColor(settings.statusBarBoltColorHex, Color(0xFFFACC15)) else Color(0xFFFACC15)
    val sbSpeedCol = if (settings.statusBarCustomColors) parseHexColor(settings.statusBarSpeedColorHex, tokens.accent) else tokens.accent
    val useSharp = settings.statusBarIconStyle == "sharp"
    val useMinimal = settings.statusBarIconStyle == "minimal"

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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(iconGap)) {
            if (settings.statusBarShowClock) {
                Text(clockText, color = sbTextCol, fontSize = fs.sp, fontWeight = FontWeight.Bold, fontFamily = tokens.fontFamily)
            }
            if (settings.statusBarShowDate) {
                Text(dateText, color = sbMutedCol, fontSize = (fs - 1).coerceAtLeast(8f).sp, fontWeight = FontWeight.SemiBold, fontFamily = tokens.fontFamily)
            }
            if (settings.statusBarShowSpeed) {
                Text(
                    text = "↓${DeviceStatsUtils.formatNetSpeed(rxSpeed)} ↑${DeviceStatsUtils.formatNetSpeed(txSpeed)}",
                    color = if (live.isOnline) sbSpeedCol else sbMutedCol,
                    fontSize = (fs - 2).coerceAtLeast(8f).sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            if (settings.statusBarShowRam && live.freeRamMb > 0) {
                val ramLabel = if (live.freeRamMb >= 1024) String.format("%.1fG", live.freeRamMb / 1024.0) else "${live.freeRamMb}M"
                Text("RAM:$ramLabel", color = sbMutedCol, fontSize = (fs - 2).coerceAtLeast(8f).sp)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(iconGap)) {
            if (settings.statusBarShowTasks && openWindowCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(sbActiveCol.copy(alpha = 0.2f))
                        .border(1.dp, tokens.borderColor, RoundedCornerShape(999.dp))
                        .clickable(onClick = onTasksClick)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text("⧉$openWindowCount", color = sbActiveCol, fontSize = (fs - 1).coerceAtLeast(8f).sp, fontWeight = FontWeight.Bold)
                }
            }
            if (settings.statusBarShowRinger) {
                if (useMinimal) {
                    val lbl = when (live.ringerMode) {
                        AudioManager.RINGER_MODE_SILENT -> "🔇"
                        AudioManager.RINGER_MODE_VIBRATE -> "📳"
                        else -> "🔔"
                    }
                    Text(lbl, fontSize = (fs - 1).coerceAtLeast(8f).sp, modifier = Modifier.clickable { HardwareBridgeUtils.openSystemPanel(context, "sound") })
                } else {
                    val rIcon = when (live.ringerMode) {
                        AudioManager.RINGER_MODE_SILENT -> if (useSharp) Icons.Outlined.NotificationsOff else Icons.Rounded.NotificationsOff
                        AudioManager.RINGER_MODE_VIBRATE -> if (useSharp) Icons.Outlined.Vibration else Icons.Rounded.Vibration
                        else -> if (useSharp) Icons.Outlined.NotificationsActive else Icons.Rounded.NotificationsActive
                    }
                    Icon(
                        imageVector = rIcon,
                        contentDescription = "Режим звука",
                        tint = if (live.ringerMode == AudioManager.RINGER_MODE_NORMAL) sbIconCol else tokens.warning,
                        modifier = Modifier.size(iconSz).clickable { HardwareBridgeUtils.openSystemPanel(context, "sound") }
                    )
                }
            }
            if (settings.statusBarShowBt) {
                if (useMinimal) {
                    Text("BT", color = if (live.isBluetoothOn) sbActiveCol else sbIconCol.copy(alpha = 0.35f), fontSize = (fs - 2).coerceAtLeast(8f).sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { HardwareBridgeUtils.openSystemPanel(context, "bluetooth") })
                } else {
                    Icon(
                        imageVector = if (useSharp) Icons.Outlined.Bluetooth else Icons.Rounded.Bluetooth,
                        contentDescription = "Bluetooth",
                        tint = if (live.isBluetoothOn) sbActiveCol else sbIconCol.copy(alpha = 0.35f),
                        modifier = Modifier.size(iconSz).clickable { HardwareBridgeUtils.openSystemPanel(context, "bluetooth") }
                    )
                }
            }
            if (settings.statusBarShowWifi) {
                if (useMinimal) {
                    Text("W", color = if (live.isWifi) sbActiveCol else sbIconCol.copy(alpha = 0.35f), fontSize = (fs - 2).coerceAtLeast(8f).sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { HardwareBridgeUtils.openSystemPanel(context, "wifi") })
                } else {
                    Icon(
                        imageVector = when {
                            live.isWifi && useSharp -> Icons.Outlined.Wifi
                            live.isWifi -> Icons.Rounded.Wifi
                            useSharp -> Icons.Outlined.WifiOff
                            else -> Icons.Rounded.WifiOff
                        },
                        contentDescription = "Wi-Fi",
                        tint = if (live.isWifi) sbActiveCol else sbIconCol.copy(alpha = 0.38f),
                        modifier = Modifier.size(iconSz).clickable { HardwareBridgeUtils.openSystemPanel(context, "wifi") }
                    )
                }
            }
            if (settings.statusBarShowMobile) {
                if (useMinimal) {
                    val mTxt = if (live.isAirplane) "✈" else if (live.isCellular) "LTE" else "×"
                    Text(mTxt, color = if (live.isAirplane) tokens.warning else if (live.isCellular) sbActiveCol else sbIconCol.copy(alpha = 0.4f), fontSize = (fs - 2).coerceAtLeast(8f).sp, fontWeight = FontWeight.Bold)
                } else {
                    Icon(
                        imageVector = when {
                            live.isAirplane -> if (useSharp) Icons.Outlined.AirplanemodeActive else Icons.Rounded.AirplanemodeActive
                            live.isCellular -> if (useSharp) Icons.Outlined.SignalCellularAlt else Icons.Rounded.SignalCellularAlt
                            else -> if (useSharp) Icons.Outlined.SignalCellularNodata else Icons.Rounded.SignalCellularNodata
                        },
                        contentDescription = "Мобильная сеть",
                        tint = when {
                            live.isAirplane -> tokens.warning
                            live.isCellular -> sbActiveCol
                            else -> sbIconCol.copy(alpha = 0.4f)
                        },
                        modifier = Modifier.size(iconSz)
                    )
                }
            }
            if (settings.statusBarShowNet && !settings.statusBarShowWifi && !settings.statusBarShowMobile) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(if (live.isOnline) sbActiveCol else tokens.danger))
            }
            if (settings.statusBarShowStorage) {
                Text(storageSizeLabel, color = sbMutedCol, fontSize = (fs - 2).coerceAtLeast(8f).sp)
            }
            if (settings.statusBarShowTemp && live.batteryTempC > 0f) {
                Text("${live.batteryTempC.toInt()}°", color = sbMutedCol, fontSize = (fs - 1).coerceAtLeast(8f).sp)
            }
            if (settings.statusBarShowBattery) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (live.isCharging) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Зарядка",
                            tint = sbBoltCol,
                            modifier = Modifier.size(iconSz).alpha(boltAlpha)
                        )
                    }
                    Text(
                        text = "${live.batteryPct}%",
                        color = when {
                            live.isCharging -> sbActiveCol
                            live.batteryPct <= 15 -> tokens.danger
                            else -> sbTextCol
                        },
                        fontSize = fs.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (hasPassword) {
                Text("🔒", fontSize = (fs - 1).coerceAtLeast(8f).sp)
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
    val cols = settings.dockCols.coerceIn(3, 17)
    val rows = settings.dockRows.coerceIn(1, 2)
    val totalSlots = cols * rows

    val dockAlpha = if (settings.dockStyle == "transparent") 0f else (settings.dockOpacity.coerceIn(0, 100) / 100f)
    val dockCorner = settings.dockCornerRadiusDp.coerceIn(0, 36).dp
    val btnSize = settings.dockIconSize.coerceIn(16, 64).dp
    val iconInnerSize = (settings.dockIconSize * 0.74f).dp
    val baseBg = if (settings.dockCustomColors) parseHexColor(settings.dockBgHex, tokens.surface) else tokens.surface
    val surfColor = baseBg.copy(alpha = dockAlpha)
    val customBorderCol = if (settings.dockCustomColors) parseHexColor(settings.dockBorderHex, tokens.accent) else tokens.accent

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
    val dividerSet = remember(settings.dockDividers) { settings.dockDividers.toSet() }
    val divBaseColor = if (settings.dockDividerColorHex.matches(Regex("^#[0-9a-fA-F]{6}$"))) {
        parseHexColor(settings.dockDividerColorHex, tokens.accent)
    } else tokens.textMuted
    val divColor = divBaseColor.copy(alpha = settings.dockDividerOpacity.coerceIn(10, 100) / 100f)
    val divHeightDp = btnSize * (settings.dockDividerHeightPct.coerceIn(20, 100) / 100f)
    val divWidthDp = settings.dockDividerWidthDp.coerceIn(1, 8).dp

    val effectiveRunning = if (settings.dockShowRunning) runningExtraItems else emptyList()
    val dockFullyTransparent = settings.dockStyle == "transparent" || settings.dockOpacity <= 0
    val dockShape = RoundedCornerShape(dockCorner)

    val containerModifier = if (dockFullyTransparent) {
        Modifier
    } else {
        when (settings.dockStyle) {
            "minimal" -> Modifier
                .clip(dockShape)
                .background(surfColor)
                .then(if (settings.dockShowBorder) Modifier.border(0.75.dp, if (settings.dockCustomColors) customBorderCol.copy(alpha = 0.45f) else tokens.borderColor, dockShape) else Modifier)
            "glass", "macos" -> {
                val rim = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = if (tokens.isDark) 0.35f else 0.85f), Color.White.copy(alpha = 0.08f))
                )
                val fill = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.16f * dockAlpha), surfColor, surfColor.copy(alpha = (dockAlpha * 0.92f).coerceIn(0f, 1f)))
                )
                Modifier
                    .clip(dockShape)
                    .background(fill)
                    .then(if (settings.dockShowBorder) Modifier.border(1.dp, rim, dockShape) else Modifier)
            }
            "aero" -> {
                val fill = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = 0.36f * dockAlpha),
                    0.46f to surfColor.copy(alpha = (dockAlpha * 0.9f).coerceIn(0f, 1f)),
                    0.48f to surfColor,
                    1.0f to tokens.surfaceAlt.copy(alpha = dockAlpha)
                )
                Modifier
                    .clip(dockShape)
                    .background(fill)
                    .then(if (settings.dockShowBorder) Modifier.border(1.1.dp, Color.White.copy(alpha = 0.45f), dockShape) else Modifier)
            }
            "neon" -> {
                val neonCol = if (settings.dockCustomColors) customBorderCol else tokens.accent
                Modifier
                    .drawWithCache {
                        val rPx = dockCorner.toPx()
                        val np = android.graphics.Paint().apply {
                            isAntiAlias = true
                            color = neonCol.copy(alpha = 0.55f).toArgb()
                            maskFilter = BlurMaskFilter(11f * density, BlurMaskFilter.Blur.NORMAL)
                        }
                        onDrawBehind {
                            drawIntoCanvas { c -> c.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, rPx, rPx, np) }
                        }
                    }
                    .clip(dockShape)
                    .background(surfColor)
                    .border(1.5.dp, neonCol, dockShape)
            }
            "win11" -> {
                Modifier
                    .clip(dockShape)
                    .background(surfColor)
                    .then(if (settings.dockShowBorder) Modifier.border(1.dp, tokens.borderColor, dockShape) else Modifier)
            }
            else -> {
                Modifier.neuRaised(
                    tokens,
                    cornerRadius = dockCorner,
                    depthScale = 0.78f,
                    surfaceColor = surfColor,
                    customBorder = if (!settings.dockShowBorder) Color.Transparent else if (settings.dockCustomColors) customBorderCol else null
                )
            }
        }
    }

    val labelSp = (settings.dockLabelFontSize.coerceIn(8, 15) / tokens.uiScale).sp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = settings.dockMarginX.coerceIn(0, 48).dp,
                end = settings.dockMarginX.coerceIn(0, 48).dp,
                bottom = settings.dockPadBottomDp.coerceIn(0, 40).dp
            )
            .onGloballyPositioned { coords ->
                val r = coords.boundsInRoot()
                myDockBounds = r
                onDockBoundsChanged(r)
            }
            .then(containerModifier)
            .padding(horizontal = 8.dp, vertical = if (dockFullyTransparent) 2.dp else settings.dockPaddingY.coerceIn(2, 20).dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        for (r in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(settings.dockIconSpacing.coerceIn(0, 20).dp, Alignment.CenterHorizontally),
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
                            val hideBg = if (item.type == "drawer") settings.dockDrawerNoIconBg else settings.dockNoIconBg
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
                                    tileShapeMode = settings.dockTileShape,
                                    isRunning = openWindowIds.contains(item.id),
                                    isHighlighted = isHover,
                                    noIconBg = hideBg,
                                    tokens = tokens
                                )
                                if (settings.dockShowLabels) {
                                    Text(
                                        text = tokens.formatText(item.title),
                                        color = tokens.text,
                                        fontSize = labelSp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else if (settings.dockShowEmptyAdd || isHover) {
                            val slotShape = when (settings.dockTileShape) {
                                "circle" -> CircleShape
                                "square" -> RoundedCornerShape(4.dp)
                                else -> RoundedCornerShape(tokens.radiusDp * 0.9f)
                            }
                            Box(
                                modifier = Modifier
                                    .size(btnSize)
                                    .clip(slotShape)
                                    .border(
                                        1.dp,
                                        if (isHover) tokens.accent else tokens.borderColor.copy(alpha = 0.4f),
                                        slotShape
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
                    if (c < cols - 1 && dividerSet.contains(slotIdx)) {
                        DockDividerLine(
                            heightDp = divHeightDp,
                            widthDp = divWidthDp,
                            style = settings.dockDividerStyle,
                            color = divColor
                        )
                    }
                }

                if (r == 0) {
                    effectiveRunning.forEach { runItem ->
                        Box(modifier = Modifier.clickable { onItemClick(runItem) }) {
                            DockTileBox(
                                item = runItem,
                                btnSize = btnSize,
                                iconInnerSize = iconInnerSize,
                                dockAlpha = dockAlpha,
                                tileShapeMode = settings.dockTileShape,
                                isRunning = true,
                                isHighlighted = false,
                                noIconBg = settings.dockNoIconBg,
                                tokens = tokens
                            )
                        }
                    }
                    if (settings.dockShowTasksBtn && openWindowIds.isNotEmpty()) {
                        val tShape = when (settings.dockTileShape) {
                            "circle" -> CircleShape
                            "square" -> RoundedCornerShape(4.dp)
                            else -> RoundedCornerShape(tokens.radiusDp * 0.9f)
                        }
                        Box(
                            modifier = Modifier
                                .size(btnSize)
                                .then(
                                    if (settings.dockNoIconBg) Modifier
                                    else Modifier.neuRaised(tokens, cornerRadius = if (settings.dockTileShape == "circle") btnSize / 2 else tokens.radiusDp * 0.9f, depthScale = 0.6f, surfaceColor = surfColor)
                                )
                                .clip(tShape)
                                .clickable(onClick = onTasksClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("⧉", color = tokens.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        if (settings.dockStyle == "win11" && !dockFullyTransparent) {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(if (settings.dockCustomColors) customBorderCol else tokens.accent)
            )
        }
    }
}

@Composable
private fun DockDividerLine(
    heightDp: Dp,
    widthDp: Dp,
    style: String,
    color: Color
) {
    when (style) {
        "gradient" -> {
            Box(
                modifier = Modifier
                    .width(widthDp)
                    .height(heightDp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, color, Color.Transparent)))
            )
        }
        "glow" -> {
            Box(
                modifier = Modifier
                    .width(widthDp)
                    .height(heightDp)
                    .drawWithCache {
                        val gp = android.graphics.Paint().apply {
                            isAntiAlias = true
                            this.color = color.toArgb()
                            maskFilter = BlurMaskFilter(5f * density, BlurMaskFilter.Blur.NORMAL)
                        }
                        onDrawBehind {
                            drawIntoCanvas { cv ->
                                cv.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, size.width / 2f, size.width / 2f, gp)
                            }
                        }
                    }
                    .clip(CircleShape)
                    .background(color)
            )
        }
        "dashed", "dotted" -> {
            Canvas(modifier = Modifier.width(widthDp).height(heightDp)) {
                val sw = size.width.coerceAtLeast(1f)
                val dashOn = if (style == "dotted") sw * 1.1f else sw * 3.2f
                val dashOff = if (style == "dotted") sw * 2.2f else sw * 2.6f
                drawLine(
                    color = color,
                    start = Offset(size.width / 2f, 0f),
                    end = Offset(size.width / 2f, size.height),
                    strokeWidth = sw,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff), 0f)
                )
            }
        }
        else -> {
            Box(
                modifier = Modifier
                    .width(widthDp)
                    .height(heightDp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun DockTileBox(
    item: MenuItem,
    btnSize: Dp,
    iconInnerSize: Dp,
    dockAlpha: Float,
    tileShapeMode: String,
    isRunning: Boolean,
    isHighlighted: Boolean,
    noIconBg: Boolean,
    tokens: NeuThemeTokens
) {
    val tileSurf = tokens.surface.copy(alpha = if (dockAlpha <= 0.05f) 0f else dockAlpha)
    val cornerDp = when (tileShapeMode) {
        "circle" -> btnSize / 2
        "square" -> 4.dp
        else -> tokens.radiusDp * 0.9f
    }
    val shape = RoundedCornerShape(cornerDp)

    Box(
        modifier = Modifier
            .size(btnSize)
            .then(
                if (noIconBg && !isHighlighted) Modifier
                else if (noIconBg && isHighlighted) Modifier.border(2.dp, tokens.accent, shape)
                else Modifier.neuRaised(
                    tokens,
                    cornerRadius = cornerDp,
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
