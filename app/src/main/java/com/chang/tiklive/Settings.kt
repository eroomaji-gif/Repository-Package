package com.chang.tiklive

import android.content.Context
import org.json.JSONObject

/** ค่าตั้งค่าของแอป (เก็บในเครื่อง) */
data class Settings(
    val builtIn: Boolean = true,
    val serverUrl: String = "127.0.0.1:3000",
    val signKey: String = "",
    val user: String = "",
    val ttsChat: Boolean = true,
    val ttsGift: Boolean = true,
    val ttsFollow: Boolean = true,
    val ttsJoin: Boolean = false,
    val readName: Boolean = true,
    val voice: String = "",
    val rate: Float = 1f,
    val pitch: Float = 1f,
    val volume: Float = 1f,
    val maxLen: Int = 120,
    val queueMax: Int = 8,
    val block: String = ""
) {
    fun toJson(): JSONObject = JSONObject()
        .put("builtIn", builtIn).put("serverUrl", serverUrl).put("signKey", signKey).put("user", user)
        .put("ttsChat", ttsChat).put("ttsGift", ttsGift)
        .put("ttsFollow", ttsFollow).put("ttsJoin", ttsJoin)
        .put("readName", readName).put("voice", voice)
        .put("rate", rate.toDouble()).put("pitch", pitch.toDouble()).put("volume", volume.toDouble())
        .put("maxLen", maxLen).put("queueMax", queueMax).put("block", block)

    companion object {
        private const val PREFS = "tlr"
        private const val KEY = "settings"

        fun fromJson(j: JSONObject): Settings {
            val d = Settings()
            return Settings(
                builtIn = j.optBoolean("builtIn", d.builtIn),
                serverUrl = j.optString("serverUrl", d.serverUrl),
                signKey = j.optString("signKey", d.signKey),
                user = j.optString("user", d.user),
                ttsChat = j.optBoolean("ttsChat", d.ttsChat),
                ttsGift = j.optBoolean("ttsGift", d.ttsGift),
                ttsFollow = j.optBoolean("ttsFollow", d.ttsFollow),
                ttsJoin = j.optBoolean("ttsJoin", d.ttsJoin),
                readName = j.optBoolean("readName", d.readName),
                voice = j.optString("voice", d.voice),
                rate = j.optDouble("rate", d.rate.toDouble()).toFloat(),
                pitch = j.optDouble("pitch", d.pitch.toDouble()).toFloat(),
                volume = j.optDouble("volume", d.volume.toDouble()).toFloat(),
                maxLen = j.optInt("maxLen", d.maxLen),
                queueMax = j.optInt("queueMax", d.queueMax),
                block = j.optString("block", d.block)
            )
        }

        fun load(ctx: Context): Settings = try {
            val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            if (raw == null) Settings() else fromJson(JSONObject(raw))
        } catch (e: Exception) {
            Settings()
        }

        fun save(ctx: Context, s: Settings) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY, s.toJson().toString()).apply()
        }
    }
}
