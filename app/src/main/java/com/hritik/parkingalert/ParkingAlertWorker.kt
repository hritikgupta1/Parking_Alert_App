package com.hritik.parkingalert

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class ParkingAlertWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val auth = FirebaseAuth.getInstance()
        val db = FirebaseFirestore.getInstance()
        val currentUser = auth.currentUser ?: return Result.success()

        try {
            val userDoc = db.collection("users").document(currentUser.uid).get().await()
            val vehiclePlate = userDoc.getString("vehicleNumber") ?: return Result.success()

            val query = db.collection("parking_alerts")
                .whereEqualTo("targetPlate", vehiclePlate)
                .whereEqualTo("read", false)
                .get()
                .await()

            for (doc in query.documents) {
                val message = doc.getString("message") ?: "Kripya dhyan dijiye. Aapki gaadi rasta rok rahi hai."
                val requester = doc.getString("requesterPlate") ?: "Unknown Vahan"
                val alertMsg = "Vahan $requester: $message"

                postBackgroundNotification(applicationContext, "Smart Parking Alert", alertMsg)
                doc.reference.update("read", true).await()
            }
            return Result.success()
        } catch (_: Exception) {
            return Result.retry()
        }
    }

    private fun postBackgroundNotification(context: Context, title: String, body: String) {
        val channelId = "parking_alerts"
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Parking Alerts", NotificationManager.IMPORTANCE_HIGH)
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
    }
}
