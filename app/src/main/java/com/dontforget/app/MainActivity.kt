package com.dontforget.app

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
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
    private lateinit var panelSettings: View
    private lateinit var greeting: TextView
    private lateinit var summary: TextView
    private lateinit var status: TextView
    private lateinit var progress: LinearProgressIndicator
    private lateinit var fab: FloatingActionButton
    private lateinit var rowSound: View
    private lateinit var rowTone: View
    private lateinit var rowVibrate: View

    private lateinit var homeAdapter: RowAdapter<Item>
    private lateinit var itemsAdapter: RowAdapter<Item>
    private lateinit var remindersAdapter: RowAdapter<Reminder>

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { askExactAlarmOnce() }

    private val tonePicker =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            if (res.resultCode == RESULT_OK) {
                store.setSoundUri(pickedUri(res.data)?.toString())
                Notifier.applySettings(this)
                refreshSettings()
            }
        }

    @Suppress("DEPRECATION")
    private fun pickedUri(i: Intent?): Uri? =
        if (Build.VERSION.SDK_INT >= 33) {
            i?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            i?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = Store(this)
        Notifier.ensureChannel(this)

        panelHome = findViewById(R.id.panel_home)
        panelItems = findViewById(R.id.panel_items)
        panelReminders = findViewById(R.id.panel_reminders)
        panelSettings = findViewById(R.id.panel_settings)
        greeting = findViewById(R.id.greeting)
        summary = findViewById(R.id.summary)
        status = findViewById(R.id.status)
        progress = findViewById(R.id.progress)
        fab = findViewById(R.id.fab)
        rowSound = findViewById(R.id.row_sound)
        rowTone = findViewById(R.id.row_tone)
        rowVibrate = findViewById(R.id.row_vibrate)

        findViewById<TextView>(R.id.credits).text =
            "Don't Forget  v${versionName()}\nMade with Claude, Project by Stephen"

        homeAdapter = RowAdapter(R.layout.row_check) { v, item ->
            val cb = v.findViewById<CheckBox>(R.id.cb)
            val name = v.findViewById<TextView>(R.id.name)
            val icon = v.findViewById<TextView>(R.id.icon)
            name.text = item.name
            icon.text = item.icon
            cb.setOnCheckedChangeListener(null)
            cb.isChecked = item.id in checked
            strike(name, icon, cb.isChecked)
            cb.setOnCheckedChangeListener { _, on ->
                if (on) checked.add(item.id) else checked.remove(item.id)
                strike(name, icon, on)
                updateStatus()
            }
            v.setOnClickListener { cb.toggle() }
        }
        itemsAdapter = RowAdapter(R.layout.row_entry) { v, item ->
            v.findViewById<TextView>(R.id.icon).text = item.icon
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
            v.findViewById<TextView>(R.id.icon).text = "\u23F0"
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
        setupSettings()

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
        Scheduler.scheduleAll(this)
        refreshHome()
    }

    private fun versionName(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    } catch (e: Exception) {
        ""
    }

    private fun setupList(id: Int, adapter: RecyclerView.Adapter<*>) {
        val rv = findViewById<RecyclerView>(id)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter
    }

    private fun strike(name: TextView, icon: View, on: Boolean) {
        name.paintFlags = if (on) name.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        else name.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        name.alpha = if (on) 0.5f else 1f
        icon.alpha = if (on) 0.5f else 1f
    }

    private fun show(tab: Int) {
        currentTab = tab
        panelHome.visibility = if (tab == R.id.nav_home) View.VISIBLE else View.GONE
        panelItems.visibility = if (tab == R.id.nav_items) View.VISIBLE else View.GONE
        panelReminders.visibility = if (tab == R.id.nav_reminders) View.VISIBLE else View.GONE
        panelSettings.visibility = if (tab == R.id.nav_settings) View.VISIBLE else View.GONE
        fab.visibility =
            if (tab == R.id.nav_items || tab == R.id.nav_reminders) View.VISIBLE else View.GONE
        if (tab == R.id.nav_home) refreshHome()
        if (tab == R.id.nav_settings) refreshSettings()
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
            hour < 12 -> "Good morning"
            hour < 18 -> "Good afternoon"
            else -> "Good evening"
        }
        summary.text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
        val today = todayItems()
        checked.retainAll(today.map { it.id }.toSet())
        homeAdapter.submit(today)
        updateStatus()
    }

    private fun updateStatus() {
        val today = todayItems()
        val total = today.size
        val left = today.count { it.id !in checked }
        val done = total - left
        status.text = when {
            total == 0 -> "Nothing to bring today"
            left == 0 -> "All set \u2713"
            else -> "$done of $total packed"
        }
        progress.visibility = if (total == 0) View.INVISIBLE else View.VISIBLE
        progress.max = if (total == 0) 1 else total
        progress.setProgressCompat(done, true)
    }

    // ---------- settings ----------

    private fun bindRow(row: View, icon: String, title: String, subtitle: String) {
        row.findViewById<TextView>(R.id.icon).text = icon
        row.findViewById<TextView>(R.id.title).text = title
        row.findViewById<TextView>(R.id.subtitle).text = subtitle
    }

    private fun setupSettings() {
        bindRow(rowSound, "\uD83D\uDD14", "Sound", "Play a tone when a reminder arrives")
        bindRow(rowTone, "\uD83C\uDFB5", "Notification tone", toneName())
        bindRow(rowVibrate, "\uD83D\uDCF3", "Vibration", "Vibrate when a reminder arrives")

        val swSound = rowSound.findViewById<SwitchCompat>(R.id.sw)
        swSound.isChecked = store.soundOn()
        swSound.setOnCheckedChangeListener { _, on ->
            store.setSoundOn(on)
            Notifier.applySettings(this)
            refreshSettings()
        }
        rowSound.setOnClickListener { swSound.toggle() }

        val swVibrate = rowVibrate.findViewById<SwitchCompat>(R.id.sw)
        swVibrate.isChecked = store.vibrateOn()
        swVibrate.setOnCheckedChangeListener { _, on ->
            store.setVibrateOn(on)
            Notifier.applySettings(this)
        }
        rowVibrate.setOnClickListener { swVibrate.toggle() }

        rowTone.findViewById<View>(R.id.sw).visibility = View.GONE
        rowTone.setOnClickListener { chooseTone() }

        findViewById<Button>(R.id.btn_test).setOnClickListener { sendTest() }
    }

    private fun refreshSettings() {
        rowTone.findViewById<TextView>(R.id.subtitle).text = toneName()
        rowTone.alpha = if (store.soundOn()) 1f else 0.4f
    }

    private fun toneName(): String {
        val s = store.soundUri() ?: return "Default"
        return try {
            RingtoneManager.getRingtone(this, Uri.parse(s))?.getTitle(this) ?: "Custom"
        } catch (e: Exception) {
            "Custom"
        }
    }

    private fun chooseTone() {
        if (!store.soundOn()) {
            Toast.makeText(this, "Turn Sound on first", Toast.LENGTH_SHORT).show()
            return
        }
        val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Reminder tone")
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
        val cur = store.soundUri()
        if (cur != null) {
            i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(cur))
        }
        tonePicker.launch(i)
    }

    private fun sendTest() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(this, "Please allow notifications first", Toast.LENGTH_SHORT).show()
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        val sample = todayItems().ifEmpty { listOf(Item("test", "Wallet", icon = "\uD83D\uDC5B")) }
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        Notifier.show(this, Reminder(0, "Test reminder", hour, 0), sample)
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
        MaterialAlertDialogBuilder(this)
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
        textSize = 13f
        alpha = 0.7f
        setPadding(0, dp(20), 0, dp(8))
    }

    private fun textField(hintText: String, initial: String): Pair<TextInputLayout, TextInputEditText> {
        val til = TextInputLayout(this)
        til.hint = hintText
        val et = TextInputEditText(til.context)
        et.setText(initial)
        et.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        et.setSingleLine()
        til.addView(et)
        return Pair(til, et)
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

    private fun pickIcon(current: String, onPicked: (String) -> Unit) {
        val grid = GridLayout(this)
        grid.columnCount = 5
        grid.setPadding(dp(12), dp(8), dp(12), dp(8))
        var dlg: AlertDialog? = null
        val tonal = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimaryContainer, 0)
        ICONS.forEach { e ->
            val tv = TextView(this)
            tv.text = e
            tv.textSize = 26f
            tv.gravity = Gravity.CENTER
            tv.layoutParams = ViewGroup.LayoutParams(dp(52), dp(52))
            if (e == current) {
                val bg = GradientDrawable()
                bg.cornerRadius = dp(14).toFloat()
                bg.setColor(tonal)
                tv.background = bg
            }
            tv.setOnClickListener {
                onPicked(e)
                dlg?.dismiss()
            }
            grid.addView(tv)
        }
        val scroll = ScrollView(this)
        scroll.addView(grid)
        dlg = MaterialAlertDialogBuilder(this)
            .setTitle("Choose an icon")
            .setView(scroll)
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun editItem(existing: Item?) {
        var icon = existing?.icon ?: DEFAULT_ICON
        val box = dialogBox()
        val (nameLayout, name) = textField("Item (e.g. Umbrella)", existing?.name ?: "")
        val (chips, getMask) = dayChips(existing?.days ?: ALL_DAYS)

        val iconBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle)
        iconBtn.text = icon
        iconBtn.textSize = 22f
        iconBtn.setAllCaps(false)
        iconBtn.setPadding(0, 0, 0, 0)
        iconBtn.insetTop = 0
        iconBtn.insetBottom = 0
        iconBtn.setOnClickListener {
            pickIcon(icon) { picked ->
                icon = picked
                iconBtn.text = picked
            }
        }
        val topRow = LinearLayout(this)
        topRow.orientation = LinearLayout.HORIZONTAL
        topRow.gravity = Gravity.CENTER_VERTICAL
        val iconLp = LinearLayout.LayoutParams(dp(60), dp(56))
        iconLp.marginEnd = dp(12)
        topRow.addView(iconBtn, iconLp)
        topRow.addView(nameLayout, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        box.addView(topRow)
        box.addView(smallLabel("Remind me on"))
        box.addView(chips)

        val b = MaterialAlertDialogBuilder(this)
            .setTitle(if (existing == null) "New item" else "Edit item")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                val n = name.text.toString().trim()
                if (n.isNotEmpty()) {
                    val finalIcon = if (icon == DEFAULT_ICON) guessIcon(n) else icon
                    if (existing != null) {
                        existing.name = n
                        existing.days = getMask()
                        existing.icon = finalIcon
                    } else {
                        itemList.add(Item(store.newId(), n, getMask(), true, finalIcon))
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
        val (labelLayout, label) = textField("Label (e.g. Leaving for work)", existing?.label ?: "")
        val timeBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle)
        timeBtn.text = formatTime(h, m)
        timeBtn.setOnClickListener {
            val picker = MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_12H)
                .setHour(h)
                .setMinute(m)
                .setTitleText("Remind me at")
                .build()
            picker.addOnPositiveButtonClickListener {
                h = picker.hour
                m = picker.minute
                timeBtn.text = formatTime(h, m)
            }
            picker.show(supportFragmentManager, "time")
        }
        val (chips, getMask) = dayChips(existing?.days ?: 31)
        box.addView(smallLabel("Time"))
        box.addView(timeBtn)
        box.addView(smallLabel("Label"))
        box.addView(labelLayout)
        box.addView(smallLabel("Days"))
        box.addView(chips)

        val b = MaterialAlertDialogBuilder(this)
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
