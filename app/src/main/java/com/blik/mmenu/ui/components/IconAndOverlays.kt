package com.blik.mmenu.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blik.mmenu.model.AppPresets
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.ui.theme.parseHexColor
import com.blik.mmenu.util.AppLauncherUtils
import com.blik.mmenu.util.DeviceStatsUtils
import com.blik.mmenu.util.ImageAndFileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
        val matchedEntry = AppPresets.SVG_CATALOG.firstOrNull { (_, paths) ->
            trimmed.contains(paths.take(24))
        }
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
    modifier: Modifier = Modifier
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
                    DefaultTileIcon(itemType, size, corner, tokens)
                }
            }
            trimmed.startsWith("vec:") || trimmed.startsWith("<svg", ignoreCase = true) -> {
                val svgPair = remember(trimmed, tokens.accent) { resolveSvgInfo(trimmed, tokens.accent) }
                if (svgPair != null) {
                    Box(
                        modifier = Modifier.fillMaxSize().neuRaised(tokens, cornerRadius = corner, depthScale = 0.6f),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(svgPair.first, null, tint = svgPair.second, modifier = Modifier.size(size * 0.56f))
                    }
                } else {
                    DefaultTileIcon(itemType, size, corner, tokens)
                }
            }
            trimmed.isNotEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize().neuRaised(tokens, cornerRadius = corner, depthScale = 0.6f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(trimmed, fontSize = (size.value * 0.52f).sp, textAlign = TextAlign.Center, maxLines = 1)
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
                    DefaultTileIcon(itemType, size, corner, tokens)
                }
            }
            else -> DefaultTileIcon(itemType, size, corner, tokens)
        }
    }
}

@Composable
private fun DefaultTileIcon(itemType: String, size: Dp, corner: Dp, tokens: NeuThemeTokens) {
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
        modifier = Modifier
            .fillMaxSize()
            .neuRaised(tokens, cornerRadius = corner, depthScale = 0.65f)
            .background(bgBrush, RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center
    ) {
        Icon(vec, null, tint = tokens.accent, modifier = Modifier.size(size * 0.54f))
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
    var batteryPct by remember { mutableIntStateOf(100) }
    var isOnline by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("dd.MM", Locale.getDefault())
        while (true) {
            val now = Date()
            clockText = timeFmt.format(now)
            dateText = dateFmt.format(now)
            batteryPct = DeviceStatsUtils.getBatteryPercent(context)
            isOnline = DeviceStatsUtils.isOnline(context)
            delay(10_000L)
        }
    }

    val barAlpha = if (settings.statusBarStyle == "transparent") 0f else (settings.statusBarOpacity.coerceIn(0, 100) / 100f)
    val corner = if (settings.statusBarStyle == "bar") tokens.radiusDp * 0.7f else 999.dp
    val fs = settings.statusBarFontSize.coerceIn(10, 16)
    val surfColor = tokens.surface.copy(alpha = barAlpha)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .neuRaised(tokens, cornerRadius = corner, depthScale = 0.6f, surfaceColor = surfColor)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (settings.statusBarShowNet) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isOnline) tokens.success else tokens.danger)
                )
            }
            if (settings.statusBarShowClock) {
                Text(clockText, color = tokens.text, fontSize = fs.sp, fontWeight = FontWeight.Bold, fontFamily = tokens.fontFamily)
            }
            if (settings.statusBarShowDate) {
                Text(dateText, color = tokens.textMuted, fontSize = (fs - 1).sp, fontWeight = FontWeight.SemiBold, fontFamily = tokens.fontFamily)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (settings.statusBarShowTasks && openWindowCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(tokens.accent.copy(alpha = 0.2f))
                        .border(1.dp, tokens.borderColor, RoundedCornerShape(999.dp))
                        .clickable(onClick = onTasksClick)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("⧉ $openWindowCount", color = tokens.accent, fontSize = (fs - 1).sp, fontWeight = FontWeight.Bold)
                }
            }
            if (settings.statusBarShowBattery) {
                Text("⚡$batteryPct%", color = if (batteryPct <= 15) tokens.danger else tokens.textMuted, fontSize = (fs - 1).sp, fontWeight = FontWeight.SemiBold)
            }
            if (settings.statusBarShowStorage) {
                Text(storageSizeLabel, color = tokens.textMuted, fontSize = (fs - 1).sp, fontWeight = FontWeight.SemiBold)
            }
            if (hasPassword) {
                Text("🔒", fontSize = (fs - 1).sp)
            }
        }
    }
}

@Composable
fun OsDockBar(
    settings: MenuSettings,
    pinnedItems: List<MenuItem>,
    runningExtraItems: List<MenuItem>,
    openWindowIds: Set<String>,
    tokens: NeuThemeTokens,
    onItemClick: (MenuItem) -> Unit,
    onItemLongClick: (MenuItem) -> Unit,
    onOpenAppDrawer: () -> Unit,
    onTasksClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val showExtra = settings.dockShowRunning
    val effectiveRunning = if (showExtra) runningExtraItems else emptyList()
    val hasContent = pinnedItems.isNotEmpty() || effectiveRunning.isNotEmpty() ||
        settings.appDrawerDockBtn || (settings.dockShowTasksBtn && openWindowIds.isNotEmpty())
    if (!hasContent) return

    val dockAlpha = if (settings.dockStyle == "transparent") 0f else (settings.dockOpacity.coerceIn(0, 100) / 100f)
    val dockCorner = if (settings.dockStyle == "bar") tokens.radiusDp * 0.85f else tokens.radiusDp * 1.4f
    val btnSize = settings.dockIconSize.coerceIn(32, 64).dp
    val iconInnerSize = (settings.dockIconSize * 0.74f).dp
    val surfColor = tokens.surface.copy(alpha = dockAlpha)

    Row(
        modifier = modifier
            .neuRaised(tokens, cornerRadius = dockCorner, depthScale = 0.78f, surfaceColor = surfColor)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        pinnedItems.forEach { item ->
            DockTileButton(
                item = item,
                btnSize = btnSize,
                iconInnerSize = iconInnerSize,
                dockAlpha = dockAlpha,
                isRunning = openWindowIds.contains(item.id),
                tokens = tokens,
                onClick = { onItemClick(item) },
                onLongClick = { onItemLongClick(item) }
            )
        }
        if (pinnedItems.isNotEmpty() && effectiveRunning.isNotEmpty()) {
            Box(modifier = Modifier.width(1.dp).height(btnSize * 0.6f).background(tokens.borderColor))
        }
        effectiveRunning.forEach { item ->
            DockTileButton(
                item = item,
                btnSize = btnSize,
                iconInnerSize = iconInnerSize,
                dockAlpha = dockAlpha,
                isRunning = true,
                tokens = tokens,
                onClick = { onItemClick(item) },
                onLongClick = { onItemLongClick(item) }
            )
        }
        if (settings.appDrawerDockBtn) {
            Box(
                modifier = Modifier
                    .size(btnSize)
                    .neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.9f, depthScale = 0.6f, surfaceColor = surfColor)
                    .clickable(onClick = onOpenAppDrawer)
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                MenuItemIconBox(
                    iconRaw = settings.appDrawerIcon,
                    itemType = "drawer",
                    packageName = "",
                    size = iconInnerSize,
                    tokens = tokens
                )
            }
        }
        if (settings.dockShowTasksBtn && openWindowIds.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(btnSize)
                    .neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.9f, depthScale = 0.6f, surfaceColor = surfColor)
                    .clickable(onClick = onTasksClick),
                contentAlignment = Alignment.Center
            ) {
                Text("⧉", color = tokens.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockTileButton(
    item: MenuItem,
    btnSize: Dp,
    iconInnerSize: Dp,
    dockAlpha: Float,
    isRunning: Boolean,
    tokens: NeuThemeTokens,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val tileSurf = tokens.surface.copy(alpha = if (dockAlpha <= 0.05f) 0f else dockAlpha)
    Box(
        modifier = Modifier
            .size(btnSize)
            .neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.9f, depthScale = 0.6f, surfaceColor = tileSurf)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        MenuItemIconBox(item.icon, item.type, item.packageName, iconInnerSize, tokens)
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
        fontSize = 13.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 2.5.sp,
        fontFamily = tokens.fontFamily,
        modifier = modifier.alpha(0.38f)
    )
}
