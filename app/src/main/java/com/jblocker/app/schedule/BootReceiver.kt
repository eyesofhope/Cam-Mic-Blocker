package com.jblocker.app.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Restores scheduled alarms after device reboot.
 */
class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val PREFS_NAME = "jblocker_schedule"
        private const val KEY_START_HOUR = "start_hour"
        private const val KEY_START_MINUTE = "start_minute"
        private const val KEY_END_HOUR = "end_hour"
        private const val KEY_END_MINUTE = "end_minute"
        private const val KEY_REPEAT = "repeat_daily"
        private const val KEY_ENABLED = "schedule_enabled"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            restoreSchedule(context)
        }
    }

    private fun restoreSchedule(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        
        if (!prefs.getBoolean(KEY_ENABLED, false)) {
            return
        }

        val startHour = prefs.getInt(KEY_START_HOUR, 9)
        val startMinute = prefs.getInt(KEY_START_MINUTE, 0)
        val endHour = prefs.getInt(KEY_END_HOUR, 18)
        val endMinute = prefs.getInt(KEY_END_MINUTE, 0)
        val repeatDaily = prefs.getBoolean(KEY_REPEAT, false)

        ScheduleManager.scheduleBlock(
            context = context,
            startHour = startHour,
            startMinute = startMinute,
            endHour = endHour,
            endMinute = endMinute,
            repeatDaily = repeatDaily
        )
    }
}
