package com.sfary.namaa.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.sfary.namaa.NamaaApp
import com.sfary.namaa.R
import com.sfary.namaa.data.db.entity.SnoozeEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Shows the notification when a reminder alarm fires, with Done / Snooze actions. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val key = intent.getStringExtra(EXTRA_KEY) ?: return
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
        val link = intent.getStringExtra(EXTRA_LINK) ?: "namaa://home"
        val channel = Channel.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_CHANNEL) } ?: Channel.GENERAL
        val taskId = intent.getLongExtra(EXTRA_TASK, 0L)
        val habitId = intent.getLongExtra(EXTRA_HABIT, 0L)
        val medId = intent.getLongExtra(EXTRA_MED, 0L)
        val notificationId = AlarmScheduler.requestCode(key)
        Notifications.post(context, channel, notificationId, title, text, link) { b ->
            b.setCategory(if (channel == Channel.CALENDAR) NotificationCompat.CATEGORY_EVENT else NotificationCompat.CATEGORY_REMINDER)
            if (taskId != 0L || habitId != 0L) b.addAction(0, context.getString(R.string.action_done), action(context, ACTION_DONE, notificationId, key, taskId, habitId, title, text, link))
            if (medId != 0L) b.addAction(0, context.getString(R.string.med_taken_action), action(context, ACTION_DONE, notificationId, key, 0L, 0L, title, text, link, medId))
            b.addAction(0, context.getString(R.string.rem_snooze), action(context, ACTION_SNOOZE, notificationId, key, taskId, habitId, title, text, link))
        }
        val app = context.applicationContext as NamaaApp
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                app.container.database.calendarDao().deleteAlarm(key)
                if (key.startsWith("snooze:")) app.container.database.calendarDao().deleteSnooze(key.removePrefix("snooze:"))
                app.container.reminderSync.syncNow() // keep the next occurrences scheduled
            } finally { pending.finish() }
        }
    }

    private fun action(c: Context, action: String, nid: Int, key: String, task: Long, habit: Long, title: String, text: String, link: String, med: Long = 0L) =
        android.app.PendingIntent.getBroadcast(
            c, nid * 31 + action.hashCode(),
            Intent(c, NotificationActionReceiver::class.java).setAction(action)
                .putExtra(EXTRA_KEY, key).putExtra(EXTRA_TASK, task).putExtra(EXTRA_HABIT, habit).putExtra(EXTRA_MED, med).putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_TEXT, text).putExtra(EXTRA_LINK, link).putExtra(EXTRA_NID, nid),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )

    companion object {
        const val ACTION_FIRE = "com.sfary.namaa.REMINDER"
        const val ACTION_DONE = "com.sfary.namaa.REMINDER_DONE"
        const val ACTION_SNOOZE = "com.sfary.namaa.REMINDER_SNOOZE"
        const val EXTRA_KEY = "key"; const val EXTRA_TITLE = "title"; const val EXTRA_TEXT = "text"; const val EXTRA_LINK = "link"
        const val EXTRA_CHANNEL = "channel"; const val EXTRA_TASK = "task"; const val EXTRA_HABIT = "habit"; const val EXTRA_NID = "nid"
        const val EXTRA_MED = "medication"
        const val SNOOZE_MINUTES = 10L

        fun extras(r: PlannedReminder): Bundle = Bundle().apply {
            putString(EXTRA_KEY, r.key); putString(EXTRA_TITLE, r.title); putString(EXTRA_TEXT, r.text); putString(EXTRA_LINK, r.deepLink)
            putString(EXTRA_CHANNEL, r.channel.name); putLong(EXTRA_TASK, r.doneTaskId ?: 0L); putLong(EXTRA_HABIT, r.doneHabitId ?: 0L)
            putLong(EXTRA_MED, r.doneMedicationId ?: 0L)
        }
    }
}

/** Handles the notification buttons. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as NamaaApp
        val nid = intent.getIntExtra(ReminderReceiver.EXTRA_NID, 0)
        NotificationManagerCompat.from(context).cancel(nid)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                val c = app.container
                when (intent.action) {
                    ReminderReceiver.ACTION_DONE -> {
                        intent.getLongExtra(ReminderReceiver.EXTRA_TASK, 0L).takeIf { it != 0L }?.let { c.planningRepository.completeTask(it) }
                        intent.getLongExtra(ReminderReceiver.EXTRA_HABIT, 0L).takeIf { it != 0L }?.let { c.planningRepository.checkIn(it, c.time.today()) }
                        intent.getLongExtra(ReminderReceiver.EXTRA_MED, 0L).takeIf { it != 0L }?.let { med ->
                            doseTime(intent.getStringExtra(ReminderReceiver.EXTRA_KEY))?.let { at -> c.medicationRepository.markTaken(med, at) }
                        }
                    }
                    ReminderReceiver.ACTION_SNOOZE -> {
                        val key = intent.getStringExtra(ReminderReceiver.EXTRA_KEY) ?: return@launch
                        c.database.calendarDao().upsertSnooze(
                            SnoozeEntity(
                                reminderKey = key.removePrefix("snooze:"),
                                untilEpochMs = c.time.nowMillis() + ReminderReceiver.SNOOZE_MINUTES * 60_000,
                                title = intent.getStringExtra(ReminderReceiver.EXTRA_TITLE).orEmpty(),
                                text = intent.getStringExtra(ReminderReceiver.EXTRA_TEXT).orEmpty(),
                                deepLink = intent.getStringExtra(ReminderReceiver.EXTRA_LINK) ?: "namaa://home",
                            ),
                        )
                    }
                }
                c.reminderSync.syncNow()
            } finally { pending.finish() }
        }
    }
}

/** The dose time inside a medication reminder key ("med:<id>:<date-time>"). */
internal fun doseTime(key: String?): java.time.LocalDateTime? =
    key?.takeIf { it.startsWith("med:") }?.split(':', limit = 3)?.getOrNull(2)?.let { runCatching { java.time.LocalDateTime.parse(it) }.getOrNull() }

/**
 * Re-plans every reminder after events that clear or shift alarms: device reboot, app update,
 * manual time change and time-zone change (reminders keep their local clock time).
 */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
            -> ReminderSync.enqueue(context, replaceAll = true)
        }
    }
}
