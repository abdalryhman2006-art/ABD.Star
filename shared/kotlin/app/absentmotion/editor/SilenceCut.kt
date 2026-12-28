package app.absentmotion.editor

import app.absentmotion.audio.PcmDecoder
import app.absentmotion.audio.soundUri
import app.absentmotion.audio.Waveforms
import app.absentmotion.model.Layer
import app.absentmotion.model.VideoTiming
import app.absentmotion.model.withSplit
import app.absentmotion.platform.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val SilenceStepMs = 20
internal const val SilenceQuiet = 0.05f
internal const val SilenceLeastMs = 350
internal const val SilencePadMs = 90

internal suspend fun EditorState.cutSilence(
    context: Context,
    layer: Layer,
    quiet: Float = SilenceQuiet,
    leastMs: Int = SilenceLeastMs,
    padMs: Int = SilencePadMs,
): Int {
    val uri = layer.soundUri ?: layer.mediaFill?.uri?.toString() ?: return 0
    val length = layer.endTime - layer.startTime
    if (length < leastMs * 2) return 0
    val peaks = withContext(Dispatchers.IO) {
        runCatching { PcmDecoder(context, uri).use { Waveforms.peaksOf(it) } }.getOrNull()
    } ?: return 0
    if (peaks.data.isEmpty()) return 0
    val timing = VideoTiming(layer)
    val gaps = silentRanges(peaks, timing, length, quiet, leastMs)
    if (gaps.isEmpty()) return 0
    val cuts = gaps.map { (it.first - padMs).coerceAtLeast(0) to (it.second + padMs).coerceAtMost(length) }
    return applySilenceCuts(layer, cuts, leastMs / 2)
}

internal fun silentRanges(
    peaks: app.absentmotion.audio.AudioPeaks,
    timing: VideoTiming,
    length: Int,
    quiet: Float,
    leastMs: Int,
): List<Pair<Int, Int>> {
    val gaps = ArrayList<Pair<Int, Int>>()
    var from = -1
    var at = 0
    while (at < length) {
        val to = minOf(length, at + SilenceStepMs)
        val level = peaks.peak(timing.mediaMs(at.toDouble()), timing.mediaMs(to.toDouble()))
        val still = level < quiet
        if (still && from < 0) from = at
        if (!still && from >= 0) {
            if (at - from >= leastMs) gaps += from to at
            from = -1
        }
        at = to
    }
    if (from >= 0 && length - from >= leastMs) gaps += from to length
    return gaps
}

internal fun EditorState.applySilenceCuts(layer: Layer, cuts: List<Pair<Int, Int>>, leastMs: Int): Int {
    val bounds = cuts.flatMap { listOf(layer.startTime + it.first, layer.startTime + it.second) }
        .distinct().sorted().filter { it > layer.startTime && it < layer.endTime }
    if (bounds.isEmpty()) return 0
    var acc = scene
    val ids = mutableSetOf(layer.id)
    for (at in bounds) {
        val piece = acc.layers.firstOrNull { it.id in ids && it.startTime < at && at < it.endTime } ?: continue
        val newId = Layer.newId()
        val next = acc.withSplit(piece, acc.frameAt(at), newId) ?: continue
        acc = next
        ids += newId
    }
    val pieces = acc.layers.filter { it.id in ids }.sortedBy { it.startTime }
    if (pieces.size < 2) return 0
    var cursor = pieces.first().startTime
    var removed = 0
    var out = acc
    for (piece in pieces) {
        val rel = piece.startTime - layer.startTime
        val inside = cuts.any { rel >= it.first && rel + leastMs <= it.second }
        if (inside) {
            out = out.remove(piece.id)
            removed++
        } else {
            val moved = out.movedClip(piece, cursor)
            cursor += (moved.endTime - moved.startTime).coerceAtLeast(1)
            out = out.update(piece.id) { moved }
        }
    }
    if (removed == 0) return 0
    edit { out }
    MultiSelect.clear()
    deselectLayer()
    return removed
}
