package com.dontforget.app

import android.Manifest
import android.app.AlarmManager
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class RowAdapter<T>(
    private val layout: Int,
    private val bind: (View, T) -> Unit
) : RecyclerView.Adapter<RowAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v)

    private var data: List<T> = emptyList()

    fun submit(list: List<T>) {
        data = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(layout, parent, false))

    override fun getItemCount(): Int = data.size

    override fun onBindViewHolder(holder: VH, position: Int) = bind(holder.itemView, data[position])
}

class MainActivity : AppCompatActivity() {

    private lateinit var store: Store
    private var itemList = mutableListOf<Item>()
    private var reminderList = mutableListOf<Reminder>()
    private val checked = mutableSetOf<String>()
    private var currentTab = R.id.nav_home

    private lateinit var panelHome: View
    private lateinit var panelItems: View
    private lateinit var panelReminders: View
    private lateinit var greeting: TextView
    private lateinit var summary: TextView
    private lateinit var status: TextView
    private lateinit var fab: FloatingActionButton

    private lateinit var homeAdapter: RowAdapter<Item>
    private lateinit var itemsAdapter: RowAdapter<Item>
    private lateinit var remindersAdapter: RowAdapter<Reminder>

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { askExactAlarmOnce() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = Store(this)
        Notifier.ensureChannel(this)

        panelHome = findViewById(R.id.panel_home)
        panelItems = findViewById(R.id.panel_items)
        panelReminders = findViewById(R.id.panel_reminders)
        greeting = findViewById(R.id.greeting)
        summary = findViewById(R.id.summary)
        status = findViewById(R.id.status)
        fab = findViewById(R.id.fab)

        homeAdapter = RowAdapter(R.layout.row_check) { v, item ->
            val cb = v.findViewById<CheckBox>(R.id.cb)
            cb.setOnCheckedChangeListener(null)
            cb.text = item.name
            cb.isChecked = item.id in checked
            cb.setOnCheckedChangeListener { _, on ->
                if (on) checked.add(item.id) else checked.remove(item.id)
                updateStatus()
            }
        }
        itemsAdapter = RowAdapter(R.layout.row_entry) { v, item ->
            v.findViewById<TextView>(R.id.title).text = item.name
            v.findViewById<TextView>(R.id.subtitle).text = daysSummary(item.days)
            val sw = v.findViewById<SwitchCompat>(R.id.sw)
            sw.setOnCheckedChangeListener(null)
            sw.isChecked = item.enabled
            sw.setOnCheckedChangeListener { _, on ->
                item.enabled = on
                store.saveItems(itemList)
                refreshHome()
            }
            v.setOnClickListener { editItem(item) }
        }
        remindersAdapter = RowAdapter(R.layout.row_entry) { v, r ->
            v.findViewById<TextView>(R.id.title).text = formatTime(r.hour, r.minute)
            v.findViewById<TextView>(R.id.subtitle).text = "${r.label} \u00B7 ${daysSummary(r.days)}"
            val sw = v.findViewById<SwitchCompat>(R.id.sw)
            sw.setOnCheckedChangeListener(null)
            sw.isChecked = r.enabled
            sw.setOnCheckedChangeListener { _, on ->
                r.enabled = on
                store.saveReminders(reminderList)
                if (on) Scheduler.schedule(this, r) else Scheduler.cancel(this, r.id)
            }
            v.setOnClickListener { editReminder(r) }
        }

        setupList(R.id.home_list, homeAdapter)
        setupList(R.id.items_list, itemsAdapter)
        setupList(R.id.reminders_list, remindersAdapter)

        findViewById<Button>(R.id.btn_reset).setOnClickListener {
            checked.clear()
            refreshHome()
        }
        fab.setOnClickListener {
            if (currentTab == R.id.nav_items) editItem(null) else editReminder(null)
        }
        findViewById<BottomNavigationView>(R.id.bottom_nav).setOnItemSelectedListener {
            show(it.itemId)
            true
        }

        loadAll()
        show(R.id.nav_home)
        Scheduler.scheduleAll(this)
        requestPermissions()
    }

    override fun onResume() {
        super.onResume()
        Scheduler.scheduleAll(this)   // picks up exact-alarm permission if just granted
        refreshHome()
    }

    private fun setupList(id: Int, adapter: RecyclerView.Adapter<*>) {
        val rv = findViewById<RecyclerView>(id)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter
    }

    private fun show(tab: Int) {
        currentTab = tab
        panelHome.visibility = if (tab == R.id.nav_home) View.VISIBLE else View.GONE
        panelItems.visibility = if (tab == R.id.nav_items) View.VISIBLE else View.GONE
        panelReminders.visibility = if (tab == R.id.nav_reminders) View.VISIBLE else View.GONE
        fab.visibility = if (tab == R.id.nav_home) View.GONE else View.VISIBLE
        if (tab == R.id.nav_home) refreshHome()
    }

    private fun loadAll() {
        itemList = store.items()
        reminderList = store.reminders()
        itemsAdapter.submit(itemList)
        remindersAdapter.submit(reminderList)
        refreshHome()
    }

    private fun todayItems(): List<Item> = itemList.filter { it.enabled && isToday(it.days) }

    private fun refreshHome() {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        greeting.text = when {
            hour < 12 -> "Good morning \u2600\uFE0F"
            hour < 18 -> "Good afternoon \uD83D\uDC4B"
            else -> "Good evening \uD83C\uDF19"
        }
        val day = SimpleDateFormat("EEEE", Locale.getDefault()).format(Date())
        summary.text = "Things to bring today ($day). Tick them off as you grab them."
        val today = todayItems()
        checked.retainAll(today.map { it.id }.toSet())
        homeAdapter.submit(today)
        updateStatus()
    }

    private fun updateStatus() {
        val today = todayItems()
        val left = today.count { it.id !in checked }
        status.text = when {
            today.isEmpty() -> "Nothing on your list for today."
            left == 0 -> "\u2705 You're all set! Have a great day."
            left == 1 -> "1 thing left to grab before you go"
            else -> "$left things left to grab before you go"
        }
    }

    // ---------- permissions ----------

    private fun requestPermissions() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            askExactAlarmOnce()
        }
    }

    private fun askExactAlarmOnce() {
        if (Build.VERSION.SDK_INT < 31) return
        val am = getSystemService(AlarmManager::class.java)
        if (am.canScheduleExactAlarms() || store.flag("asked_exact")) return
        store.setFlag("asked_exact")
        AlertDialog.Builder(this)
            .setTitle("Allow on-time reminders")
            .setMessage("To remind you at the exact minute, Android needs your permission for alarms & reminders. Without it, reminders may arrive a few minutes late.")
            .setPositiveButton("Open settings") { _, _ ->
                startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))
                )
            }
            .setNegativeButton("Later", null)
            .show()
    }

    // ---------- dialogs ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun dialogBox(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(24), dp(8), dp(24), 0)
    }

    private fun smallLabel(text: String): TextView = TextView(this).apply {
        this.text = text
        setPadding(0, dp(16), 0, dp(4))
    }

    private fun dayChips(mask: Int): Pair<ChipGroup, () -> Int> {
        val group = ChipGroup(this)
        val chips = DAY_NAMES.mapIndexed { i, n ->
            Chip(this).apply {
                text = n
                isCheckable = true
                isChecked = (mask and (1 shl i)) != 0
            }.also { group.addView(it) }
        }
        val getMask: () -> Int = {
            var m = 0
            chips.forEachIndexed { i, c -> if (c.isChecked) m = m or (1 shl i) }
            m
        }
        return Pair(group, getMask)
    }

    private fun editItem(existing: Item?) {
        val box = dialogBox()
        val name = EditText(this).apply {
            hint = "e.g. Umbrella, Laptop, Water bottle"
            setText(existing?.name ?: "")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setSingleLine()
        }
        val (chips, getMask) = dayChips(existing?.days ?: ALL_DAYS)
        box.addView(name)
        box.addView(smallLabel("Remind me about this on"))
        box.addView(chips)

        val b = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Add a thing to remember" else "Edit")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                val n = name.text.toString().trim()
                if (n.isNotEmpty()) {
                    if (existing != null) {
                        existing.name = n
                        existing.days = getMask()
                    } else {
                        itemList.add(Item(store.newId(), n, getMask()))
                    }
                    store.saveItems(itemList)
                    itemsAdapter.submit(itemList)
                    refreshHome()
                }
            }
            .setNegativeButton("Cancel", null)
        if (existing != null) {
            b.setNeutralButton("Delete") { _, _ ->
                itemList.remove(existing)
                store.saveItems(itemList)
                itemsAdapter.submit(itemList)
                refreshHome()
            }
        }
        b.show()
    }

    private fun editReminder(existing: Reminder?) {
        var h = existing?.hour ?: 8
        var m = existing?.minute ?: 0
        val box = dialogBox()
        val label = EditText(this).apply {
            hint = "e.g. Leaving for work"
            setText(existing?.label ?: "")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setSingleLine()
        }
        val timeBtn = Button(this).apply { text = formatTime(h, m) }
        timeBtn.setOnClickListener {
            TimePickerDialog(this, { _, hh, mm ->
                h = hh
                m = mm
                timeBtn.text = formatTime(h, m)
            }, h, m, false).show()
        }
        val (chips, getMask) = dayChips(existing?.days ?: 31)
        box.addView(smallLabel("Remind me at"))
        box.addView(timeBtn)
        box.addView(smallLabel("Label"))
        box.addView(label)
        box.addView(smallLabel("On these days"))
        box.addView(chips)

        val b = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "New reminder" else "Edit reminder")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                val text = label.text.toString().trim().ifEmpty { "Time to head out" }
                val r = existing ?: Reminder(store.nextReminderId(), text, h, m, getMask())
                r.label = text
                r.hour = h
                r.minute = m
                r.days = getMask()
                r.enabled = true
                if (existing == null) reminderList.add(r)
                store.saveReminders(reminderList)
                Scheduler.schedule(this, r)
                remindersAdapter.submit(reminderList)
            }
            .setNegativeButton("Cancel", null)
        if (existing != null) {
            b.setNeutralButton("Delete") { _, _ ->
                Scheduler.cancel(this, existing.id)
                reminderList.remove(existing)
                store.saveReminders(reminderList)
                remindersAdapter.submit(reminderList)
            }
        }
        b.show()
    }
}
