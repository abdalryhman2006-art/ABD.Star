package app.absentmotion.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.absentmotion.R
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.FaceMode
import app.absentmotion.editor.ReframePace
import app.absentmotion.editor.ReframePlan
import app.absentmotion.editor.ReframeRatios
import app.absentmotion.editor.ReframeTarget
import app.absentmotion.editor.applyReframe
import app.absentmotion.editor.leaveDrawing
import app.absentmotion.editor.reframePlan
import app.absentmotion.i18n.AppText
import app.absentmotion.i18n.failureText
import app.absentmotion.model.Layer
import app.absentmotion.model.shownName
import app.absentmotion.ui.theme.Am
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun ReframeSheet(state: EditorState, layer: Layer, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ratio by remember { mutableIntStateOf(0) }
    var pace by remember { mutableIntStateOf(ReframePace.Normal.ordinal) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf("") }
    val target = ReframeTarget.entries[state.reframeTarget.coerceIn(0, ReframeTarget.entries.lastIndex)]
    val box = state.reframeBox?.takeIf { it.first == layer.id }?.second
    val key = listOf(layer.id, layer.startTime, layer.endTime, layer.mediaFill?.uri, layer.node["inTime"], layer.node["outTime"], layer.node["speed"], state.scene.fps, target, box)
    var plan by remember(key) { mutableStateOf<ReframePlan?>(null) }
    BeatSheetShell(onClose, content = {
        BeatSheetHeader(stringResource(R.string.reframe_title), layer.shownName(), progress?.let { stringResource(R.string.reframe_looking, "${(it * 100).roundToInt()}%") } ?: error, onClose)
        Heading(stringResource(R.string.reframe_target))
        BeatSegmentedRow(ReframeTarget.entries.map { stringResource(it.label) }, state.reframeTarget.coerceIn(0, ReframeTarget.entries.lastIndex), { state.reframeTarget = it })
        if (target.picksBox) {
            Spacer(Modifier.height(8.dp))
            val label = when {
                box != null -> R.string.reframe_pick_again
                target == ReframeTarget.Hands -> R.string.reframe_pick_hand
                else -> R.string.reframe_pick_box
            }
            Action(stringResource(label), Modifier.fillMaxWidth(), enabled = progress == null) { pickReframeBox(state, layer, target) }
            if (target == ReframeTarget.Hands) {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.reframe_hand_hint), color = Am.OnDarkDim, fontSize = 12.sp, lineHeight = 15.sp)
            }
        }
        Heading(stringResource(R.string.reframe_format))
        BeatSegmentedRow(listOf(stringResource(R.string.reframe_format_project)) + ReframeRatios.map { (a, b) -> "$a:$b" }, ratio, { ratio = it })
        Heading(stringResource(R.string.reframe_movement))
        BeatSegmentedRow(ReframePace.entries.map { stringResource(it.label) }, pace, { pace = it })
        Spacer(Modifier.height(12.dp))
        BeatSliderRow(stringResource(R.string.reframe_zoom), "${(zoom * 100).roundToInt()}%", zoom - 1f, { zoom = 1f + it.coerceIn(0f, 1f) })
    }, footer = {
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Action(stringResource(R.string.cancel), Modifier.weight(1f), onClick = onClose)
            Action(stringResource(R.string.apply), Modifier.weight(1.4f), primary = true, enabled = progress == null) {
                error = ""
                if (target.picksBox && box == null) {
                    error = AppText.get(R.string.reframe_pick_box)
                    return@Action
                }
                progress = 0f
                scope.launch {
                    try {
                        val ready = plan ?: reframePlan(context, state.scene, layer, target, box) { progress = it }?.also { plan = it }
                        if (ready == null) error = AppText.get(R.string.track_motion_failed)
                        else {
                            state.applyReframe(layer.id, ready, ReframeRatios.getOrNull(ratio - 1), zoom, ReframePace.entries[pace])
                            onClose()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: LinkageError) {
                        error = AppText.get(R.string.track_motion_unavailable)
                    } catch (e: Exception) {
                        error = failureText(AppText.get(R.string.track_motion_failed), e)
                    } finally {
                        progress = null
                    }
                }
            }
        }
    })
}

private fun pickReframeBox(state: EditorState, layer: Layer, target: ReframeTarget) {
    state.reframeOpen = false
    state.reframeBox = null
    state.playing = false
    if (state.sampleMs !in layer.startTime..layer.endTime) state.frame = state.scene.firstShownFrame(layer.startTime)
    state.drawing = FaceMode(layer.id, 0, objects = true).apply {
        message = AppText.get(if (target == ReframeTarget.Hands) R.string.reframe_pick_hand else R.string.object_tracking_drag)
        onBox = { pick ->
            state.reframeBox = layer.id to pick
            state.leaveDrawing()
            state.reframeOpen = true
        }
    }
}

@Composable
private fun Heading(text: String) {
    Spacer(Modifier.height(12.dp))
    Text(text, color = Am.OnDarkDim, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    Spacer(Modifier.height(6.dp))
}
