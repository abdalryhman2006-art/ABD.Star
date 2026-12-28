// Added for ABD.Star on 2026-12-28: a 1080x1080 share card for a preset QR, so what he posts is a card, not a bare code.
package app.absentmotion.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import app.absentmotion.platform.Context
import kotlin.math.cos
import kotlin.math.sin

private const val CARD = 1080

/** How many cards have been exported, kept across runs. */
internal fun nextPresetCardNumber(context: Context): Int {
    val prefs = context.getSharedPreferences("abdstar.preset.cards", 0)
    val next = prefs.getInt("count", 0) + 1
    prefs.edit().putInt("count", next).apply()
    return next
}

internal fun presetCardNumber(context: Context): Int = context.getSharedPreferences("abdstar.preset.cards", 0).getInt("count", 0)

private fun starPath(cx: Float, cy: Float, radius: Float, inner: Float): Path {
    val path = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) radius else radius * inner
        val a = (-90.0 + i * 36.0) * Math.PI / 180.0
        val x = cx + (r * cos(a)).toFloat()
        val y = cy + (r * sin(a)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/** Draws the share card. Returns null when the payload cannot be encoded at all. */
internal fun renderPresetCard(payload: String, name: String, handles: List<String>, number: Int): Bitmap? = runCatching {
    val matrix = QRCodeWriter().encode(
        payload, BarcodeFormat.QR_CODE, 0, 0,
        mapOf(EncodeHintType.MARGIN to 0, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M),
    )
    val bitmap = Bitmap.createBitmap(CARD, CARD, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val pink = Color.parseColor("#FF2E7E")
    val violet = Color.parseColor("#8B5CF6")

    canvas.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 0f, CARD.toFloat(), Color.parseColor("#111117"), Color.parseColor("#0B0B10"), Shader.TileMode.CLAMP) })
    paint.shader = RadialGradient(120f, 120f, 620f, Color.argb(32, 255, 46, 126), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, CARD.toFloat(), CARD.toFloat(), paint)
    paint.shader = RadialGradient(960f, 120f, 620f, Color.argb(34, 139, 92, 246), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, CARD.toFloat(), CARD.toFloat(), paint)
    paint.shader = null

    val bold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    val black = Typeface.create("sans-serif-black", Typeface.BOLD)

    // Wordmark, box y 39..192, x 56..1022: star, then ABD. in white and Star in the brand gradient.
    val wordSize = 175f
    paint.typeface = black
    paint.textSize = wordSize
    val starRadius = wordSize * 0.30f
    val starCx = 56f + starRadius + 6f
    val starCy = (39f + 192f) / 2f
    paint.color = pink
    canvas.drawPath(starPath(starCx, starCy, starRadius, 0.45f), paint)
    val textX = starCx + starRadius + wordSize * 0.18f
    paint.typeface = black
    paint.textSize = wordSize
    val baseline = starCy - (paint.descent() + paint.ascent()) / 2f
    paint.color = Color.WHITE
    canvas.drawText("ABD.", textX, baseline, paint)
    val abWidth = paint.measureText("ABD.")
    paint.shader = LinearGradient(textX + abWidth, baseline - wordSize, textX + abWidth, baseline, pink, violet, Shader.TileMode.CLAMP)
    canvas.drawText("Star", textX + abWidth, baseline, paint)
    paint.shader = null

    // Name line, bottom-anchored at y 520, shrinking until it fits 900px.
    var nameSize = 86f
    paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    paint.textSize = nameSize
    while (nameSize > 40f && paint.measureText(name) > 900f) {
        nameSize -= 2f
        paint.textSize = nameSize
    }
    paint.color = Color.WHITE
    paint.textAlign = Paint.Align.CENTER
    canvas.drawText(name, CARD / 2f, 520f, paint)

    // Optional handle lines under the name.
    paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    paint.textSize = 46f
    paint.color = Color.parseColor("#9898A6")
    var handleY = 520f + 18f + 46f
    handles.filter { it.isNotBlank() }.take(2).forEach { line ->
        canvas.drawText(line, CARD / 2f, handleY, paint)
        handleY += 46f + 12f
    }
    paint.textAlign = Paint.Align.LEFT

    // Number chip.
    val chipTop = 540f
    val chipH = 66f
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.SANS_SERIF; textSize = 30f; color = Color.parseColor("#A0A0AF") }
    val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 32f; color = Color.parseColor("#FF96BE") }
    val label = "الإعداد"
    val numberText = "#$number"
    val pad = 34f
    val gap = 26f
    val chipW = pad + labelPaint.measureText(label) + gap + numberPaint.measureText(numberText) + pad
    val chipLeft = (CARD - chipW) / 2f
    val chip = RectF(chipLeft, chipTop, chipLeft + chipW, chipTop + chipH)
    paint.shader = null
    paint.color = Color.parseColor("#1A1A22")
    canvas.drawRoundRect(chip, 33f, 33f, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 2f
    paint.color = Color.parseColor("#2D2D38")
    canvas.drawRoundRect(chip, 33f, 33f, paint)
    paint.style = Paint.Style.FILL
    val chipBaseline = chipTop + chipH / 2f - (labelPaint.descent() + labelPaint.ascent()) / 2f
    canvas.drawText(label, chipLeft + pad, chipBaseline, labelPaint)
    canvas.drawText(numberText, chipLeft + pad + labelPaint.measureText(label) + gap, chipTop + chipH / 2f - (numberPaint.descent() + numberPaint.ascent()) / 2f, numberPaint)

    // Icon tile with the star.
    val tile = RectF(56f, 630f, 56f + 390f, 630f + 392f)
    paint.shader = LinearGradient(tile.left, tile.top, tile.right, tile.bottom, pink, violet, Shader.TileMode.CLAMP)
    canvas.drawRoundRect(tile, 76f, 76f, paint)
    paint.shader = null
    paint.color = Color.WHITE
    canvas.drawPath(starPath(tile.centerX(), tile.centerY(), 98f, 0.45f), paint)

    // QR panel and modules.
    val panel = RectF(640f, 642f, 640f + 374f, 642f + 374f)
    paint.color = Color.WHITE
    canvas.drawRoundRect(panel, 18f, 18f, paint)
    paint.color = Color.parseColor("#0C0C10")
    val modules = matrix.width
    val cell = 25f * 12f / modules
    val gridSize = cell * modules
    val gx = panel.centerX() - gridSize / 2f
    val gy = panel.centerY() - gridSize / 2f
    for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
        if (matrix[x, y]) canvas.drawRect(gx + x * cell, gy + y * cell, gx + (x + 1) * cell + 0.4f, gy + (y + 1) * cell + 0.4f, paint)
    }

    // Scan line, right edge at 1014, centre y 1050.
    val scanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.SANS_SERIF; textSize = 24f }
    val scanLabel = "امسح بواسطة"
    val scanBrand = "ABD.Star"
    scanPaint.color = Color.parseColor("#A0A0AF")
    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 24f; color = Color.WHITE }
    val totalW = scanPaint.measureText(scanLabel) + 8f + brandPaint.measureText(scanBrand)
    var sx = 1014f - totalW
    canvas.drawText(scanLabel, sx, 1050f + 8f, scanPaint)
    sx += scanPaint.measureText(scanLabel) + 8f
    canvas.drawText(scanBrand, sx, 1050f + 8f, brandPaint)

    bitmap
}.getOrNull()
