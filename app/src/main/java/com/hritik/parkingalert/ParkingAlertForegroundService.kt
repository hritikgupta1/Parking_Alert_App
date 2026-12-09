package com.hritik.parkingalert

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import java.util.Locale

class ParkingAlertForegroundService : Service(), TextToSpeech.OnInitListener {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var tts: TextToSpeech? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
        acquireWakeLock()
    }

    private fun acquireWakeLock() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ParkingAlert::ServiceWakeLock").apply {
                acquire(24 * 60 * 60 * 1000L) // 24 hours max
            }
        } catch (_: Exception) {}
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("en", "IN")
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val vehiclePlate = intent?.getStringExtra("vehiclePlate") ?: run {
            serviceScope.launch {
                val uid = auth.currentUser?.uid ?: return@launch
                val doc = db.collection("users").document(uid).get().await()
                val plate = doc.getString("vehicleNumber") ?: return@launch
                startMonitoring(plate)
            }
            return START_STICKY
        }

        startForegroundServiceNotification()
        startMonitoring(vehiclePlate)

        return START_STICKY
    }

    private fun startForegroundServiceNotification() {
        val channelId = "parking_foreground_channel"
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Parking Alert Active Protection",
                NotificationManager.IMPORTANCE_LOW
            )
            notificationManager.createNotificationChannel(channel)
        }

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Smart Parking Alert Active")
            .setContentText("Running in background to protect your vehicle from blockages (Screen-On/Off enabled).")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()

        startForeground(1001, notification)
    }

    private fun startMonitoring(vehiclePlate: String) {
        val normalizedPlate = vehiclePlate.uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")
        serviceScope.launch {
            while (isActive) {
                try {
                    val query = db.collection("parking_alerts")
                        .whereEqualTo("targetPlate", normalizedPlate)
                        .whereEqualTo("read", false)
                        .get()
                        .await()

                    for (doc in query.documents) {
                        val message = doc.getString("message") ?: "Kripya dhyan dijiye. Aapki gaadi rasta rok rahi hai."
                        val requester = doc.getString("requesterPlate") ?: "Unknown Vahan"
                        val alertMsg = "Vahan $requester: $message"

                        postAlertNotification(alertMsg)
                        tts?.speak(alertMsg, TextToSpeech.QUEUE_FLUSH, null, null)
                        doc.reference.update("read", true).await()
                    }
                } catch (_: Exception) {}
                delay(6000) // Poll every 6 seconds in background
            }
        }
    }

    private fun postAlertNotification(body: String) {
        val channelId = "parking_alerts"
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Parking Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableLights(true)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Smart Parking Alert (Voice Alert)")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(Notification.DEFAULT_ALL)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {}
        tts?.stop()
        tts?.shutdown()
        serviceJob.cancel()
    }
}
