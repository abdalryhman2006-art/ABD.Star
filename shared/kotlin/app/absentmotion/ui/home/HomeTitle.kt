// Modified for ABD.Star on 2026-12-28: the title is always ABD.Star; tapping plays a small star flourish instead of the upstream word trick.
package app.absentmotion.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.absentmotion.ui.theme.Am
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

internal const val HomeTitleWord = "ABD.Star"

private val StarPink = Color(0xFFE6007E)

@Composable
internal fun HomeTitle() {
    val style = LocalTextStyle.current.merge(TextStyle(color = Am.Navy, fontSize = 22.sp, fontWeight = FontWeight.Medium))
    val at = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box {
        Text(
            HomeTitleWord,
            Modifier.pointerInput(Unit) {
                detectTapGestures {
                    if (!at.isRunning) scope.launch {
                        at.snapTo(0f)
                        at.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
                        at.snapTo(0f)
                    }
                }
            },
            style = style,
        )
        Canvas(Modifier.matchParentSize()) {
            val progress = at.value
            if (progress <= 0f || progress >= 1f) return@Canvas
            val grow = (progress / 0.32f).coerceIn(0f, 1f)
            val fade = if (progress < 0.62f) 1f else (1f - (progress - 0.62f) / 0.38f).coerceIn(0f, 1f)
            val radius = size.height * 0.78f * (0.35f + 0.65f * grow)
            rotate(degrees = -40f + 110f * progress, pivot = center) {
                drawPath(starPath(center, radius), StarPink.copy(alpha = fade))
            }
        }
    }
}

private fun starPath(middle: Offset, outer: Float): Path {
    val inner = outer * 0.42f
    val path = Path()
    for (point in 0 until 10) {
        val radius = if (point % 2 == 0) outer else inner
        val angle = (-Math.PI / 2) + point * Math.PI / 5
        val x = middle.x + (radius * cos(angle)).toFloat()
        val y = middle.y + (radius * sin(angle)).toFloat()
        if (point == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
