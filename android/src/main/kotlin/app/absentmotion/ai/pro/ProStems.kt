package app.absentmotion.ai.pro

import android.content.Context
import app.absentmotion.R
import app.absentmotion.ai.AiProgress
import app.absentmotion.ai.Downsampled
import app.absentmotion.ai.PcmFeed
import app.absentmotion.ai.ProModel
import app.absentmotion.audio.PcmDecoder
import app.absentmotion.i18n.AppText
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Arrays
import kotlin.coroutines.coroutineContext
import kotlin.math.sqrt

internal object ProStems {
    const val RATE = 44_100
    const val SEGMENT = 343_980
    const val STEMS = 4
    private const val STRIDE = 257_985

    suspend fun separate(context: Context, uri: String, out: List<File>, progress: AiProgress): List<Int> {
        check(out.size == STEMS) { AppText.get(R.string.ai_unable_to_process) }
        val model = ProModel.Stems
        model.verify(context)
        val writers = out.map { WavOut(it) }
        var success = false
        try {
            PcmDecoder(context, uri).use { decoder ->
                val first = checkNotNull(decoder.next()) { AppText.get(R.string.ai_no_samples_decoded) }
                val seconds = decoder.durationUs.coerceAtLeast(0) / 1e6
                val needed = (seconds * RATE * 8).toLong() * STEMS + 50_000_000L
                check(out[0].parentFile!!.usableSpace >= needed) { AppText.get(R.string.ai_not_enough_storage, (needed / 1_000_000).toString()) }
                val feed = PcmFeed(decoder, first, first.rate)
                val sound: (Int) -> ShortArray = if (first.rate == RATE) feed::read else Downsampled(feed::read, first.rate, RATE)::read
                val total = (seconds * RATE).toLong()
                val window = FloatArray(SEGMENT) { i -> minOf(i + 1f, SEGMENT - i.toFloat()) / (SEGMENT / 2f) }
                val input = FloatArray(2 * SEGMENT)
                val acc = Array(STEMS) { FloatArray(2 * SEGMENT) }
                val weight = FloatArray(SEGMENT)
                val stems = FloatArray(STEMS * 2 * SEGMENT)
                val threads = Runtime.getRuntime().availableProcessors()
                var position = 0L
                var eof = false
                OnnxSession(model.file(context, model.files[0].name).path, "mix", threads).use { net ->
                    while (true) {
                        coroutineContext.ensureActive()
                        if (position > 0) {
                            input.copyInto(input, 0, 2 * STRIDE, input.size)
                            for (s in 0 until STEMS) acc[s].copyInto(acc[s], 0, 2 * STRIDE, acc[s].size)
                            weight.copyInto(weight, 0, STRIDE, weight.size)
                            Arrays.fill(input, 2 * (SEGMENT - STRIDE), input.size, 0f)
                            for (s in 0 until STEMS) Arrays.fill(acc[s], 2 * (SEGMENT - STRIDE), acc[s].size, 0f)
                            Arrays.fill(weight, SEGMENT - STRIDE, SEGMENT, 0f)
                        }
                        if (!eof) {
                            val step = sound(STRIDE)
                            for (i in 0 until STRIDE) {
                                input[2 * (SEGMENT - STRIDE) + 2 * i] = step[2 * i] / 32768f
                                input[2 * (SEGMENT - STRIDE) + 2 * i + 1] = step[2 * i + 1] / 32768f
                            }
                            if (feed.finished) eof = true
                        }
                        var mean = 0.0
                        for (i in 0 until SEGMENT) mean += (input[2 * i] + input[2 * i + 1]) / 2.0
                        mean /= SEGMENT
                        var variance = 0.0
                        for (i in 0 until SEGMENT) {
                            val mono = (input[2 * i] + input[2 * i + 1]) / 2.0 - mean
                            variance += mono * mono
                        }
                        val std = sqrt(variance / SEGMENT).toFloat()
                        for (i in 0 until 2 * SEGMENT) input[i] = (input[i] - mean.toFloat()) / (1e-5f + std)
                        val count = net.run(input, longArrayOf(1, 2, SEGMENT.toLong()), stems)
                        check(count == stems.size) { AppText.get(R.string.ai_model_failed) }
                        for (i in 0 until SEGMENT) {
                            val w = window[i]
                            weight[i] += w
                            for (s in 0 until STEMS) {
                                val base = s * 2 * SEGMENT + 2 * i
                                acc[s][2 * i] += (stems[base] * std + mean.toFloat()) * w
                                acc[s][2 * i + 1] += (stems[base + 1] * std + mean.toFloat()) * w
                            }
                        }
                        val room = if (total > 0) (total - position) else SEGMENT.toLong()
                        val emit = (if (eof) minOf(SEGMENT.toLong(), room) else minOf(STRIDE.toLong(), room)).toInt().coerceAtLeast(0)
                        if (emit > 0) {
                            for (s in 0 until STEMS) {
                                val block = FloatArray(2 * emit)
                                for (i in 0 until emit) {
                                    val w = weight[i].coerceAtLeast(1e-4f)
                                    block[2 * i] = acc[s][2 * i] / w
                                    block[2 * i + 1] = acc[s][2 * i + 1] / w
                                }
                                writers[s].write(block)
                            }
                        }
                        position += emit
                        val part = if (total > 0) (position.toFloat() / total).coerceIn(0f, 1f) else 0f
                        progress(part, AppText.get(R.string.split_sound_running, (part * 100).toInt()))
                        if (eof || (total > 0 && position >= total)) break
                    }
                }
            }
            val made = writers.map { it.finish() }
            success = true
            return made
        } finally {
            if (!success) writers.forEach { it.drop() }
        }
    }

    private class WavOut(private val file: File) {
        private val out = file.outputStream().buffered().also { it.write(ByteArray(44)) }
        private var bytes = 0L

        fun write(pcm: FloatArray) {
            val block = ByteBuffer.allocate(pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (sample in pcm) block.putShort((sample.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
            out.write(block.array())
            bytes += block.capacity()
            check(bytes <= 0xFFFFFFFFL - 36) { AppText.get(R.string.ai_recording_too_large) }
        }

        fun finish(): Int {
            out.close()
            val head = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            head.put("RIFF".toByteArray()).putInt((36 + bytes).toInt()).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(2)
                .putInt(RATE).putInt(RATE * 4).putShort(4).putShort(16).put("data".toByteArray()).putInt(bytes.toInt())
            RandomAccessFile(file, "rw").use { it.write(head.array()) }
            return (bytes / 4 * 1_000_000 / RATE).toInt()
        }

        fun drop() {
            runCatching { out.close() }
            file.delete()
        }
    }
}
