package app.absentmotion.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import app.absentmotion.R
import app.absentmotion.i18n.AppText
import app.absentmotion.media.decodePicture
import app.absentmotion.model.MediaDeclaration
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

internal object ProRestore {
    val offered: Boolean get() = ProEngineHost.ready

    suspend fun install(context: Context, progress: (Float) -> Unit) {
        if (!ProModel.Faces.installed(context)) ProModel.Faces.download(context, progress)
    }

    suspend fun run(context: Context, uri: String, original: MediaDeclaration?, limit: Int, progress: AiProgress): AiMedia {
        val engine = checkNotNull(ProEngineHost.engine) { AppText.get(R.string.ai_runtime_unavailable) }
        val model = ProModel.Faces
        model.verify(context)
        check(aiRam(context) >= model.ramBytes) { AppText.get(R.string.ai_phone_cannot) }
        var bitmap: Bitmap? = null
        var file: java.io.File? = null
        var success = false
        try {
            file = aiFile(context, "png")
            progress(0f, AppText.get(R.string.ai_loading_model))
            val turn = original?.orientation ?: 0
            val stored = decode(context, Uri.parse(uri), limit.coerceAtLeast(1))
            bitmap = stored
            val picture = stored.turned(turn).also { if (it !== stored) { bitmap = it; stored.recycle() } }
            coroutineContext.ensureActive()
            progress(0.2f, AppText.get(R.string.ai_enhance))
            val restored = engine.restoreFaces(context, picture)
            if (restored !== picture) { bitmap = restored; picture.recycle() }
            coroutineContext.ensureActive()
            progress(0.9f, AppText.get(R.string.ai_cannot_save_image))
            val result = restored.turned(360 - turn).also { if (it !== restored) { bitmap = it; restored.recycle() } }
            file.outputStream().use { check(result.compress(Bitmap.CompressFormat.PNG, 100, it)) { AppText.get(R.string.ai_cannot_save_image) } }
            coroutineContext.ensureActive()
            return aiMedia(context, file, "image/png", mapOf("width" to "${result.width}", "height" to "${result.height}",
                "orientation" to "${original?.orientation ?: 0}")).also { success = true }
        } finally {
            bitmap?.recycle()
            if (!success) file?.delete()
        }
    }

    private fun decode(context: Context, uri: Uri, limit: Int): Bitmap {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        check(bounds.outWidth > 0 && bounds.outHeight > 0) { AppText.get(R.string.ai_cannot_read_image) }
        val decoded = checkNotNull(decodePicture(resolver, uri, matteLimit(bounds.outWidth, bounds.outHeight, limit), keepOutOfMemory = true)) { AppText.get(R.string.ai_cannot_decode_image) }
        if (decoded.isMutable && decoded.config == Bitmap.Config.ARGB_8888) return decoded
        return try { checkNotNull(decoded.copy(Bitmap.Config.ARGB_8888, true)) { AppText.get(R.string.ai_cannot_decode_image) } } finally { decoded.recycle() }
    }
}
