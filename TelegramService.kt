package com.imranalam.telegramtorch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject

class TelegramService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()
        val store = Store(this)
        if (!store.enabled) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (job?.isActive != true) {
            Torch.init(this)
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "torch:poll")
                .apply { acquire() }
            Bus.running.value = true
            job = scope.launch { poll(store) }
        }
        return START_STICKY
    }

    private fun startInForeground() {
        val channel = NotificationChannel("torch", "Torch Listener", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, "torch")
            .setContentTitle("Telegram Torch Listener Active")
            .setContentText("Commands ka intezaar hai")
            .setSmallIcon(R.drawable.ic_fg)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }
    }

    private suspend fun CoroutineScope.poll(store: Store) {
        val token = store.token
        val owner = store.chatId
        while (isActive) {
            try {
                val updates = Telegram.call(
                    token, "getUpdates",
                    mapOf("offset" to store.offset.toString(), "timeout" to "50")
                ).getJSONArray("result")
                ensureActive()
                for (i in 0 until updates.length()) {
                    val update = updates.getJSONObject(i)
                    store.offset = update.getLong("update_id") + 1
                    val message = update.optJSONObject("message") ?: continue
                    handle(store, token, owner, message)
                }
            } catch (e: Exception) {
                ensureActive()
                val reason = if (e is IllegalStateException) e.message else "Network problem"
                store.log("Error: $reason")
                delay(10000)
            }
        }
    }

    private fun handle(store: Store, token: String, owner: String, message: JSONObject) {
        val chat = message.getJSONObject("chat").getLong("id").toString()
        if (chat != owner) return
        val command = message.optString("text").trim().substringBefore(" ")
            .substringBefore("@").lowercase()
        if (System.currentTimeMillis() / 1000 - message.getLong("date") > 120) {
            store.log("Purana command ignore kiya: $command")
            return
        }
        store.log("Command: $command")
        val reply = when (command) {
            "/lighton" -> if (Torch.set(true)) "✅ Flashlight is now ON" else "⚠️ Torch ON nahi hui (camera busy?)"
            "/lightoff" -> if (Torch.set(false)) "❌ Flashlight is now OFF" else "⚠️ Torch OFF nahi hui"
            "/status" -> {
                val battery = getSystemService(BatteryManager::class.java)
                    .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                val state = if (Bus.torch.value) "ON" else "OFF"
                "🔦 Light: $state | 🔋 Battery: $battery%"
            }
            else -> "Commands: /lighton /lightoff /status"
        }
        Telegram.send(token, owner, reply)
    }

    override fun onDestroy() {
        scope.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        Bus.running.value = false
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            context.startForegroundService(Intent(context, TelegramService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TelegramService::class.java))
        }
    }
}
