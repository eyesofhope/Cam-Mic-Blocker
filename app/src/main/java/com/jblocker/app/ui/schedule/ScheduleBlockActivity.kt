package com.jblocker.app.ui.schedule

import android.app.TimePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.recyclerview.widget.LinearLayoutManager
import com.jblocker.app.R
import com.jblocker.app.databinding.ActivityScheduleBlockBinding
import com.jblocker.app.schedule.ScheduleManager
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class ScheduleBlockActivity : AppCompatActivity() {

    private lateinit var binding: ActivityScheduleBlockBinding
    private lateinit var scheduleAdapter: ScheduleAdapter

    private var fromHour = 9
    private var fromMinute = 0
    private var toHour = 17
    private var toMinute = 0

    private val selectedDays = mutableSetOf(1, 2, 3, 4, 5) // Mon-Fri by default
    private lateinit var dayViews: List<TextView>
    private val scheduleList = mutableListOf<ScheduleItem>()

    companion object {
        private const val PREFS_NAME = "jblocker_schedule"
        private const val KEY_SCHEDULES = "schedules_json"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityScheduleBlockBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initDayViews()
        setupScheduleList()
        loadSchedules()
        setupListeners()
        updateTimeDisplays()
    }

    private fun initDayViews() {
        dayViews = listOf(
            binding.daySun, binding.dayMon, binding.dayTue,
            binding.dayWed, binding.dayThu, binding.dayFri, binding.daySat
        )

        dayViews.forEachIndexed { index, textView ->
            textView.setOnClickListener { toggleDay(index, textView) }
            updateDayAppearance(index, textView)
        }
    }

    private fun setupScheduleList() {
        scheduleAdapter = ScheduleAdapter(
            onItemClick = { schedule ->
                // Could open edit dialog
            }
        )
        binding.rvSchedules.layoutManager = LinearLayoutManager(this)
        binding.rvSchedules.adapter = scheduleAdapter
    }

    private fun toggleDay(dayIndex: Int, textView: TextView) {
        if (selectedDays.contains(dayIndex)) {
            selectedDays.remove(dayIndex)
        } else {
            selectedDays.add(dayIndex)
        }
        updateDayAppearance(dayIndex, textView)
    }

    private fun updateDayAppearance(dayIndex: Int, textView: TextView) {
        if (selectedDays.contains(dayIndex)) {
            textView.setBackgroundResource(R.drawable.bg_day_selector)
            textView.setTextColor(getColor(R.color.white))
        } else {
            textView.setBackgroundResource(R.drawable.bg_day_unselected)
            textView.setTextColor(getColor(R.color.gray))
        }
    }

    private fun updateDaySelectors() {
        dayViews.forEachIndexed { index, textView ->
            updateDayAppearance(index, textView)
        }
    }

    private fun updateTimeDisplays() {
        binding.tvFromTime.text = formatTime(fromHour, fromMinute)
        binding.tvToTime.text = formatTime(toHour, toMinute)
    }

    private fun formatTime(hour: Int, minute: Int): String {
        val h = if (hour == 0) 12 else if (hour > 12) hour - 12 else hour
        val amPm = if (hour < 12) "AM" else "PM"
        return String.format("%02d:%02d %s", h, minute, amPm)
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener { finish() }

        binding.layoutFromTime.setOnClickListener {
            showTimePicker(fromHour, fromMinute) { hour, minute ->
                fromHour = hour
                fromMinute = minute
                updateTimeDisplays()
            }
        }

        binding.layoutToTime.setOnClickListener {
            showTimePicker(toHour, toMinute) { hour, minute ->
                toHour = hour
                toMinute = minute
                updateTimeDisplays()
            }
        }

        binding.btnAddSchedule.setOnClickListener { saveNewSchedule() }
    }

    private fun showTimePicker(currentHour: Int, currentMinute: Int, onTimeSet: (Int, Int) -> Unit) {
        TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                onTimeSet(hourOfDay, minute)
            },
            currentHour,
            currentMinute,
            false
        ).show()
    }

    private fun saveNewSchedule() {
        if (selectedDays.isEmpty()) {
            Toast.makeText(this, "Select at least one day", Toast.LENGTH_SHORT).show()
            return
        }

        val scheduleName = generateScheduleName()

        val newSchedule = ScheduleItem(
            id = System.currentTimeMillis().toInt(),
            name = scheduleName,
            startHour = fromHour,
            startMinute = fromMinute,
            endHour = toHour,
            endMinute = toMinute,
            days = selectedDays.toSet(),
            blockCamera = binding.switchCamera.isChecked,
            blockMic = binding.switchMic.isChecked,
            isEnabled = true
        )

        scheduleList.add(newSchedule)
        saveSchedules()
        updateScheduleListUI()
        rescheduleAlarms()

        Toast.makeText(this, R.string.schedule_saved, Toast.LENGTH_SHORT).show()
    }

    private fun generateScheduleName(): String {
        return if (selectedDays.size == 7) {
            "Everyday"
        } else if (selectedDays == setOf(1, 2, 3, 4, 5)) {
            "Work Hours"
        } else if (selectedDays == setOf(0, 6)) {
            "Weekend"
        } else {
            "Custom Schedule"
        }
    }

    private fun loadSchedules() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val json = prefs.getString(KEY_SCHEDULES, null)

        scheduleList.clear()
        if (json != null) {
            try {
                val array = JSONArray(json)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val daysArray = obj.getJSONArray("days")
                    val days = mutableSetOf<Int>()
                    for (j in 0 until daysArray.length()) {
                        days.add(daysArray.getInt(j))
                    }
                    scheduleList.add(
                        ScheduleItem(
                            id = obj.getInt("id"),
                            name = obj.optString("name", "Schedule"),
                            startHour = obj.getInt("startHour"),
                            startMinute = obj.getInt("startMinute"),
                            endHour = obj.getInt("endHour"),
                            endMinute = obj.getInt("endMinute"),
                            days = days,
                            blockCamera = obj.optBoolean("blockCamera", true),
                            blockMic = obj.optBoolean("blockMic", true),
                            isEnabled = obj.optBoolean("isEnabled", true)
                        )
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        updateScheduleListUI()
    }

    private fun saveSchedules() {
        val array = JSONArray()
        scheduleList.forEach { schedule ->
            val obj = JSONObject().apply {
                put("id", schedule.id)
                put("name", schedule.name)
                put("startHour", schedule.startHour)
                put("startMinute", schedule.startMinute)
                put("endHour", schedule.endHour)
                put("endMinute", schedule.endMinute)
                put("days", JSONArray(schedule.days.toList()))
                put("blockCamera", schedule.blockCamera)
                put("blockMic", schedule.blockMic)
                put("isEnabled", schedule.isEnabled)
            }
            array.put(obj)
        }

        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit {
            putString(KEY_SCHEDULES, array.toString())
        }
    }

    private fun updateScheduleListUI() {
        scheduleAdapter.submitList(scheduleList.toList())
        binding.tvNoSchedules.visibility = if (scheduleList.isEmpty()) View.VISIBLE else View.GONE
        binding.rvSchedules.visibility = if (scheduleList.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun rescheduleAlarms() {
        ScheduleManager.cancelSchedule(this)

        val enabledSchedule = scheduleList.firstOrNull { it.isEnabled }
        if (enabledSchedule != null) {
            ScheduleManager.scheduleBlock(
                context = this,
                startHour = enabledSchedule.startHour,
                startMinute = enabledSchedule.startMinute,
                endHour = enabledSchedule.endHour,
                endMinute = enabledSchedule.endMinute,
                repeatDaily = enabledSchedule.days.size == 7
            )
        }
    }
}
