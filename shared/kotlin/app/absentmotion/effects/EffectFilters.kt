package app.absentmotion.effects

import app.absentmotion.model.XmlNode
import org.json.JSONObject

/**
 * One row of shared/assets/effects/filters.json: a named look that is a set of values for an existing
 * colour effect, plus the parameters a strength slider drives. The file is data only, so a new filter
 * is a new row, not new code.
 */
data class EffectFilter(
    val id: String,
    val name: String,
    val nameAr: String,
    val familyAr: String,
    val effect: String,
    val slug: String,
    val thumb: String,
    val params: Map<String, String>,
    val strengthParams: List<String> = emptyList(),
    val strengthDefault: Float = 1f,
) {
    fun name(arabic: Boolean): String = if (arabic && nameAr.isNotBlank()) nameAr else name

    val hasStrength: Boolean get() = strengthParams.isNotEmpty()

    /** The values this filter writes at the given strength: the listed parameters scale, the rest stay put. */
    fun values(strength: Float): Map<String, String> {
        val level = strength.coerceIn(0f, 1f)
        if (strengthParams.isEmpty()) return params
        return params.mapValues { (key, value) ->
            if (key !in strengthParams) return@mapValues value
            val base = value.toFloatOrNull() ?: return@mapValues value
            val scaled = base * level
            if (scaled == scaled.toInt().toFloat() && base == base.toInt().toFloat()) scaled.toInt().toString() else scaled.toString()
        }
    }
}

internal fun parseFilters(text: String): List<EffectFilter> = runCatching {
    val items = JSONObject(text).optJSONArray("items") ?: return emptyList()
    List(items.length()) { index ->
        val row = items.getJSONObject(index)
        val params = row.optJSONObject("params")?.let { values ->
            values.keys().asSequence().associateWith { key -> values.optString(key) }
        }.orEmpty()
        val strength = row.optJSONObject("strength")
        EffectFilter(
            id = row.getString("id"),
            name = row.getString("name"),
            nameAr = row.optString("name_ar"),
            familyAr = row.optString("family_ar"),
            effect = row.getString("effect"),
            slug = row.getString("slug"),
            thumb = row.optString("thumb"),
            params = params,
            strengthParams = strength?.optJSONArray("params")?.let { list -> List(list.length()) { list.getString(it) } }.orEmpty(),
            strengthDefault = strength?.optDouble("default", 1.0)?.toFloat() ?: 1f,
        )
    }.filter { it.params.isNotEmpty() && it.effect.isNotBlank() }
}.getOrDefault(emptyList())

/** The effect instance this filter would add, with its values already written in at the given strength. */
fun EffectFilter.node(catalog: EffectCatalog, strength: Float = strengthDefault, lengthMs: Int = 2000): XmlNode? {
    val definition = catalog.find("absent.$effect") ?: return null
    if (!definition.available) return null
    val preset = EffectPreset(name, values(strength), emptyMap(), slug)
    return runCatching { definition.instance(preset, lengthMs) }.getOrNull()
}

fun loadFilters(context: app.absentmotion.platform.Context): List<EffectFilter> =
    runCatching { context.assets.open("effects/filters.json").bufferedReader().use { it.readText() } }.map(::parseFilters).getOrDefault(emptyList())
