package app.absentmotion.ai

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import app.absentmotion.R
import app.absentmotion.globalState
import app.absentmotion.i18n.AppText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

internal const val PRO_MODEL_RELEASE = "https://github.com/abdalryhman2006-art/ABD.Star/releases/download/ai-models-pro-1/"

internal enum class ProModel(val folder: String, @StringRes val title: Int, val licence: String, val version: Int, val ramBytes: Long, val files: List<ModelFile>) {
    Matte("pro-matte-birefnet-lite", R.string.ai_pro_cutout, "BiRefNet Lite (MIT)", 1, 1_500_000_000L, listOf(
        ModelFile("birefnet-lite-fp16.onnx", PRO_MODEL_RELEASE + "birefnet-lite-fp16.onnx", 114_538_221,
            "d39b897ceb16ae654c1731f3dba0cf9b368d9cae74b5a57459b455cc8bfec402"))),
    Faces("pro-faces-gfpgan-1.4", R.string.ai_pro_faces, "GFPGAN 1.4 (Apache-2.0)", 1, 1_200_000_000L, listOf(
        ModelFile("gfpgan-1.4.onnx", PRO_MODEL_RELEASE + "gfpgan-1.4.onnx", 340_299_087,
            "accc4757b26bdb89b32b4d3500d4f79c9dff97c1dd7c7104bf9dcb95e3311385"))),
    Stems("pro-stems-htdemucs", R.string.ai_pro_stems, "htdemucs (MIT)", 1, 2_500_000_000L, listOf(
        ModelFile("htdemucs.onnx", PRO_MODEL_RELEASE + "htdemucs.onnx", 316_446_953,
            "68d0bf16428ef66e692cdff8a9ccf28f1ef3f69440d57e58605a4cc55fcc5e74")));

    val bytes: Long get() = files.sumOf { it.bytes }
    val tier: AiTier get() = AiTier.Xenon

    fun dir(context: Context) = File(context.filesDir, "models/ai/$folder")
    fun file(context: Context, name: String) = File(dir(context), name)
    fun installed(context: Context) = files.all { file(context, it.name).let { stored -> stored.isFile && stored.length() == it.bytes } }
    fun onDisk(context: Context): Long = dir(context).listFiles()?.sumOf { it.length() } ?: 0L
    fun outdated(context: Context): Boolean = installed(context) && ModelVersions.outdated(context, folder, version)
    fun keepVersion(context: Context) = ModelVersions.keepCurrent(context, folder, version)

    fun delete(context: Context) {
        dir(context).deleteRecursively()
        ModelVersions.forget(context, folder)
        revision++
    }

    fun verify(context: Context) {
        for (f in files) {
            val target = file(context, f.name)
            val intact = target.isFile && target.length() == f.bytes && try {
                target.inputStream().use(CaptionModel::sha256) == f.sha256
            } catch (_: IOException) {
                false
            }
            if (!intact) {
                target.delete()
                ModelVersions.forget(context, folder)
                error(AppText.get(R.string.ai_model_broken))
            }
        }
    }

    suspend fun download(context: Context, progress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val dir = dir(context)
        check(dir.isDirectory || dir.mkdirs()) { AppText.get(R.string.ai_cannot_create_model_storage) }
        val total = bytes.toFloat()
        var before = 0L
        for (f in files) {
            val target = file(context, f.name)
            if (target.length() != f.bytes || target.inputStream().use(CaptionModel::sha256) != f.sha256) {
                target.delete()
                try {
                    fetch(f, target, { ensureActive() }) { progress((before + it * f.bytes) / total) }
                } catch (_: IOException) {
                    error(AppText.get(R.string.ai_model_download_failed))
                }
            }
            before += f.bytes
            progress(before / total)
        }
        ModelVersions.record(context, folder, version)
        revision++
    }

    companion object {
        var revision by globalState { mutableIntStateOf(0) }

        fun of(tier: AiTier) = entries.filter { it.tier == tier }
    }
}
