package app.absentmotion.ai.pro

import android.content.Context
import android.graphics.Bitmap
import app.absentmotion.R
import app.absentmotion.ai.ProModel
import app.absentmotion.i18n.AppText
import kotlin.math.exp
import kotlin.math.roundToInt

internal object ProMatte {
    private const val SIDE = 1024
    private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val STD = floatArrayOf(0.229f, 0.224f, 0.225f)

    fun matte(context: Context, source: Bitmap, threads: Int): Bitmap {
        val model = ProModel.Matte
        model.verify(context)
        val scaled = Bitmap.createScaledBitmap(source, SIDE, SIDE, true)
        val pixels = IntArray(SIDE * SIDE)
        scaled.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
        if (scaled !== source) scaled.recycle()
        val input = FloatArray(3 * SIDE * SIDE)
        for (i in pixels.indices) {
            val pixel = pixels[i]
            input[i] = (((pixel shr 16) and 0xFF) / 255f - MEAN[0]) / STD[0]
            input[SIDE * SIDE + i] = (((pixel shr 8) and 0xFF) / 255f - MEAN[1]) / STD[1]
            input[2 * SIDE * SIDE + i] = ((pixel and 0xFF) / 255f - MEAN[2]) / STD[2]
        }
        val mask = FloatArray(SIDE * SIDE)
        OnnxSession(model.file(context, model.files[0].name).path, "input_image", threads).use { net ->
            val count = net.run(input, longArrayOf(1, 3, SIDE.toLong(), SIDE.toLong()), mask)
            check(count == mask.size) { AppText.get(R.string.ai_model_failed) }
        }
        var logits = false
        for (value in mask) {
            if (value < -0.001f || value > 1.001f) {
                logits = true
                break
            }
        }
        val gray = IntArray(SIDE * SIDE)
        for (i in mask.indices) {
            val raw = mask[i]
            val alpha = (if (logits) 1f / (1f + exp(-raw)) else raw).coerceIn(0f, 1f)
            gray[i] = (alpha * 255f).roundToInt() shl 24
        }
        val alpha = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        alpha.setPixels(gray, 0, SIDE, 0, 0, SIDE, SIDE)
        val sized = Bitmap.createScaledBitmap(alpha, source.width, source.height, true)
        if (sized !== alpha) alpha.recycle()
        val alphas = IntArray(source.width * source.height)
        sized.getPixels(alphas, 0, source.width, 0, 0, source.width, source.height)
        sized.recycle()
        val out = checkNotNull(source.copy(Bitmap.Config.ARGB_8888, true)) { AppText.get(R.string.ai_cannot_save_image) }
        val row = IntArray(source.width)
        for (y in 0 until source.height) {
            out.getPixels(row, 0, source.width, 0, y, source.width, 1)
            for (x in row.indices) row[x] = (row[x] and 0x00FFFFFF) or (alphas[y * source.width + x] and 0xFF000000.toInt())
            out.setPixels(row, 0, source.width, 0, y, source.width, 1)
        }
        out.setHasAlpha(true)
        out.isPremultiplied = false
        return out
    }
}
