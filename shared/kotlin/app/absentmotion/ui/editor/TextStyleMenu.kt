package app.absentmotion.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.absentmotion.R
import app.absentmotion.editor.EditorPanel
import app.absentmotion.editor.EditorState
import app.absentmotion.model.Layer
import app.absentmotion.model.withFill
import app.absentmotion.ui.theme.Am

private val TextSwatches = intArrayOf(
    0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFFF3B30.toInt(), 0xFFFF9500.toInt(),
    0xFFFFCC00.toInt(), 0xFF34C759.toInt(), 0xFF32ADE6.toInt(), 0xFFAF52DE.toInt(),
)

@Composable
internal fun TextStyleMenu(state: EditorState, layer: Layer, modifier: Modifier = Modifier) {
    val current = layer.fillColor
    Column(
        modifier.width(250.dp).heightIn(max = 300.dp).clip(RoundedCornerShape(14.dp)).background(Am.Panel).padding(12.dp).verticalScroll(rememberScrollState()),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.color), Modifier.weight(1f), color = Am.OnDark, fontSize = 13.sp)
            Text(stringResource(R.string.done), Modifier.clip(RoundedCornerShape(8.dp)).clickable { state.textMenu = null }.padding(horizontal = 8.dp, vertical = 4.dp), color = Am.Accent, fontSize = 13.sp)
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            for (color in TextSwatches) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape).background(Color(color))
                        .border(if (color == current) 2.dp else 1.dp, if (color == current) Am.Accent else Am.Caption, CircleShape)
                        .clickable { state.editSelected("text-color") { it.withFill("color", color) } },
                )
            }
        }
        MenuRow(stringResource(R.string.edit_panel_edit_text)) { state.panel = EditorPanel.EditText; state.textMenu = null }
        MenuRow(stringResource(R.string.adjust_text)) { state.panel = EditorPanel.AdjustText; state.textMenu = null }
        MenuRow(stringResource(R.string.edit_panel_frame_shadow)) { state.panel = EditorPanel.BorderShadow; state.textMenu = null }
        MenuRow(stringResource(R.string.edit_panel_opacity_blend)) { state.panel = EditorPanel.Blending; state.textMenu = null }
        MenuRow(stringResource(R.string.edit_panel_transform)) { state.panel = EditorPanel.MoveTransform; state.textMenu = null }
    }
}

@Composable
private fun MenuRow(label: String, onClick: () -> Unit) {
    Text(
        label,
        Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 9.dp),
        color = Am.OnDark,
        fontSize = 14.sp,
    )
}
