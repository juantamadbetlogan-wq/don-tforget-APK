package com.dontforget.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class Store(context: Context) {
    private val p = context.applicationContext
        .getSharedPreferences("dontforget", Context.MODE_PRIVATE)

    fun newId(): String = UUID.randomUUID().toString()

    fun items(): MutableList<Item> {
        val raw = p.getString("items", null)
        if (raw == null) {
            val defaults = mutableListOf(
                Item(newId(), "Wallet"),
                Item(newId(), "Phone"),
                Item(newId(), "Keys"),
                Item(newId(), "ID")
            )
            saveItems(defaults)
            return defaults
        }
        val a = JSONArray(raw)
        return MutableList(a.length()) {
            val o = a.getJSONObject(it)
            Item(
                o.getString("id"),
                o.getString("name"),
                o.optInt("days", ALL_DAYS),
                o.optBoolean("enabled", true)
            )
        }
    }

    fun saveItems(list: List<Item>) {
        val a = JSONArray()
        list.forEach {
            a.put(
                JSONObject().put("id", it.id).put("name", it.name)
                    .put("days", it.days).put("enabled", it.enabled)
            )
        }
        p.edit().putString("items", a.toString()).apply()
    }

    fun reminders(): MutableList<Reminder> {
        val raw = p.getString("reminders", null)
        if (raw == null) {
            val defaults = mutableListOf(Reminder(1, "Heading out for the day", 7, 30, 31, true))
            saveReminders(defaults)
            return defaults
        }
        val a = JSONArray(raw)
        return MutableList(a.length()) {
            val o = a.getJSONObject(it)
            Reminder(
                o.getInt("id"),
                o.getString("label"),
                o.getInt("hour"),
                o.getInt("minute"),
                o.optInt("days", ALL_DAYS),
                o.optBoolean("enabled", true)
            )
        }
    }

    fun saveReminders(list: List<Reminder>) {
        val a = JSONArray()
        list.forEach {
            a.put(
                JSONObject().put("id", it.id).put("label", it.label)
                    .put("hour", it.hour).put("minute", it.minute)
                    .put("days", it.days).put("enabled", it.enabled)
            )
        }
        p.edit().putString("reminders", a.toString()).apply()
    }

    fun nextReminderId(): Int {
        val id = p.getInt("next_rid", 2)
        p.edit().putInt("next_rid", id + 1).apply()
        return id
    }

    fun flag(key: String): Boolean = p.getBoolean(key, false)
    fun setFlag(key: String) = p.edit().putBoolean(key, true).apply()
}
