package com.example.briefing

import com.example.data.model.BroadcastTone
import com.example.data.model.CalendarEvent
import com.example.data.model.CalendarSourceMode
import com.example.data.model.WeatherSnapshot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object MorningScriptBuilder {

    fun buildScript(
        tone: BroadcastTone,
        weather: WeatherSnapshot?,
        events: List<CalendarEvent>,
        calendarSourceMode: CalendarSourceMode,
        now: Calendar = Calendar.getInstance(),
    ): String {
        val sections = mutableListOf<String>()
        val hour = now.get(Calendar.HOUR_OF_DAY)
        val dateText = SimpleDateFormat("M月d日 EEEE", Locale.TRADITIONAL_CHINESE).format(now.time)
        val timeText = String.format(Locale.US, "%d點%02d分", hour, now.get(Calendar.MINUTE))

        // 1. Warm greeting
        val greeting = when (tone) {
            BroadcastTone.ENERGETIC -> when (hour) {
                in 4..10 -> "早安呀！太棒了，你順利繞過 S 形彎道起床囉！現在是 $dateText，$timeText，今天也是充滿元氣的一天！"
                in 11..17 -> "午安你好！恭喜成功闖關 S 形鬧鐘！現在是 $dateText，$timeText，打起精神繼續閃閃發亮吧！"
                else -> "嗨，晚安前的你好呀！現在是 $dateText，$timeText，很高興陪你一起開啟這段時光。"
            }
            BroadcastTone.GENTLE -> when (hour) {
                in 4..10 -> "早安，辛苦你順著彎道慢慢清醒過來囉。今天是 $dateText，現在時間是 $timeText，先伸個懶腰、喝口溫水吧。"
                in 11..17 -> "午安呀，現在是 $dateText，$timeText。慢慢呼吸一下，我來陪你看看今天的天氣和待辦行程。"
                else -> "嗨，現在是 $dateText，$timeText。謝謝你今天也這麼努力，一起看看接下來的資訊吧。"
            }
            BroadcastTone.PLAYFUL -> when (hour) {
                in 4..10 -> "早安早安！恭喜你沒有誤按底下那顆誘人的延後鍵，順利滑出 S 形囉！現在是 $dateText，$timeText，你的手指和腦袋都正式開機啦！"
                in 11..17 -> "哈囉～成功突破 S 形關卡！現在是 $dateText，$timeText，感覺清醒度已經來到百分之八十了呢！"
                else -> "嗨～沒想到你現在設鬧鐘，還是成功滑過彎道啦！現在是 $dateText，$timeText。"
            }
        }
        sections.add(greeting)

        // 2. Friendly weather section
        if (weather != null) {
            val current = weather.currentTempC.roundToInt()
            val high = weather.highTempC.roundToInt()
            val low = weather.lowTempC.roundToInt()
            val apparent = weather.apparentTempC.roundToInt()
            val rainText = when {
                weather.rainProbabilityPercent >= 60 -> "降雨機率有百分之${weather.rainProbabilityPercent}，出門千萬記得帶傘喔。"
                weather.rainProbabilityPercent >= 30 -> "降雨機率大約百分之${weather.rainProbabilityPercent}，放把小傘在包包裡比較安心。"
                else -> "降雨機率只有百分之${weather.rainProbabilityPercent}，不太需要擔心下雨。"
            }
            val weatherLead = when (tone) {
                BroadcastTone.ENERGETIC -> "先來看看 ${weather.cityName} 的天氣：現在是 ${weather.conditionLabel}，氣溫 $current 度，體感約 $apparent 度。今天最高溫 $high 度、最低溫 $low 度。$rainText ${weather.friendlyTip}"
                BroadcastTone.GENTLE -> "${weather.cityName} 目前是 ${weather.conditionLabel}，氣溫 $current 度，體感溫度大概 $apparent 度。今天溫度會落在 $low 到 $high 度之間。$rainText ${weather.friendlyTip}"
                BroadcastTone.PLAYFUL -> "報一下 ${weather.cityName} 的天氣小情報：外面現在 ${weather.conditionLabel}，氣溫 $current 度，體感 $apparent 度，高低溫大約 $low 到 $high 度。$rainText ${weather.friendlyTip}"
            }
            sections.add(weatherLead)
        } else {
            sections.add("目前還沒有抓到最新的天氣資料，稍後連上網路就能再幫你更新喔。")
        }

        // 3. Outlook calendar section
        val timeFmt = SimpleDateFormat("HH點mm分", Locale.US)
        val calendarText = when {
            calendarSourceMode == CalendarSourceMode.NONE ->
                "另外，你目前還沒連結 Outlook 行事曆喔。只要到設定頁貼上 Outlook 訂閱連結或開啟手機行事曆同步，下次鬧鐘結束後我就會親切提醒你每一件事。"
            events.isEmpty() -> when (tone) {
                BroadcastTone.ENERGETIC -> "Outlook 行事曆今天完全沒有排定行程，哇！是難得可以自由安排的黃金一天呢！"
                BroadcastTone.GENTLE -> "看了一下你的 Outlook 行事曆，今天沒有安排會議或事項，可以照著自己的步調慢慢來唷。"
                BroadcastTone.PLAYFUL -> "好消息！Outlook 行事曆今天乾乾淨淨、零行程！今天想偷閒一下或專心做喜歡的事都很可以喔。"
            }
            else -> {
                val count = events.size
                val header = "再來是你的 Outlook 行事曆，今天共有 $count 項安排。"
                val spokenItems = events.take(4).mapIndexed { index, ev ->
                    val prefix = if (index == 0) "第一項" else "第${index + 1}項"
                    val whenText = if (ev.isAllDay) {
                        "全天"
                    } else {
                        timeFmt.format(Date(ev.startTimeMillis))
                    }
                    val locText = ev.location?.takeIf { it.isNotBlank() }?.let { "，地點在 $it" } ?: ""
                    "$prefix，$whenText，${ev.title}$locText。"
                }.joinToString("")
                val overflow = if (count > 4) "後面還有 ${count - 4} 項行程，等等可以打開早安播報卡片慢慢看喔。" else ""
                val firstUpcoming = events.firstOrNull { !it.isAllDay && it.startTimeMillis > now.timeInMillis }
                val encouragement = if (firstUpcoming != null) {
                    val mins = ((firstUpcoming.startTimeMillis - now.timeInMillis) / 60_000L)
                    if (mins in 1..120) {
                        "距離下一個行程「${firstUpcoming.title}」還有大約 $mins 分鐘，可以從容準備一下。"
                    } else {
                        "行程時間很充裕，記得先好好吃頓早餐喔。"
                    }
                } else {
                    "記得適時休息、喝口水唷。"
                }
                "$header$spokenItems$overflow$encouragement"
            }
        }
        sections.add(calendarText)

        // 4. Warm closing
        val closing = when (tone) {
            BroadcastTone.ENERGETIC -> "祝你今天一切順利，我們一起加油吧！"
            BroadcastTone.GENTLE -> "願你今天被溫柔以待，有個美好又平靜的一天。"
            BroadcastTone.PLAYFUL -> "好啦，播報完畢！給自己一個微笑，出發去征服今天吧！"
        }
        sections.add(closing)

        return sections.joinToString("\n\n")
    }
}
