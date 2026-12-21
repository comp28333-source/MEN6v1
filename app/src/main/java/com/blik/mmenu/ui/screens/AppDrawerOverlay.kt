package com.blik.mmenu.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blik.mmenu.model.InstalledAppInfo
import com.blik.mmenu.model.MenuSettings
import com.blik.mmenu.ui.components.NeuActionPill
import com.blik.mmenu.ui.components.NeuCircleIconButton
import com.blik.mmenu.ui.dialogs.NeuInputField
import com.blik.mmenu.ui.dialogs.NeuModalDialog
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.util.AppLauncherUtils
import com.blik.mmenu.util.DeviceStatsUtils
import com.blik.mmenu.viewmodel.MenuViewModel
import com.blik.mmenu.viewmodel.addAndroidApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerOverlay(
    vm: MenuViewModel,
    settings: MenuSettings,
    tokens: NeuThemeTokens,
    apps: List<InstalledAppInfo>,
    isLoading: Boolean,
    targetParentId: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var longPressedApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    val drawerAlpha = (settings.glassOpacity.coerceIn(25, 98) / 100f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bg.copy(alpha = drawerAlpha))
            .pointerInput(Unit) {
                var downDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { downDrag = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        downDrag += dragAmount
                        if (downDrag > 140f) onDismiss()
                    }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    NeuInputField(query, { query = it }, "🔍 Поиск приложений (${apps.size})...", tokens)
                }
                NeuCircleIconButton(Icons.Rounded.Close, "Закрыть", tokens, size = 40.dp, onClick = onDismiss)
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Загрузка приложений...", color = tokens.textMuted, fontSize = 14.sp)
                }
            } else {
                val cols = settings.appDrawerCols.coerceIn(3, 7)
                val iconDp = settings.appDrawerIconSize.coerceIn(40, 84).dp

                LazyVerticalGrid(
                    columns = GridCells.Fixed(cols),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val cachedBmp = remember(app.packageName) { AppLauncherUtils.getCachedAppIcon(app.packageName) }
                        val bmp by produceState<ImageBitmap?>(initialValue = cachedBmp, app.packageName) {
                            if (value == null) {
                                value = withContext(Dispatchers.IO) {
                                    AppLauncherUtils.getAppIconBitmap(context, app.packageName)
                                }
                            }
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        onDismiss()
                                        AppLauncherUtils.launchAndroidApp(context, app.packageName)
                                    },
                                    onLongClick = {
                                        DeviceStatsUtils.vibrate(context, 18)
                                        longPressedApp = app
                                    }
                                )
                                .padding(2.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(iconDp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp!!,
                                        contentDescription = app.label,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(tokens.radiusDp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxSize().neuRaised(tokens, depthScale = 0.6f),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Apps, null, tint = tokens.accent, modifier = Modifier.size(iconDp * 0.55f))
                                    }
                                }
                            }
                            Text(
                                text = tokens.formatText(app.label),
                                color = tokens.text,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = tokens.fontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    longPressedApp?.let { app ->
        NeuModalDialog(app.label, tokens, onDismiss = { longPressedApp = null }) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NeuActionPill("▶ Запустить", tokens, isPrimary = true, modifier = Modifier.fillMaxWidth()) {
                    longPressedApp = null
                    onDismiss()
                    AppLauncherUtils.launchAndroidApp(context, app.packageName)
                }
                NeuActionPill("➕ Добавить на рабочий стол", tokens, modifier = Modifier.fillMaxWidth()) {
                    vm.addAndroidApps(listOf(app), targetParentId)
                    longPressedApp = null
                }
                NeuActionPill("ℹ О приложении (Android)", tokens, modifier = Modifier.fillMaxWidth()) {
                    longPressedApp = null
                    AppLauncherUtils.openAppInfo(context, app.packageName)
                }
                NeuActionPill("Отмена", tokens, modifier = Modifier.fillMaxWidth()) { longPressedApp = null }
            }
        }
    }
}
