package com.dontforget.app

import java.util.Calendar

const val ALL_DAYS = 127            // bit0 = Mon ... bit6 = Sun
const val EXTRA_ID = "reminder_id"
const val EXTRA_SNOOZE = "snooze"
const val ACTION_DONE = "com.dontforget.app.DONE"
const val ACTION_SNOOZE = "com.dontforget.app.SNOOZE"
val DAY_NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

data class Item(
    val id: String,
    var name: String,
    var days: Int = ALL_DAYS,
    var enabled: Boolean = true
)

data class Reminder(
    val id: Int,
    var label: String,
    var hour: Int,
    var minute: Int,
    var days: Int = ALL_DAYS,
    var enabled: Boolean = true
)

/** Calendar.DAY_OF_WEEK (Sun=1..Sat=7) -> bit index (Mon=0..Sun=6) */
fun dayBit(calendarDow: Int): Int = (calendarDow + 5) % 7

fun isToday(mask: Int): Boolean {
    val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    return (mask and (1 shl dayBit(dow))) != 0
}

fun daysSummary(mask: Int): String = when (mask and ALL_DAYS) {
    ALL_DAYS -> "Every day"
    31 -> "Weekdays"
    96 -> "Weekends"
    0 -> "Never"
    else -> DAY_NAMES.filterIndexed { i, _ -> (mask and (1 shl i)) != 0 }.joinToString(", ")
}

fun formatTime(h: Int, m: Int): String {
    val hh = if (h % 12 == 0) 12 else h % 12
    return String.format("%d:%02d %s", hh, m, if (h < 12) "AM" else "PM")
}
