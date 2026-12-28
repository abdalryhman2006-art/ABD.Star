package app.absentmotion.ai.pro

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer

internal class OnnxSession(path: String, private val inputName: String, threads: Int) : AutoCloseable {
    private val env = OrtEnvironment.getEnvironment()
    private val session: OrtSession

    init {
        var opened: OrtSession? = null
        try {
            opened = open(path, threads, true)
        } catch (_: Throwable) {
            opened = null
        }
        if (opened == null) opened = open(path, threads, false)
        session = opened
    }

    private fun open(path: String, threads: Int, nnapi: Boolean): OrtSession {
        val options = OrtSession.SessionOptions()
        options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        options.setIntraOpNumThreads(threads.coerceIn(1, 4))
        options.setInterOpNumThreads(1)
        if (nnapi) options.addNnapi()
        return env.createSession(path, options)
    }

    fun run(input: FloatArray, shape: LongArray, output: FloatArray): Int {
        val tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(input), shape)
        tensor.use { feeding ->
            session.run(mapOf(inputName to feeding)).use { result ->
                val value = result.get(0) as OnnxTensor
                val buffer = value.floatBuffer
                val count = minOf(output.size, buffer.remaining())
                buffer.get(output, 0, count)
                return count
            }
        }
    }

    override fun close() {
        session.close()
    }
}
