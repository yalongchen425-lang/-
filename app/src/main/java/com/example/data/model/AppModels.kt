package com.example.data.model

import java.util.Calendar

enum class CurveDifficulty(
    val displayName: String,
    val description: String,
    val toleranceMultiplier: Float,
) {
    GENTLE(
        displayName = "溫柔 S",
        description = "寬敞滑順，輕柔喚醒",
        toleranceMultiplier = 1.45f,
    ),
    STANDARD(
        displayName = "標準 S",
        description = "經典彎道，清醒剛好",
        toleranceMultiplier = 1.15f,
    ),
    DOUBLE_S(
        displayName = "挑戰雙 S",
        description = "雙重轉彎，絕對不賴床",
        toleranceMultiplier = 0.95f,
    );

    companion object {
        fun fromName(value: String): CurveDifficulty =
            entries.firstOrNull { it.name == value } ?: STANDARD
    }
}

enum class BroadcastTone(
    val displayName: String,
    val description: String,
) {
    ENERGETIC(
        displayName = "活力元氣",
        description = "像陽光一樣朝氣滿滿地陪你起床",
    ),
    GENTLE(
        displayName = "溫柔陪伴",
        description = "輕聲細語，給你安心溫暖的早安",
    ),
    PLAYFUL(
        displayName = "幽默輕鬆",
        description = "帶點俏皮鼓勵，讓早晨心情變好",
    );

    companion object {
        fun fromName(value: String): BroadcastTone =
            entries.firstOrNull { it.name == value } ?: GENTLE
    }
}

enum class CalendarSourceMode(val displayName: String) {
    NONE("尚未連結"),
    ICS_URL("Outlook 訂閱連結 (.ics)"),
    DEVICE_CALENDAR("手機已同步行事曆"),
    ;

    companion object {
        fun fromName(value: String): CalendarSourceMode =
            entries.firstOrNull { it.name == value } ?: NONE
    }
}

data class CityPreset(
    val name: String,
    val region: String,
    val latitude: Double,
    val longitude: Double,
)

val DEFAULT_CITY_PRESETS = listOf(
    CityPreset("台北", "台灣", 25.0330, 121.5654),
    CityPreset("新北", "台灣", 25.0120, 121.4657),
    CityPreset("桃園", "台灣", 24.9936, 121.3010),
    CityPreset("新竹", "台灣", 24.8138, 120.9675),
    CityPreset("台中", "台灣", 24.1477, 120.6736),
    CityPreset("台南", "台灣", 22.9999, 120.2269),
    CityPreset("高雄", "台灣", 22.6273, 120.3014),
    CityPreset("花蓮", "台灣", 23.9872, 121.6016),
    CityPreset("東京", "日本", 35.6762, 139.6503),
    CityPreset("大阪", "日本", 34.6937, 135.5023),
)

data class HourlyWeatherPoint(
    val timeLabel: String,
    val temperatureC: Double,
    val rainProbability: Int,
    val weatherCode: Int,
)

data class WeatherSnapshot(
    val cityName: String,
    val currentTempC: Double,
    val apparentTempC: Double,
    val highTempC: Double,
    val lowTempC: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val rainProbabilityPercent: Int,
    val weatherCode: Int,
    val conditionLabel: String,
    val friendlyTip: String,
    val hourlyForecast: List<HourlyWeatherPoint>,
    val updatedAtMillis: Long,
)

data class CalendarEvent(
    val id: String,
    val title: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val isAllDay: Boolean,
    val location: String?,
    val calendarName: String,
)

data class DeviceCalendarInfo(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val accountType: String,
    val isLikelyOutlook: Boolean,
)

enum class WakeMode(
    val displayName: String,
    val description: String,
    val overSnoozeWarning: String?,
) {
    NORMAL(
        displayName = "一般模式",
        description = "溫柔提醒，輕鬆起床",
        overSnoozeWarning = null,
    ),
    STUDENT(
        displayName = "學生模式",
        description = "延後超過 3 次會大聲提醒成績危機！",
        overSnoozeWarning = "再延後就要和成績說掰掰囉！",
    ),
    WORKER(
        displayName = "上班族模式",
        description = "延後超過 3 次會大聲提醒薪水危機！",
        overSnoozeWarning = "再延後就要和薪水說掰掰囉！",
    );

    companion object {
        fun fromName(value: String): WakeMode =
            entries.firstOrNull { it.name == value } ?: NORMAL
    }
}

enum class WeekLayoutMode(
    val displayName: String,
    val description: String,
) {
    AUTO_ALTERNATE(
        displayName = "單雙週自動切換",
        description = "單數週：關閉S形＋延後按鍵／雙數週：關閉按鍵＋延後S形",
    ),
    FORCE_ODD(
        displayName = "固定單數週",
        description = "關閉用 S 形滑動，延後用大按鍵",
    ),
    FORCE_EVEN(
        displayName = "固定雙數週",
        description = "關閉用大按鍵，延後用 S 形滑動",
    );

    companion object {
        fun fromName(value: String): WeekLayoutMode =
            entries.firstOrNull { it.name == value } ?: AUTO_ALTERNATE
    }
}

object WeeklyRuleUtils {
    const val SNOOZE_WARNING_THRESHOLD = 3

    fun currentWeekOfYear(calendar: Calendar = Calendar.getInstance()): Int =
        calendar.get(Calendar.WEEK_OF_YEAR)

    fun isCurrentWeekOdd(calendar: Calendar = Calendar.getInstance()): Boolean =
        currentWeekOfYear(calendar) % 2 == 1

    /**
     * Returns true when Dismiss uses the S-curve and Snooze uses the button (Odd week rule).
     * Returns false when Dismiss uses the button and Snooze uses the S-curve (Even week rule).
     */
    fun isDismissSCurve(
        mode: WeekLayoutMode,
        calendar: Calendar = Calendar.getInstance(),
    ): Boolean = when (mode) {
        WeekLayoutMode.AUTO_ALTERNATE -> isCurrentWeekOdd(calendar)
        WeekLayoutMode.FORCE_ODD -> true
        WeekLayoutMode.FORCE_EVEN -> false
    }

    fun layoutSummary(isDismissSCurve: Boolean): String =
        if (isDismissSCurve) "關閉 S 形 ＋ 延後按鍵" else "關閉按鍵 ＋ 延後 S 形"

    fun weekBadgeLabel(
        mode: WeekLayoutMode,
        calendar: Calendar = Calendar.getInstance(),
    ): String {
        val week = currentWeekOfYear(calendar)
        return when (mode) {
            WeekLayoutMode.AUTO_ALTERNATE ->
                "第 $week 週 · ${if (week % 2 == 1) "單數週" else "雙數週"}"
            WeekLayoutMode.FORCE_ODD -> "已固定：單數週規則"
            WeekLayoutMode.FORCE_EVEN -> "已固定：雙數週規則"
        }
    }
}

data class UserSettings(
    val cityName: String = "台北",
    val latitude: Double = 25.0330,
    val longitude: Double = 121.5654,
    val useGpsLocation: Boolean = false,
    val outlookIcsUrl: String = "",
    val calendarSourceMode: CalendarSourceMode = CalendarSourceMode.NONE,
    val selectedDeviceCalendarId: Long = -1L,
    val selectedDeviceCalendarName: String = "",
    val broadcastTone: BroadcastTone = BroadcastTone.GENTLE,
    val speechRate: Float = 0.95f,
    val speechPitch: Float = 1.05f,
    val autoPlayBriefingAfterDismiss: Boolean = true,
    val defaultDifficulty: CurveDifficulty = CurveDifficulty.STANDARD,
    val defaultSnoozeMinutes: Int = 5,
    val hapticFeedbackEnabled: Boolean = true,
    val wakeMode: WakeMode = WakeMode.STUDENT,
    val weekLayoutMode: WeekLayoutMode = WeekLayoutMode.AUTO_ALTERNATE,
)

sealed interface AsyncState<out T> {
    data object Idle : AsyncState<Nothing>
    data object Loading : AsyncState<Nothing>
    data class Success<T>(val data: T) : AsyncState<T>
    data class Error(val message: String) : AsyncState<Nothing>
}

object RepeatDayUtils {
    // Bitmask: Mon=bit0 .. Sun=bit6
    val DAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")
    val CALENDAR_DAYS = listOf(
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.FRIDAY,
        Calendar.SATURDAY,
        Calendar.SUNDAY,
    )

    const val WEEKDAYS_MASK = 0b0011111
    const val WEEKENDS_MASK = 0b1100000
    const val EVERYDAY_MASK = 0b1111111

    fun isDaySelected(mask: Int, dayIndex: Int): Boolean = (mask and (1 shl dayIndex)) != 0

    fun toggleDay(mask: Int, dayIndex: Int): Int = mask xor (1 shl dayIndex)

    fun formatRepeatMask(mask: Int): String = when (mask) {
        0 -> "單次響鈴"
        EVERYDAY_MASK -> "每天"
        WEEKDAYS_MASK -> "平日（一至五）"
        WEEKENDS_MASK -> "週末（六、日）"
        else -> DAY_LABELS.filterIndexed { index, _ -> isDaySelected(mask, index) }
            .joinToString("、") { "週$it" }
    }
}
