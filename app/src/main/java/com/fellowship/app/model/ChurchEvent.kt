package com.fellowship.app.model

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

data class ChurchEvent(
    val id: String,
    val title: String,
    val host: String,
    val speaker: String,
    val location: String,
    val date: String,
    val time: String,
    val schedule: String
) {
    val isScheduleTemplate: Boolean get() = id.startsWith("evt_sched_")
}

object ChurchEventStore {
    private const val PREFS = "fellowship_events"
    private const val KEY = "events_json"

    /**
     * Builds the next upcoming programme template automatically from the real
     * Jehovah Ezer weekly schedule whenever no custom event is uploaded.
     */
    fun nextScheduledTemplate(now: Calendar = Calendar.getInstance()): ChurchEvent {
        data class WeeklySlot(
            val id: String,
            val dayOfWeek: Int,
            val endHour: Int,
            val title: String,
            val host: String,
            val speaker: String,
            val location: String,
            val time: String,
            val schedule: String
        )

        val slots = listOf(
            WeeklySlot(
                id = "evt_sched_sunday",
                dayOfWeek = Calendar.SUNDAY,
                endHour = 13,
                title = "Sunday Service",
                host = "Jehovah Ezer Fellowship",
                speaker = "Main Church Fellowship",
                location = "Magere Seeta",
                time = "10:00 AM – 1:00 PM",
                schedule = "10:00 AM – Praise & Worship\n10:45 AM – Prayer & Scripture Reading\n11:15 AM – Word / Sermon\n12:30 PM – Announcements & Fellowship"
            ),
            WeeklySlot(
                id = "evt_sched_tuesday",
                dayOfWeek = Calendar.TUESDAY,
                endHour = 20,
                title = "Bible Studies",
                host = "Jehovah Ezer Fellowship",
                speaker = "Bible Study Team",
                location = "Magere Seeta",
                time = "6:00 PM – 8:00 PM",
                schedule = "6:00 PM – Opening Prayer\n6:15 PM – Scripture Study & Discussion\n7:30 PM – Sharing & Closing Prayer"
            ),
            WeeklySlot(
                id = "evt_sched_saturday",
                dayOfWeek = Calendar.SATURDAY,
                endHour = 18,
                title = "Outreach",
                host = "Jehovah Ezer Fellowship",
                speaker = "Outreach Team",
                location = "Buyinja",
                time = "Saturday",
                schedule = "Opening Prayer & Briefing\nCommunity Outreach in Buyinja\nFellowship & Closing Prayer"
            )
        )

        val fmt = SimpleDateFormat("EEE, MMM d", Locale.ENGLISH)
        val currentHour = now.get(Calendar.HOUR_OF_DAY)

        var bestSlot = slots.first()
        var bestDaysAhead = Int.MAX_VALUE
        var bestCal = now.clone() as Calendar

        for (slot in slots) {
            val today = now.get(Calendar.DAY_OF_WEEK)
            var daysAhead = (slot.dayOfWeek - today + 7) % 7
            if (daysAhead == 0 && currentHour >= slot.endHour) {
                daysAhead = 7
            }
            if (daysAhead < bestDaysAhead) {
                bestDaysAhead = daysAhead
                bestSlot = slot
                bestCal = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, daysAhead) }
            }
        }

        val dateLabel = when (bestDaysAhead) {
            0 -> "Today · ${fmt.format(bestCal.time)}"
            1 -> "Tomorrow · ${fmt.format(bestCal.time)}"
            else -> fmt.format(bestCal.time)
        }

        return ChurchEvent(
            id = bestSlot.id,
            title = bestSlot.title,
            host = bestSlot.host,
            speaker = bestSlot.speaker,
            location = bestSlot.location,
            date = dateLabel,
            time = bestSlot.time,
            schedule = bestSlot.schedule
        )
    }

    fun load(context: Context): List<ChurchEvent> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = ArrayList<ChurchEvent>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.getString("id")
                // Skip legacy placeholder seed if present
                if (id == "evt_sample_1") continue
                list.add(
                    ChurchEvent(
                        id = id,
                        title = o.getString("title"),
                        host = o.optString("host", ""),
                        speaker = o.optString("speaker", ""),
                        location = o.optString("location", ""),
                        date = o.optString("date", ""),
                        time = o.optString("time", ""),
                        schedule = o.optString("schedule", "")
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    fun add(
        context: Context,
        title: String,
        host: String,
        speaker: String,
        location: String,
        date: String,
        time: String,
        schedule: String
    ): List<ChurchEvent> {
        val item = ChurchEvent(
            id = "evt_${UUID.randomUUID().toString().take(8)}",
            title = title.trim(),
            host = host.trim(),
            speaker = speaker.trim(),
            location = location.trim(),
            date = date.trim(),
            time = time.trim(),
            schedule = schedule.trim()
        )
        val next = listOf(item) + load(context)
        save(context, next)
        return next
    }

    fun delete(context: Context, id: String): List<ChurchEvent> {
        val next = load(context).filterNot { it.id == id }
        save(context, next)
        return next
    }

    private fun save(context: Context, items: List<ChurchEvent>) {
        val arr = JSONArray()
        items.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("host", e.host)
                    put("speaker", e.speaker)
                    put("location", e.location)
                    put("date", e.date)
                    put("time", e.time)
                    put("schedule", e.schedule)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, arr.toString())
            .apply()
    }
}
