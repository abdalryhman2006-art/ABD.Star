package app.absentmotion.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.absentmotion.R
import app.absentmotion.ai.AiDownloads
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

private class TierEntry(val key: String, val title: String, val bytes: Long, val version: Int, val installed: Boolean, val outdated: Boolean, val blocked: Boolean,
                        val download: suspend (android.content.Context, (Float) -> Unit) -> Unit)

@Composable
internal fun AiTierRows() {
    val context = LocalContext.current
    var open by remember { mutableStateOf<AiTier?>(null) }
    val revision = AiModel.revision + ProModel.revision
    val downloads = AiDownloads.state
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
        onDismissRequest = { open = null },
        title = { Text(stringResource(tier.title), color = Am.Navy) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                for (entry in entries) {
                    val running = downloads[entry.key]?.running == true
                    ActionRow(entry.title, value(entry, running, AiDownloads.fraction(entry.key)), chevron = false) {
                        if (running || entry.blocked || entry.installed && !entry.outdated) return@ActionRow
                        val app = context.applicationContext
                        AiDownloads.start(entry.key) { report -> entry.download(app, report) }
                    }
                    if (downloads[entry.key]?.failed == true) {
                        Text(AppText.get(R.string.ai_model_download_failed), Modifier.padding(start = 15.dp, bottom = 8.dp), color = Am.HomeMid, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
                if (entries.any { downloads[it.key]?.running == true }) {
                    Text(AppText.get(R.string.ai_downloading_model), Modifier.padding(top = 8.dp), color = Am.HomeMid, fontSize = 12.sp)
                }
            }
        },
        confirmButton = { DialogPill(stringResource(R.string.done)) { open = null } },
        containerColor = Am.Card,
    )
}

private fun value(entry: TierEntry, running: Boolean, fraction: Float): String = when {
    running -> "${(fraction * 100).toInt()}%"
    entry.installed -> AppText.get(R.string.ai_pro_version, entry.version)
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
