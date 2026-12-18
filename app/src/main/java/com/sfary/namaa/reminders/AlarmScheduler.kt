package com.sfary.namaa.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.entity.ScheduledAlarmEntity
import java.time.ZoneId

/**
 * Turns planned reminders into AlarmManager alarms. Exact alarms are used when the user has
 * allowed them; otherwise Android may deliver within a short window. Every scheduled alarm is
 * recorded so stale ones can be cancelled after re-planning or a process restart.
 */
class AlarmScheduler(private val context: Context, private val db: () -> NamaaDatabase) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    suspend fun apply(planned: List<PlannedReminder>, zone: ZoneId = ZoneId.systemDefault()): Int {
        val dao = db().calendarDao()
        val wanted = planned.associateBy { it.key }
        val existing = dao.scheduledAlarms().associateBy { it.reminderKey }
        // Cancel alarms that are no longer planned.
        existing.keys.filter { it !in wanted }.forEach { key ->
            val pi = pending(existing.getValue(key).requestCode, null)
            alarms.cancel(pi)
            pi.cancel() // also drop the PendingIntent so lookups no longer find it
            dao.deleteAlarm(key)
        }
        var count = 0
        planned.forEach { r ->
            val trigger = r.at.atZone(zone).toInstant().toEpochMilli()
            val code = requestCode(r.key)
            val pi = pending(code, r)
            val exactAllowed = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
            try {
                if (exactAllowed) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
                else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            } catch (e: SecurityException) {
                // Permission revoked between the check and the call: fall back to an inexact alarm.
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            }
            dao.upsertAlarm(ScheduledAlarmEntity(r.key, trigger, code))
            count++
        }
        return count
    }

    /** Cancels everything (used before restoring a backup). */
    suspend fun cancelAll() {
        val dao = db().calendarDao()
        dao.scheduledAlarms().forEach { val pi = pending(it.requestCode, null); alarms.cancel(pi); pi.cancel() }
        dao.clearAlarms()
    }

    /** True when an alarm for [key] is currently registered (PendingIntents match on action + component). */
    fun isScheduled(key: String): Boolean = PendingIntent.getBroadcast(
        context, requestCode(key), Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_FIRE),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    ) != null

    private fun pending(code: Int, r: PlannedReminder?): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_FIRE)
        if (r != null) intent.putExtras(ReminderReceiver.extras(r))
        return PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    companion object {
        /** Stable, non-negative request code per reminder key. */
        fun requestCode(key: String): Int = key.hashCode() and 0x7FFFFFFF
    }
}
