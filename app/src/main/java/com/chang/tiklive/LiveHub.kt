package com.chang.tiklive

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject

data class LiveEvent(
    val type: String,
    val name: String = "",
    val text: String = "",
    val gift: String = "",
    val count: Int = 1,
    val diamonds: Int = 0
)

/** ศูนย์กลางของแอป: ถือ socket / เสียงอ่าน / เสียงเอฟเฟกต์ / สถานะ ให้ทั้งหน้าจอและ service ใช้ร่วมกัน */
object LiveHub {
    private lateinit var app: Context
    private lateinit var socket: SocketClient
    private var inited = false
    private var pendingUser: String? = null
    private const val BUILTIN_WAIT = "กำลังเริ่มเซิร์ฟเวอร์ในแอป (ครั้งแรกอาจใช้เวลา 10–30 วินาที)…"

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var speaker: Speaker
        private set
    lateinit var board: SoundBoard
        private set

    val settings = MutableStateFlow(Settings())
    val status = MutableStateFlow("ยังไม่ได้เชื่อมต่อ")
    val log = MutableStateFlow<List<String>>(emptyList())
    val running = MutableStateFlow(false)

    fun init(ctx: Context) {
        if (inited) return
        inited = true
        app = ctx.applicationContext
        settings.value = Settings.load(app)
        speaker = Speaker(app)
        board = SoundBoard(app)
        socket = SocketClient({ onMessage(it) }, { onLink(it) })
    }

    fun update(f: (Settings) -> Settings) {
        settings.value = f(settings.value)
        Settings.save(app, settings.value)
    }

    fun normalizeUrl(raw: String): String {
        val u = raw.trim().trimEnd('/').ifEmpty { "127.0.0.1:3000" }
        return when {
            u.startsWith("ws://") || u.startsWith("wss://") -> u
            u.startsWith("http://") -> "ws://" + u.removePrefix("http://")
            u.startsWith("https://") -> "wss://" + u.removePrefix("https://")
            else -> "ws://$u"
        }
    }

    fun connect() {
        val s = settings.value
        val user = s.user.trim().removePrefix("@").trim()
        if (user.isEmpty()) {
            status.value = "ใส่ชื่อผู้ใช้ TikTok ก่อน"
            return
        }
        val url = if (s.builtIn) "ws://127.0.0.1:${NodeBridge.PORT}" else normalizeUrl(s.serverUrl)
        if (url.replaceFirst("ws", "http").toHttpUrlOrNull() == null) {
            status.value = "ที่อยู่เซิร์ฟเวอร์ไม่ถูกต้อง"
            return
        }
        ContextCompat.startForegroundService(app, Intent(app, LiveService::class.java))
        pendingUser = user
        running.value = true
        if (s.builtIn) {
            status.value = BUILTIN_WAIT
            NodeBridge.start(app) { msg -> status.value = msg }
        } else {
            status.value = "กำลังต่อเซิร์ฟเวอร์…"
        }
        socket.open(url)
        speaker.say("เริ่มอ่านแชตแล้ว")
    }

    fun disconnect() {
        socket.send(JSONObject().put("type", "disconnect"))
        socket.close()
        speaker.stop()
        pendingUser = null
        running.value = false
        status.value = "ยังไม่ได้เชื่อมต่อ"
        app.stopService(Intent(app, LiveService::class.java))
    }

    private fun onLink(open: Boolean) {
        if (open) {
            pendingUser?.let {
                val msg = JSONObject().put("type", "connect").put("user", it)
                val key = settings.value.signKey.trim()
                if (key.isNotEmpty()) msg.put("signApiKey", key)
                socket.send(msg)
                pendingUser = null
                status.value = "ต่อเซิร์ฟเวอร์แล้ว กำลังเชื่อมไลฟ์ @$it…"
            }
        } else if (running.value) {
            val s = settings.value
            // โหมดในแอป: ยังรอ Node เริ่มทำงาน อย่าทับข้อความปัญหาที่ NodeBridge แจ้งไว้
            if (s.builtIn) {
                if (status.value.startsWith("กำลัง")) status.value = BUILTIN_WAIT
            } else {
                status.value = "ต่อเซิร์ฟเวอร์ไม่ได้ (${normalizeUrl(s.serverUrl)}) กำลังลองใหม่…"
            }
        }
    }

    private fun onMessage(m: JSONObject) {
        when (val t = m.optString("type")) {
            "status" -> status.value = statusText(m)
            "chat", "gift", "follow", "join", "like" -> handle(
                LiveEvent(
                    type = t,
                    name = m.optString("name", "ผู้ชม").ifEmpty { "ผู้ชม" },
                    text = m.optString("text"),
                    gift = m.optString("gift"),
                    count = m.optInt("count", 1),
                    diamonds = m.optInt("diamonds", 0)
                )
            )
        }
    }

    private fun statusText(m: JSONObject): String {
        val user = m.optString("user")
        val msg = m.optString("msg")
        return when (m.optString("state")) {
            "idle" -> "ตัดการเชื่อมต่อจากไลฟ์แล้ว" + if (msg.isNotEmpty()) " · $msg" else ""
            "connecting" -> "กำลังเชื่อมต่อ @$user…"
            "connected" -> "เชื่อมต่อแล้ว @$user · รอรับเหตุการณ์จากไลฟ์"
            "ended" -> "ไลฟ์จบแล้ว"
            "error" -> "เชื่อมต่อไม่สำเร็จ: ${msg.ifEmpty { "ไม่ทราบสาเหตุ" }} (ต้องกำลังไลฟ์อยู่จริง)"
            else -> m.optString("state")
        }
    }

    private fun addLog(line: String) = log.update { (listOf(line) + it).take(40) }

    fun handle(e: LiveEvent) {
        val s = settings.value
        runCatching { board.trigger(e) }
        when (e.type) {
            "chat" -> {
                addLog("${e.name}: ${e.text}")
                if (s.ttsChat) {
                    val t = Speaker.clean(e.text)
                    if (t.isNotEmpty() && !t.startsWith("!") && !t.startsWith("/")) {
                        speaker.say(if (s.readName) "${e.name} บอกว่า $t" else t)
                    }
                }
            }
            "gift" -> {
                addLog("🎁 ${e.name} ส่ง ${e.gift} x${e.count} (${e.diamonds} 💎)")
                if (s.ttsGift) {
                    speaker.say("ขอบคุณ ${e.name} สำหรับ ${e.gift}" + if (e.count > 1) " ${e.count} ชิ้น" else "")
                }
            }
            "follow" -> {
                addLog("➕ ${e.name} ติดตามแล้ว")
                if (s.ttsFollow) speaker.say("ขอบคุณ ${e.name} ที่ติดตาม")
            }
            "join" -> if (s.ttsJoin) speaker.say("${e.name} เข้ามาในไลฟ์")
        }
    }

    /** ทดสอบโดยไม่ต้องไลฟ์ */
    fun test(type: String) {
        val n = "ทดสอบ"
        handle(
            when (type) {
                "chat" -> LiveEvent("chat", n, text = "สวัสดีครับ 55555 มาดูไลฟ์")
                "gift" -> LiveEvent("gift", n, gift = "Rose", count = 1, diamonds = 1)
                else -> LiveEvent(type, n)
            }
        )
    }
}
