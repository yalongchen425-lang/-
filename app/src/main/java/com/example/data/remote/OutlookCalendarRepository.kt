package com.example.data.remote

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.example.data.model.CalendarEvent
import com.example.data.model.DeviceCalendarInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class OutlookCalendarRepository(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun hasCalendarPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED

    suspend fun queryDeviceCalendars(): List<DeviceCalendarInfo> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) return@withContext emptyList()
        val result = mutableListOf<DeviceCalendarInfo>()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
        )
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                null,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
                val nameCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val accNameCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
                val accTypeCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_TYPE)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol) ?: "未命名行事曆"
                    val accountName = cursor.getString(accNameCol) ?: ""
                    val accountType = cursor.getString(accTypeCol) ?: ""
                    val combined = "$displayName $accountName $accountType".lowercase(Locale.ROOT)
                    val isOutlook = listOf("outlook", "office", "microsoft", "exchange", "hotmail", "live.com")
                        .any { combined.contains(it) }
                    result.add(
                        DeviceCalendarInfo(
                            id = id,
                            displayName = displayName,
                            accountName = accountName,
                            accountType = accountType,
                            isLikelyOutlook = isOutlook,
                        ),
                    )
                }
            }
        }
        result.sortedByDescending { it.isLikelyOutlook }
    }

    suspend fun fetchTodayFromDeviceCalendar(
        calendarId: Long,
        calendarName: String,
    ): Result<List<CalendarEvent>> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasCalendarPermission()) {
                throw SecurityException("尚未取得行事曆讀取權限")
            }
            val (dayStart, dayEnd) = todayBoundsMillis()
            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, dayStart)
            ContentUris.appendId(builder, dayEnd)

            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.EVENT_LOCATION,
                CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            )
            val selection = if (calendarId > 0L) {
                "${CalendarContract.Instances.CALENDAR_ID} = ?"
            } else {
                null
            }
            val selectionArgs = if (calendarId > 0L) arrayOf(calendarId.toString()) else null

            val events = mutableListOf<CalendarEvent>()
            context.contentResolver.query(
                builder.build(),
                projection,
                selection,
                selectionArgs,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val titleCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val beginCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                val locCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)
                val calNameCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)

                while (cursor.moveToNext()) {
                    val isAllDay = cursor.getInt(allDayCol) == 1
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "未命名行程"
                    val begin = cursor.getLong(beginCol)
                    val end = cursor.getLong(endCol)
                    val loc = cursor.getString(locCol)?.takeIf { it.isNotBlank() }
                    val cName = cursor.getString(calNameCol) ?: calendarName
                    events.add(
                        CalendarEvent(
                            id = "${cursor.getLong(idCol)}_$begin",
                            title = title,
                            startTimeMillis = begin,
                            endTimeMillis = end,
                            isAllDay = isAllDay,
                            location = loc,
                            calendarName = cName,
                        ),
                    )
                }
            }
            events.sortedWith(compareByDescending<CalendarEvent> { it.isAllDay }.thenBy { it.startTimeMillis })
        }
    }

    suspend fun fetchTodayFromIcsUrl(rawUrl: String): Result<List<CalendarEvent>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val normalized = normalizeAndValidateIcsUrl(rawUrl)
                val request = Request.Builder()
                    .url(normalized)
                    .header("Accept", "text/calendar,text/plain;q=0.9,*/*;q=0.1")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("無法讀取 Outlook 行事曆連結（HTTP ${response.code}），請確認已開啟「發布行事曆」並使用 .ics 連結。")
                    }
                    val contentLength = response.body?.contentLength() ?: -1L
                    if (contentLength > MAX_ICS_BYTES) {
                        throw IOException("行事曆檔案過大，請改用較短範圍的連結")
                    }
                    val body = response.body?.string() ?: throw IOException("行事曆內容為空")
                    if (!body.contains("BEGIN:VCALENDAR", ignoreCase = true)) {
                        throw IOException("此網址不是有效的 .ics 行事曆格式，請確認複製的是 Outlook 的 ICS 連結。")
                    }
                    val (dayStart, dayEnd) = todayBoundsMillis()
                    IcsParser.parseEventsForWindow(body, dayStart, dayEnd, "Outlook 行事曆")
                }
            }
        }

    fun normalizeAndValidateIcsUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        require(trimmed.isNotEmpty()) { "請先貼上 Outlook 的 .ics 行事曆連結" }
        val converted = if (trimmed.startsWith("webcal://", ignoreCase = true)) {
            "https://" + trimmed.substring("webcal://".length)
        } else {
            trimmed
        }
        val uri = runCatching { URI(converted) }.getOrElse {
            throw IllegalArgumentException("網址格式不正確，請重新貼上完整的 Outlook .ics 連結")
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        require(scheme == "https") { "為了安全，請使用 https:// 或 webcal:// 開頭的 Outlook 行事曆連結" }
        require(!uri.host.isNullOrBlank()) { "網址缺少網域名稱" }
        return converted
    }

    private fun todayBoundsMillis(): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            add(Calendar.MILLISECOND, -1)
        }
        return start.timeInMillis to end.timeInMillis
    }

    companion object {
        private const val MAX_ICS_BYTES = 5L * 1024L * 1024L // 5 MB safety cap
    }
}

internal object IcsParser {

    fun parseEventsForWindow(
        icsContent: String,
        windowStartMillis: Long,
        windowEndMillis: Long,
        calendarName: String,
    ): List<CalendarEvent> {
        val lines = unfoldLines(icsContent)
        val events = mutableListOf<CalendarEvent>()

        var inEvent = false
        var uid = ""
        var summary = ""
        var location: String? = null
        var dtStartLine = ""
        var dtEndLine = ""
        var rrule = ""

        for (line in lines) {
            when {
                line.equals("BEGIN:VEVENT", ignoreCase = true) -> {
                    inEvent = true
                    uid = ""
                    summary = ""
                    location = null
                    dtStartLine = ""
                    dtEndLine = ""
                    rrule = ""
                }
                line.equals("END:VEVENT", ignoreCase = true) && inEvent -> {
                    inEvent = false
                    if (dtStartLine.isNotBlank()) {
                        val parsed = parseEvent(
                            uid = uid.ifBlank { "${summary}_${dtStartLine}" },
                            summary = unescapeIcs(summary.ifBlank { "未命名行程" }),
                            location = location?.let(::unescapeIcs)?.takeIf { it.isNotBlank() },
                            dtStartLine = dtStartLine,
                            dtEndLine = dtEndLine,
                            rrule = rrule,
                            windowStart = windowStartMillis,
                            windowEnd = windowEndMillis,
                            calendarName = calendarName,
                        )
                        if (parsed != null) events.add(parsed)
                    }
                }
                inEvent -> {
                    val upper = line.uppercase(Locale.ROOT)
                    when {
                        upper.startsWith("UID:") -> uid = line.substringAfter(":")
                        upper.startsWith("SUMMARY") && line.contains(":") -> summary = line.substringAfter(":")
                        upper.startsWith("LOCATION") && line.contains(":") -> location = line.substringAfter(":")
                        upper.startsWith("DTSTART") && line.contains(":") -> dtStartLine = line
                        upper.startsWith("DTEND") && line.contains(":") -> dtEndLine = line
                        upper.startsWith("RRULE:") -> rrule = line.substringAfter(":")
                    }
                }
            }
        }

        return events.sortedWith(compareByDescending<CalendarEvent> { it.isAllDay }.thenBy { it.startTimeMillis })
    }

    private fun parseEvent(
        uid: String,
        summary: String,
        location: String?,
        dtStartLine: String,
        dtEndLine: String,
        rrule: String,
        windowStart: Long,
        windowEnd: Long,
        calendarName: String,
    ): CalendarEvent? {
        val startParsed = parseIcsDateLine(dtStartLine) ?: return null
        val endParsed = if (dtEndLine.isNotBlank()) parseIcsDateLine(dtEndLine) else null
        val duration = if (endParsed != null && endParsed.millis > startParsed.millis) {
            endParsed.millis - startParsed.millis
        } else {
            if (startParsed.isAllDay) 24L * 60L * 60L * 1000L else 60L * 60L * 1000L
        }

        val matchesDirect = startParsed.millis <= windowEnd && (startParsed.millis + duration) > windowStart
        if (matchesDirect) {
            return CalendarEvent(
                id = "${uid}_${startParsed.millis}",
                title = summary,
                startTimeMillis = startParsed.millis,
                endTimeMillis = startParsed.millis + duration,
                isAllDay = startParsed.isAllDay,
                location = location,
                calendarName = calendarName,
            )
        }

        if (rrule.isNotBlank() && startParsed.millis < windowEnd) {
            val recurringStart = matchRecurringToday(startParsed.millis, startParsed.isAllDay, rrule, windowStart)
            if (recurringStart != null) {
                return CalendarEvent(
                    id = "${uid}_${recurringStart}",
                    title = summary,
                    startTimeMillis = recurringStart,
                    endTimeMillis = recurringStart + duration,
                    isAllDay = startParsed.isAllDay,
                    location = location,
                    calendarName = calendarName,
                )
            }
        }
        return null
    }

    private fun matchRecurringToday(
        originalStartMillis: Long,
        isAllDay: Boolean,
        rrule: String,
        windowStart: Long,
    ): Long? {
        val parts = rrule.split(";").mapNotNull {
            val idx = it.indexOf('=')
            if (idx > 0) it.substring(0, idx).uppercase(Locale.ROOT) to it.substring(idx + 1).uppercase(Locale.ROOT) else null
        }.toMap()

        val untilStr = parts["UNTIL"]
        if (untilStr != null) {
            val untilMillis = parseRawDateTime(untilStr, null)?.millis
            if (untilMillis != null && untilMillis < windowStart) return null
        }

        val interval = parts["INTERVAL"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val origCal = Calendar.getInstance().apply { timeInMillis = originalStartMillis }
        val todayCal = Calendar.getInstance().apply { timeInMillis = windowStart }

        val freq = parts["FREQ"] ?: return null
        val daysDiff = ((todayCal.timeInMillis - startOfDay(origCal).timeInMillis) / (24L * 60L * 60L * 1000L)).toInt()
        if (daysDiff < 0) return null

        val applies = when (freq) {
            "DAILY" -> daysDiff % interval == 0
            "WEEKLY" -> {
                val byDay = parts["BYDAY"]
                val todayToken = calendarDayToIcsToken(todayCal.get(Calendar.DAY_OF_WEEK))
                val matchesDay = if (byDay.isNullOrBlank()) {
                    todayCal.get(Calendar.DAY_OF_WEEK) == origCal.get(Calendar.DAY_OF_WEEK)
                } else {
                    byDay.split(",").any { it.endsWith(todayToken) }
                }
                val weeksDiff = daysDiff / 7
                matchesDay && (weeksDiff % interval == 0)
            }
            else -> false
        }

        if (!applies) return null

        return Calendar.getInstance().apply {
            timeInMillis = windowStart
            if (!isAllDay) {
                set(Calendar.HOUR_OF_DAY, origCal.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, origCal.get(Calendar.MINUTE))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }.timeInMillis
    }

    private fun startOfDay(cal: Calendar): Calendar = (cal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun calendarDayToIcsToken(dayOfWeek: Int): String = when (dayOfWeek) {
        Calendar.MONDAY -> "MO"
        Calendar.TUESDAY -> "TU"
        Calendar.WEDNESDAY -> "WE"
        Calendar.THURSDAY -> "TH"
        Calendar.FRIDAY -> "FR"
        Calendar.SATURDAY -> "SA"
        else -> "SU"
    }

    private data class ParsedDate(val millis: Long, val isAllDay: Boolean)

    private fun parseIcsDateLine(line: String): ParsedDate? {
        val colonIdx = line.indexOf(':')
        if (colonIdx <= 0) return null
        val params = line.substring(0, colonIdx)
        val value = line.substring(colonIdx + 1).trim()
        val isAllDay = params.contains("VALUE=DATE", ignoreCase = true) &&
            !params.contains("VALUE=DATE-TIME", ignoreCase = true)
        val tzId = params.split(";").firstOrNull { it.startsWith("TZID=", ignoreCase = true) }
            ?.substringAfter("=")
            ?.trim('"')

        if (isAllDay || value.length == 8) {
            val fmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }
            val date = runCatching { fmt.parse(value.take(8)) }.getOrNull() ?: return null
            return ParsedDate(date.time, true)
        }
        return parseRawDateTime(value, tzId)
    }

    private fun parseRawDateTime(value: String, tzId: String?): ParsedDate? {
        val isUtc = value.endsWith("Z", ignoreCase = true)
        val clean = value.trimEnd('Z', 'z')
        val tz = when {
            isUtc -> TimeZone.getTimeZone("UTC")
            !tzId.isNullOrBlank() -> resolveOutlookTimeZone(tzId)
            else -> TimeZone.getDefault()
        }
        val pattern = when {
            clean.length >= 15 -> "yyyyMMdd'T'HHmmss"
            clean.length >= 13 -> "yyyyMMdd'T'HHmm"
            else -> return null
        }
        val fmt = SimpleDateFormat(pattern, Locale.US).apply { timeZone = tz }
        val date = runCatching { fmt.parse(clean.take(pattern.replace("'", "").length)) }.getOrNull()
            ?: return null
        return ParsedDate(date.time, false)
    }

    // Map common Microsoft / Outlook Windows timezone names to IANA TimeZone IDs
    private fun resolveOutlookTimeZone(raw: String): TimeZone {
        val mapped = when (raw) {
            "Taipei Standard Time" -> "Asia/Taipei"
            "Tokyo Standard Time" -> "Asia/Tokyo"
            "China Standard Time" -> "Asia/Shanghai"
            "Singapore Standard Time" -> "Asia/Singapore"
            "Korea Standard Time" -> "Asia/Seoul"
            "UTC" -> "UTC"
            "Pacific Standard Time" -> "America/Los_Angeles"
            "Eastern Standard Time" -> "America/New_York"
            "Central Standard Time" -> "America/Chicago"
            "GMT Standard Time" -> "Europe/London"
            else -> raw
        }
        val tz = TimeZone.getTimeZone(mapped)
        return if (tz.id == "GMT" && mapped != "GMT" && mapped != "UTC") TimeZone.getDefault() else tz
    }

    private fun unfoldLines(raw: String): List<String> {
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n")
        val out = mutableListOf<String>()
        for (line in normalized.split("\n")) {
            if ((line.startsWith(" ") || line.startsWith("\t")) && out.isNotEmpty()) {
                out[out.lastIndex] = out.last() + line.substring(1)
            } else if (line.isNotBlank()) {
                out.add(line)
            }
        }
        return out
    }

    private fun unescapeIcs(text: String): String =
        text.replace("\\n", "\n")
            .replace("\\N", "\n")
            .replace("\\,", ",")
            .replace("\\;", ";")
            .replace("\\\\", "\\")
}
