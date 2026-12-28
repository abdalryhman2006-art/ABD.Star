// Modified for ABD.Star on 2026-12-28: the header is ABD.Star with its star, and tapping it plays the approved star flourish.
// Modified for ABD.Star on 2026-12-28: the Neon theme draws the name as a glass pill with a pink neon rim, a halo, an orbiting ring, a specular sweep and sparkles.
package app.absentmotion.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.absentmotion.library.AppSettings
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.Themes
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal const val HomeTitleWord = "ABD.Star"

private val StarPink = Color(0xFFE6007E)
private val StarPurple = Color(0xFF8B5CF6)
private val Sparkle = Color(0xFFFFD6EC)

private const val REST_MS = 240f
private const val BLOOM_MS = 1000f
private const val TOTAL_MS = 1800f
private const val SPARKLES = 12

private val NeonPink = Color(0xFFFF2D6E)
private val NeonRimLight = Color(0xFFFFA6C4)
private val NeonSilver = Color(0xFFFFFFFF)
private val NeonInk = Color(0xFF2A0A16)
private val NeonTwinkle = Color(0xFFFFE3EE)
private val PillHeight = 38.dp

@Composable
internal fun HomeTitle(settings: AppSettings) {
    if (settings.theme == Themes.NEON) NeonTitle(settings.neonMotion, settings.neonDarkText) else PlainTitle()
}

@Composable
private fun PlainTitle() {
    val style = LocalTextStyle.current.merge(TextStyle(color = Am.Navy, fontSize = 22.sp, fontWeight = FontWeight.Medium))
    val at = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box {
        Canvas(Modifier.matchParentSize()) {
            val ms = at.value
            if (ms <= REST_MS) return@Canvas
            val phase = ((ms - REST_MS) / (BLOOM_MS - REST_MS)).coerceIn(0f, 1f)
            val glow = (if (phase < 0.22f) phase / 0.22f else 1f - (phase - 0.22f) / 0.78f).coerceIn(0f, 1f)
            val reach = size.width * (0.42f + 0.35f * phase)
            drawCircle(
                Brush.radialGradient(
                    listOf(StarPink.copy(alpha = 0.34f * glow), StarPink.copy(alpha = 0f)),
                    center = center,
                    radius = reach,
                ),
                radius = reach,
                center = center,
            )
            val spread = (if (phase < 0.3f) phase / 0.3f else 1f).coerceIn(0f, 1f)
            val fade = (1f - phase).coerceIn(0f, 1f)
            val step = size.height * 0.9f
            for (i in 0 until SPARKLES) {
                val angle = (i * (2.0 * PI / SPARKLES)) - PI / 2
                val distance = step * (0.35f + 0.55f * spread) * (if (i % 2 == 0) 1f else 0.72f)
                val dot = (size.height * 0.055f) * (1f - 0.5f * phase)
                drawCircle(
                    Sparkle.copy(alpha = 0.85f * fade),
                    radius = dot,
                    center = Offset(center.x + (distance * cos(angle)).toFloat(), center.y + (distance * sin(angle)).toFloat()),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                HomeTitleWord,
                Modifier.pointerInput(Unit) {
                    detectTapGestures {
                        if (!at.isRunning) scope.launch {
                            at.snapTo(0f)
                            at.animateTo(TOTAL_MS, tween(TOTAL_MS.toInt(), easing = LinearEasing))
                            at.snapTo(0f)
                        }
                    }
                },
                style = style,
            )
            Spacer(Modifier.width(6.dp))
            Canvas(Modifier.size(22.dp)) {
                val ms = at.value
                val phase = if (ms <= REST_MS) 0f else ((ms - REST_MS) / (BLOOM_MS - REST_MS)).coerceIn(0f, 1f)
                val bounce = if (phase <= 0f || phase >= 1f) 0f else sin(PI * phase).toFloat()
                val scale = 1f + 0.42f * bounce
                val tint = if (bounce <= 0f) StarPink else lerp(StarPink, StarPurple, bounce * 0.85f)
                val radius = (size.minDimension / 2f) * scale
                drawPath(starPath(center, radius), tint)
            }
        }
    }
}

private class Phases(val sweep: Float, val orbit: Float, val twinkle: Float)

@Composable
private fun neonPhases(motion: Boolean): Phases {
    if (!motion) return remember { Phases(sweep = 0.62f, orbit = 0f, twinkle = 0.5f) }
    val transition = rememberInfiniteTransition(label = "neon")
    val sweep by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(6200, easing = LinearEasing)), label = "sweep")
    val orbit by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "orbit")
    val twinkle by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse), label = "twinkle")
    return Phases(sweep, orbit, twinkle)
}

@Composable
private fun NeonTitle(motion: Boolean, darkText: Boolean) {
    val phases = neonPhases(motion)
    val style = LocalTextStyle.current.merge(
        TextStyle(
            color = if (darkText) NeonInk else NeonSilver,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            shadow = if (darkText) Shadow(Color(0x33FFFFFF), Offset(0f, 1f), 2f) else Shadow(Color(0x99000000), Offset(0f, 2f), 6f),
        ),
    )
    Box(
        Modifier
            .height(PillHeight)
            .drawBehind { neonPill(phases.sweep, phases.orbit, phases.twinkle, darkText) },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(Modifier.padding(horizontal = 26.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("ABD", style = style)
                Spacer(Modifier.width(9.dp))
                Canvas(Modifier.size(18.dp)) {
                    val glow = size.minDimension * 0.95f
                    drawCircle(
                        Brush.radialGradient(listOf(NeonPink.copy(alpha = 0.55f), NeonPink.copy(alpha = 0f)), center = center, radius = glow),
                        radius = glow,
                        center = center,
                    )
                    drawPath(starPath(center, size.minDimension * 0.52f), NeonPink)
                    drawPath(starPath(center, size.minDimension * 0.30f), Color(0xFFFFD3E2).copy(alpha = 0.75f))
                }
                Spacer(Modifier.width(9.dp))
                Text("Star", style = style)
            }
        }
    }
}

private fun DrawScope.neonPill(sweep: Float, orbit: Float, twinkle: Float, darkText: Boolean) {
    val u = 1.dp.toPx()
    val w = size.width
    val h = size.height
    val radius = h / 2f
    val pill = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, CornerRadius(radius, radius))) }

    for (i in 0..5) {
        val spread = u * (1.5f + 1.7f * i)
        drawRoundRect(
            color = NeonPink.copy(alpha = 0.085f - 0.012f * i),
            topLeft = Offset(-spread, -spread),
            size = Size(w + spread * 2f, h + spread * 2f),
            cornerRadius = CornerRadius(radius + spread, radius + spread),
            style = Stroke(width = u * 2.2f),
        )
    }

    drawPath(pill, Color(0x0E000000))
    val glass = if (darkText) listOf(Color(0xC8FFFFFF), Color(0xA0FFFFFF), Color(0xB4FFFFFF)) else listOf(Color(0x74FFFFFF), Color(0x3EFFFFFF), Color(0x5AFFFFFF))
    drawPath(pill, Brush.verticalGradient(glass))
    val inset = u * 1.3f
    drawRoundRect(
        Color(0x59FFFFFF), Offset(inset, inset), Size((w - inset * 2f).coerceAtLeast(0f), (h - inset * 2f).coerceAtLeast(0f)),
        CornerRadius(radius, radius), style = Stroke(u * 0.9f),
    )
    drawRoundRect(NeonPink, Offset(0f, 0f), Size(w, h), CornerRadius(radius, radius), style = Stroke(u * 1.6f))
    val inner = u * 1.9f
    drawRoundRect(NeonRimLight.copy(alpha = 0.7f), Offset(inner, inner), Size((w - inner * 2f).coerceAtLeast(0f), (h - inner * 2f).coerceAtLeast(0f)), CornerRadius(radius, radius), style = Stroke(u * 0.7f))

    clipPath(pill) {
        val band = w * 0.38f
        val x = -band + (w + band * 2f) * sweep
        rotate(16f, pivot = Offset(w / 2f, h / 2f)) {
            drawRect(
                Brush.horizontalGradient(listOf(Color.Transparent, Color(0x4DFFFFFF), Color.Transparent), startX = x, endX = x + band),
                topLeft = Offset(x, -h),
                size = Size(band, h * 3f),
            )
        }
    }

    val a = w * 0.52f
    val b = h * 0.70f
    rotate(-7f, pivot = Offset(w / 2f, h / 2f)) {
        val segments = 96
        for (i in 0 until segments) {
            val t0 = (i / segments.toFloat() + orbit) * 2f * PI.toFloat()
            val t1 = ((i + 1) / segments.toFloat() + orbit) * 2f * PI.toFloat()
            val light = ((cos(t0 - 0.9f) + 1f) / 2f)
            val alpha = 0.02f + 0.16f * light * light
            drawLine(
                Color.White.copy(alpha = alpha),
                Offset(w / 2f + a * cos(t0), h / 2f + b * sin(t0)),
                Offset(w / 2f + a * cos(t1), h / 2f + b * sin(t1)),
                strokeWidth = u * 0.8f,
            )
        }
    }

    val sparks = listOf(0.13f to 0.30f, 0.24f to 0.72f, 0.61f to 0.26f, 0.83f to 0.68f, 0.44f to 0.18f, 0.70f to 0.82f)
    sparks.forEachIndexed { i, (fx, fy) ->
        val pulse = 0.42f + 0.58f * abs(sin(twinkle * PI.toFloat() + i * 0.85f))
        val dot = h * 0.026f * (0.55f + 0.75f * pulse)
        drawCircle(NeonTwinkle.copy(alpha = 0.65f * pulse), dot, Offset(w * fx, h * fy))
    }
}

private fun starPath(middle: Offset, outer: Float): Path {
    val inner = outer * 0.42f
    val path = Path()
    for (point in 0 until 10) {
        val radius = if (point % 2 == 0) outer else inner
        val angle = (-PI / 2) + point * PI / 5
        val x = middle.x + (radius * cos(angle)).toFloat()
        val y = middle.y + (radius * sin(angle)).toFloat()
        if (point == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
