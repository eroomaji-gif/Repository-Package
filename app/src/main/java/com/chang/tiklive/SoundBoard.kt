package com.chang.tiklive

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** กติกาเสียงเอฟเฟกต์/มีม: type = gift | chat | cmd | follow | join */
data class SoundRule(
    val id: String,
    val name: String,
    val type: String,
    val value: String,
    val vol: Float,
    val cd: Float
)

class SoundBoard(private val ctx: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val dir = File(ctx.filesDir, "sfx").apply { mkdirs() }
    private val index = File(ctx.filesDir, "sounds.json")
    private val last = HashMap<String, Long>()

    val rules = MutableStateFlow<List<SoundRule>>(emptyList())

    init {
        rules.value = try {
            val a = JSONArray(index.readText())
            (0 until a.length()).map {
                val o = a.getJSONObject(it)
                SoundRule(
                    o.getString("id"), o.getString("name"), o.getString("type"),
                    o.optString("value"), o.optDouble("vol", 1.0).toFloat(), o.optDouble("cd", 3.0).toFloat()
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun persist() {
        val a = JSONArray()
        rules.value.forEach {
            a.put(
                JSONObject().put("id", it.id).put("name", it.name).put("type", it.type)
                    .put("value", it.value).put("vol", it.vol.toDouble()).put("cd", it.cd.toDouble())
            )
        }
        try {
            index.writeText(a.toString())
        } catch (e: Exception) {
        }
    }

    /** คัดลอกไฟล์เสียงที่เลือกเข้าที่เก็บของแอป แล้วเพิ่มกติกา */
    fun add(uri: Uri, type: String, value: String, vol: Float, cd: Float, onDone: (Boolean) -> Unit) {
        LiveHub.scope.launch(Dispatchers.IO) {
            val id = "s" + System.currentTimeMillis()
            val ok = try {
                var name = "sound"
                ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (i >= 0 && c.moveToFirst()) name = c.getString(i) ?: name
                }
                ctx.contentResolver.openInputStream(uri)!!.use { input ->
                    File(dir, id).outputStream().use { input.copyTo(it) }
                }
                rules.value = rules.value + SoundRule(id, name, type, value, vol, cd)
                persist()
                true
            } catch (e: Exception) {
                File(dir, id).delete()
                false
            }
            main.post { onDone(ok) }
        }
    }

    fun remove(id: String) {
        File(dir, id).delete()
        rules.value = rules.value.filter { it.id != id }
        persist()
    }

    fun play(r: SoundRule, ignoreCooldown: Boolean = false) {
        main.post {
            val now = SystemClock.elapsedRealtime()
            if (!ignoreCooldown) {
                last[r.id]?.let { if (now - it < r.cd * 1000) return@post }
                last[r.id] = now
            }
            val f = File(dir, r.id)
            if (!f.exists()) return@post
            try {
                MediaPlayer().apply {
                    setDataSource(f.path)
                    setVolume(r.vol, r.vol)
                    setOnPreparedListener { it.start() }
                    setOnCompletionListener { it.release() }
                    setOnErrorListener { mp, _, _ -> mp.release(); true }
                    prepareAsync()
                }
            } catch (e: Exception) {
            }
        }
    }

    /** เรียกทุกครั้งที่มีเหตุการณ์ เพื่อดูว่ามีเสียงไหนต้องดัง */
    fun trigger(e: LiveEvent) {
        val text = e.text.lowercase()
        rules.value.forEach { r ->
            val v = r.value.lowercase().trim()
            val hit = when (r.type) {
                "gift" -> e.type == "gift" && (v.isEmpty() || e.gift.lowercase().contains(v))
                "chat" -> e.type == "chat" && v.isNotEmpty() && text.contains(v)
                "cmd" -> e.type == "chat" && v.isNotEmpty() && text.trim().startsWith(v)
                "follow" -> e.type == "follow"
                "join" -> e.type == "join"
                else -> false
            }
            if (hit) play(r)
        }
    }
}
