package com.dontforget.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_ID, -1)
        val snooze = intent.getBooleanExtra(EXTRA_SNOOZE, false)
        val store = Store(context)
        val r = store.reminders().firstOrNull { it.id == id } ?: return
        if (!r.enabled) return
        if (!snooze) Scheduler.schedule(context, r)   // line up the next occurrence first
        val items = store.items().filter { it.enabled && isToday(it.days) }
        if (items.isNotEmpty()) Notifier.show(context, r, items)
    }
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_ID, -1)
        NotificationManagerCompat.from(context).cancel(id)
        if (intent.action == ACTION_SNOOZE) {
            val am = context.getSystemService(AlarmManager::class.java)
            val pi = PendingIntent.getBroadcast(
                context, 100000 + id,
                Intent(context, AlarmReceiver::class.java)
                    .putExtra(EXTRA_ID, id).putExtra(EXTRA_SNOOZE, true),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            am.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + 10 * 60 * 1000L,
                pi
            )
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Scheduler.scheduleAll(context)
    }
}
