package com.jblocker.app.schedule

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import com.jblocker.app.R
import com.jblocker.app.overlay.CameraBlockOverlayService
import com.jblocker.app.privacy.PrivacyController
import com.jblocker.app.utils.NotificationHelper

/**
 * Receives scheduled alarm broadcasts and triggers block/unblock actions.
 */
class ScheduleAlarmReceiver : BroadcastReceiver() {

    companion object {
        private const val CHANNEL_ID = "schedule_notifications"
        private const val NOTIFICATION_ID_START = 3001
        private const val NOTIFICATION_ID_END = 3002
        private const val PREFS_NAME = "jblocker_schedule"
        private const val KEY_START_HOUR = "start_hour"
        private const val KEY_START_MINUTE = "start_minute"
        private const val KEY_END_HOUR = "end_hour"
        private const val KEY_END_MINUTE = "end_minute"
    }

    override fun onReceive(context: Context, intent: Intent) {
        android.util.Log.d("ScheduleAlarmReceiver", "onReceive called with action: ${intent.action}")
        val repeatDaily = intent.getBooleanExtra(ScheduleManager.EXTRA_REPEAT, false)

        when (intent.action) {
            ScheduleManager.ACTION_START_BLOCK -> {
                android.util.Log.d("ScheduleAlarmReceiver", "Handling START_BLOCK")
                handleStartBlock(context, repeatDaily)
            }
            ScheduleManager.ACTION_END_BLOCK -> {
                android.util.Log.d("ScheduleAlarmReceiver", "Handling END_BLOCK")
                handleEndBlock(context, repeatDaily)
            }
            else -> {
                android.util.Log.w("ScheduleAlarmReceiver", "Unknown action: ${intent.action}")
            }
        }
    }

    private fun handleStartBlock(context: Context, repeatDaily: Boolean) {
        android.util.Log.d("ScheduleAlarmReceiver", "handleStartBlock - blocking camera and mic")
        // Block camera and mic - set state and show overlay
        PrivacyController.setBlockedStateDirectly(context, cameraBlocked = true, micBlocked = true)
        
        // Start the monitor service to detect camera/mic usage
        try {
            val monitorIntent = android.content.Intent(context, Class.forName("com.jblocker.app.service.CameraMonitorService"))
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(monitorIntent)
            } else {
                context.startService(monitorIntent)
            }
        } catch (e: Exception) {
            android.util.Log.e("ScheduleAlarmReceiver", "Failed to start monitor service", e)
        }
        
        // Show notification using NotificationHelper
        NotificationHelper.showBlockedNotification(context, true, true)

        // Reschedule if repeating
        if (repeatDaily) {
            rescheduleForTomorrow(context)
        }
    }

    private fun handleEndBlock(context: Context, repeatDaily: Boolean) {
        android.util.Log.d("ScheduleAlarmReceiver", "handleEndBlock - unblocking camera and mic")
        // Unblock camera and mic
        PrivacyController.setBlockedStateDirectly(context, cameraBlocked = false, micBlocked = false)
        CameraBlockOverlayService.stop(context)
        
        // Stop the monitor service
        try {
            val monitorIntent = android.content.Intent(context, Class.forName("com.jblocker.app.service.CameraMonitorService"))
            context.stopService(monitorIntent)
        } catch (e: Exception) {
            android.util.Log.e("ScheduleAlarmReceiver", "Failed to stop monitor service", e)
        }

        // Show notification using NotificationHelper
        NotificationHelper.showUnblockedNotification(context)

        // Reschedule if repeating
        if (repeatDaily) {
            rescheduleForTomorrow(context)
        }
    }


    private fun rescheduleForTomorrow(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val startHour = prefs.getInt(KEY_START_HOUR, 9)
        val startMinute = prefs.getInt(KEY_START_MINUTE, 0)
        val endHour = prefs.getInt(KEY_END_HOUR, 18)
        val endMinute = prefs.getInt(KEY_END_MINUTE, 0)

        ScheduleManager.scheduleBlock(
            context = context,
            startHour = startHour,
            startMinute = startMinute,
            endHour = endHour,
            endMinute = endMinute,
            repeatDaily = true
        )
    }

    private fun showNotification(context: Context, notificationId: Int, title: String, message: String) {
        createNotificationChannel(context)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_lock)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(notificationId, notification)
    }

    private fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
            }
            val notificationManager = context.getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }
}
