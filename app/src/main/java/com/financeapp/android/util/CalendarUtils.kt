package com.financeapp.android.util

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import java.time.LocalDate
import java.time.ZoneId

/**
 * Opens the phone's calendar app with a pre-filled reminder. No calendar
 * permission is required because the user confirms the event themselves.
 */
fun addEventToCalendar(
    context: Context,
    title: String,
    description: String,
    date: LocalDate,
    allDay: Boolean = true,
) {
    val startMillis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val endMillis = if (allDay) {
        date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    } else {
        startMillis + 60 * 60 * 1000L
    }
    val intent = Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        putExtra(CalendarContract.Events.TITLE, title)
        putExtra(CalendarContract.Events.DESCRIPTION, description)
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
        putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, allDay)
    }
    runCatching { context.startActivity(intent) }
}
