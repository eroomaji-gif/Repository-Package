package com.chang.tiklive

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

/** อ่านออกเสียงด้วย TextToSpeech ของ Android (ทำงานตอนจอดับได้เมื่อมี foreground service) */
class Speaker(ctx: Context) {
    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private var busy = false
    private val queue = ArrayDeque<String>()

    val voices = MutableStateFlow<List<String>>(emptyList())
    val hint = MutableStateFlow("")

    private val tts: TextToSpeech = TextToSpeech(ctx) { code -> main.post { onInit(code) } }

    private fun onInit(code: Int) {
        if (code != TextToSpeech.SUCCESS) {
            hint.value = "เปิดตัวอ่านออกเสียงของเครื่องไม่ได้"
            return
        }
        ready = true
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) = finished()

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = finished()
        })
        val th = try {
            tts.voices?.filter { it.locale.language == "th" }?.map { it.name }?.sorted() ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
        voices.value = th
        hint.value = if (th.isEmpty())
            "ไม่พบเสียงไทยในเครื่อง ติดตั้งข้อมูลเสียงไทยได้ที่ การตั้งค่า > ตัวอ่านออกเสียง (Google)"
        else ""
        pump()
    }

    private fun finished() {
        main.post {
            busy = false
            pump()
        }
    }

    fun say(raw: String) {
        main.post {
            val s = LiveHub.settings.value
            val t = clean(raw)
            if (t.isEmpty() || isBlocked(t, s.block)) return@post
            queue.addLast(t.take(s.maxLen))
            while (queue.size > s.queueMax) queue.removeFirst()
            pump()
        }
    }

    private fun pump() {
        if (!ready || busy || queue.isEmpty()) return
        val s = LiveHub.settings.value
        val text = queue.removeFirst()
        busy = true
        try {
            val v = tts.voices?.firstOrNull { it.name == s.voice }
            if (v != null) tts.voice = v else tts.language = Locale("th", "TH")
            tts.setSpeechRate(s.rate)
            tts.setPitch(s.pitch)
            val p = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, s.volume) }
            if (tts.speak(text, TextToSpeech.QUEUE_ADD, p, "u" + System.nanoTime()) != TextToSpeech.SUCCESS) {
                busy = false
            }
        } catch (e: Exception) {
            busy = false
        }
    }

    fun stop() {
        main.post {
            queue.clear()
            if (ready) tts.stop()
            busy = false
        }
    }

    companion object {
        private val URL = Regex("https?://\\S+")
        private val EMOJI = Regex("[\\x{1F000}-\\x{1FFFF}\\u2600-\\u27BF\\uFE0F]")
        private val LAUGH = Regex("5{3,}")
        private val REPEAT = Regex("(.)\\1{3,}")
        private val SPACES = Regex("\\s+")

        fun clean(t: String): String = t
            .replace(URL, " ลิงก์ ")
            .replace(EMOJI, "")
            .replace(LAUGH, "ฮ่าๆ")
            .replace(REPEAT, "$1$1$1")
            .replace(SPACES, " ")
            .trim()

        fun isBlocked(t: String, block: String): Boolean =
            block.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                .any { t.contains(it, ignoreCase = true) }
    }
}
