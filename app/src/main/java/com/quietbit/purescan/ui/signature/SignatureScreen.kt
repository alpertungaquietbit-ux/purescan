package com.quietbit.purescan.ui.signature

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.quietbit.purescan.R
import com.quietbit.purescan.domain.model.SavedSignature
import com.quietbit.purescan.ui.common.LocalFileThumbnail
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignatureScreen(
    uiState: SignatureUiState,
    loadTargetPageBitmap: suspend () -> Bitmap?,
    onSaveSignatureBitmap: (Bitmap) -> Unit,
    onSelectSignature: (SavedSignature) -> Unit,
    onDeleteSignature: (SavedSignature) -> Unit,
    onUpdatePlacement: (Float, Float) -> Unit,
    onUpdateScale: (Float) -> Unit,
    onApplySignature: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var padSize by remember { mutableStateOf(IntSize(600, 260)) }
    var targetPageBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(uiState.appliedSuccess) {
        if (uiState.appliedSuccess) {
            onNavigateBack()
        }
    }

    LaunchedEffect(uiState.documentId, uiState.pageIndex) {
        targetPageBitmap = loadTargetPageBitmap()
    }

    DisposableEffect(Unit) {
        onDispose {
            targetPageBitmap?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    Scaffold(
        modifier = modifier.testTag("signature_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.signature_title),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.signature_draw_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Signature Drawing Pad
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    .onSizeChanged { padSize = it }
                    .testTag("signature_canvas")
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { start ->
                                currentStroke = listOf(start)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                currentStroke = currentStroke + change.position
                            },
                            onDragEnd = {
                                if (currentStroke.size > 1) {
                                    strokes.add(currentStroke)
                                }
                                currentStroke = emptyList()
                            },
                            onDragCancel = {
                                currentStroke = emptyList()
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeStyle = Stroke(
                        width = 7f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                    for (pts in strokes) {
                        drawPath(buildComposePath(pts), color = Color(0xFF0A192F), style = strokeStyle)
                    }
                    if (currentStroke.size > 1) {
                        drawPath(buildComposePath(currentStroke), color = Color(0xFF0A192F), style = strokeStyle)
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = {
                        strokes.clear()
                        currentStroke = emptyList()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.action_clear_canvas))
                }
                Button(
                    onClick = {
                        val exported = exportSignatureToTransparentBitmap(strokes, padSize)
                        if (exported != null) {
                            onSaveSignatureBitmap(exported)
                            strokes.clear()
                        }
                    },
                    enabled = strokes.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.action_save_signature))
                }
            }

            // Saved Signatures List
            if (uiState.savedSignatures.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.saved_signatures_title),
                    style = MaterialTheme.typography.titleMedium
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(uiState.savedSignatures, key = { it.id }) { sig ->
                        val selected = uiState.selectedSignature?.id == sig.id
                        Box(
                            modifier = Modifier
                                .size(width = 120.dp, height = 64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectSignature(sig) }
                        ) {
                            LocalFileThumbnail(
                                filePath = sig.filePath,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp)
                            )
                            IconButton(
                                onClick = { onDeleteSignature(sig) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(22.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = Color.DarkGray,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Interactive Page Placement & Size Preview
            val pageBmp = targetPageBitmap
            val selectedSig = uiState.selectedSignature
            if (pageBmp != null && !pageBmp.isRecycled && selectedSig != null) {
                Text(
                    text = stringResource(R.string.signature_position_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.signature_scale_label),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = uiState.normalizedWidth,
                        onValueChange = onUpdateScale,
                        valueRange = 0.14f..0.72f,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 12.dp)
                    )
                }

                val aspect = pageBmp.height.toFloat() / pageBmp.width.toFloat().coerceAtLeast(1f)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                ) {
                    val containerW = maxWidth
                    val containerH = containerW * aspect
                    val density = LocalDensity.current
                    val containerWidthPx = with(density) { containerW.toPx() }.coerceAtLeast(1f)
                    val containerHeightPx = with(density) { containerH.toPx() }.coerceAtLeast(1f)

                    val sigBoxW = containerW * uiState.normalizedWidth
                    val sigBoxH = sigBoxW * 0.45f
                    val sigWidthPx = with(density) { sigBoxW.toPx() }
                    val sigHeightPx = with(density) { sigBoxH.toPx() }

                    val maxOffsetX = (containerWidthPx - sigWidthPx).coerceAtLeast(1f)
                    val maxOffsetY = (containerHeightPx - sigHeightPx).coerceAtLeast(1f)

                    Box(
                        modifier = Modifier
                            .width(containerW)
                            .height(containerH)
                    ) {
                        Image(
                            bitmap = pageBmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )

                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = (uiState.normalizedX * maxOffsetX).roundToInt(),
                                        y = (uiState.normalizedY * maxOffsetY).roundToInt()
                                    )
                                }
                                .width(sigBoxW)
                                .height(sigBoxH)
                                .border(
                                    1.5.dp,
                                    MaterialTheme.colorScheme.primary,
                                    RoundedCornerShape(4.dp)
                                )
                                .pointerInput(maxOffsetX, maxOffsetY) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val curX = uiState.normalizedX * maxOffsetX + dragAmount.x
                                        val curY = uiState.normalizedY * maxOffsetY + dragAmount.y
                                        onUpdatePlacement(
                                            (curX / maxOffsetX).coerceIn(0f, 1f),
                                            (curY / maxOffsetY).coerceIn(0f, 1f)
                                        )
                                    }
                                }
                        ) {
                            LocalFileThumbnail(
                                filePath = selectedSig.filePath,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Transparent)
                            )
                        }
                    }
                }

                Button(
                    onClick = onApplySignature,
                    enabled = !uiState.isApplying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_apply_signature")
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_apply_signature))
                }
            }
        }
    }
}

private fun buildComposePath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (i in 1 until points.size) {
        val prev = points[i - 1]
        val curr = points[i]
        path.quadraticTo(prev.x, prev.y, (prev.x + curr.x) / 2f, (prev.y + curr.y) / 2f)
    }
    if (points.size > 1) {
        path.lineTo(points.last().x, points.last().y)
    }
    return path
}

private fun exportSignatureToTransparentBitmap(
    strokes: List<List<Offset>>,
    padSize: IntSize
): Bitmap? {
    val allPoints = strokes.flatten()
    if (allPoints.isEmpty()) return null

    val pad = 18f
    val minX = (allPoints.minOf { it.x } - pad).coerceAtLeast(0f)
    val minY = (allPoints.minOf { it.y } - pad).coerceAtLeast(0f)
    val maxX = (allPoints.maxOf { it.x } + pad).coerceAtMost(padSize.width.toFloat().coerceAtLeast(100f))
    val maxY = (allPoints.maxOf { it.y } + pad).coerceAtMost(padSize.height.toFloat().coerceAtLeast(100f))

    val outW = (maxX - minX).roundToInt().coerceAtLeast(64)
    val outH = (maxY - minY).roundToInt().coerceAtLeast(48)

    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    canvas.drawColor(AndroidColor.TRANSPARENT)

    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(10, 25, 47)
        style = AndroidPaint.Style.STROKE
        strokeWidth = 8f
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }

    for (pts in strokes) {
        if (pts.size < 2) continue
        val androidPath = AndroidPath()
        androidPath.moveTo(pts.first().x - minX, pts.first().y - minY)
        for (i in 1 until pts.size) {
            val prev = pts[i - 1]
            val curr = pts[i]
            androidPath.quadTo(
                prev.x - minX,
                prev.y - minY,
                ((prev.x + curr.x) / 2f) - minX,
                ((prev.y + curr.y) / 2f) - minY
            )
        }
        androidPath.lineTo(pts.last().x - minX, pts.last().y - minY)
        canvas.drawPath(androidPath, paint)
    }
    return bitmap
}
