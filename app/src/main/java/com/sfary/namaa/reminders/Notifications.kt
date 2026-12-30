package com.sfary.namaa.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sfary.namaa.MainActivity
import com.sfary.namaa.R

/** Notification channels; users can tune each one in Android settings. */
enum class Channel(val id: String, @param:StringRes val title: Int, val importance: Int) {
    TASKS("tasks", R.string.channel_tasks, NotificationManager.IMPORTANCE_HIGH),
    CALENDAR("calendar", R.string.channel_calendar, NotificationManager.IMPORTANCE_HIGH),
    FINANCE("finance", R.string.channel_finance, NotificationManager.IMPORTANCE_DEFAULT),
    DOCUMENTS("documents", R.string.channel_documents, NotificationManager.IMPORTANCE_DEFAULT),
    HABITS("habits", R.string.channel_habits, NotificationManager.IMPORTANCE_DEFAULT),
    ADHKAR("adhkar", R.string.channel_adhkar, NotificationManager.IMPORTANCE_DEFAULT),
    MEDICATIONS("medications", R.string.channel_medications, NotificationManager.IMPORTANCE_HIGH),
    FAMILY("family", R.string.channel_family, NotificationManager.IMPORTANCE_DEFAULT),
    HOME("home", R.string.channel_home, NotificationManager.IMPORTANCE_DEFAULT),
    GENERAL("general", R.string.channel_general, NotificationManager.IMPORTANCE_DEFAULT),
}

object Notifications {
    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        Channel.entries.forEach { c ->
            nm.createNotificationChannel(NotificationChannel(c.id, context.getString(c.title), c.importance))
        }
    }

    fun canPost(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    /** Intent that opens the app at [deepLink] (namaa://… route). */
    fun contentIntent(context: Context, deepLink: String, requestCode: Int): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLink), context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Posts a simple notification. Returns false when the user has not allowed notifications. */
    fun post(context: Context, channel: Channel, id: Int, title: String, text: String, deepLink: String, build: (NotificationCompat.Builder) -> Unit = {}): Boolean {
        if (!canPost(context)) return false
        val n = NotificationCompat.Builder(context, channel.id)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context, deepLink, id))
            .setColor(0xFF1E6BFF.toInt())
            .also(build)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(id, n); true
        } catch (e: SecurityException) {
            false
        }
    }
}
