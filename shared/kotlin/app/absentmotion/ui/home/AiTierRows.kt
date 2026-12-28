package app.absentmotion.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.absentmotion.R
import app.absentmotion.ai.AiModel
import app.absentmotion.ai.AiTier
import app.absentmotion.ai.ProEngineHost
import app.absentmotion.ai.ProModel
import app.absentmotion.ai.keepVersion
import app.absentmotion.ai.outdated
import app.absentmotion.ai.tier
import app.absentmotion.ai.version
import app.absentmotion.export.formatBytes
import app.absentmotion.i18n.AppText
import app.absentmotion.ui.AppDialog
import app.absentmotion.ui.theme.Am
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class TierEntry(val key: String, val title: String, val bytes: Long, val version: Int, val installed: Boolean, val outdated: Boolean, val blocked: Boolean,
                        val download: suspend (android.content.Context, (Float) -> Unit) -> Unit)

@Composable
internal fun AiTierRows() {
    val context = LocalContext.current
    var open by remember { mutableStateOf<AiTier?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var fraction by remember { mutableFloatStateOf(0f) }
    var failure by remember { mutableStateOf(false) }
    val revision = AiModel.revision + ProModel.revision
    val scope = rememberCoroutineScope()
    LaunchedEffect(revision) {
        for (model in AiModel.entries) if (model.installed(context)) model.keepVersion(context)
        for (model in ProModel.entries) if (model.installed(context)) model.keepVersion(context)
    }
    for (tier in AiTier.entries) {
        val entries = remember(tier, revision) { entriesOf(context, tier) }
        val missing = entries.filterNot { it.installed }.sumOf { it.bytes }
        ActionRow(stringResource(tier.title), if (missing > 0) formatBytes(missing) else null) { open = tier }
    }
    val tier = open ?: return
    val entries = remember(tier, revision) { entriesOf(context, tier) }
    AppDialog(
        onDismissRequest = { if (busy == null) open = null },
        title = { Text(stringResource(tier.title), color = Am.Navy) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                for (entry in entries) {
                    ActionRow(entry.title, value(entry, busy == entry.key, fraction), chevron = false) {
                        if (busy != null || entry.blocked || entry.installed && !entry.outdated) return@ActionRow
                        busy = entry.key
                        failure = false
                        fraction = 0f
                        scope.launch {
                            val done = runCatching {
                                withContext(Dispatchers.IO) { entry.download(context) { fraction = it } }
                            }.isSuccess
                            failure = !done
                            busy = null
                            fraction = 0f
                        }
                    }
                }
                if (busy != null) {
                    LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), color = Am.Accent)
                    Text(AppText.get(R.string.ai_downloading_model), Modifier.padding(top = 6.dp), color = Am.HomeMid, fontSize = 12.sp)
                }
                if (failure) Text(AppText.get(R.string.ai_model_download_failed), Modifier.padding(top = 8.dp), color = Am.HomeMid, fontSize = 12.sp)
            }
        },
        confirmButton = { DialogPill(stringResource(R.string.done)) { if (busy == null) open = null } },
        containerColor = Am.Card,
    )
}

private fun value(entry: TierEntry, busy: Boolean, fraction: Float): String = when {
    busy -> "${(fraction * 100).toInt()}%"
    entry.installed -> AppText.get(R.string.ai_pro_version, entry.version.toString())
    else -> formatBytes(entry.bytes)
}

private fun entriesOf(context: android.content.Context, tier: AiTier): List<TierEntry> = buildList {
    for (model in AiModel.entries) {
        if (model.tier != tier) continue
        add(TierEntry(model.folder, AppText.get(model.title), model.bytes, model.version, model.installed(context), model.outdated(context), false,
            { app, progress -> model.download(app, progress) }))
    }
    for (model in ProModel.entries) {
        if (model.tier != tier) continue
        add(TierEntry(model.folder, AppText.get(model.title), model.bytes, model.version, model.installed(context), model.outdated(context), !ProEngineHost.ready,
            { app, progress -> model.download(app, progress) }))
    }
}
