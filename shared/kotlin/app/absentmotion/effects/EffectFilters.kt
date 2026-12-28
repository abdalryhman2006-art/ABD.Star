package app.absentmotion.effects

import app.absentmotion.model.XmlNode
import org.json.JSONObject

/**
 * One entry of shared/assets/effects/filters.json: a named look that is a saved set of values for an
 * existing colour effect. The file is data only, so a new filter is a new row, not new code.
 */
data class EffectFilter(
    val id: String,
    val name: String,
    val nameAr: String,
    val effect: String,
    val slug: String,
    val thumb: String,
    val params: Map<String, String>,
) {
    fun name(arabic: Boolean): String = if (arabic && nameAr.isNotBlank()) nameAr else name
}

internal fun parseFilters(text: String): List<EffectFilter> = runCatching {
    val items = JSONObject(text).optJSONArray("items") ?: return emptyList()
    List(items.length()) { index ->
        val row = items.getJSONObject(index)
        val params = row.optJSONObject("params")?.let { values ->
            values.keys().asSequence().associateWith { key -> values.optString(key) }
        }.orEmpty()
        EffectFilter(
            id = row.getString("id"),
            name = row.getString("name"),
            nameAr = row.optString("name_ar"),
            effect = row.getString("effect"),
            slug = row.getString("slug"),
            thumb = row.optString("thumb"),
            params = params,
        )
    }.filter { it.params.isNotEmpty() && it.effect.isNotBlank() }
}.getOrDefault(emptyList())

/** The effect instance this filter would add, with its values already written in. */
fun EffectFilter.node(catalog: EffectCatalog, lengthMs: Int = 2000): XmlNode? {
    val definition = catalog.find("absent.$effect") ?: return null
    if (!definition.available) return null
    val preset = EffectPreset(name, params, emptyMap(), slug)
    return runCatching { definition.instance(preset, lengthMs) }.getOrNull()
}
