package com.erhanyaman.sari.live

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONObject

/** Tek bir Gemini Live WebSocket baglantisi. Ayni anda yalnizca BIR oturum acik tutulur (ucretsiz katman siniri). */
class LiveClient(private val http: OkHttpClient, private val listener: Listener) {
    interface Listener {
        fun onEvents(events: List<LiveProtocol.Event>)
        fun onClosed(code: Int, reason: String, wasSetup: Boolean)
    }

    private var ws: WebSocket? = null
    @Volatile var setupDone = false
        private set
    @Volatile private var closedNotified = false

    val isOpen: Boolean get() = ws != null

    fun connect(apiKey: String, setup: JSONObject) {
        close()
        setupDone = false
        closedNotified = false
        val req = Request.Builder().url("${LiveProtocol.ENDPOINT}?key=$apiKey").build()
        ws = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(setup.toString())
            }
            override fun onMessage(webSocket: WebSocket, text: String) = handle(webSocket, text)
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) = handle(webSocket, bytes.utf8())
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                notifyClosed(webSocket, code, reason)
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = notifyClosed(webSocket, code, reason)
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val body = runCatching { response?.body?.string() }.getOrNull().orEmpty()
                notifyClosed(webSocket, response?.code ?: -1, (t.message ?: t::class.java.simpleName) + " " + body.take(200))
            }
        })
    }

    private fun handle(webSocket: WebSocket, text: String) {
        if (webSocket != ws) return
        val ev = LiveProtocol.parse(text)
        if (ev.any { it is LiveProtocol.Event.SetupComplete }) setupDone = true
        listener.onEvents(ev)
    }

    private fun notifyClosed(webSocket: WebSocket, code: Int, reason: String) {
        if (webSocket != ws || closedNotified) return
        closedNotified = true
        ws = null
        listener.onClosed(code, reason, setupDone)
    }

    fun send(json: String): Boolean = ws?.send(json) ?: false

    fun close() {
        val w = ws ?: return
        ws = null
        closedNotified = true
        w.close(1000, "kapat")
    }
}
