package app.absentmotion.ai.pro

import android.content.Context
import android.graphics.Bitmap
import app.absentmotion.ai.AiProgress
import app.absentmotion.ai.ProEngine
import java.io.File

internal object AndroidProEngine : ProEngine {
    override val ready: Boolean
        get() = runCatching { Class.forName("ai.onnxruntime.OrtEnvironment") }.isSuccess

    private fun threads(): Int = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)

    override suspend fun matte(context: Context, bitmap: Bitmap): Bitmap = ProMatte.matte(context, bitmap, threads())

    override suspend fun restoreFaces(context: Context, bitmap: Bitmap): Bitmap = ProFaces.restore(context, bitmap, threads())

    override suspend fun separateStems(context: Context, uri: String, out: List<File>, progress: AiProgress): List<Int> =
        ProStems.separate(context, uri, out, progress)
}
