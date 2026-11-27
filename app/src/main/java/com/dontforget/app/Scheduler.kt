package com.dontforget.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object Scheduler {

    private fun pending(ctx: Context, id: Int, flags: Int): PendingIntent? {
        val intent = Intent(ctx, AlarmReceiver::class.java).putExtra(EXTRA_ID, id)
        return PendingIntent.getBroadcast(ctx, id, intent, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    fun scheduleAll(ctx: Context) {
        Store(ctx).reminders().forEach {
            if (it.enabled) schedule(ctx, it) else cancel(ctx, it.id)
        }
    }

    fun schedule(ctx: Context, r: Reminder) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val trigger = nextTrigger(r)
        if (trigger == null) {
            cancel(ctx, r.id)
            return
        }
        val pi = pending(ctx, r.id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        }
    }

    fun cancel(ctx: Context, id: Int) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = pending(ctx, id, PendingIntent.FLAG_NO_CREATE)
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    fun nextTrigger(r: Reminder): Long? {
        if ((r.days and ALL_DAYS) == 0) return null
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        for (offset in 0..7) {
            cal.timeInMillis = now
            cal.add(Calendar.DAY_OF_YEAR, offset)
            cal.set(Calendar.HOUR_OF_DAY, r.hour)
            cal.set(Calendar.MINUTE, r.minute)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val dayOk = (r.days and (1 shl dayBit(cal.get(Calendar.DAY_OF_WEEK)))) != 0
            if (cal.timeInMillis > now && dayOk) return cal.timeInMillis
        }
        return null
    }
}
