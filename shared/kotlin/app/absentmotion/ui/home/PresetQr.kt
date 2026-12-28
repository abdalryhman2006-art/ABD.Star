// Modified for ABD.Star on 2026-12-28: export a preset as an ABD.Star QR code, import one back, and fall back to a .abdpreset file when it does not fit.
package app.absentmotion.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.absentmotion.R
import app.absentmotion.export.MediaStoreExport
import app.absentmotion.library.AbdStarPresetKeyframe
import app.absentmotion.library.AbdStarPresetMetadata
import app.absentmotion.library.AbdStarPresetQrDecodeResult
import app.absentmotion.library.AbdStarPresetQrEncodeResult
import app.absentmotion.library.PresetStore
import app.absentmotion.library.SavedPreset
import app.absentmotion.library.decodeAbdStarPresetQr
import app.absentmotion.library.encodeAbdStarPresetQr
import app.absentmotion.model.Layer
import app.absentmotion.model.Scene
import app.absentmotion.model.XmlNode
import app.absentmotion.platform.Context
import app.absentmotion.platform.LocalContext
import app.absentmotion.platform.Toast
import app.absentmotion.platform.sheetDialogProperties
import app.absentmotion.ui.theme.Am
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The preset's own settings, reduced to the metadata the QR carries. Never any media. */
internal fun presetMetadata(preset: SavedPreset): AbdStarPresetMetadata {
    val layer = preset.layer
    val node = layer?.node
    val effects = node?.children.orEmpty()
        .filter { it.name == "effect" }
        .associate { effect ->
            val id = effect["id"] ?: "effect"
            id to effect.attrs.filterKeys { it != "id" }.entries.joinToString("&") { "${it.key}=${it.value}" }
        }
    val transformNode = node?.child("transform")
    val transform = transformNode?.children.orEmpty()
        .filter { it.name != "kf" }
        .mapNotNull { part -> part["value"]?.let { part.name to it } }
        .toMap()
    val frames = transformNode?.children.orEmpty()
        .flatMap { part -> part.children.filter { it.name == "kf" }.map { frame -> AbdStarPresetKeyframe(frame["t"]?.toFloatOrNull() ?: 0f, frame["v"] ?: "") } }
    return AbdStarPresetMetadata(
        title = preset.title,
        layerKind = layer?.kind ?: "shape",
        effects = effects,
        transform = transform,
        keyframes = frames,
        color = node?.get("color"),
        settings = mapOf(
            "width" to preset.scene.width.toString(),
            "height" to preset.scene.height.toString(),
            "fps" to preset.scene.fps.toString(),
        ),
    )
}

/** Rebuilds a one-layer preset scene from what the QR carried. */
internal fun importedPreset(metadata: AbdStarPresetMetadata): Scene {
    val base = Scene.create(
        metadata.title,
        metadata.settings["width"]?.toIntOrNull() ?: 1080,
        metadata.settings["height"]?.toIntOrNull() ?: 1920,
        metadata.settings["fps"]?.toIntOrNull() ?: 30,
        0,
    )
    val transform = XmlNode(
        "transform",
        emptyMap(),
        metadata.transform.map { (name, value) -> XmlNode(name, mapOf("value" to value)) } +
            metadata.keyframes.map { frame -> XmlNode("kf", mapOf("t" to frame.time.toString(), "v" to frame.value)) },
    )
    val effects = metadata.effects.map { (id, params) ->
        XmlNode("effect", buildMap { put("id", id); params.split("&").filter { it.isNotBlank() }.forEach { pair -> val at = pair.indexOf('='); if (at > 0) put(pair.substring(0, at), pair.substring(at + 1)) } })
    }
    val layer = XmlNode(
        "layer",
        buildMap {
            put("id", "1")
            put("kind", metadata.layerKind)
            put("label", metadata.title)
            put("startTime", "0")
            put("endTime", "3000")
            metadata.color?.let { put("color", it) }
        },
        listOf(transform) + effects,
    )
    return Scene(base.node.with("type", "preset")).add(Layer(layer))
}

internal fun saveImportedPreset(context: Context, metadata: AbdStarPresetMetadata): Boolean = runCatching {
    PresetStore(context).save(importedPreset(metadata))
    app.absentmotion.ui.export.PresetSharing.revision++
}.isSuccess

/** Handles a scanned or read code. Returns true when the text was an ABD.Star preset, handled or rejected with a message. */
internal fun handlePresetQr(context: Context, text: String): Boolean {
    val result = decodeAbdStarPresetQr(text)
    if (result is AbdStarPresetQrDecodeResult.Failure && !text.startsWith("ABDSTAR:")) return false
    val message = when (result) {
        is AbdStarPresetQrDecodeResult.Success -> if (saveImportedPreset(context, result.metadata)) {
            context.getString(R.string.preset_qr_imported, result.metadata.title)
        } else {
            context.getString(R.string.preset_qr_import_failed)
        }
        is AbdStarPresetQrDecodeResult.Failure -> context.getString(R.string.preset_qr_import_failed)
    }
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    return true
}

@Composable
internal fun PresetQrDialog(preset: SavedPreset, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val result = remember(preset.id) { encodeAbdStarPresetQr(presetMetadata(preset)) }
    Dialog(onClose, sheetDialogProperties()) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Am.Card).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.preset_qr_export_title, preset.title), color = Am.HomeInk, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            when (result) {
                is AbdStarPresetQrEncodeResult.Success -> {
                    QrCode(result.payload, Modifier.size(260.dp))
                    Text(stringResource(R.string.preset_qr_export_hint), color = Am.HomeMid, fontSize = 13.sp)
                }
                is AbdStarPresetQrEncodeResult.Oversized -> {
                    Text(
                        stringResource(R.string.preset_qr_too_big, result.encodedBytes.toString(), result.maxBytes.toString()),
                        color = Am.HomeInk, fontSize = 14.sp, lineHeight = 20.sp,
                    )
                    QrAction(stringResource(R.string.preset_qr_save_file)) {
                        scope.launch {
                            val message = withContext(Dispatchers.IO) {
                                runCatching {
                                    MediaStoreExport(context).save(null, result.fileName, "application/json") { output -> output.write(result.fallbackJson.toByteArray()) }
                                    context.getString(R.string.preset_qr_saved, result.fileName)
                                }.getOrElse { context.getString(R.string.backup_error_generic, it.message ?: it.javaClass.simpleName) }
                            }
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
                is AbdStarPresetQrEncodeResult.Rejected -> Text(stringResource(R.string.preset_qr_rejected), color = Am.HomeInk, fontSize = 14.sp)
            }
            QrAction(stringResource(R.string.action_close), primary = false, onClick = onClose)
        }
    }
}

@Composable
private fun QrAction(label: String, primary: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(14.dp))
            .background(if (primary) Am.Navy else Am.HomeBg)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        Alignment.Center,
    ) {
        Text(label, color = if (primary) Am.OnNavy else Am.HomeInk, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}
