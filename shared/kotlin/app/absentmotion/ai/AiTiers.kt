package app.absentmotion.ai

import android.content.Context
import androidx.annotation.StringRes
import app.absentmotion.R

enum class AiTier(@StringRes val title: Int) {
    Helium(R.string.ai_tier_helium),
    Photon(R.string.ai_tier_photon),
    Xenon(R.string.ai_tier_xenon),
}

internal val AiModel.tier: AiTier get() = when (this) {
    AiModel.SmoothLow, AiModel.Detail, AiModel.Grain, AiModel.Cartoon, AiModel.CutoutSmall, AiModel.Noise, AiModel.RemoveLight -> AiTier.Helium
    else -> AiTier.Photon
}

internal val AiModel.version: Int get() = 1

internal object ModelVersions {
    private const val FILE = "ai_model_versions"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun installed(context: Context, key: String): Int? = prefs(context).getInt(key, 0).takeIf { it > 0 }

    fun record(context: Context, key: String, version: Int) {
        prefs(context).edit().putInt(key, version).apply()
    }

    fun forget(context: Context, key: String) {
        prefs(context).edit().remove(key).apply()
    }

    fun outdated(context: Context, key: String, version: Int): Boolean = (installed(context, key) ?: version) < version

    fun keepCurrent(context: Context, key: String, version: Int) {
        if (installed(context, key) == null) record(context, key, version)
    }
}

internal fun AiModel.outdated(context: Context): Boolean = installed(context) && ModelVersions.outdated(context, folder, version)

internal fun AiModel.keepVersion(context: Context) = ModelVersions.keepCurrent(context, folder, version)
