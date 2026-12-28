package app.absentmotion.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.absentmotion.globalState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

internal class AiDownload(val fraction: Float, val running: Boolean, val failed: Boolean)

internal object AiDownloads {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var state by globalState { mutableStateOf<Map<String, AiDownload>>(emptyMap()) }
        private set

    fun running(key: String): Boolean = state[key]?.running == true

    fun failed(key: String): Boolean = state[key]?.failed == true

    fun fraction(key: String): Float = state[key]?.fraction ?: 0f

    fun start(key: String, download: suspend ((Float) -> Unit) -> Unit) {
        synchronized(this) {
            if (state[key]?.running == true) return
            put(key, AiDownload(0f, true, false))
        }
        scope.launch {
            val done = runCatching {
                download { fraction -> put(key, AiDownload(fraction.coerceIn(0f, 1f), true, false)) }
            }.isSuccess
            put(key, AiDownload(0f, false, !done))
        }
    }

    private fun put(key: String, value: AiDownload) {
        state = state + (key to value)
    }
}
