package com.blik.mmenu.ui.theme

import android.annotation.SuppressLint
import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.net.Uri
import android.view.TextureView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import java.io.File
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.blik.mmenu.model.AppPresets
import com.blik.mmenu.model.ThemePalette
import com.blik.mmenu.model.CustomThemePack
import com.blik.mmenu.model.EffectiveSettings
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.util.ImageAndFileUtils
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Immutable
data class NeuThemeTokens(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val inputBg: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val accentContrast: Color,
    val danger: Color,
    val success: Color,
    val warning: Color,
    val borderColor: Color,
    val lightShadow: Color,
    val darkShadow: Color,
    val neonColor: Color?,
    val neonGlowAlpha: Float,
    val neonOuterAlpha: Float,
    val neonBlurMultiplier: Float,
    val radiusDp: Dp,
    val shadowDepthDp: Dp,
    val fontFamily: FontFamily,
    val cssFontFamily: String,
    val fontSizeSp: Float,
    val desktopFontSp: Float,
    val uiScale: Float,
    val letterSpacingSp: Float,
    val uppercase: Boolean,
    val textShadow: Shadow?,
    val renderStyle: String,
    val bgHex: String,
    val surfaceCss: String,
    val surfaceAltCss: String,
    val inputBgHex: String,
    val textHex: String,
    val textMutedHex: String,
    val accentHex: String,
    val accentContrastHex: String,
    val neonShadowCss: String,
    val neonInsetCss: String,
    val neonBorderCss: String,
    val neonColorCss: String,
    val lightShadowCss: String,
    val darkShadowCss: String,
    val radiusPx: Int,
    val shadowDepthPx: Int
) {
    fun formatText(raw: String): String = if (uppercase) raw.uppercase() else raw

    fun toCssVariablesMap(): Map<String, String> = mapOf(
        "--bg" to bgHex,
        "--surface" to surfaceCss,
        "--surface-alt" to surfaceAltCss,
        "--input-bg" to inputBgHex,
        "--text" to textHex,
        "--text-muted" to textMutedHex,
        "--border-subtle" to neonBorderCss,
        "--shadow-light" to lightShadowCss,
        "--shadow-dark" to darkShadowCss,
        "--neon-shadow" to neonShadowCss,
        "--neon-inset-shadow" to neonInsetCss,
        "--neon-border" to neonBorderCss,
        "--neon-color" to neonColorCss,
        "--accent" to accentHex,
        "--accent-contrast" to accentContrastHex,
        "--radius" to "${radiusPx}px",
        "--shadow-depth" to "${shadowDepthPx}px",
        "--shadow-blur" to "${max(2f, shadowDepthPx * 2.4f)}px",
        "--font-family" to cssFontFamily,
        "--font-size" to "${fontSizeSp.roundToInt()}px",
        "--letter-spacing" to "${letterSpacingSp}px",
        "--text-transform" to if (uppercase) "uppercase" else "none",
        "--text-shadow" to if (textShadow != null) "1px 1px 2px rgba(0,0,0,0.65)" else "none"
    )
}

val LocalNeuTokens = staticCompositionLocalOf<NeuThemeTokens> {
    error("LocalNeuTokens not provided")
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF007AFF)): Color {
    return runCatching {
        val clean = hex.trim().removePrefix("#")
        val value = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000L or value)
            8 -> Color(value)
            else -> fallback
        }
    }.getOrDefault(fallback)
}

private fun hexToRgb(hex: String): Triple<Int, Int, Int> {
    val clean = hex.trim().removePrefix("#").padEnd(6, '0')
    val r = clean.substring(0, 2).toIntOrNull(16) ?: 0
    val g = clean.substring(2, 4).toIntOrNull(16) ?: 0
    val b = clean.substring(4, 6).toIntOrNull(16) ?: 0
    return Triple(r, g, b)
}

fun hslToRgb(h: Int, s: Int, l: Int): Triple<Int, Int, Int> {
    val hue = ((h % 360) + 360) % 360
    val sat = s / 100f
    val lig = l / 100f
    val c = (1f - abs(2f * lig - 1f)) * sat
    val x = c * (1f - abs(((hue / 60f) % 2f) - 1f))
    val m = lig - c / 2f
    val (r1, g1, b1) = when {
        hue < 60 -> Triple(c, x, 0f)
        hue < 120 -> Triple(x, c, 0f)
        hue < 180 -> Triple(0f, c, x)
        hue < 240 -> Triple(0f, x, c)
        hue < 300 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Triple(
        ((r1 + m) * 255f).roundToInt().coerceIn(0, 255),
        ((g1 + m) * 255f).roundToInt().coerceIn(0, 255),
        ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
    )
}

fun resolveThemeTokens(eff: EffectiveSettings, customPack: CustomThemePack? = null): NeuThemeTokens {
    val base = eff.base
    val basePalette = AppPresets.THEMES[eff.theme] ?: AppPresets.THEMES["dark"]!!
    val palette = if (customPack != null) {
        ThemePalette(
            key = customPack.id,
            name = customPack.name,
            isDark = customPack.isDark,
            bgHex = customPack.bgHex,
            surfaceHex = customPack.surfaceHex,
            surfaceAltHex = customPack.surfaceAltHex,
            inputBgHex = customPack.inputBgHex,
            textHex = customPack.textHex,
            textMutedHex = customPack.textMutedHex,
            borderColor = parseHexColor(customPack.borderHex, basePalette.borderColor),
            lightShadowColor = parseHexColor(customPack.lightShadowHex, basePalette.lightShadowColor),
            lightAlpha = if (customPack.isDark) 0.10f else 0.90f,
            darkShadowColor = parseHexColor(customPack.darkShadowHex, basePalette.darkShadowColor),
            darkAlpha = if (customPack.isDark) 0.65f else 0.72f,
            defaultAccent = customPack.accentHex,
            renderStyle = customPack.renderStyle
        )
    } else basePalette
    val useCustom = base.customThemeColors
    val bgHexFinal = if (useCustom) base.customBgColor else palette.bgHex
    val surfHexFinal = if (useCustom) base.customSurfaceColor else palette.surfaceHex
    val surfAltHexFinal = if (useCustom) base.customSurfaceAltColor else palette.surfaceAltHex
    val textHexFinal = if (useCustom) base.customTextColor else palette.textHex
    val mutedHexFinal = if (useCustom) base.customTextMutedColor else palette.textMutedHex

    val bg = parseHexColor(bgHexFinal, parseHexColor(palette.bgHex))
    val baseSurface = parseHexColor(surfHexFinal, parseHexColor(palette.surfaceHex))
    val baseSurfaceAlt = parseHexColor(surfAltHexFinal, parseHexColor(palette.surfaceAltHex))
    val inputBg = parseHexColor(palette.inputBgHex)
    val text = parseHexColor(textHexFinal, parseHexColor(palette.textHex))
    val textMuted = parseHexColor(mutedHexFinal, parseHexColor(palette.textMutedHex))
    val accent = parseHexColor(eff.accent, Color(0xFF007AFF))

    val (ar, ag, ab) = hexToRgb(eff.accent)
    val luma = (ar * 299 + ag * 587 + ab * 114) / 1000
    val accentContrast = if (luma >= 155) Color(0xFF111827) else Color.White
    val accentContrastHex = if (luma >= 155) "#111827" else "#FFFFFF"

    val rawGlass = base.glassOpacity.coerceIn(0, 100)
    val glassPct = if (rawGlass == 100 && palette.renderStyle == "liquid") 58
        else if (rawGlass == 100 && palette.renderStyle == "aero") 74
        else rawGlass
    val glassAlpha = glassPct / 100f
    val surface = if (glassPct < 100) baseSurface.copy(alpha = glassAlpha) else baseSurface
    val surfaceAlt = if (glassPct < 100) baseSurfaceAlt.copy(alpha = glassAlpha) else baseSurfaceAlt

    val (sr, sg, sb) = hexToRgb(palette.surfaceHex)
    val (sar, sag, sab) = hexToRgb(palette.surfaceAltHex)
    val surfaceCss = if (glassPct < 100) "rgba($sr,$sg,$sb,$glassAlpha)" else palette.surfaceHex
    val surfaceAltCss = if (glassPct < 100) "rgba($sar,$sag,$sab,$glassAlpha)" else palette.surfaceAltHex

    val intensity = (base.shadowIntensity.coerceIn(0, 150)) / 100f
    val lightA = min(1f, palette.lightAlpha * intensity)
    val darkA = min(1f, palette.darkAlpha * intensity)
    val lightShadow = palette.lightShadowColor.copy(alpha = lightA)
    val darkShadow = palette.darkShadowColor.copy(alpha = darkA)

    val (lr, lg, lb) = if (palette.isDark && eff.theme == "ocean") Triple(110, 185, 255)
    else if (palette.isDark && eff.theme == "emerald") Triple(110, 235, 180)
    else if (palette.isDark && eff.theme == "amethyst") Triple(195, 155, 255)
    else Triple(255, 255, 255)
    val (dr, dg, db) = hexToRgb(if (palette.isDark) "#000000" else "#A6B3C6")

    val neonPreset = AppPresets.NEON_PRESETS.find { it.key == base.neonPreset }
    val isFlatStyle = palette.renderStyle == "flat"
    val neonRgb: Triple<Int, Int, Int>? = if (isFlatStyle) null else when (base.neonPreset) {
        "none" -> null
        "blue", "yellow", "red", "green" -> {
            if (!palette.isDark && base.neonPreset == "yellow") Triple(235, 175, 0)
            else neonPreset?.rgb
        }
        else -> hslToRgb(base.neonHue, 100, if (palette.isDark) 55 else 46)
    }

    val neonStr = base.neonStrength.coerceIn(20, 160) / 100f
    var neonColor: Color? = null
    var neonGlowAlpha = 0f
    var neonOuterAlpha = 0f
    var borderColor = palette.borderColor
    var neonShadowCss = "0 0 0 transparent"
    var neonInsetCss = "inset 0 0 0 transparent"
    var neonBorderCss = if (palette.isDark) "rgba(255,255,255,0.06)" else "rgba(255,255,255,0.65)"
    var neonColorCss = "transparent"

    if (neonRgb != null) {
        val (nr, ng, nb) = neonRgb
        neonColor = Color(nr, ng, nb)
        neonGlowAlpha = min(0.95f, (if (palette.isDark) 0.62f else 0.68f) * neonStr)
        neonOuterAlpha = min(0.85f, (if (palette.isDark) 0.34f else 0.36f) * neonStr)
        val borderAlpha = min(0.92f, (if (palette.isDark) 0.52f else 0.62f) * neonStr)
        borderColor = neonColor.copy(alpha = borderAlpha)
        val b1 = max(3, (10f * neonStr).roundToInt())
        val b2 = max(6, (24f * neonStr).roundToInt())
        val bIn = max(3, (9f * neonStr).roundToInt())
        val aIn = min(0.8f, (if (palette.isDark) 0.38f else 0.42f) * neonStr)
        neonShadowCss = "0 0 ${b1}px rgba($nr,$ng,$nb,$neonGlowAlpha), 0 0 ${b2}px rgba($nr,$ng,$nb,$neonOuterAlpha)"
        neonInsetCss = "inset 0 0 ${bIn}px rgba($nr,$ng,$nb,$aIn)"
        neonBorderCss = "rgba($nr,$ng,$nb,$borderAlpha)"
        neonColorCss = "rgb($nr,$ng,$nb)"
    }

    val (composeFont, cssFont) = when {
        base.fontFamily.contains("serif", ignoreCase = true) && !base.fontFamily.contains("sans", ignoreCase = true) ->
            FontFamily.Serif to "Georgia, 'Times New Roman', serif"
        base.fontFamily.contains("mono", ignoreCase = true) ->
            FontFamily.Monospace to "ui-monospace, Consolas, monospace"
        base.fontFamily.contains("roboto", ignoreCase = true) ->
            FontFamily.SansSerif to "Roboto, Arial, sans-serif"
        else ->
            FontFamily.Default to "'Segoe UI', Roboto, system-ui, sans-serif"
    }

    val tShadow = if (base.textShadow && !isFlatStyle) {
        Shadow(
            color = if (palette.isDark) Color.Black.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.18f),
            offset = Offset(1.5f, 1.5f),
            blurRadius = 3f
        )
    } else null

    return NeuThemeTokens(
        isDark = palette.isDark,
        bg = bg,
        surface = surface,
        surfaceAlt = surfaceAlt,
        inputBg = inputBg,
        text = text,
        textMuted = textMuted,
        accent = accent,
        accentContrast = accentContrast,
        danger = Color(0xFFEF4444),
        success = Color(0xFF7BD88F),
        warning = Color(0xFFF59E0B),
        borderColor = borderColor,
        lightShadow = lightShadow,
        darkShadow = darkShadow,
        neonColor = neonColor,
        neonGlowAlpha = neonGlowAlpha,
        neonOuterAlpha = neonOuterAlpha,
        neonBlurMultiplier = neonStr,
        radiusDp = base.radius.dp,
        shadowDepthDp = if (isFlatStyle) 0.dp else base.shadowDepth.dp,
        fontFamily = composeFont,
        cssFontFamily = cssFont,
        fontSizeSp = base.fontSize.toFloat(),
        desktopFontSp = base.desktopFontSize.coerceIn(8, 22).toFloat(),
        uiScale = base.uiFontScale.coerceIn(75, 150) / 100f,
        letterSpacingSp = base.letterSpacing,
        uppercase = base.uppercase,
        textShadow = tShadow,
        renderStyle = palette.renderStyle,
        bgHex = palette.bgHex,
        surfaceCss = surfaceCss,
        surfaceAltCss = surfaceAltCss,
        inputBgHex = palette.inputBgHex,
        textHex = palette.textHex,
        textMutedHex = palette.textMutedHex,
        accentHex = eff.accent,
        accentContrastHex = accentContrastHex,
        neonShadowCss = neonShadowCss,
        neonInsetCss = neonInsetCss,
        neonBorderCss = neonBorderCss,
        neonColorCss = neonColorCss,
        lightShadowCss = "rgba($lr,$lg,$lb,$lightA)",
        darkShadowCss = "rgba($dr,$dg,$db,$darkA)",
        radiusPx = base.radius,
        shadowDepthPx = if (isFlatStyle) 0 else base.shadowDepth
    )
}

fun Modifier.neuRaised(
    tokens: NeuThemeTokens,
    cornerRadius: Dp = tokens.radiusDp,
    depthScale: Float = 1f,
    surfaceColor: Color = tokens.surface,
    customBorder: Color? = null
): Modifier {
    val style = tokens.renderStyle
    val shape = RoundedCornerShape(cornerRadius)
    val surfAlpha = surfaceColor.alpha.coerceIn(0f, 1f)

    val fillModifier = when {
        surfAlpha <= 0.02f -> Modifier.background(surfaceColor)
        style == "aero" -> Modifier.background(
            Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = (0.36f * surfAlpha).coerceIn(0f, 0.45f)),
                0.46f to surfaceColor.copy(alpha = (surfAlpha * 0.92f).coerceIn(0f, 1f)),
                0.48f to surfaceColor,
                1.0f to tokens.surfaceAlt.copy(alpha = surfAlpha)
            )
        )
        style == "3d" -> Modifier.background(
            Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = if (tokens.isDark) 0.14f * surfAlpha else 0.75f * surfAlpha),
                0.18f to surfaceColor,
                0.85f to surfaceColor,
                1.0f to Color.Black.copy(alpha = if (tokens.isDark) 0.35f * surfAlpha else 0.14f * surfAlpha)
            )
        )
        style == "liquid" -> Modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.22f * surfAlpha),
                    surfaceColor,
                    tokens.accent.copy(alpha = 0.10f * surfAlpha)
                )
            )
        )
        else -> Modifier.background(surfaceColor)
    }

    val borderModifier = when {
        customBorder != null -> Modifier.border(1.5.dp, customBorder, shape)
        surfAlpha <= 0.02f && tokens.neonColor == null -> Modifier
        style == "brutal" -> Modifier.border(2.dp, Color(0xFF111111), shape)
        style == "liquid" -> Modifier.border(
            1.2.dp,
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.68f),
                    tokens.accent.copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.18f)
                )
            ),
            shape
        )
        style == "aero" -> Modifier.border(
            1.1.dp,
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (tokens.isDark) 0.55f else 0.92f),
                    tokens.borderColor
                )
            ),
            shape
        )
        style == "synth" -> Modifier.border(
            1.2.dp,
            Brush.linearGradient(colors = listOf(Color(0xFFFF2E93), Color(0xFF00F0FF))),
            shape
        )
        style == "3d" -> Modifier.border(
            1.2.dp,
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (tokens.isDark) 0.32f else 0.95f),
                    Color.Black.copy(alpha = if (tokens.isDark) 0.55f else 0.25f)
                )
            ),
            shape
        )
        style == "flat" -> Modifier
        else -> Modifier.border(1.dp, tokens.borderColor, shape)
    }

    return this
        .drawWithCache {
            val radiusPx = cornerRadius.toPx()
            val depthPx = tokens.shadowDepthDp.toPx() * depthScale
            val blurPx = max(2f, depthPx * 2.1f)

            val brutalPaint = if (style == "brutal" && surfAlpha > 0.05f) {
                android.graphics.Paint().apply { isAntiAlias = true; color = Color(0xFF111111).toArgb() }
            } else null
            val brutalOff = max(3f, depthPx * 0.85f)

            val lightPaint = if (style == "neu" && depthPx > 0.5f && surfAlpha > 0.05f && tokens.lightShadow.alpha > 0.01f) {
                android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = tokens.lightShadow.copy(alpha = tokens.lightShadow.alpha * surfAlpha).toArgb()
                    maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                }
            } else null

            val darkPaint = if (style != "brutal" && depthPx > 0.5f && surfAlpha > 0.05f && tokens.darkShadow.alpha > 0.01f) {
                android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = tokens.darkShadow.copy(alpha = tokens.darkShadow.alpha * surfAlpha).toArgb()
                    maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                }
            } else null

            val neonPaint = if (style != "flat" && tokens.neonColor != null && tokens.neonGlowAlpha > 0.01f) {
                val glowBlur = max(4f, 12f * density * tokens.neonBlurMultiplier)
                android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = tokens.neonColor.copy(alpha = tokens.neonGlowAlpha * 0.7f).toArgb()
                    maskFilter = BlurMaskFilter(glowBlur, BlurMaskFilter.Blur.NORMAL)
                }
            } else null

            val darkOffX = if (style == "neu") depthPx * 0.82f else 0f
            val darkOffY = depthPx * (if (style == "3d") 1.05f else 0.85f)
            val lightOff = -depthPx * 0.72f

            onDrawBehind {
                drawIntoCanvas { canvas ->
                    val nc = canvas.nativeCanvas
                    if (brutalPaint != null) {
                        nc.drawRoundRect(brutalOff, brutalOff, size.width + brutalOff, size.height + brutalOff, radiusPx, radiusPx, brutalPaint)
                    } else {
                        if (lightPaint != null) {
                            nc.drawRoundRect(lightOff, lightOff, size.width + lightOff, size.height + lightOff, radiusPx, radiusPx, lightPaint)
                        }
                        if (darkPaint != null) {
                            nc.drawRoundRect(darkOffX, darkOffY, size.width + darkOffX, size.height + darkOffY, radiusPx, radiusPx, darkPaint)
                        }
                    }
                    if (neonPaint != null) {
                        nc.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, neonPaint)
                    }
                }
            }
        }
        .clip(shape)
        .then(fillModifier)
        .then(borderModifier)
}

fun Modifier.neuInset(
    tokens: NeuThemeTokens,
    cornerRadius: Dp = tokens.radiusDp * 0.85f
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    if (tokens.renderStyle == "flat") {
        return this
            .clip(shape)
            .background(tokens.inputBg)
            .border(0.75.dp, tokens.borderColor, shape)
    }
    return this
        .clip(shape)
        .background(tokens.inputBg)
        .drawBehind {
            val radiusPx = cornerRadius.toPx()
            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                val strokeW = max(2f, 3f * density)
                val darkPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = strokeW
                    color = tokens.darkShadow.copy(alpha = (tokens.darkShadow.alpha * 0.7f).coerceIn(0f, 0.75f)).toArgb()
                    maskFilter = BlurMaskFilter(4f * density, BlurMaskFilter.Blur.NORMAL)
                }
                nc.drawRoundRect(1f, 1f, size.width + strokeW, size.height + strokeW, radiusPx, radiusPx, darkPaint)

                if (tokens.neonColor != null) {
                    val np = android.graphics.Paint().apply {
                        isAntiAlias = true
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = 2.5f * density
                        color = tokens.neonColor.copy(alpha = tokens.neonGlowAlpha * 0.55f).toArgb()
                        maskFilter = BlurMaskFilter(5f * density, BlurMaskFilter.Blur.NORMAL)
                    }
                    nc.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, np)
                }
            }
        }
        .border(1.dp, tokens.borderColor, shape)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DesktopWallpaperLayer(
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    isPaused: Boolean = false,
    onRegisterPointerCallback: (((Float, Float, String) -> Unit)?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize().background(tokens.bg)) {
        val wpKey = settings.wallpaper
        if (wpKey == "video" && settings.wallpaperVideoPath.isNotBlank()) {
            val videoPath = settings.wallpaperVideoPath
            var playerRef by remember(videoPath) { mutableStateOf<ExoPlayer?>(null) }

            LaunchedEffect(isPaused, playerRef) {
                playerRef?.let { p ->
                    p.playWhenReady = !isPaused
                }
            }

            DisposableEffect(videoPath) {
                onDispose {
                    playerRef?.release()
                    playerRef = null
                    onRegisterPointerCallback(null)
                }
            }

            key(videoPath) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val tv = TextureView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }

                        fun applyCrop(vw: Int, vh: Int) {
                            if (vw <= 0 || vh <= 0 || tv.width <= 0 || tv.height <= 0) return
                            val vr = vw.toFloat() / vh.toFloat()
                            val sr = tv.width.toFloat() / tv.height.toFloat()
                            val sx = if (vr > sr) vr / sr else 1f
                            val sy = if (vr > sr) 1f else sr / vr
                            val m = Matrix()
                            m.setScale(sx, sy, tv.width / 2f, tv.height / 2f)
                            tv.setTransform(m)
                        }

                        val exo = ExoPlayer.Builder(ctx).build().apply {
                            repeatMode = Player.REPEAT_MODE_ONE
                            volume = 0f
                            trackSelectionParameters = trackSelectionParameters.buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                                .build()
                            setVideoTextureView(tv)
                            addListener(object : Player.Listener {
                                override fun onVideoSizeChanged(videoSize: VideoSize) {
                                    applyCrop(videoSize.width, videoSize.height)
                                }
                            })
                            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(videoPath))))
                            prepare()
                            playWhenReady = !isPaused
                        }
                        tv.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            val vs = exo.videoSize
                            applyCrop(vs.width, vs.height)
                        }
                        playerRef = exo
                        tv
                    }
                )
            }
        } else if (wpKey == "html3d") {
            val htmlSource = remember(settings.wallpaperHtml3dPreset, settings.wallpaperHtml3dCode) {
                if (settings.wallpaperHtml3dPreset == "custom" && settings.wallpaperHtml3dCode.isNotBlank()) {
                    settings.wallpaperHtml3dCode
                } else {
                    AppPresets.HTML3D_PRESETS.find { it.first == settings.wallpaperHtml3dPreset }?.third
                        ?: AppPresets.HTML3D_PRESETS.first().third
                }
            }
            var wpWebView by remember(htmlSource) { mutableStateOf<WebView?>(null) }

            LaunchedEffect(isPaused, wpWebView) {
                val wv = wpWebView ?: return@LaunchedEffect
                if (isPaused) wv.onPause() else wv.onResume()
            }

            DisposableEffect(htmlSource) {
                onDispose {
                    onRegisterPointerCallback(null)
                    wpWebView?.let { wv ->
                        wv.stopLoading()
                        wv.destroy()
                    }
                    wpWebView = null
                }
            }

            key(htmlSource) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(tokens.bg.toArgb())
                            this.settings.javaScriptEnabled = true
                            this.settings.domStorageEnabled = true
                            this.settings.useWideViewPort = true
                            this.settings.loadWithOverviewMode = false
                            this.settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                this.settings.safeBrowsingEnabled = false
                            }
                            webViewClient = WebViewClient()
                            loadDataWithBaseURL("https://mmenu6.local/", htmlSource, "text/html", "UTF-8", null)
                            wpWebView = this

                            var lastPush = 0L
                            onRegisterPointerCallback { nx, ny, phase ->
                                val now = System.currentTimeMillis()
                                if (phase == "move" && now - lastPush < 32L) return@onRegisterPointerCallback
                                lastPush = now
                                post {
                                    evaluateJavascript("if(window.__wallpaperPointer) window.__wallpaperPointer($nx, $ny, '$phase');", null)
                                }
                            }
                        }
                    }
                )
            }
        } else if (wpKey == "custom" && settings.wallpaperImage.isNotBlank()) {
            val bmp = remember(settings.wallpaperImage) {
                ImageAndFileUtils.decodeBase64ToImageBitmap(settings.wallpaperImage)
            }
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else if (wpKey != "none") {
            val preset = AppPresets.WALLPAPERS.find { it.key == wpKey }
            if (preset != null) {
                if (preset.isGrid) {
                    val gridColor = tokens.accent.copy(alpha = 0.14f)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val step = 28.dp.toPx()
                        var x = 0f
                        while (x < size.width) {
                            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                            x += step
                        }
                        var y = 0f
                        while (y < size.height) {
                            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                            y += step
                        }
                    }
                } else if (preset.colors.size >= 2) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(colors = preset.colors))
                    )
                }
            }
        }

        if (wpKey != "none" && settings.wallpaperDim > 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = settings.wallpaperDim.coerceIn(0, 75) / 100f))
            )
        }
    }
}

@Composable
fun ProvideNeuTheme(tokens: NeuThemeTokens, content: @Composable () -> Unit) {
    val curDensity = androidx.compose.ui.platform.LocalDensity.current
    val scaledDensity = remember(curDensity, tokens.uiScale) {
        androidx.compose.ui.unit.Density(
            density = curDensity.density,
            fontScale = curDensity.fontScale * tokens.uiScale
        )
    }
    CompositionLocalProvider(
        LocalNeuTokens provides tokens,
        androidx.compose.ui.platform.LocalDensity provides scaledDensity,
        content = content
    )
}
