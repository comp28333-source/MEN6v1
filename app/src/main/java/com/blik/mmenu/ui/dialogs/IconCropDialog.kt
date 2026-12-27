package com.blik.mmenu.ui.dialogs

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun IconCropDialog(
    sourceUri: Uri?,
    sourcePath: String?,
    onCancel: () -> Unit,
    onSaved: (String) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var loadedBmp by remember { mutableStateOf<Bitmap?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    var userScale by remember { mutableFloatStateOf(1f) }
    var userOffset by remember { mutableStateOf(Offset.Zero) }
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var cropFraction by remember { mutableFloatStateOf(0.56f) }

    LaunchedEffect(sourceUri, sourcePath) {
        loadedBmp = withContext(Dispatchers.IO) {
            runCatching {
                val raw = when {
                    sourceUri != null -> context.contentResolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it) }
                    !sourcePath.isNullOrBlank() && sourcePath.startsWith("file://") -> BitmapFactory.decodeFile(sourcePath.removePrefix("file://"))
                    !sourcePath.isNullOrBlank() && sourcePath.startsWith("data:image/") -> {
                        val b64 = sourcePath.substringAfter("base64,", "")
                        val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                    else -> null
                } ?: return@runCatching null

                val maxSide = 1200f
                val maxCur = maxOf(raw.width, raw.height).toFloat()
                if (maxCur > maxSide) {
                    val s = maxSide / maxCur
                    val scaled = Bitmap.createScaledBitmap(raw, (raw.width * s).roundToInt(), (raw.height * s).roundToInt(), true)
                    if (scaled !== raw) raw.recycle()
                    scaled
                } else raw
            }.getOrNull()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            loadedBmp?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onCancel() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Верхняя панель как на скриншоте: ✕ Отмена | ✓ Готово
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1F272E))
                    .height(52.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(enabled = !isSaving, onClick = onCancel),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Close, "Отмена", tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Отмена", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color(0x33FFFFFF)))
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(enabled = !isSaving && loadedBmp != null) {
                            val bmp = loadedBmp ?: return@clickable
                            isSaving = true
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Check, "Готово", tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isSaving) "..." else "Готово", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Область центровки, масштаба и рамки
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val cw = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val ch = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                val minDim = min(cw, ch)
                val cropPx = (minDim * cropFraction).coerceIn(minDim * 0.25f, minDim * 0.92f)
                val cropLeft = (cw - cropPx) / 2f
                val cropTop = (ch - cropPx) / 2f
                val cropRect = Rect(cropLeft, cropTop, cropLeft + cropPx, cropTop + cropPx)

                val bmp = loadedBmp
                val fitScale = remember(bmp, cropPx) {
                    if (bmp == null) 1f else min(cropPx / bmp.width.toFloat(), cropPx / bmp.height.toFloat())
                }

                // Сохранение при нажатии "Готово" с точным расчётом размеров preview -> 256x256 PNG
                LaunchedEffect(isSaving) {
                    if (isSaving && bmp != null) {
                        val savedUrl = withContext(Dispatchers.IO) {
                            runCatching {
                                val outSize = 256
                                val outBmp = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
                                val cv = AndroidCanvas(outBmp)
                                val ratio = outSize.toFloat() / cropPx
                                val totalScale = fitScale * userScale * ratio
                                val m = Matrix().apply {
                                    postTranslate(-bmp.width / 2f, -bmp.height / 2f)
                                    postRotate(rotationDeg)
                                    postScale(totalScale, totalScale)
                                    postTranslate(outSize / 2f + userOffset.x * ratio, outSize / 2f + userOffset.y * ratio)
                                }
                                cv.drawBitmap(bmp, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

                                val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
                                val outFile = File(mediaDir, "img_${System.currentTimeMillis()}.png")
                                outFile.outputStream().use { fos ->
                                    outBmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                                }
                                outBmp.recycle()
                                "file://${outFile.absolutePath}"
                            }.getOrNull()
                        }
                        isSaving = false
                        if (savedUrl != null) onSaved(savedUrl) else onCancel()
                    }
                }

                if (bmp != null) {
                    val imgBmp = remember(bmp) { bmp.asImageBitmap() }

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    userScale = (userScale * zoom).coerceIn(0.35f, 5.0f)
                                    userOffset += pan
                                }
                            }
                    ) {
                        val totalS = fitScale * userScale
                        withTransform({
                            translate(left = cw / 2f + userOffset.x, top = ch / 2f + userOffset.y)
                            rotate(degrees = rotationDeg, pivot = Offset.Zero)
                            scale(scaleX = totalS, scaleY = totalS, pivot = Offset.Zero)
                            translate(left = -bmp.width / 2f, top = -bmp.height / 2f)
                        }) {
                            drawImage(imgBmp)
                        }

                        // Затемнение вне квадратной рамки
                        val framePath = Path().apply { addRect(cropRect) }
                        clipPath(framePath, clipOp = ClipOp.Difference) {
                            drawRect(Color.Black.copy(alpha = 0.68f))
                        }

                        // Белая квадратная рамка
                        drawRect(
                            color = Color.White,
                            topLeft = cropRect.topLeft,
                            size = Size(cropPx, cropPx),
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }

                    // 4 белые круглые ручки по краям квадратной рамки (как на скриншоте)
                    val dotSize = 20.dp
                    val halfDotPx = with(density) { (dotSize / 2).toPx() }
                    val handles = listOf(
                        Offset(cw / 2f, cropTop) to 1f,          // Верх
                        Offset(cw / 2f, cropTop + cropPx) to -1f,// Низ
                        Offset(cropLeft, ch / 2f) to 1f,         // Лево
                        Offset(cropLeft + cropPx, ch / 2f) to -1f // Право
                    )
                    handles.forEachIndexed { idx, (pos, sign) ->
                        val isHoriz = idx >= 2
                        Box(
                            modifier = Modifier
                                .offset { IntOffset((pos.x - halfDotPx).roundToInt(), (pos.y - halfDotPx).roundToInt()) }
                                .size(dotSize)
                                .background(Color.White, androidx.compose.foundation.shape.CircleShape)
                                .pointerInput(idx, minDim) {
                                    detectDragGestures { chEv, amt ->
                                        chEv.consume()
                                        val deltaPx = if (isHoriz) amt.x * -sign * 2f else amt.y * -sign * 2f
                                        cropFraction = ((cropPx + deltaPx) / minDim).coerceIn(0.25f, 0.92f)
                                    }
                                }
                        )
                    }
                } else {
                    Text("Загрузка...", color = Color.White, modifier = Modifier.align(Alignment.Center))
                }
            }

            // Нижняя панель точного масштаба, центровки и поворота
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF14181D))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CropToolBtn("− Меньше") { userScale = (userScale * 0.88f).coerceIn(0.35f, 5.0f) }
                CropToolBtn("+ Больше") { userScale = (userScale * 1.14f).coerceIn(0.35f, 5.0f) }
                CropToolBtn("Центр") { userOffset = Offset.Zero }
                CropToolBtn("↻ 90°") { rotationDeg = (rotationDeg + 90f) % 360f }
                CropToolBtn("Сброс") { userScale = 1f; userOffset = Offset.Zero; rotationDeg = 0f; cropFraction = 0.56f }
            }
        }
    }
}

@Composable
private fun CropToolBtn(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(Color(0xFF232A34), androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
