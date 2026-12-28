package app.absentmotion.editor

import app.absentmotion.model.Layer
import app.absentmotion.model.withSplit

internal fun EditorState.splitOnBeats(layer: Layer, beats: List<Double>): Int {
    val frames = beats.mapNotNull { scene.beatFrame(layer, it) }.distinct().sorted()
    if (frames.isEmpty()) return 0
    var acc = scene
    var count = 0
    val ids = mutableSetOf(layer.id)
    for (at in frames) {
        val piece = acc.layers.firstOrNull { it.id in ids && it.startTime < at && at < it.endTime } ?: continue
        val newId = Layer.newId()
        val next = acc.withSplit(piece, at, newId) ?: continue
        acc = next
        ids += newId
        count++
    }
    if (count > 0) {
        edit { acc }
        MultiSelect.clear()
        deselectLayer()
    }
    return count
}
