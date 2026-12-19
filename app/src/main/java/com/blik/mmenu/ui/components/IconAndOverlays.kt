package com.blik.mmenu.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blik.mmenu.model.AppPresets
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.neuInset
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.ui.theme.parseHexColor
import com.blik.mmenu.util.AppLauncherUtils
import com.blik.mmenu.util.DeviceStatsUtils
import com.blik.mmenu.util.ImageAndFileUtils
import kotlinx.coroutines.delay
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

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        when {
            trimmed.startsWith("data:image/") -> {
                val bmp = remember(trimmed) { ImageAndFileUtils.decodeBase64ToImageBitmap(trimmed) }
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(corner))
                    )
                } else {
                    DefaultTileIcon(itemType == "category", size, corner, tokens)
                }
            }
            trimmed.startsWith("vec:") || trimmed.startsWith("<svg", ignoreCase = true) -> {
                val svgPair = remember(trimmed, tokens.accent) { resolveSvgInfo(trimmed, tokens.accent) }
                if (svgPair != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .neuRaised(tokens, cornerRadius = corner, depthScale = 0.6f),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = svgPair.first,
                            contentDescription = null,
                            tint = svgPair.second,
                            modifier = Modifier.size(size * 0.56f)
                        )
                    }
                } else {
                    DefaultTileIcon(itemType == "category", size, corner, tokens)
                }
            }
            trimmed.isNotEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .neuRaised(tokens, cornerRadius = corner, depthScale = 0.6f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = trimmed,
                        fontSize = (size.value * 0.52f).sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
            itemType == "app" && packageName.isNotBlank() -> {
                val appBmp = remember(packageName) {
                    AppLauncherUtils.getAppIconBitmap(context, packageName)
                }
                if (appBmp != null) {
                    Image(
                        bitmap = appBmp,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(corner))
                    )
                } else {
                    DefaultTileIcon(false, size, corner, tokens)
                }
            }
            else -> {
                DefaultTileIcon(itemType == "category", size, corner, tokens)
            }
        }
    }
}

@Composable
private fun DefaultTileIcon(isCategory: Boolean, size: Dp, corner: Dp, tokens: NeuThemeTokens) {
    val bgBrush = Brush.linearGradient(
        colors = listOf(
            tokens.surfaceAlt.copy(alpha = 0.95f),
            tokens.surface
        ),
        start = Offset.Zero,
        end = Offset(100f, 100f)
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .neuRaised(tokens, cornerRadius = corner, depthScale = 0.65f)
            .background(bgBrush, RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isCategory) Icons.Rounded.Folder else Icons.Rounded.GridView,
            contentDescription = null,
            tint = tokens.accent,
            modifier = Modifier.size(size * 0.54f)
        )
    }
}

@Composable
fun NeuCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    tokens: NeuThemeTokens,
    tint: Color = tokens.text,
    badgeDotColor: Color? = null,
    size: Dp = 38.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .neuRaised(tokens, cornerRadius = size / 2, depthScale = 0.75f)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size * 0.48f)
        )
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .neuRaised(tokens, cornerRadius = 999.dp, depthScale = 0.65f)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isOnline) tokens.success else tokens.danger)
            )
            Text(
                text = clockText,
                color = tokens.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = tokens.fontFamily
            )
            Text(
                text = dateText,
                color = tokens.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = tokens.fontFamily
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (openWindowCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(tokens.accent.copy(alpha = 0.2f))
                        .border(1.dp, tokens.borderColor, RoundedCornerShape(999.dp))
                        .clickable(onClick = onTasksClick)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "⧉ $openWindowCount",
                        color = tokens.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                text = "⚡$batteryPct%",
                color = if (batteryPct <= 15) tokens.danger else tokens.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = storageSizeLabel,
                color = tokens.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (hasPassword) {
                Text(text = "🔒", fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun OsDockBar(
    pinnedItems: List<MenuItem>,
    runningExtraItems: List<MenuItem>,
    openWindowIds: Set<String>,
    tokens: NeuThemeTokens,
    onItemClick: (MenuItem) -> Unit,
    onItemLongClick: (MenuItem) -> Unit,
    onTasksClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (pinnedItems.isEmpty() && runningExtraItems.isEmpty()) return

    Row(
        modifier = modifier
            .neuRaised(tokens, cornerRadius = tokens.radiusDp * 1.35f, depthScale = 0.8f)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        pinnedItems.forEach { item ->
            DockTileButton(
                item = item,
                isRunning = openWindowIds.contains(item.id),
                tokens = tokens,
                onClick = { onItemClick(item) }
            )
        }
        if (pinnedItems.isNotEmpty() && runningExtraItems.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(28.dp)
                    .background(tokens.borderColor)
            )
        }
        runningExtraItems.forEach { item ->
            DockTileButton(
                item = item,
                isRunning = true,
                tokens = tokens,
                onClick = { onItemClick(item) }
            )
        }
        if (openWindowIds.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.9f, depthScale = 0.65f)
                    .clickable(onClick = onTasksClick),
                contentAlignment = Alignment.Center
            ) {
                Text("⧉", color = tokens.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DockTileButton(
    item: MenuItem,
    isRunning: Boolean,
    tokens: NeuThemeTokens,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .neuRaised(tokens, cornerRadius = tokens.radiusDp * 0.9f, depthScale = 0.65f)
            .clickable(onClick = onClick)
            .padding(5.dp),
        contentAlignment = Alignment.Center
    ) {
        MenuItemIconBox(
            iconRaw = item.icon,
            itemType = item.type,
            packageName = item.packageName,
            size = 34.dp,
            tokens = tokens
        )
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
            Text(
                text = message ?: "",
                color = tokens.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = tokens.fontFamily,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun WatermarkBlik(tokens: NeuThemeTokens, modifier: Modifier = Modifier) {
    Text(
        text = "БЛiК",
        color = tokens.textMuted,
        fontSize = 14.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 2.5.sp,
        fontFamily = tokens.fontFamily,
        modifier = modifier.alpha(0.42f)
    )
}
