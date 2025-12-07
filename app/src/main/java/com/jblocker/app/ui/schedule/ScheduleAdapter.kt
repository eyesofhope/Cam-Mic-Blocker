package com.jblocker.app.ui.schedule

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.jblocker.app.R

data class ScheduleItem(
    val id: Int,
    val name: String = "Schedule",
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val days: Set<Int>,
    val blockCamera: Boolean,
    val blockMic: Boolean,
    var isEnabled: Boolean
)

class ScheduleAdapter(
    private val onItemClick: (ScheduleItem) -> Unit
) : RecyclerView.Adapter<ScheduleAdapter.ScheduleViewHolder>() {

    private val schedules = mutableListOf<ScheduleItem>()

    fun submitList(list: List<ScheduleItem>) {
        schedules.clear()
        schedules.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ScheduleViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_schedule, parent, false)
        return ScheduleViewHolder(view)
    }

    override fun onBindViewHolder(holder: ScheduleViewHolder, position: Int) {
        holder.bind(schedules[position])
    }

    override fun getItemCount() = schedules.size

    inner class ScheduleViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvName: TextView = itemView.findViewById(R.id.tvScheduleName)
        private val tvDetails: TextView = itemView.findViewById(R.id.tvScheduleDetails)

        fun bind(schedule: ScheduleItem) {
            tvName.text = schedule.name

            val startTime = formatTime(schedule.startHour, schedule.startMinute)
            val endTime = formatTime(schedule.endHour, schedule.endMinute)
            val daysText = formatDays(schedule.days)

            tvDetails.text = "$startTime - $endTime • $daysText"

            itemView.setOnClickListener { onItemClick(schedule) }
        }

        private fun formatTime(hour: Int, minute: Int): String {
            val h = if (hour == 0) 12 else if (hour > 12) hour - 12 else hour
            val amPm = if (hour < 12) "AM" else "PM"
            return String.format("%d:%02d %s", h, minute, amPm)
        }

        private fun formatDays(days: Set<Int>): String {
            if (days.size == 7) return "Everyday"

            val dayNames = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
            val sorted = days.sorted()

            // Check for Mon-Fri
            if (sorted == listOf(1, 2, 3, 4, 5)) return "Mon - Fri"

            // Check for weekends
            if (sorted == listOf(0, 6)) return "Weekends"

            return sorted.map { dayNames[it] }.joinToString(", ")
        }
    }
}
