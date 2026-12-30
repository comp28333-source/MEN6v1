package com.blik.mmenu.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class MenuSettings(
    val theme: String = "dark",
    val activeCustomThemeId: String = "",
    val customThemeColors: Boolean = false,
    val customBgColor: String = "#181C23",
    val customSurfaceColor: String = "#202630",
    val customSurfaceAltColor: String = "#262D39",
    val customTextColor: String = "#EEF2F7",
    val customTextMutedColor: String = "#8D99AB",
    val neonPreset: String = "none",
    val neonHue: Int = 205,
    val neonStrength: Int = 100,
    val wallpaper: String = "none",
    val wallpaperImage: String = "",
    val wallpaperVideoPath: String = "",
    val wallpaperDim: Int = 0,
    val glassOpacity: Int = 100,
    val folderOpacity: Int = 92,

    // Верхний статус-бар (полная настройка)
    val showStatusBar: Boolean = true,
    val statusBarOpacity: Int = 90,
    val statusBarStyle: String = "pill",
    val statusBarHeightDp: Int = 30,
    val statusBarPadTopDp: Int = 0,
    val statusBarFontSize: Int = 11,
    val statusBarShowClock: Boolean = true,
    val statusBarShowSeconds: Boolean = false,
    val statusBarShowDate: Boolean = true,
    val statusBarDateFormat: String = "dd/MM/yy",
    val statusBarIconSize: Int = 14,
    val statusBarIconSpacing: Int = 6,
    val statusBarIconStyle: String = "rounded", // "rounded" | "sharp" | "minimal"
    val statusBarCustomColors: Boolean = false,
    val statusBarTextColorHex: String = "#EEF2F7",
    val statusBarIconColorHex: String = "#EEF2F7",
    val statusBarActiveColorHex: String = "#7BD88F",
    val statusBarBoltColorHex: String = "#FACC15",
    val statusBarSpeedColorHex: String = "#007AFF",
    val statusBarShowNet: Boolean = true,
    val statusBarShowWifi: Boolean = true,
    val statusBarShowBt: Boolean = true,
    val statusBarShowMobile: Boolean = true,
    val statusBarShowSpeed: Boolean = true,
    val statusBarShowRinger: Boolean = true,
    val statusBarShowBattery: Boolean = true,
    val statusBarShowTemp: Boolean = false,
    val statusBarShowRam: Boolean = false,
    val statusBarShowStorage: Boolean = false,
    val statusBarShowTasks: Boolean = true,

    // Нижний док (сетка и полная настройка)
    val showDock: Boolean = true,
    val dockOpacity: Int = 90,
    val dockStyle: String = "pill",
    val dockCols: Int = 5,
    val dockRows: Int = 1,
    val dockIconSize: Int = 44,
    val dockNoIconBg: Boolean = true,
    val dockPadBottomDp: Int = 0,
    val dockDrawerNoIconBg: Boolean = true,
    val dockTileShape: String = "rounded", // "rounded" | "circle" | "square"
    val dockCornerRadiusDp: Int = 20,
    val dockMarginX: Int = 0,
    val dockPaddingY: Int = 6,
    val dockIconSpacing: Int = 6,
    val dockShowBorder: Boolean = true,
    val dockCustomColors: Boolean = false,
    val dockBgHex: String = "#202630",
    val dockBorderHex: String = "#007AFF",
    val dockLabelFontSize: Int = 10,
    val dockDividers: List<Int> = emptyList(),
    val dockDividerWidthDp: Int = 2,
    val dockDividerHeightPct: Int = 65,
    val dockDividerStyle: String = "solid", // "solid" | "dashed" | "dotted" | "gradient" | "glow"
    val dockDividerColorHex: String = "",
    val dockDividerOpacity: Int = 75,
    val dockShowLabels: Boolean = false,
    val dockShowEmptyAdd: Boolean = true,
    val dockShowRunning: Boolean = true,
    val dockShowTasksBtn: Boolean = true,
    val pinnedIds: List<String> = emptyList(),

    // Кнопки в правом верхнем углу
    val showSearchBtn: Boolean = true,
    val showLockBtn: Boolean = false,
    val showThemeBtn: Boolean = true,
    val showSettingsBtn: Boolean = true,

    // Шторка всех Android-приложений
    val appDrawerSwipeUp: Boolean = true,
    val appDrawerDockBtn: Boolean = true,
    val appDrawerIcon: String = "",
    val appDrawerCols: Int = 4,
    val appDrawerIconSize: Int = 56,
    val autoAddNewApps: Boolean = true,
    val appMenuStyle: String = "android", // "android" | "win7" | "win10" | "win11"
    val appMenuOpacity: Int = 92,
    val appMenuWidthDp: Int = 360,
    val appMenuHeightDp: Int = 460,
    val appMenuFontSize: Int = 12,
    val appMenuIncludeBlocks: Boolean = true,
    val appMenuShowSearch: Boolean = true,
    val androidMenuBottomSearch: Boolean = false,
    val win7ShowSidebar: Boolean = true,
    val win7IconSize: Int = 30,
    val win10TileCols: Int = 3,
    val win10ShowRail: Boolean = true,
    val win10AlphaHeaders: Boolean = true,
    val win11Cols: Int = 5,
    val win11ShowRecent: Boolean = true,
    val win11RadiusDp: Int = 18,

    // Защита, жесты и ориентация
    val lockMode: String = "password",
    val autoLockMode: String = "0",
    val biometricEnabled: Boolean = false,
    val vaultLockMode: String = "pin",
    val vaultBiometricEnabled: Boolean = false,
    val vaultAutoLockMode: String = "bg",
    val flagSecure: Boolean = false,
    val systemLauncherEnabled: Boolean = false,
    val screenOrientation: String = "auto",
    val doubleTapLock: Boolean = true,
    val swipeDownNotif: Boolean = true,
    val showAppBadges: Boolean = true,

    // Рабочий стол и папки
    val menuStyle: String = "free",
    val categoryStyle: String = "icons",
    val categoryIconSize: Int = 58,
    val categoryFontSize: Int = 12,
    val categoryIconGapX: Int = 10,
    val categoryIconGapY: Int = 14,
    val categoryShowIconsInList: Boolean = true,
    val categoryTheme: String = "inherit",
    val categoryAccent: String = "",
    val snapToGrid: Boolean = true,
    val desktopPageCount: Int = 2,
    val homePageIndex: Int = 0,
    val desktopCols: Int = 5,
    val desktopRows: Int = 7,
    val folderCols: Int = 3,
    val folderAnimMs: Int = 220,
    val iconSize: Int = 60,
    val iconCols: String = "auto",
    val iconGapX: Int = 10,
    val iconGapY: Int = 14,
    val showIconsInList: Boolean = true,
    val menuTitle: String = "МЕНЮ",
    val accent: String = "#007aff",
    val radius: Int = 14,
    val shadowDepth: Int = 5,
    val shadowIntensity: Int = 100,
    val fontFamily: String = "system",
    val fontSize: Int = 16,
    val desktopFontSize: Int = 13,
    val uiFontScale: Int = 115,
    val hiddenBuiltinThemes: List<String> = emptyList(),
    val letterSpacing: Float = 0.5f,
    val menuWidth: Int = 340,
    val itemPadY: Int = 14,
    val textShadow: Boolean = false,
    val uppercase: Boolean = true,
    val backdropBlur: Boolean = true
)

@Immutable
@Serializable
data class CategorySettings(
    val style: String = "inherit",
    val iconCols: String = "inherit",
    val showIconsInList: String = "inherit",
    val iconSize: Int? = null,
    val iconGapX: Int? = null,
    val iconGapY: Int? = null,
    val menuWidth: Int? = null,
    val theme: String = "inherit",
    val accent: String = ""
)

@Immutable
@Serializable
data class MenuItem(
    val id: String,
    val type: String = "block",
    val parentId: String? = null,
    val title: String = "",
    val icon: String = "",
    val code: String = "",
    val packageName: String = "",
    val pythonMode: String = "builtin",
    val keepAliveInBg: Boolean = false,
    val appWidgetId: Int = -1,
    val spanCols: Int = 4,
    val spanRows: Int = 2,
    val visible: Boolean = true,
    val adaptTheme: Boolean = true,
    val fullscreen: Boolean = false,
    val locked: Boolean = false,
    val badge: String = "",
    val statusText: String = "",
    val page: Int = 0,
    val dockSlot: Int = -1,
    val posX: Float = -1f,
    val posY: Float = -1f,
    val sortOrder: Int = 0,
    val lastOpenedAt: Long = 0L,
    val openCount: Int = 0,
    val catSettings: CategorySettings? = null
)

@Serializable
data class BlockDataPayload(
    val fields: Map<String, String> = emptyMap(),
    val custom: Map<String, String> = emptyMap(),
    val updatedAt: Long = 0L
)

@Serializable
data class BackupPayload(
    val settings: MenuSettings? = null,
    val items: List<MenuItem> = emptyList(),
    val blockData: Map<String, BlockDataPayload> = emptyMap(),
    val sharedData: Map<String, String> = emptyMap(),
    val passwordHash: String = "",
    val vaultPasswordHash: String = ""
)

@Serializable
data class SingleBlockExport(
    val menuBlockExport: Boolean = true,
    val version: Int = 1,
    val item: MenuItem,
    val blockData: BlockDataPayload? = null
)


@Immutable
@Serializable
data class CustomThemePack(
    val blLauncherTheme: Boolean = true,
    val version: Int = 1,
    val id: String = "custom_theme",
    val name: String = "Моя тема",
    val author: String = "",
    val isDark: Boolean = true,
    val renderStyle: String = "neu",
    val bgHex: String = "#181C23",
    val surfaceHex: String = "#202630",
    val surfaceAltHex: String = "#262D39",
    val inputBgHex: String = "#191E26",
    val textHex: String = "#EEF2F7",
    val textMutedHex: String = "#8D99AB",
    val accentHex: String = "#007AFF",
    val borderHex: String = "#14FFFFFF",
    val lightShadowHex: String = "#0FFFFFFF",
    val darkShadowHex: String = "#99000000",
    val neonPreset: String = "none",
    val neonHue: Int = 205,
    val neonStrength: Int = 100,
    val radius: Int = 14,
    val shadowDepth: Int = 5,
    val shadowIntensity: Int = 100,
    val glassOpacity: Int = 100,
    val folderOpacity: Int = 92,
    val statusBarOpacity: Int = 90,
    val statusBarStyle: String = "pill",
    val dockOpacity: Int = 90,
    val dockStyle: String = "pill",
    val dockNoIconBg: Boolean = false,
    val fontFamily: String = "system",
    val uppercase: Boolean = true,
    val textShadow: Boolean = false,
    val wallpaper: String = "none",
    val wallpaperImageBase64: String = ""
)

@Immutable
data class EffectiveSettings(
    val base: MenuSettings,
    val theme: String,
    val accent: String,
    val activeStyle: String,
    val iconSize: Int,
    val iconCols: String,
    val iconGapX: Int,
    val iconGapY: Int,
    val showIconsInList: Boolean,
    val fontSizeSp: Int = 12
)

@Immutable
data class ThemePalette(
    val key: String,
    val name: String,
    val isDark: Boolean,
    val bgHex: String,
    val surfaceHex: String,
    val surfaceAltHex: String,
    val inputBgHex: String,
    val textHex: String,
    val textMutedHex: String,
    val borderColor: Color,
    val lightShadowColor: Color,
    val lightAlpha: Float,
    val darkShadowColor: Color,
    val darkAlpha: Float,
    val defaultAccent: String,
    val renderStyle: String = "neu"
)

data class NeonPreset(
    val key: String,
    val name: String,
    val hue: Int,
    val rgb: Triple<Int, Int, Int>?
)

data class WallpaperPreset(
    val key: String,
    val name: String,
    val colors: List<Color>,
    val isGrid: Boolean = false
)

@Immutable
data class InstalledAppInfo(
    val packageName: String,
    val label: String
)

@Immutable
data class WidgetProviderItem(
    val providerPackage: String,
    val providerClass: String,
    val label: String,
    val appLabel: String,
    val minCols: Int,
    val minRows: Int
)

@Immutable
data class OpenWindowState(
    val itemId: String,
    val title: String,
    val isFullscreen: Boolean,
    val errors: List<String> = emptyList(),
    val reloadVersion: Int = 0
)

object AppPresets {
    val THEMES: Map<String, ThemePalette> = linkedMapOf(
        "dark" to ThemePalette("dark", "Тёмная", true, "#181C23", "#202630", "#262D39", "#191E26", "#EEF2F7", "#8D99AB", Color(0x0DFFFFFF), Color.White, 0.06f, Color.Black, 0.60f, "#007aff", "neu"),
        "light" to ThemePalette("light", "Светлая", false, "#E5EBF2", "#E8EDF4", "#DFE6EF", "#DDE4ED", "#283344", "#68778C", Color(0xA6FFFFFF), Color.White, 0.90f, Color(0xFFA6B3C6), 0.72f, "#007aff", "neu"),
        "aero" to ThemePalette("aero", "Aero Стекло", true, "#0E2238", "#183B5C", "#24547E", "#102840", "#F0F9FF", "#A7D4F2", Color(0x66FFFFFF), Color(0xFFA5F3FC), 0.25f, Color(0xFF020B14), 0.70f, "#38bdf8", "aero"),
        "aero_light" to ThemePalette("aero_light", "Aero Светлый", false, "#CFE7F7", "#E6F4FC", "#D4ECF9", "#DAEAF5", "#0F2942", "#476C8A", Color(0xCCFFFFFF), Color.White, 0.95f, Color(0xFF6B9AC4), 0.55f, "#0284c7", "aero"),
        "skeuo3d" to ThemePalette("skeuo3d", "3D Рельеф", true, "#1B1E24", "#2B303A", "#353B47", "#181B20", "#F8FAFC", "#9CA3AF", Color(0x38FFFFFF), Color.White, 0.18f, Color.Black, 0.85f, "#3b82f6", "3d"),
        "skeuo3d_light" to ThemePalette("skeuo3d_light", "3D Светлый", false, "#D8DEE6", "#E7ECF2", "#D5DCE4", "#CFD7E0", "#1E293B", "#526071", Color(0xD9FFFFFF), Color.White, 0.95f, Color(0xFF8C9BB0), 0.75f, "#2563eb", "3d"),
        "liquid" to ThemePalette("liquid", "Liquid Glass", true, "#0B111E", "#182338", "#22314F", "#101829", "#F8FAFC", "#94A3B8", Color(0x4DFFFFFF), Color(0xFFBAE6FD), 0.14f, Color.Black, 0.55f, "#60a5fa", "liquid"),
        "brutal" to ThemePalette("brutal", "Необрутализм", false, "#F4F0E6", "#FFFDF7", "#FDE047", "#FFFFFF", "#111111", "#4B5563", Color(0xFF111111), Color.Transparent, 0f, Color(0xFF111111), 1f, "#ff3b30", "brutal"),
        "synth" to ThemePalette("synth", "Synthwave", true, "#120824", "#1E0F3B", "#2C1654", "#160A2E", "#FCE7F3", "#C084FC", Color(0x88FF2E93), Color(0xFF00F0FF), 0.22f, Color(0xFFFF2E93), 0.45f, "#ff2e93", "synth"),
        "monet" to ThemePalette("monet", "Material You", true, "#191C1A", "#232825", "#2D332F", "#1E221F", "#E1E3DF", "#9AA19B", Color(0x22A7F3D0), Color(0xFFA7F3D0), 0.05f, Color.Black, 0.35f, "#6ee7b7", "tonal"),
        "ocean" to ThemePalette("ocean", "Океан", true, "#101D2B", "#162739", "#1C3147", "#101E2C", "#E3F1FF", "#7EA2C4", Color(0x1478C3FF), Color(0xFF6EB9FF), 0.08f, Color(0xFF040A12), 0.68f, "#00b4d8", "neu"),
        "emerald" to ThemePalette("emerald", "Изумруд", true, "#101E1A", "#162822", "#1C332C", "#101F1A", "#E3F7EE", "#81AB9A", Color(0x146EF0B9), Color(0xFF6EEBB4), 0.07f, Color(0xFF030C09), 0.68f, "#10b981", "neu"),
        "amethyst" to ThemePalette("amethyst", "Аметист", true, "#191424", "#221B30", "#2A223B", "#181322", "#F1EBFF", "#9E8EC2", Color(0x14C8A5FF), Color(0xFFC39BFF), 0.08f, Color(0xFF080510), 0.68f, "#a855f7", "neu"),
        "sand" to ThemePalette("sand", "Песок", false, "#EBE4DA", "#EFE9E0", "#E4DCD0", "#E2D9CD", "#3C3328", "#7C6F5E", Color(0xA6FFFCF5), Color(0xFFFFFCF6), 0.92f, Color(0xFFB9AD9C), 0.70f, "#d97706", "neu"),
        "cyber" to ThemePalette("cyber", "Графит", true, "#101114", "#17181D", "#1E2027", "#111216", "#F4F4F8", "#858899", Color(0x0FFFFFFF), Color.White, 0.05f, Color.Black, 0.78f, "#f43f5e", "neu")
    )

    val NEON_PRESETS = listOf(
        NeonPreset("none", "Выкл", 205, null),
        NeonPreset("blue", "Синий", 202, Triple(0, 175, 255)),
        NeonPreset("yellow", "Жёлтый", 50, Triple(255, 212, 0)),
        NeonPreset("red", "Красный", 350, Triple(255, 36, 72)),
        NeonPreset("green", "Зелёный", 145, Triple(0, 235, 115)),
        NeonPreset("custom", "Свой", 280, null)
    )


    val WALLPAPERS = listOf(
        WallpaperPreset("none", "Нет", emptyList()),
        WallpaperPreset("cosmos", "Космос", listOf(Color(0xFF3B1D6E), Color(0xFF14182B), Color(0xFF0A0D16))),
        WallpaperPreset("ocean", "Глубина", listOf(Color(0xFF0B2447), Color(0xFF19376D), Color(0xFF091526))),
        WallpaperPreset("aurora", "Аврора", listOf(Color(0xFF0F766E), Color(0xFF132A3E), Color(0xFF0C121B))),
        WallpaperPreset("sunset", "Закат", listOf(Color(0xFF4C1D3D), Color(0xFF7C2D12), Color(0xFF18141F))),
        WallpaperPreset("grid", "Сетка", listOf(Color(0xFF0EA5E9), Color(0xFF111827)), isGrid = true)
    )

    val SVG_CATALOG: List<Pair<String, String>> = listOf(
        "grid" to """<rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/>""",
        "folder" to """<path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"/>""",
        "note" to """<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/>""",
        "check" to """<path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/>""",
        "calc" to """<rect x="4" y="2" width="16" height="20" rx="2"/><line x1="8" y1="6" x2="16" y2="6"/><line x1="8" y1="11" x2="8.01" y2="11"/><line x1="12" y1="11" x2="12.01" y2="11"/><line x1="16" y1="11" x2="16.01" y2="11"/><line x1="8" y1="15" x2="8.01" y2="15"/><line x1="12" y1="15" x2="12.01" y2="15"/><line x1="16" y1="15" x2="16.01" y2="15"/><line x1="8" y1="19" x2="12" y2="19"/>""",
        "clock" to """<circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/>""",
        "calendar" to """<rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>""",
        "shield" to """<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>""",
        "lock" to """<rect x="3" y="11" width="18" height="11" rx="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/>""",
        "key" to """<circle cx="7.5" cy="15.5" r="4.5"/><path d="m21 2-9.6 9.6"/><path d="m15.5 7.5 3 3L22 7l-3-3"/>""",
        "wrench" to """<path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"/>""",
        "sliders" to """<line x1="4" y1="21" x2="4" y2="14"/><line x1="4" y1="10" x2="4" y2="3"/><line x1="12" y1="21" x2="12" y2="12"/><line x1="12" y1="8" x2="12" y2="3"/><line x1="20" y1="21" x2="20" y2="16"/><line x1="20" y1="12" x2="20" y2="3"/>""",
        "chart" to """<line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/>""",
        "wallet" to """<path d="M21 12V7H5a2 2 0 0 1 0-4h14v4"/><path d="M3 5v14a2 2 0 0 0 2 2h16v-5"/><path d="M18 12a2 2 0 0 0 0 4h4v-4Z"/>""",
        "map" to """<polygon points="1 6 1 22 8 18 16 22 23 18 23 2 16 6 8 2 1 6"/>""",
        "phone" to """<path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72c.13.96.36 1.9.7 2.81a2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45c.91.34 1.85.57 2.81.7A2 2 0 0 1 22 16.92z"/>""",
        "msg" to """<path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>""",
        "user" to """<path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>""",
        "star" to """<polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/>""",
        "heart" to """<path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"/>""",
        "bolt" to """<polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/>""",
        "music" to """<path d="M9 18V5l12-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="18" cy="16" r="3"/>""",
        "camera" to """<path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"/><circle cx="12" cy="13" r="4"/>""",
        "book" to """<path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"/>""",
        "code" to """<polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/>""",
        "terminal" to """<polyline points="4 17 10 11 4 5"/><line x1="12" y1="19" x2="20" y2="19"/>""",
        "globe" to """<circle cx="12" cy="12" r="10"/><line x1="2" y1="12" x2="22" y2="12"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/>""",
        "bell" to """<path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/>""",
        "home" to """<path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><polyline points="9 22 9 12 15 12 15 22"/>""",
        "briefcase" to """<rect x="2" y="7" width="20" height="14" rx="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/>""",
        "car" to """<path d="M14 16H9m10 0h3v-3.15a1 1 0 0 0-.84-.99L16 11l-2.7-3.6a1 1 0 0 0-.8-.4H5.24a2 2 0 0 0-1.8 1.1l-.8 1.63A6 6 0 0 0 2 12.42V16h2"/><circle cx="6.5" cy="16.5" r="2.5"/><circle cx="16.5" cy="16.5" r="2.5"/>""",
        "med" to """<path d="M22 12h-4l-3 9L9 3l-3 9H2"/>"""
    )

    const val PYTHON_TEMPLATE = """import datetime, math, platform

print("=== blLauncher Python ===")
print("Время:", datetime.datetime.now().strftime("%H:%M:%S"))
print("Система:", platform.machine())

name = input("Как вас зовут? ")
print(f"Привет, {name}! sqrt(144) = {math.sqrt(144)}")
"""

    const val TERMUX_HTTP_RUNNER_CMD = """python3 -c "import http.server,socketserver,json,io,contextlib,traceback;exec('class H(http.server.BaseHTTPRequestHandler):\\n def do_POST(s):\\n  d=json.loads(s.rfile.read(int(s.headers[\\\"Content-Length\\\"])));buf=io.StringIO()\\n  try:\\n   with contextlib.redirect_stdout(buf),contextlib.redirect_stderr(buf):exec(compile(d[\\\"code\\\"],\\\"<termux>\\\",\\\"exec\\\"),{\\\"__name__\\\":\\\"__main__\\\"})\\n  except BaseException:buf.write(traceback.format_exc())\\n  s.send_response(200);s.end_headers();s.wfile.write(json.dumps({\\\"out\\\":buf.getvalue()}).encode())\\n def log_message(s,*a):pass\\nsocketserver.ThreadingTCPServer((\\\"127.0.0.1\\\",8765),H).serve_forever()')" """

    const val BLOCK_TEMPLATE = """<div class="card" style="display:flex; flex-direction:column; gap:12px;">
  <h2 style="margin:0;">Мой блок</h2>
  <textarea id="note" rows="5" placeholder="Текст сохраняется автоматически..."></textarea>
  <div style="display:flex; gap:8px; flex-wrap:wrap;">
    <button onclick="setBadgeCount(1)">+ Бейдж</button>
    <button onclick="setBadgeCount(0)">Сбросить</button>
    <button onclick="BlockState.notify('blLauncher', 'Напоминание из блока!')">🔔 Уведомление</button>
  </div>
</div>
<script>
  var count = Number(BlockState.get('cnt', 0));
  function setBadgeCount(delta) {
    count = delta === 0 ? 0 : count + delta;
    BlockState.set('cnt', count);
    BlockState.setBadge(count > 0 ? String(count) : '');
    BlockState.setStatus(count > 0 ? 'Задач: ' + count : '');
    if (BlockState.vibrate) BlockState.vibrate(25);
  }
</script>"""
}
