package app.absentmotion.ui.editor.effects

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import app.absentmotion.ai.AiAction

/**
 * The AI panel glyphs. Every tile draws on the same 24 unit grid with one
 * stroke weight, one cap and one join, so the nine read as one set.
 */
private const val GRID = 24f
private const val WEIGHT = 1.75f
private const val GLYPH_SHARE = 0.62f

private fun DrawScope.glyphScale() = size.minDimension * GLYPH_SHARE

private fun DrawScope.strokeWidth(unit: Float) = unit * WEIGHT

private fun DrawScope.at(unit: Float, x: Float, y: Float): Offset {
    val side = unit * GRID
    return Offset((size.width - side) / 2 + x * unit, (size.height - side) / 2 + y * unit)
}

private fun DrawScope.stroke(unit: Float, dash: Boolean = false) = Stroke(
    width = strokeWidth(unit),
    cap = StrokeCap.Round,
    join = StrokeJoin.Round,
    pathEffect = if (dash) PathEffect.dashPathEffect(floatArrayOf(unit * 2.4f, unit * 1.7f), 0f) else null,
)

private fun DrawScope.line(unit: Float, x1: Float, y1: Float, x2: Float, y2: Float) =
    drawLine(Color.White, at(unit, x1, y1), at(unit, x2, y2), strokeWidth(unit), StrokeCap.Round)

private fun DrawScope.disc(unit: Float, cx: Float, cy: Float, r: Float, alpha: Float = 1f) =
    drawCircle(Color.White.copy(alpha = alpha), unit * r, at(unit, cx, cy))

private fun DrawScope.trail(unit: Float, points: List<Pair<Float, Float>>, close: Boolean = false): Path =
    Path().apply {
        points.forEachIndexed { index, (x, y) ->
            val point = at(unit, x, y)
            if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        }
        if (close) close()
    }

/** Four point star, the app's "enhance" mark. */
private fun DrawScope.sparkle(unit: Float, cx: Float, cy: Float, reach: Float, waist: Float, alpha: Float = 1f) {
    val path = Path().apply {
        val top = at(unit, cx, cy - reach)
        val right = at(unit, cx + reach, cy)
        val bottom = at(unit, cx, cy + reach)
        val left = at(unit, cx - reach, cy)
        moveTo(top.x, top.y)
        quadraticTo(at(unit, cx + waist, cy - waist).x, at(unit, cx + waist, cy - waist).y, right.x, right.y)
        quadraticTo(at(unit, cx + waist, cy + waist).x, at(unit, cx + waist, cy + waist).y, bottom.x, bottom.y)
        quadraticTo(at(unit, cx - waist, cy + waist).x, at(unit, cx - waist, cy + waist).y, left.x, left.y)
        quadraticTo(at(unit, cx - waist, cy - waist).x, at(unit, cx - waist, cy - waist).y, top.x, top.y)
        close()
    }
    drawPath(path, Color.White.copy(alpha = alpha))
}

internal fun DrawScope.drawAiGlyph(action: AiAction?) {
    val unit = glyphScale() / GRID
    when (action) {
        AiAction.Background -> {
            drawRoundRect(Color.White, topLeft = at(unit, 3f, 3f), size = Size(unit * 18f, unit * 18f),
                cornerRadius = CornerRadius(unit * 4f), style = stroke(unit, dash = true))
            disc(unit, 12f, 9.6f, 2.7f)
            drawPath(trail(unit, listOf(7.2f, 17.6f, 7.2f, 16.2f, 9.4f, 13.6f, 12f, 13.2f, 14.6f, 13.6f, 16.8f, 16.2f, 16.8f, 17.6f), close = true), Color.White)
        }
        AiAction.Noise -> {
            val heights = listOf(0.9f, 1.9f, 3.1f, 4.4f, 2.6f, 1.6f, 0.8f)
            heights.forEachIndexed { index, half ->
                val x = 4.5f + index * 2.5f
                line(unit, x, 12f - half, x, 12f + half)
            }
        }
        AiAction.Video -> {
            drawRoundRect(Color.White, topLeft = at(unit, 3f, 4.5f), size = Size(unit * 18f, unit * 15f),
                cornerRadius = CornerRadius(unit * 3.5f), style = stroke(unit))
            drawPath(trail(unit, listOf(9.4f, 8.6f, 15.4f, 12f, 9.4f, 15.4f), close = true), Color.White)
            disc(unit, 6.4f, 7.6f, 0.85f, 0.9f)
            disc(unit, 6.4f, 16.4f, 0.85f, 0.9f)
        }
        AiAction.Smooth -> {
            for ((index, radius) in listOf(3.4f, 6.2f, 9f).withIndex()) {
                drawArc(Color.White.copy(alpha = 0.95f - index * 0.18f), startAngle = -62f, sweepAngle = 124f, useCenter = false,
                    topLeft = at(unit, 5f - radius, 12f - radius), size = Size(unit * radius * 2, unit * radius * 2), style = stroke(unit))
            }
            drawPath(trail(unit, listOf(12.6f, 9f, 18.4f, 12f, 12.6f, 15f), close = true), Color.White)
        }
        AiAction.Enhance -> {
            sparkle(unit, 10.6f, 13.2f, 6.4f, 2.6f)
            sparkle(unit, 17.4f, 6.6f, 3.1f, 1.3f, 0.9f)
        }
        AiAction.Remove -> {
            // eraser: one bar tilted across the tile, split by its collar, a wiped trail behind it
            rotate(-32f, pivot = Offset(size.width / 2, size.height / 2)) {
                drawRoundRect(Color.White, topLeft = at(unit, 5.4f, 8.8f), size = Size(unit * 13.2f, unit * 6.4f),
                    cornerRadius = CornerRadius(unit * 3.2f), style = stroke(unit))
                line(unit, 11.6f, 8.8f, 11.6f, 15.2f)
            }
            sparkle(unit, 19f, 6.6f, 2.5f, 1.05f, 0.9f)
        }
        AiAction.Split -> {
            for (index in 0..2) {
                val lift = index * 3.6f
                drawPath(trail(unit, listOf(12f, 4.6f + lift, 19.2f, 8.8f + lift, 12f, 13f + lift, 4.8f, 8.8f + lift), close = true),
                    Color.White.copy(alpha = 0.95f - index * 0.2f), style = stroke(unit))
            }
        }
        AiAction.Stems -> {
            drawRoundRect(Color.White, topLeft = at(unit, 8.4f, 3.6f), size = Size(unit * 4.6f, unit * 8.4f),
                cornerRadius = CornerRadius(unit * 2.3f), style = stroke(unit))
            line(unit, 6f, 12f, 6f, 14.2f)
            line(unit, 6f, 14.2f, 9f, 14.2f)
            line(unit, 4f, 20.4f, 20f, 3.6f)
            line(unit, 17.4f, 8.6f, 17.4f, 15.4f)
            disc(unit, 15.9f, 15.6f, 1.6f)
            line(unit, 13.2f, 18.6f, 15.4f, 18.6f)
        }
        AiAction.Depth -> {
            drawRoundRect(Color.White.copy(alpha = 0.55f), topLeft = at(unit, 4.2f, 8.2f), size = Size(unit * 12.6f, unit * 12.2f),
                cornerRadius = CornerRadius(unit * 2.4f), style = stroke(unit))
            drawRoundRect(Color.White, topLeft = at(unit, 8.4f, 3.8f), size = Size(unit * 12.6f, unit * 12.2f),
                cornerRadius = CornerRadius(unit * 2.4f), style = stroke(unit))
            disc(unit, 12.6f, 8f, 1.1f, 0.95f)
            drawPath(trail(unit, listOf(9.4f, 15.2f, 13f, 11.2f, 16.2f, 14.6f, 18.6f, 12.2f, 18.6f, 15.4f)), Color.White.copy(alpha = 0.9f), style = stroke(unit))
        }
        AiAction.Reverse, AiAction.Fix, null -> Unit
    }
}
