package app.absentmotion.ai.pro

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import android.media.FaceDetector
import app.absentmotion.R
import app.absentmotion.ai.FaceBox
import app.absentmotion.ai.ProModel
import app.absentmotion.ai.featherWeight
import app.absentmotion.ai.mixArgb
import app.absentmotion.ai.trackFaces
import app.absentmotion.i18n.AppText
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal object ProFaces {
    private const val SIDE = 512
    private const val DETECT_SIDE = 640f
    private const val MAX_FACES = 4
    private const val MIN_CONFIDENCE = 0.3f
    private const val CROP = 1.7f

    fun restore(context: Context, source: Bitmap, threads: Int): Bitmap {
        val model = ProModel.Faces
        model.verify(context)
        val out = checkNotNull(source.copy(Bitmap.Config.ARGB_8888, true)) { AppText.get(R.string.ai_cannot_save_image) }
        val faces = detect(source)
        check(faces.isNotEmpty()) { AppText.get(R.string.ai_pro_no_face) }
        OnnxSession(model.file(context, model.files[0].name).path, "input", threads).use { net ->
            for (face in faces) {
                val side = (face.side * CROP).roundToInt().coerceIn(32, min(source.width, source.height))
                val x0 = (face.cx - side / 2f).roundToInt().coerceIn(0, source.width - side)
                val y0 = (face.cy - side / 2f).roundToInt().coerceIn(0, source.height - side)
                val crop = Bitmap.createBitmap(source, x0, y0, side, side)
                val scaled = Bitmap.createScaledBitmap(crop, SIDE, SIDE, true)
                if (scaled !== crop) crop.recycle()
                val pixels = IntArray(SIDE * SIDE)
                scaled.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
                scaled.recycle()
                val input = FloatArray(3 * SIDE * SIDE)
                for (i in pixels.indices) {
                    val pixel = pixels[i]
                    input[i] = (((pixel shr 16) and 0xFF) / 255f - 0.5f) * 2f
                    input[SIDE * SIDE + i] = (((pixel shr 8) and 0xFF) / 255f - 0.5f) * 2f
                    input[2 * SIDE * SIDE + i] = ((pixel and 0xFF) / 255f - 0.5f) * 2f
                }
                val restored = FloatArray(3 * SIDE * SIDE)
                val count = net.run(input, longArrayOf(1, 3, SIDE.toLong(), SIDE.toLong()), restored)
                check(count == restored.size) { AppText.get(R.string.ai_model_failed) }
                val result = IntArray(SIDE * SIDE)
                for (i in result.indices) {
                    val r = (((restored[i] + 1f) / 2f).coerceIn(0f, 1f) * 255f).roundToInt()
                    val g = (((restored[SIDE * SIDE + i] + 1f) / 2f).coerceIn(0f, 1f) * 255f).roundToInt()
                    val b = (((restored[2 * SIDE * SIDE + i] + 1f) / 2f).coerceIn(0f, 1f) * 255f).roundToInt()
                    result[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
                val patch = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
                patch.setPixels(result, 0, SIDE, 0, 0, SIDE, SIDE)
                val sized = Bitmap.createScaledBitmap(patch, side, side, true)
                patch.recycle()
                val blend = IntArray(side * side)
                sized.getPixels(blend, 0, side, 0, 0, side, side)
                sized.recycle()
                val row = IntArray(side)
                for (y in 0 until side) {
                    out.getPixels(row, 0, side, x0, y0 + y, side, 1)
                    for (x in 0 until side) row[x] = mixArgb(row[x], blend[y * side + x], featherWeight(x, y, side, side))
                    out.setPixels(row, 0, side, x0, y0 + y, side, 1)
                }
            }
        }
        return out
    }

    private fun detect(source: Bitmap): List<FaceBox> {
        val k = min(1f, DETECT_SIDE / max(source.width, source.height).toFloat())
        val w = max(2, (source.width * k).toInt() and 1.inv())
        val h = max(2, (source.height * k).toInt() and 1.inv())
        val scaled = Bitmap.createScaledBitmap(source, w, h, true)
        val rgb = scaled.copy(Bitmap.Config.RGB_565, false)
        if (scaled !== source) scaled.recycle()
        try {
            val faces = arrayOfNulls<FaceDetector.Face>(MAX_FACES)
            val count = FaceDetector(rgb.width, rgb.height, MAX_FACES).findFaces(rgb, faces)
            val mid = PointF()
            val toFrame = source.width.toFloat() / w
            return trackFaces(mutableListOf(), faces.take(count).filterNotNull().filter { it.confidence() >= MIN_CONFIDENCE }.map { face ->
                face.getMidPoint(mid)
                val eyes = face.eyesDistance()
                FaceBox(mid.x * toFrame, (mid.y + eyes * 0.25f) * toFrame, eyes * toFrame * 3.2f)
            })
        } finally {
            rgb.recycle()
        }
    }
}
