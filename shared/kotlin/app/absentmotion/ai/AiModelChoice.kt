package app.absentmotion.ai

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.absentmotion.globalState

/**
 * The model tier picked in the AI panel header.
 *
 * Each tool uses it as its own default quality when that tool has a model in
 * that tier, and keeps its usual default where it has not. Helium is the
 * default because it is the lightest tier and it is what the panel shows
 * before anyone picks anything.
 */
internal object AiModelChoice {
    private const val KEY = "aiModelTier"
    private const val FILE = "settings"

    var chosen by globalState { mutableStateOf(AiTier.Helium) }
        private set

    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        chosen = prefs(context).getString(KEY, null)
            ?.let { name -> AiTier.entries.firstOrNull { it.name == name } } ?: AiTier.Helium
    }

    fun choose(context: Context, tier: AiTier) {
        loaded = true
        chosen = tier
        prefs(context).edit().putString(KEY, tier.name).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Everything the tool can run in code, in the order the badges show it. */
    fun available(action: AiAction): List<AiTier> = when (action) {
        AiAction.Background -> listOf(AiTier.Helium, AiTier.Photon, AiTier.Xenon)
        AiAction.Noise -> listOf(AiTier.Helium)
        AiAction.Smooth -> listOf(AiTier.Helium, AiTier.Photon)
        AiAction.Enhance -> listOf(AiTier.Helium, AiTier.Xenon)
        AiAction.Remove -> listOf(AiTier.Helium, AiTier.Photon)
        AiAction.Split -> listOf(AiTier.Photon)
        AiAction.Stems -> listOf(AiTier.Photon, AiTier.Xenon)
        AiAction.Depth -> listOf(AiTier.Photon)
        AiAction.Video, AiAction.Reverse, AiAction.Fix -> emptyList()
    }

    /** The tier the tool falls back to when the chosen one is not its own. */
    fun own(action: AiAction): AiTier? = when (action) {
        AiAction.Background -> AiTier.Photon
        AiAction.Noise -> AiTier.Helium
        AiAction.Smooth -> AiTier.Photon
        AiAction.Enhance -> AiTier.Helium
        AiAction.Remove -> AiTier.Photon
        AiAction.Split -> AiTier.Photon
        AiAction.Stems -> AiTier.Photon
        AiAction.Depth -> AiTier.Photon
        AiAction.Video, AiAction.Reverse, AiAction.Fix -> null
    }

    /**
     * The tier [action] will actually run with. A tier the tool offers but
     * cannot reach from its own dialog is not used: the Pro cut-out is one,
     * because the background dialog rewrites its quality on every open.
     */
    fun used(action: AiAction, tier: AiTier = chosen): AiTier? {
        if (action == AiAction.Background && tier == AiTier.Xenon) return AiTier.Photon
        return if (tier in available(action)) tier else own(action)
    }

    /** Bytes of every model a tier covers, for the sizes in the header list. */
    fun bytes(tier: AiTier): Long = when (tier) {
        AiTier.Xenon -> ProModel.entries.sumOf { it.bytes }
        else -> AiModel.entries.filter { it.tier == tier }.sumOf { it.bytes }
    }
}
