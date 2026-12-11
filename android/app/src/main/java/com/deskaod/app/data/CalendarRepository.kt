package com.deskaod.app.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class CalendarRepository(private val context: Context) {

    private val zoneId = ZoneId.of("Asia/Hong_Kong")

    fun hasCalendarPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun getEventsForDate(date: LocalDate): List<CalendarEventItem> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) return@withContext emptyList()

        val startMillis = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMillis = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startMillis)
        ContentUris.appendId(builder, endMillis)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION
        )

        val events = mutableListOf<CalendarEventItem>()
        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                val idxId = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                val idxTitle = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val idxBegin = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val idxEnd = cursor.getColumnIndex(CalendarContract.Instances.END)
                val idxAllDay = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                val idxLoc = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)

                while (cursor.moveToNext()) {
                    val title = if (idxTitle >= 0) cursor.getString(idxTitle).orEmpty() else ""
                    if (title.isBlank()) continue
                    events.add(
                        CalendarEventItem(
                            id = if (idxId >= 0) cursor.getLong(idxId) else 0L,
                            title = title,
                            startMillis = if (idxBegin >= 0) cursor.getLong(idxBegin) else 0L,
                            endMillis = if (idxEnd >= 0) cursor.getLong(idxEnd) else 0L,
                            isAllDay = if (idxAllDay >= 0) cursor.getInt(idxAllDay) == 1 else false,
                            location = if (idxLoc >= 0) cursor.getString(idxLoc).orEmpty() else ""
                        )
                    )
                }
            }
        }
        events
    }

    suspend fun getEventCountsForMonth(yearMonth: YearMonth): Map<LocalDate, Int> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) return@withContext emptyMap()

        val firstDay = yearMonth.atDay(1)
        val lastDay = yearMonth.atEndOfMonth()
        val startMillis = firstDay.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMillis = lastDay.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startMillis)
        ContentUris.appendId(builder, endMillis)

        val projection = arrayOf(
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.TITLE
        )

        val counts = mutableMapOf<LocalDate, Int>()
        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                val idxBegin = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val idxAllDay = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                val idxTitle = cursor.getColumnIndex(CalendarContract.Instances.TITLE)

                while (cursor.moveToNext()) {
                    val title = if (idxTitle >= 0) cursor.getString(idxTitle).orEmpty() else ""
                    if (title.isBlank()) continue
                    val begin = if (idxBegin >= 0) cursor.getLong(idxBegin) else continue
                    val isAllDay = if (idxAllDay >= 0) cursor.getInt(idxAllDay) == 1 else false
                    val date = if (isAllDay) {
                        // All-day events are stored in UTC midnight in Android CalendarProvider
                        Instant.ofEpochMilli(begin).atZone(ZoneId.of("UTC")).toLocalDate()
                    } else {
                        Instant.ofEpochMilli(begin).atZone(zoneId).toLocalDate()
                    }
                    if (!date.isBefore(firstDay) && !date.isAfter(lastDay)) {
                        counts[date] = (counts[date] ?: 0) + 1
                    }
                }
            }
        }
        counts
    }
}
