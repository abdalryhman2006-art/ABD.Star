// Modified for ABD.Star on 2026-12-28: add a bounded, metadata-only preset QR codec.
package app.absentmotion.library

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater

const val ABD_STAR_PRESET_QR_PREFIX = "ABDSTAR:v1:"
const val ABD_STAR_PRESET_QR_MAX_BYTES = 1800
private const val MAX_COMPRESSED_BYTES = 4096
private const val MAX_DECOMPRESSED_BYTES = 8192
private const val APP = "ABD.Star"
private const val SCHEMA = 1

/** Only serialisable preset metadata is accepted; media bytes and references have no representation here. */
data class AbdStarPresetKeyframe(val time: Float, val value: String)
data class AbdStarPresetMetadata(
    val title: String,
    val layerKind: String,
    val effects: Map<String, String> = emptyMap(),
    val transform: Map<String, String> = emptyMap(),
    val keyframes: List<AbdStarPresetKeyframe> = emptyList(),
    val color: String? = null,
    val settings: Map<String, String> = emptyMap(),
)

sealed interface AbdStarPresetQrEncodeResult {
    data class Success(val payload: String) : AbdStarPresetQrEncodeResult
    data class Oversized(
        val encodedBytes: Int,
        val fallbackJson: String,
        val fileName: String = "ABD-Star-preset.abdpreset",
        val maxBytes: Int = ABD_STAR_PRESET_QR_MAX_BYTES,
    ) : AbdStarPresetQrEncodeResult
    data class Rejected(val error: AbdStarPresetQrError) : AbdStarPresetQrEncodeResult
}

sealed class AbdStarPresetQrError(message: String) : IllegalArgumentException(message) {
    data object InvalidPrefix : AbdStarPresetQrError("unsupported ABD.Star QR prefix")
    data object UnsupportedSchema : AbdStarPresetQrError("unsupported ABD.Star QR schema")
    data object WrongApp : AbdStarPresetQrError("QR belongs to another app")
    data object MalformedJson : AbdStarPresetQrError("malformed preset metadata JSON")
    data object MissingRequiredField : AbdStarPresetQrError("required preset metadata field is missing")
    data object ForbiddenMedia : AbdStarPresetQrError("media URIs, media bytes, and raw media are not allowed")
    data object CompressedLimit : AbdStarPresetQrError("compressed QR payload exceeds the safety limit")
    data object DecompressedLimit : AbdStarPresetQrError("decompressed QR payload exceeds the safety limit")
    data object CorruptCompression : AbdStarPresetQrError("compressed QR payload is corrupt")
    data object Oversized : AbdStarPresetQrError("preset metadata exceeds the safe QR size")
}

sealed interface AbdStarPresetQrDecodeResult {
    data class Success(val metadata: AbdStarPresetMetadata) : AbdStarPresetQrDecodeResult
    data class Failure(val error: AbdStarPresetQrError) : AbdStarPresetQrDecodeResult
}

fun encodeAbdStarPresetQr(metadata: AbdStarPresetMetadata): AbdStarPresetQrEncodeResult {
    val json = runCatching { metadata.toJson() }.getOrElse { return AbdStarPresetQrEncodeResult.Rejected(it.asQrError()) }
    val compressed = deflate(json.toString().toByteArray(Charsets.UTF_8))
    val encoded = ABD_STAR_PRESET_QR_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)
    val bytes = encoded.toByteArray(Charsets.UTF_8).size
    return if (bytes > ABD_STAR_PRESET_QR_MAX_BYTES) AbdStarPresetQrEncodeResult.Oversized(bytes, json.toString()) else AbdStarPresetQrEncodeResult.Success(encoded)
}

/** Returns the same metadata JSON used inside the QR, suitable for sharing as a .abdpreset file. */
fun abdStarPresetFallbackJson(metadata: AbdStarPresetMetadata): String = metadata.toJson().toString()

fun decodeAbdStarPresetQr(payload: String): AbdStarPresetQrDecodeResult = try {
    decodeAbdStarPresetQrUnsafe(payload)
} catch (e: AbdStarPresetQrError) {
    AbdStarPresetQrDecodeResult.Failure(e)
} catch (_: Throwable) {
    AbdStarPresetQrDecodeResult.Failure(AbdStarPresetQrError.MalformedJson)
}

private fun decodeAbdStarPresetQrUnsafe(payload: String): AbdStarPresetQrDecodeResult {
    if (!payload.startsWith(ABD_STAR_PRESET_QR_PREFIX)) return AbdStarPresetQrDecodeResult.Failure(AbdStarPresetQrError.InvalidPrefix)
    if (payload.toByteArray(Charsets.UTF_8).size > ABD_STAR_PRESET_QR_MAX_BYTES) return AbdStarPresetQrDecodeResult.Failure(AbdStarPresetQrError.Oversized)
    val encoded = payload.removePrefix(ABD_STAR_PRESET_QR_PREFIX)
    val compressed = runCatching { Base64.getUrlDecoder().decode(encoded) }.getOrElse { return AbdStarPresetQrDecodeResult.Failure(AbdStarPresetQrError.CorruptCompression) }
    if (compressed.isEmpty() || compressed.size > MAX_COMPRESSED_BYTES) return AbdStarPresetQrDecodeResult.Failure(AbdStarPresetQrError.CompressedLimit)
    val json = try { inflateBounded(compressed).toString(Charsets.UTF_8) } catch (e: AbdStarPresetQrError) { return AbdStarPresetQrDecodeResult.Failure(e) }
    val metadata = try { JSONObject(json).toMetadata() } catch (e: AbdStarPresetQrError) { return AbdStarPresetQrDecodeResult.Failure(e) } catch (_: Exception) { return AbdStarPresetQrDecodeResult.Failure(AbdStarPresetQrError.MalformedJson) }
    return AbdStarPresetQrDecodeResult.Success(metadata)
}

private fun AbdStarPresetMetadata.toJson() = JSONObject().apply {
    put("app", APP); put("schemaVersion", SCHEMA); put("title", title); put("layerKind", layerKind)
    put("effects", JSONObject(effects)); put("transform", JSONObject(transform))
    put("keyframes", JSONArray().also { array -> keyframes.forEach { array.put(JSONObject().put("time", it.time.toDouble()).put("value", it.value)) } })
    put("color", color ?: JSONObject.NULL); put("settings", JSONObject(settings))
}.also { validateJson(it) }

private fun JSONObject.toMetadata(): AbdStarPresetMetadata {
    if (optString("app", "") != APP) throw AbdStarPresetQrError.WrongApp
    if (optInt("schemaVersion", -1) != SCHEMA) throw AbdStarPresetQrError.UnsupportedSchema
    validateJson(this)
    val required = listOf("title", "layerKind", "effects", "transform", "keyframes", "color", "settings")
    if (required.any { !has(it) }) throw AbdStarPresetQrError.MissingRequiredField
    val frames = getJSONArray("keyframes")
    return AbdStarPresetMetadata(
        getString("title"), getString("layerKind"), stringMap(getJSONObject("effects")), stringMap(getJSONObject("transform")),
        (0 until frames.length()).map { frame -> val item = frames.getJSONObject(frame); AbdStarPresetKeyframe(item.getDouble("time").toFloat(), item.getString("value")) },
        if (isNull("color")) null else getString("color"), stringMap(getJSONObject("settings")),
    )
}

private fun stringMap(json: JSONObject): Map<String, String> = json.keys().asSequence().associateWith { key -> json.getString(key) }

private val ForbiddenKeys = setOf("uri", "url", "path", "file", "media", "bytes", "raw", "bitmap", "blob", "base64", "data", "content", "video", "audio")
private val ForbiddenEndings = setOf("uri", "url", "path", "media", "bytes", "bitmap", "blob", "base64")
private val UriLike = Regex("^(content|file|android\\.resource|https?|data|asset):", RegexOption.IGNORE_CASE)

private fun validateJson(value: Any?, depth: Int = 0) {
    if (depth > 8) throw AbdStarPresetQrError.MalformedJson
    when (value) {
        is JSONObject -> value.keys().asSequence().forEach { key ->
            val lower = key.lowercase()
            if (lower in ForbiddenKeys || ForbiddenEndings.any { lower.endsWith(it) }) throw AbdStarPresetQrError.ForbiddenMedia
            validateJson(value.get(key), depth + 1)
        }
        is JSONArray -> for (i in 0 until value.length()) validateJson(value.get(i), depth + 1)
        is String -> if (UriLike.containsMatchIn(value)) throw AbdStarPresetQrError.ForbiddenMedia
    }
}

private fun deflate(bytes: ByteArray): ByteArray = ByteArrayOutputStream().use { output ->
    val deflater = Deflater(Deflater.BEST_COMPRESSION)
    deflater.setInput(bytes); deflater.finish()
    val buffer = ByteArray(1024)
    while (!deflater.finished()) output.write(buffer, 0, deflater.deflate(buffer))
    deflater.end(); output.toByteArray()
}

private fun inflateBounded(bytes: ByteArray): ByteArray {
    val inflater = Inflater(); inflater.setInput(bytes)
    val output = ByteArrayOutputStream(); val buffer = ByteArray(1024)
    try {
        while (!inflater.finished()) {
            val count = inflater.inflate(buffer)
            if (count == 0 && (inflater.needsDictionary() || inflater.needsInput())) throw AbdStarPresetQrError.CorruptCompression
            if (output.size() + count > MAX_DECOMPRESSED_BYTES) throw AbdStarPresetQrError.DecompressedLimit
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    } catch (e: AbdStarPresetQrError) { throw e } catch (_: Exception) { throw AbdStarPresetQrError.CorruptCompression } finally { inflater.end() }
}

private fun Throwable.asQrError(): AbdStarPresetQrError = this as? AbdStarPresetQrError ?: AbdStarPresetQrError.MalformedJson
