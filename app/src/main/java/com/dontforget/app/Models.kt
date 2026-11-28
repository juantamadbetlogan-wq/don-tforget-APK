package com.dontforget.app

import java.util.Calendar

const val ALL_DAYS = 127            // bit0 = Mon ... bit6 = Sun
const val EXTRA_ID = "reminder_id"
const val EXTRA_SNOOZE = "snooze"
const val ACTION_DONE = "com.dontforget.app.DONE"
const val ACTION_SNOOZE = "com.dontforget.app.SNOOZE"
const val DEFAULT_ICON = "\uD83D\uDCCC"   // pushpin
val DAY_NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

val ICONS = listOf(
    "💳", "🆔", "🔑", "📱", "👛", "💼", "🎒", "🧳", "☂️", "💻",
    "🔌", "🔋", "🎧", "👓", "🕶️", "⌚", "💧", "🥤", "☕", "🍱",
    "🍎", "💊", "🧴", "😷", "🧻", "🧥", "🧢", "📚", "✏️", "📷",
    "🔦", "🎫", "💵", "🧾", "🚗", "⚽", "🏋️", "🐶", "📌", "⭐"
)

data class Item(
    val id: String,
    var name: String,
    var days: Int = ALL_DAYS,
    var enabled: Boolean = true,
    var icon: String = DEFAULT_ICON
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

/** Suggests an icon from the item's name; used for new items and items saved before icons existed. */
fun guessIcon(name: String): String {
    val n = name.lowercase().trim()
    return when {
        "wallet" in n || "purse" in n -> "👛"
        "phone" in n || "mobile" in n -> "📱"
        "key" in n -> "🔑"
        n == "id" || n.startsWith("id ") || n.endsWith(" id") ||
            "passport" in n || "license" in n || "licence" in n -> "🆔"
        "umbrella" in n -> "☂️"
        "laptop" in n || "computer" in n || "tablet" in n -> "💻"
        "charger" in n || "cable" in n || "plug" in n -> "🔌"
        "power bank" in n || "powerbank" in n || "battery" in n -> "🔋"
        "headphone" in n || "earphone" in n || "earbud" in n || "airpod" in n -> "🎧"
        "glasses" in n || "spectacle" in n -> "👓"
        "water" in n || "bottle" in n || "tumbler" in n -> "💧"
        "lunch" in n || "food" in n || "snack" in n -> "🍱"
        "medic" in n || "pill" in n || "vitamin" in n -> "💊"
        "mask" in n -> "😷"
        "jacket" in n || "coat" in n || "sweater" in n -> "🧥"
        "bag" in n || "backpack" in n -> "🎒"
        "card" in n || "atm" in n -> "💳"
        "cash" in n || "money" in n || "coin" in n -> "💵"
        "book" in n -> "📚"
        "watch" in n -> "⌚"
        else -> DEFAULT_ICON
    }
}
