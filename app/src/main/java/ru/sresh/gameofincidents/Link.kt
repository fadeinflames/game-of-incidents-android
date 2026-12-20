package ru.sresh.gameofincidents

import android.os.SystemClock
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okio.ByteString
import org.json.JSONObject
import kotlin.random.Random
import kotlin.math.roundToLong

fun retryDelay(code: Int, attempt: Int, jitter: Double = 0.0): Long? {
    if (attempt !in 1..6 || code in setOf(1000, 4000, 1002, 1003, 1007, 1008, 1009)) return null
    return (minOf(15000, 1000 shl (attempt - 1)) * (1 + jitter.coerceIn(0.0, 0.999) * 0.25)).roundToLong()
}

/** One owner on the main thread. A retry always checks the session and requests a fresh ticket. */
class Link(private val api: Platform, private val id: String, private val scope: CoroutineScope,
           val display: (String) -> Unit, val status: (String) -> Unit) {
    private var socket: WebSocket? = null
    private var retry: Job? = null
    @Volatile var generation = 0
        private set
    fun accepts(epoch: Int) = connected && !paused && generation == epoch
    private var failures = 0
    private var opened = 0L
    private var connected = false
    private var lastGrid: String? = null
    private var hadShell = false
    private var paused = false
    private var finalClose = false
    fun pause() { paused = true }
    fun resume() {
        if (!paused) return
        paused = false
        if (!connected && !finalClose) connect(true)
        else if (connected) socket?.send("""{"type":"ping"}""")
    }

    fun input(value: String) {
        if (connected && !paused) socket?.send(obj("type" to "input", "data" to value).toString())
    }

    fun resize(cols: Int, rows: Int) {
        if (cols <= 0 || rows <= 0) return
        val grid = obj("type" to "resize", "cols" to cols, "rows" to rows).toString()
        if (grid != lastGrid && connected) socket?.send(grid)
        lastGrid = grid
    }

    fun close() {
        generation++
        connected = false
        retry?.cancel()
        socket?.cancel()
        socket = null
    }

    fun connect(manual: Boolean = false) {
        close()
        if (manual) { failures = 0; finalClose = false }
        if (paused || finalClose) return
        val current = generation
        status(tr("Подключение", "Connecting"))
        retry = scope.launch {
            try {
                val state = api.session(id).str("status")
                if (state !in listOf("RUNNING", "CHECKING")) {
                    status(tr("Стенд недоступен", "Lab unavailable"))
                    return@launch
                }
                val token = api.api("/api/sessions/" + segment(id) + "/terminal-token", JSONObject()).getString("token")
                if (current != generation) return@launch
                val url = api.socketOrigin.toHttpUrl().newBuilder()
                    .addPathSegments("ws/term/" + segment(id)).addQueryParameter("token", token).build()
                val request = Request.Builder().url(url).header("Origin", api.server).build()
                socket = api.client.newWebSocket(request, object : WebSocketListener() {
                    private fun dispatch(block: () -> Unit) {
                        scope.launch { if (current == generation) block() }
                    }
                    private var firstFrame = true
                    override fun onOpen(webSocket: WebSocket, response: Response) = dispatch {
                        opened = SystemClock.elapsedRealtime()
                        connected = true
                        lastGrid?.let { webSocket.send(it) }
                        status(if (hadShell) tr("Новая оболочка", "New shell") else tr("На связи", "Online"))
                        hadShell = true
                    }
                    override fun onMessage(webSocket: WebSocket, bytes: ByteString) = dispatch {
                        // The gateway finishes docker exec after WSS opens. Confirm only the grid at the first prompt.
                        if (firstFrame) {
                            firstFrame = false
                            lastGrid?.let { webSocket.send(it) }
                        }
                        display(bytes.base64())
                    }
                    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                        webSocket.close(code, null)
                        dispatch { lost(code) }
                    }
                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = dispatch { lost(1006) }
                })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (current == generation) lost(if (e is HttpFailure && e.status in listOf(401, 403, 404, 409)) 1008 else 1006)
            }
        }
    }

    private fun lost(code: Int) {
        if (connected && SystemClock.elapsedRealtime() - opened >= 15000) failures = 0
        close()
        finalClose = retryDelay(code, 1) == null
        val wait = retryDelay(code, ++failures, Random.nextDouble())
        status(when {
            code == 4000 -> tr("Открыт в другом окне", "Open in another window")
            wait == null -> tr("Отключён", "Disconnected")
            else -> tr("Повтор", "Retry") + " $failures/6"
        })
        if (!paused && wait != null) retry = scope.launch { delay(wait); connect() }
    }
}
