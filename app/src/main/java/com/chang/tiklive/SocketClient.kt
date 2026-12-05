package com.chang.tiklive

import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * WebSocket ไปหา server.mjs (โปรโตคอลเดิมของเว็บ) พร้อมต่อใหม่อัตโนมัติ
 * ทุก callback ถูกส่งกลับมาที่ main thread
 */
class SocketClient(
    private val onMsg: (JSONObject) -> Unit,
    private val onLink: (Boolean) -> Unit
) {
    private val http = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val main = Handler(Looper.getMainLooper())
    private var ws: WebSocket? = null
    private var url = ""
    private var want = false

    fun open(u: String) = main.post {
        url = u
        want = true
        connectNow()
    }

    private fun connectNow() {
        ws?.cancel()
        ws = null
        val req = try {
            Request.Builder().url(url.replaceFirst("ws", "http")).build()
        } catch (e: IllegalArgumentException) {
            want = false
            onLink(false)
            return
        }
        ws = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                main.post { if (webSocket === ws) onLink(true) }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                main.post {
                    if (webSocket !== ws) return@post
                    try {
                        onMsg(JSONObject(text))
                    } catch (e: Exception) {
                        // ข้ามข้อความที่อ่านไม่ได้
                    }
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = dropped(webSocket)
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = dropped(webSocket)
        })
    }

    private fun dropped(webSocket: WebSocket) {
        main.post {
            if (webSocket !== ws) return@post
            ws = null
            onLink(false)
            if (want) main.postDelayed({ if (want && ws == null) connectNow() }, 2000)
        }
    }

    fun send(o: JSONObject) {
        ws?.send(o.toString())
    }

    fun close() = main.post {
        want = false
        main.removeCallbacksAndMessages(null)
        ws?.close(1000, null)
        ws = null
    }
}
