package app.absentmotion.ai

import android.content.Context
import android.graphics.Bitmap
import java.io.File

internal interface ProEngine {
    val ready: Boolean
    suspend fun matte(context: Context, bitmap: Bitmap): Bitmap
    suspend fun restoreFaces(context: Context, bitmap: Bitmap): Bitmap
    suspend fun separateStems(context: Context, uri: String, out: List<File>, progress: AiProgress): List<Int>
}

internal object ProEngineHost {
    @Volatile var engine: ProEngine? = null

    val ready: Boolean get() = engine?.ready == true

    fun usable(context: Context, model: ProModel): Boolean = ready && model.installed(context) && aiRam(context) >= model.ramBytes
}
