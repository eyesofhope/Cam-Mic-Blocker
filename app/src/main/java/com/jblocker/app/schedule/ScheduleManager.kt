package com.jblocker.app.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/**
 * Manages scheduling of privacy block/unblock using AlarmManager.
 */
object ScheduleManager {

    private const val REQUEST_CODE_START = 2001
    private const val REQUEST_CODE_END = 2002

    const val ACTION_START_BLOCK = "com.jblocker.app.ACTION_START_BLOCK"
    const val ACTION_END_BLOCK = "com.jblocker.app.ACTION_END_BLOCK"
    const val EXTRA_REPEAT = "repeat_daily"

    /**
     * Schedule block start and end times.
     */
    fun scheduleBlock(
        context: Context,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        repeatDaily: Boolean
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        // Schedule start time
        val startCalendar = getNextOccurrence(startHour, startMinute)
        val startIntent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
            action = ACTION_START_BLOCK
            putExtra(EXTRA_REPEAT, repeatDaily)
        }
        val startPendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_START,
            startIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Schedule end time
        val endCalendar = getNextOccurrence(endHour, endMinute)
        val endIntent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
            action = ACTION_END_BLOCK
            putExtra(EXTRA_REPEAT, repeatDaily)
        }
        val endPendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_END,
            endIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Set alarms
        if (repeatDaily) {
            setRepeatingAlarm(alarmManager, startCalendar.timeInMillis, startPendingIntent)
            setRepeatingAlarm(alarmManager, endCalendar.timeInMillis, endPendingIntent)
        } else {
            setExactAlarm(alarmManager, startCalendar.timeInMillis, startPendingIntent)
            setExactAlarm(alarmManager, endCalendar.timeInMillis, endPendingIntent)
        }
    }

    /**
     * Cancel all scheduled alarms.
     */
    fun cancelSchedule(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val startIntent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
            action = ACTION_START_BLOCK
        }
        val startPendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_START,
            startIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val endIntent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
            action = ACTION_END_BLOCK
        }
        val endPendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_END,
            endIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.cancel(startPendingIntent)
        alarmManager.cancel(endPendingIntent)
    }


    private fun getNextOccurrence(hour: Int, minute: Int): Calendar {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // If time has passed today, schedule for tomorrow
        if (calendar.timeInMillis <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        return calendar
    }

    private fun setExactAlarm(alarmManager: AlarmManager, triggerTime: Long, pendingIntent: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                    android.util.Log.d("ScheduleManager", "Exact alarm scheduled for: $triggerTime")
                } else {
                    // Fallback to inexact alarm
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                    android.util.Log.d("ScheduleManager", "Inexact alarm scheduled (no permission) for: $triggerTime")
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                android.util.Log.d("ScheduleManager", "Exact alarm scheduled for: $triggerTime")
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                android.util.Log.d("ScheduleManager", "Exact alarm scheduled for: $triggerTime")
            }
        } catch (e: Exception) {
            android.util.Log.e("ScheduleManager", "Failed to schedule alarm", e)
        }
    }

    private fun setRepeatingAlarm(alarmManager: AlarmManager, triggerTime: Long, pendingIntent: PendingIntent) {
        // For repeating, we set exact alarm and reschedule in receiver
        setExactAlarm(alarmManager, triggerTime, pendingIntent)
    }
}
