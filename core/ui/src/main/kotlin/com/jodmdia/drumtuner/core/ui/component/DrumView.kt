package com.jodmdia.drumtuner.core.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.jodmdia.drumtuner.core.ui.theme.LocalStageColors
import com.jodmdia.drumtuner.core.ui.theme.NumeralFont
import com.jodmdia.drumtuner.core.ui.theme.StageColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class LugLight {
    /** Not measured yet. */
    OFF,

    /** Below the goal: tighten. Drawn as a ring with an upward mark. */
    LOW,

    /** Above the goal: loosen. Drawn as a ring with a downward mark. */
    HIGH,

    /** Within tolerance. Drawn as a full light. */
    GOOD,

    /** Simply lit, without a verdict. Used for beats. */
    LIT,
}

@Immutable
data class LugMark(val light: LugLight, val description: String = "")

/** One strike on the head. A new [id] starts a new ripple. */
@Immutable
data class Strike(val id: Long = 0, val strength: Float = 0f)

/**
 * The instrument itself, seen from above: head, hoop and lugs under one warm light. Every main screen
 * uses it, with the hoop as the gauge or the lugs as points of light.
 *
 * @param needle position from -1 (flat) to 1 (sharp) on the gauge along the top of the hoop
 */
@Composable
fun DrumView(
    modifier: Modifier = Modifier,
    lugs: List<LugMark> = emptyList(),
    activeLug: Int? = null,
    strike: Strike = Strike(),
    strikeAtLug: Int? = null,
    needle: Float? = null,
    showGauge: Boolean = false,
    glow: Float = 1f,
    numbered: Boolean = false,
    maxDiameter: Dp = 560.dp,
    onLugClick: ((Int) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    BoxWithConstraints(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        val diameter = min(min(maxWidth, maxHeight), maxDiameter)
        Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
            DrumCanvas(lugs, activeLug, strike, strikeAtLug, needle, showGauge, glow, numbered)
            Box(
                Modifier.size(diameter * (if (lugs.isEmpty()) 0.78f else 0.56f)).padding(4.dp),
                contentAlignment = Alignment.Center,
                content = content,
            )
            if (onLugClick != null) {
                val target = 52.dp
                lugs.forEachIndexed { index, lug ->
                    val angle = lugAngle(index, lugs.size)
                    val radius = diameter / 2 * LUG_RADIUS
                    Box(
                        Modifier
                            .offset(radius * cos(angle).toFloat(), radius * sin(angle).toFloat())
                            .size(target)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = false),
                                role = Role.Button,
                            ) { onLugClick(index) }
                            .semantics {
                                contentDescription = lug.description
                                selected = index == activeLug
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun DrumCanvas(
    lugs: List<LugMark>,
    activeLug: Int?,
    strike: Strike,
    strikeAtLug: Int?,
    needle: Float?,
    showGauge: Boolean,
    glow: Float,
    numbered: Boolean,
) {
    val colors = LocalStageColors.current
    val number = MaterialTheme.colorScheme.onSurfaceVariant
    val activeNumber = MaterialTheme.colorScheme.primary
    val ripple = remember { Animatable(1f) }
    LaunchedEffect(strike.id) {
        if (strike.id > 0) {
            ripple.snapTo(0f)
            ripple.animateTo(1f, tween(620, easing = LinearOutSlowInEasing))
        }
    }
    // Previews and screenshot tests need a picture that stands still.
    val pulse = if (activeLug == null || LocalInspectionMode.current) 0.5f else {
        val transition = rememberInfiniteTransition(label = "active lug")
        transition.animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse").value
    }
    val needleAt by animateFloatAsState(needle ?: 0f, spring(dampingRatio = 0.7f, stiffness = 260f), label = "needle")
    val measurer = rememberTextMeasurer()

    Canvas(Modifier.fillMaxSize()) {
        val radius = size.minDimension / 2
        drawHoop(radius, colors)
        drawHead(radius * HEAD_RADIUS, colors, glow, 1 - ripple.value, strike.strength)
        if (ripple.value < 1f) drawRipple(radius, lugs.size, strikeAtLug, ripple.value, strike.strength, colors)
        if (showGauge) drawGauge(radius, needle?.let { needleAt }, colors)
        lugs.forEachIndexed { index, lug ->
            val angle = lugAngle(index, lugs.size)
            val at = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (radius * LUG_RADIUS)
            drawLug(at, radius, angle, lug.light, if (index == activeLug) pulse else null, colors)
            if (numbered) {
                val style = TextStyle(
                    fontFamily = NumeralFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (radius * 0.105f).toSp(),
                    color = if (index == activeLug) activeNumber else number,
                )
                val text = measurer.measure((index + 1).toString(), style)
                val spot = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (radius * 0.72f)
                drawText(text, topLeft = spot - Offset(text.size.width / 2f, text.size.height / 2f))
            }
        }
    }
}

private fun DrawScope.drawHoop(radius: Float, colors: StageColors) {
    if (colors.isDark) {
        drawCircle(
            Brush.radialGradient(
                0.9f to colors.light.copy(alpha = 0.16f),
                1f to Color.Transparent,
                center = center - Offset(0f, radius * 0.05f),
                radius = radius * 1.08f,
            ),
            radius = radius * 1.08f,
        )
    }
    // Brushed metal: the light comes from above, so the top and bottom edges catch it.
    // A vertical gradient, because a sweep gradient leaves a bright seam on some graphics chips.
    val metal = Brush.verticalGradient(
        0.000f to lerp(colors.hoopBright, colors.lightSoft, if (colors.isDark) 0.45f else 0f),
        0.025f to colors.hoopBright,
        0.500f to colors.hoopDark,
        0.975f to lerp(colors.hoopDark, colors.hoopBright, 0.35f),
        1.000f to lerp(colors.hoopDark, colors.hoopBright, 0.5f),
        startY = center.y - radius,
        endY = center.y + radius,
    )
    val width = radius * 0.13f
    drawCircle(metal, radius = radius - width / 2 - radius * 0.01f, style = Stroke(width))
    drawCircle(colors.hoopDark.copy(alpha = 0.9f), radius = radius * 0.858f, style = Stroke(radius * 0.012f))
    drawCircle(colors.hoopBright.copy(alpha = 0.55f), radius = radius * 0.985f, style = Stroke(radius * 0.006f))
}

private fun DrawScope.drawHead(radius: Float, colors: StageColors, glow: Float, flash: Float, strength: Float) {
    val lift = (flash * flash * strength * 0.5f).coerceIn(0f, 0.5f)
    val inner = lerp(colors.headCenter, if (colors.isDark) colors.light else colors.lightSoft, lift * 0.45f)
    drawCircle(
        Brush.radialGradient(
            0f to lerp(colors.headEdge, inner, glow.coerceIn(0f, 1f)),
            0.55f to lerp(colors.headEdge, inner, 0.55f * glow.coerceIn(0f, 1f)),
            1f to colors.headEdge,
            center = center - Offset(0f, radius * 0.35f),
            radius = radius * 1.35f,
        ),
        radius = radius,
    )
    // Edge of the collar and of the coating.
    drawCircle(colors.mark.copy(alpha = 0.22f), radius = radius * 0.955f, style = Stroke(radius * 0.006f))
    drawCircle(colors.mark.copy(alpha = 0.10f), radius = radius * 0.9f, style = Stroke(radius * 0.05f))
}

private fun DrawScope.drawRipple(radius: Float, lugCount: Int, atLug: Int?, progress: Float, strength: Float, colors: StageColors) {
    val origin = if (atLug == null || lugCount == 0) center else {
        val angle = lugAngle(atLug, lugCount)
        center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (radius * 0.66f)
    }
    val reach = radius * HEAD_RADIUS
    val clip = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, reach)) }
    drawContext.canvas.save()
    drawContext.canvas.clipPath(clip)
    for (ring in 0..2) {
        val local = progress - ring * 0.14f
        if (local <= 0f) continue
        val alpha = (1 - local) * (1 - local) * strength * (0.75f - ring * 0.2f)
        drawCircle(
            colors.light.copy(alpha = alpha.coerceIn(0f, 1f)),
            radius = reach * (if (atLug == null) 1f else 1.5f) * local,
            center = origin,
            style = Stroke(radius * (0.035f - 0.02f * local)),
        )
    }
    drawContext.canvas.restore()
}

/** Ticks along the top of the hoop, lit from the middle out to the current deviation. */
private fun DrawScope.drawGauge(radius: Float, needle: Float?, colors: StageColors) {
    val steps = 10
    for (step in -steps..steps) {
        val at = step / steps.toFloat()
        val major = step % 5 == 0
        val lit = needle != null && (if (needle >= 0) at in -0.01f..needle + 0.02f else at in needle - 0.02f..0.01f)
        rotate(at * GAUGE_SWEEP) {
            drawLine(
                color = if (lit) colors.light else colors.mark.copy(alpha = 0.7f),
                start = center - Offset(0f, radius * (if (major) 0.89f else 0.905f)),
                end = center - Offset(0f, radius * (if (major) 0.97f else 0.955f)),
                strokeWidth = radius * (if (lit) 0.018f else 0.010f),
                cap = StrokeCap.Round,
            )
        }
    }
    if (needle != null) {
        rotate(needle.coerceIn(-1f, 1f) * GAUGE_SWEEP) {
            val tip = center - Offset(0f, radius * 0.835f)
            drawCircle(
                Brush.radialGradient(listOf(colors.light.copy(alpha = 0.55f), Color.Transparent), center = tip, radius = radius * 0.15f),
                radius = radius * 0.15f,
                center = tip,
            )
            val marker = Path().apply {
                moveTo(tip.x, tip.y - radius * 0.035f)
                lineTo(tip.x - radius * 0.032f, tip.y + radius * 0.03f)
                lineTo(tip.x + radius * 0.032f, tip.y + radius * 0.03f)
                close()
            }
            drawPath(marker, colors.light)
        }
    }
}

private fun DrawScope.drawLug(at: Offset, radius: Float, angle: Double, light: LugLight, pulse: Float?, colors: StageColors) {
    val r = radius * 0.062f
    val lit = light == LugLight.GOOD || light == LugLight.LIT
    if (pulse != null) {
        val halo = r * (2.1f + 0.7f * pulse)
        drawCircle(Brush.radialGradient(listOf(colors.light.copy(alpha = 0.55f), Color.Transparent), at, halo * 1.25f), halo * 1.25f, at)
        drawCircle(colors.light, r * 1.75f, at, style = Stroke(r * 0.26f))
    } else if (lit) {
        drawCircle(Brush.radialGradient(listOf(colors.light.copy(alpha = 0.5f), Color.Transparent), at, r * 2.6f), r * 2.6f, at)
    }
    // Seat of the tension rod.
    drawCircle(if (colors.isDark) Color(0xFF0B0907) else Color(0xFF4D463C), r * 1.3f, at)
    when (light) {
        LugLight.GOOD, LugLight.LIT -> {
            drawCircle(colors.light, r, at)
            drawCircle(if (colors.isDark) Color(0xFFFFF3DC) else Color(0xFFFFE0B0), r * 0.5f, at)
        }
        LugLight.OFF -> rotate((angle * 180 / PI).toFloat(), at) {
            val side = r * 1.05f
            drawRect(colors.lugOff, at - Offset(side / 2, side / 2), Size(side, side))
        }
        LugLight.LOW, LugLight.HIGH -> {
            val tint = if (colors.isDark) colors.light else Color(0xFFFFC26B)
            drawCircle(tint, r * 1.12f, at, style = Stroke(r * 0.2f))
            val direction = if (light == LugLight.LOW) -1 else 1
            val mark = Path().apply {
                moveTo(at.x - r * 0.48f, at.y - direction * r * 0.22f)
                lineTo(at.x, at.y + direction * r * 0.32f)
                lineTo(at.x + r * 0.48f, at.y - direction * r * 0.22f)
            }
            drawPath(mark, tint, style = Stroke(r * 0.26f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Lug 0 sits at the top, the rest follow clockwise. */
private fun lugAngle(index: Int, count: Int): Double = -PI / 2 + 2 * PI * index / count

private const val HEAD_RADIUS = 0.85f
private const val LUG_RADIUS = 0.925f
private const val GAUGE_SWEEP = 62f
