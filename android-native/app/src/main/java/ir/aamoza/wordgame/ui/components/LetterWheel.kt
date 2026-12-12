package ir.aamoza.wordgame.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.aamoza.wordgame.ui.theme.DeepNavy
import ir.aamoza.wordgame.ui.theme.GoldAmber
import ir.aamoza.wordgame.ui.theme.GoldBright
import ir.aamoza.wordgame.ui.theme.GoldCream
import ir.aamoza.wordgame.ui.theme.NavyCard
import ir.aamoza.wordgame.ui.theme.ParchmentBottom
import ir.aamoza.wordgame.ui.theme.ParchmentTop
import ir.aamoza.wordgame.ui.theme.WarmGoldText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun LetterWheel(
    letters: List<String>,
    disabled: Boolean,
    onSelectionChange: (String) -> Unit,
    onLetterHit: (stepIndex: Int) -> Unit,
    onSubmitWord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIndices = remember { mutableStateListOf<Int>() }
    var isDragging by remember { mutableStateOf(false) }
    var pointerPos by remember { mutableStateOf<Offset?>(null) }

    LaunchedEffect(letters) {
        selectedIndices.clear()
        isDragging = false
        pointerPos = null
        onSelectionChange("")
    }

    // Polar geometry + pointerInput + Canvas use physical LTR (top-left origin), so enforce LTR inside the wheel container
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            contentAlignment = Alignment.TopStart,
            modifier = modifier.size(258.dp),
        ) {
        val density = LocalDensity.current
        val wheelPx = with(density) { maxWidth.toPx() }
        val nodeDp = if (letters.size >= 7) 48.dp else 54.dp
        val nodePx = with(density) { nodeDp.toPx() }
        val center = wheelPx / 2f
        val orbitRadius = (center - nodePx * 0.72f).coerceAtLeast(with(density) { 64.dp.toPx() })

        val nodeCenters = remember(letters, wheelPx, nodePx) {
            val count = letters.size.coerceAtLeast(1)
            letters.indices.map { idx ->
                val angle = (idx.toDouble() / count.toDouble()) * PI * 2.0 - PI / 2.0
                Offset(
                    x = center + (cos(angle) * orbitRadius).toFloat(),
                    y = center + (sin(angle) * orbitRadius).toFloat(),
                )
            }
        }

        fun hitTest(pt: Offset): Int {
            val hitRadius = nodePx * 0.62f
            var bestIdx = -1
            var bestDist = hitRadius
            for (i in nodeCenters.indices) {
                val nc = nodeCenters[i]
                val dist = hypot((pt.x - nc.x).toDouble(), (pt.y - nc.y).toDouble()).toFloat()
                if (dist <= bestDist) {
                    bestDist = dist
                    bestIdx = i
                }
            }
            return bestIdx
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(letters, disabled, nodeCenters) {
                    if (disabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startIdx = hitTest(down.position)
                        if (startIdx == -1) return@awaitEachGesture

                        down.consume()
                        selectedIndices.clear()
                        selectedIndices.add(startIdx)
                        isDragging = true
                        pointerPos = down.position
                        onLetterHit(0)
                        onSelectionChange(letters[startIdx])

                        var cancelled = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null) {
                                cancelled = true
                                break
                            }

                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            val pt = change.position
                            pointerPos = pt

                            val hit = hitTest(pt)
                            if (hit != -1) {
                                val existingPos = selectedIndices.indexOf(hit)
                                if (existingPos == -1) {
                                    selectedIndices.add(hit)
                                    onLetterHit(selectedIndices.size - 1)
                                    onSelectionChange(selectedIndices.joinToString("") { letters[it] })
                                } else if (selectedIndices.size >= 2 && existingPos == selectedIndices.size - 2) {
                                    // Smooth backtrack to previous letter
                                    selectedIndices.removeAt(selectedIndices.lastIndex)
                                    onLetterHit(selectedIndices.size - 1)
                                    onSelectionChange(selectedIndices.joinToString("") { letters[it] })
                                }
                            }
                        }

                        val formed = selectedIndices.joinToString("") { letters.getOrElse(it) { "" } }
                        selectedIndices.clear()
                        isDragging = false
                        pointerPos = null
                        onSelectionChange("")

                        if (!cancelled && formed.length >= 2) {
                            onSubmitWord(formed)
                        }
                    }
                },
        ) {
            // Wheel background, inner ring, ornamental star, and gold connection polyline
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val c = Offset(size.width / 2f, size.height / 2f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF151515), Color(0xFF0C0C0C), Color(0xFF050505)),
                        center = Offset(c.x, c.y * 0.72f),
                        radius = r,
                    ),
                    radius = r,
                    center = c,
                )
                drawCircle(
                    color = GoldAmber,
                    radius = r - 2.dp.toPx(),
                    center = c,
                    style = Stroke(width = 4.dp.toPx()),
                )
                drawCircle(
                    color = WarmGoldText.copy(alpha = 0.25f),
                    radius = r - 11.dp.toPx(),
                    center = c,
                    style = Stroke(width = 1.dp.toPx()),
                )

                // Subtle 4-point compass star in center
                val starR = 26.dp.toPx()
                val innerR = 7.dp.toPx()
                val starPath = Path().apply {
                    moveTo(c.x, c.y - starR)
                    lineTo(c.x + innerR, c.y - innerR)
                    lineTo(c.x + starR, c.y)
                    lineTo(c.x + innerR, c.y + innerR)
                    lineTo(c.x, c.y + starR)
                    lineTo(c.x - innerR, c.y + innerR)
                    lineTo(c.x - starR, c.y)
                    lineTo(c.x - innerR, c.y - innerR)
                    close()
                }
                drawPath(path = starPath, color = Color(0xFFFBBF24).copy(alpha = 0.20f))

                // Connection path across selected letters + active finger tip
                if (selectedIndices.isNotEmpty()) {
                    val path = Path()
                    selectedIndices.forEachIndexed { i, nodeIdx ->
                        val p = nodeCenters.getOrNull(nodeIdx) ?: return@forEachIndexed
                        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                    }
                    val tip = pointerPos
                    if (isDragging && tip != null) {
                        path.lineTo(tip.x, tip.y)
                    }

                    drawPath(
                        path = path,
                        color = Color(0xFFFBBF24).copy(alpha = 0.35f),
                        style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawPath(
                        path = path,
                        color = Color(0xFFFBBF24),
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }

            // Letter nodes placed at exact polar offsets (LTR offset coordinates relative to wheel top-left)
            letters.forEachIndexed { idx, letter ->
                val pt = nodeCenters.getOrNull(idx) ?: return@forEachIndexed
                val isSelected = selectedIndices.contains(idx)
                val nodeScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.12f else 1.0f,
                    animationSpec = tween(durationMillis = 100),
                    label = "wheelNode",
                )
                val shape = RoundedCornerShape(16.dp)
                val bg = if (isSelected) {
                    Brush.verticalGradient(listOf(GoldBright, Color(0xFFD97706)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xFF232323), Color(0xFF0F0F0F)))
                }
                val borderColor = if (isSelected) Color(0xFFFFFBEB) else Color(0xFFD97706).copy(alpha = 0.65f)
                val textColor = if (isSelected) NavyCard else Color(0xFFF5F5F4)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .absoluteOffset {
                            IntOffset(
                                x = (pt.x - nodePx / 2f).roundToInt(),
                                y = (pt.y - nodePx / 2f).roundToInt(),
                            )
                        }
                        .size(nodeDp)
                        .scale(nodeScale)
                        .shadow(if (isSelected) 10.dp else 4.dp, shape)
                        .clip(shape)
                        .background(bg)
                        .border(2.dp, borderColor, shape),
                ) {
                    Text(
                        text = letter,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = textColor,
                    )
                }
            }
        }
        }
    }
}
