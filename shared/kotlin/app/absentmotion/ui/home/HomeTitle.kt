// Modified for ABD.Star on 2026-12-28: the header is ABD.Star with its star, and tapping it plays the approved star flourish.
package app.absentmotion.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.absentmotion.ui.theme.Am
import kotlinx.coroutines.launch
import kotlin.math.PI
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

@Composable
internal fun HomeTitle() {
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
