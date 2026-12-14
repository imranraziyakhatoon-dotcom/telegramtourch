package com.imranalam.telegramtorch

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("torch", Context.MODE_PRIVATE)
    var token: String
        get() = prefs.getString("token", "") ?: ""
        set(v) = prefs.edit().putString("token", v).apply()
    var chatId: String
        get() = prefs.getString("chat", "") ?: ""
        set(v) = prefs.edit().putString("chat", v).apply()
    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(v) = prefs.edit().putBoolean("enabled", v).apply()
    var offset: Long
        get() = prefs.getLong("offset", 0L)
        set(v) = prefs.edit().putLong("offset", v).apply()

    fun logs(): List<String> {
        val a = JSONArray(prefs.getString("logs", "[]"))
        return List(a.length()) { a.getString(it) }
    }

    fun log(text: String) {
        val time = SimpleDateFormat("dd MMM, HH:mm:ss", Locale.getDefault()).format(Date())
        val list = (listOf("[$time] $text") + logs()).take(20)
        prefs.edit().putString("logs", JSONArray(list).toString()).apply()
        Bus.logs.value = list
    }
}

object Bus {
    val running = MutableStateFlow(false)
    val torch = MutableStateFlow(false)
    val logs = MutableStateFlow(emptyList<String>())
}

object Torch {
    private var manager: CameraManager? = null
    private var cameraId: String? = null

    @Synchronized
    fun init(context: Context) {
        if (manager != null) return
        val m = context.applicationContext.getSystemService(CameraManager::class.java)
        manager = m
        try {
            val flashIds = m.cameraIdList.filter {
                m.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            cameraId = flashIds.firstOrNull {
                m.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_BACK
            } ?: flashIds.firstOrNull()
            m.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(id: String, enabled: Boolean) {
                    if (id == cameraId) Bus.torch.value = enabled
                }
            }, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            cameraId = null
        }
    }

    fun set(on: Boolean): Boolean {
        val id = cameraId ?: return false
        return try {
            manager?.setTorchMode(id, on)
            Bus.torch.value = on
            true
        } catch (e: Exception) {
            false
        }
    }
}

object Telegram {
    fun call(token: String, method: String, params: Map<String, String> = emptyMap()): JSONObject {
        val body = params.entries.joinToString("&") {
            it.key + "=" + URLEncoder.encode(it.value, "UTF-8")
        }
        val c = URL("https://api.telegram.org/bot$token/$method").openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15000
            c.readTimeout = 65000
            c.requestMethod = "POST"
            c.doOutput = true
            c.outputStream.use { it.write(body.toByteArray()) }
            val stream = if (c.responseCode < 400) c.inputStream else c.errorStream
            val json = JSONObject(stream.bufferedReader().use { it.readText() })
            check(json.optBoolean("ok")) { json.optString("description", "Telegram error") }
            return json
        } finally {
            c.disconnect()
        }
    }

    fun send(token: String, chatId: String, text: String) {
        call(token, "sendMessage", mapOf("chat_id" to chatId, "text" to text))
    }
}
