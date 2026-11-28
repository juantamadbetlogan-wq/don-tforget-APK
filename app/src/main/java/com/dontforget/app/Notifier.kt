package com.dontforget.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object Notifier {
    private const val LEGACY_CHANNEL = "reminders"

    /** Makes sure a channel matching the current sound/vibration settings exists. */
    fun ensureChannel(ctx: Context) {
        val store = Store(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val id = store.channelId()
        if (id.isEmpty() || nm.getNotificationChannel(id) == null) applySettings(ctx)
    }

    /**
     * Android fixes a channel's sound/vibration once it is created, so whenever the user
     * changes those settings we replace the channel with a fresh one.
     */
    fun applySettings(ctx: Context) {
        val store = Store(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val old = store.channelId()
        if (old.isNotEmpty()) nm.deleteNotificationChannel(old)
        nm.deleteNotificationChannel(LEGACY_CHANNEL)

        val id = "reminders_" + System.currentTimeMillis()
        val ch = NotificationChannel(id, "Reminders", NotificationManager.IMPORTANCE_HIGH)
        ch.description = "Reminders of things to bring when you go out"
        if (store.soundOn()) {
            val uri: Uri = store.soundUri()?.let { Uri.parse(it) }
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            ch.setSound(uri, attrs)
        } else {
            ch.setSound(null, null)
        }
        ch.enableVibration(store.vibrateOn())
        if (store.vibrateOn()) ch.vibrationPattern = longArrayOf(0, 250, 150, 250)
        nm.createNotificationChannel(ch)
        store.setChannelId(id)
    }

    fun show(ctx: Context, r: Reminder, items: List<Item>) {
        ensureChannel(ctx)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val greeting = when {
            r.hour < 12 -> "Good morning"
            r.hour < 18 -> "Good afternoon"
            else -> "Good evening"
        }
        val names = items.joinToString(", ") { "${it.icon} ${it.name}" }
        val bullets = items.joinToString("\n") { "\u2022 ${it.icon} ${it.name}" }
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            flags
        )
        val done = PendingIntent.getBroadcast(
            ctx, 200000 + r.id,
            Intent(ctx, ActionReceiver::class.java).setAction(ACTION_DONE).putExtra(EXTRA_ID, r.id),
            flags
        )
        val snooze = PendingIntent.getBroadcast(
            ctx, 300000 + r.id,
            Intent(ctx, ActionReceiver::class.java).setAction(ACTION_SNOOZE).putExtra(EXTRA_ID, r.id),
            flags
        )

        val n = NotificationCompat.Builder(ctx, Store(ctx).channelId())
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$greeting! ${r.label}")
            .setContentText("Don't forget: $names")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Before you go, make sure you have:\n$bullets"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, "Got everything", done)
            .addAction(0, "Snooze 10 min", snooze)
            .build()

        NotificationManagerCompat.from(ctx).notify(r.id, n)
    }
}
