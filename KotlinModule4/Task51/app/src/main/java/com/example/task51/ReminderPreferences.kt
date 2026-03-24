package com.example.task51

import android.content.Context

object ReminderPreferences {
    private const val PREFS_NAME = "reminder_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_TRIGGER = "trigger"

    fun save(context: Context, enabled: Boolean, nextTriggerAt: Long?) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply {
                if (nextTriggerAt != null) putLong(KEY_TRIGGER, nextTriggerAt) else remove(KEY_TRIGGER)
            }
            .apply()
    }

    fun isEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)
    }

    fun getNextTriggerAt(context: Context): Long? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return if (prefs.contains(KEY_TRIGGER)) prefs.getLong(KEY_TRIGGER, 0L) else null
    }
}
