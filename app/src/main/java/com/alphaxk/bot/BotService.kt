package com.alphaxk.bot

import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import org.json.JSONObject

class BotService : Service() {
    private var voiceManager: VoiceManager? = null
    private lateinit var localLLM: LocalLLMClient

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val notification = NotificationCompat.Builder(this, "BotChannel")
            .setContentTitle("AlphaBot AI المحلي")
            .setContentText("يعمل بدون إنترنت.. جاري التجهيز")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(1, notification)
        }

        localLLM = LocalLLMClient(this)
        localLLM.initialize { status ->
            updateNotification(status)
        }

        voiceManager = VoiceManager(this) { command -> handleCommand(command) }
        voiceManager?.startListening()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "FORCE_LISTEN") {
            FloatingBubbleService.setListeningState(true)
            voiceManager?.startListening()
        }
        return START_STICKY
    }

    private fun handleCommand(command: String) {
        FloatingBubbleService.setListeningState(false)
        if (command.lowercase().contains("اقفل نفسك")) {
            voiceManager?.speak("تمام، بقفل.")
            stopService(Intent(this, FloatingBubbleService::class.java))
            stopSelf()
            return
        }

        localLLM.getResponse(command) { jsonResponse ->
            try {
                val json = JSONObject(jsonResponse)
                when (json.optString("action")) {
                    "open" -> {
                        val target = json.optString("target")
                        val launched = launchAppByName(target)
                        if (launched) voiceManager?.speak("فتحت $target")
                        else voiceManager?.speak("مش لاقي تطبيق $target")
                    }
                    "send_msg" -> {
                        val contact = json.optString("contact")
                        val msg = json.optString("msg")
                        voiceManager?.speak("ببعت رسالة لـ $contact")
                        val success = MyAccessibilityService.instance?.sendMessageInChat(contact, msg) ?: false
                        if (!success) voiceManager?.speak("اتأكد إنك فاتح التطبيق الأول.")
                    }
                    "type" -> {
                        val text = json.optString("text")
                        MyAccessibilityService.instance?.typeText(text)
                        voiceManager?.speak("كتبت.")
                    }
                    "click" -> {
                        val target = json.optString("target")
                        val clicked = MyAccessibilityService.instance?.findAndClickText(target) ?: false
                        if (clicked) voiceManager?.speak("ضغطت على $target")
                    }
                    "tap" -> {
                        val x = json.optDouble("x", 500.0).toFloat()
                        val y = json.optDouble("y", 1000.0).toFloat()
                        MyAccessibilityService.instance?.injectTap(x, y)
                        voiceManager?.speak("تم النقر.")
                    }
                    "read" -> {
                        val text = MyAccessibilityService.instance?.readScreen()
                        voiceManager?.speak("مكتوب على الشاشة: $text")
                    }
                    "back" -> {
                        MyAccessibilityService.instance?.pressBack()
                        voiceManager?.speak("رجعت.")
                    }
                    "speak" -> {
                        val reply = json.optString("text")
                        if (reply.isNotEmpty()) voiceManager?.speak(reply)
                    }
                }
            } catch (e: Exception) {
                voiceManager?.speak(jsonResponse)
            }
        }
    }

    private fun launchAppByName(name: String): Boolean {
        val pm = packageManager
        val packages = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        for (pkg in packages) {
            val appNameStr = pm.getApplicationLabel(pkg).toString().lowercase()
            if (appNameStr.contains(name.lowercase())) {
                val intent = pm.getLaunchIntentForPackage(pkg.packageName)
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(intent)
                    return true
                }
            }
        }
        return false
    }

    private fun updateNotification(text: String) {
        val notification = NotificationCompat.Builder(this, "BotChannel")
            .setContentTitle("AlphaBot AI المحلي")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        getSystemService(NotificationManager::class.java).notify(1, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel("BotChannel", "AlphaBot Service", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
