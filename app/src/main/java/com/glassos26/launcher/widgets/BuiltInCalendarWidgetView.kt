package com.glassos26.launcher.widgets

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.glassos26.launcher.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 2x2 / 4x2 Calendar glass widget showing weekday/date and the next CalendarContract event
 * with graceful fallback when READ_CALENDAR is not granted.
 */
class BuiltInCalendarWidgetView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val weekdayText: TextView
    private val dayNumberText: TextView
    private val monthText: TextView
    private val eventTitleText: TextView
    private val eventTimeText: TextView

    init {
        LayoutInflater.from(context).inflate(R.layout.widget_calendar, this, true)
        weekdayText = findViewById(R.id.calendar_weekday_text)
        dayNumberText = findViewById(R.id.calendar_day_number)
        monthText = findViewById(R.id.calendar_month_text)
        eventTitleText = findViewById(R.id.calendar_event_title)
        eventTimeText = findViewById(R.id.calendar_event_time)

        setOnClickListener { openSystemCalendar() }
        refresh()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        refresh()
    }

    fun refresh() {
        val now = Calendar.getInstance()
        weekdayText.text = SimpleDateFormat("EEEE", Locale.getDefault())
            .format(now.time)
            .uppercase(Locale.getDefault())
        dayNumberText.text = now.get(Calendar.DAY_OF_MONTH).toString()
        monthText.text = SimpleDateFormat("MMMM", Locale.getDefault()).format(now.time)

        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            eventTitleText.text = "Calendar access off"
            eventTimeText.text = "Grant permission in Settings"
            return
        }

        val nextEvent = queryNextEvent(System.currentTimeMillis())
        if (nextEvent == null) {
            eventTitleText.text = "No upcoming events"
            eventTimeText.text = "Clear schedule today"
        } else {
            eventTitleText.text = nextEvent.title
            eventTimeText.text = nextEvent.formattedTime
        }
    }

    private fun queryNextEvent(nowMillis: Long): CalendarEventSummary? {
        val endMillis = nowMillis + 7L * 24L * 60L * 60L * 1000L
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, nowMillis)
        ContentUris.appendId(builder, endMillis)

        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.ALL_DAY
        )

        return try {
            context.contentResolver.query(
                builder.build(),
                projection,
                "${CalendarContract.Instances.VISIBLE} = 1",
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val title = cursor.getString(0)?.takeIf { it.isNotBlank() } ?: "(Untitled)"
                    val begin = cursor.getLong(1)
                    val allDay = cursor.getInt(2) == 1
                    val timeLabel = if (allDay) {
                        SimpleDateFormat("EEE, MMM d · All day", Locale.getDefault()).format(Date(begin))
                    } else {
                        SimpleDateFormat("EEE, h:mm a", Locale.getDefault()).format(Date(begin))
                    }
                    CalendarEventSummary(title, timeLabel)
                } else {
                    null
                }
            }
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun openSystemCalendar() {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_CALENDAR)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // Ignore if no calendar app is installed
        }
    }

    private data class CalendarEventSummary(
        val title: String,
        val formattedTime: String
    )
}
