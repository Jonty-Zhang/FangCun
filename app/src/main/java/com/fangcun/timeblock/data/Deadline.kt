package com.fangcun.timeblock.data

import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * 纯 DDL 倒计时记录（如"期末考试""四六级"），独立于任务。
 * colorIndex 复用四象限配色（1红2黄3蓝4绿）。
 */
data class Deadline(
    val id: Long,
    val name: String,
    /** 目标日期 yyyy-MM-dd */
    val date: String,
    /** 目标时间（分钟，可选）；null = 只到天 */
    val timeMin: Int?,
    val colorIndex: Int,
    val note: String,
    /** 提前 N 天提醒；0 = 不提醒 */
    val remindDaysBefore: Int,
    val done: Boolean,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("date", date)
        put("timeMin", timeMin ?: JSONObject.NULL)
        put("color", colorIndex)
        put("note", note)
        put("remindDaysBefore", remindDaysBefore)
        put("done", done)
    }

    companion object {
        fun fromJson(o: JSONObject): Deadline = Deadline(
            id = o.getLong("id"),
            name = o.getString("name"),
            date = o.getString("date"),
            timeMin = if (o.isNull("timeMin")) null else o.getInt("timeMin"),
            colorIndex = o.optInt("color", 1),
            note = o.optString("note", ""),
            remindDaysBefore = o.optInt("remindDaysBefore", 0),
            done = o.optBoolean("done", false),
        )
    }
}

/**
 * 倒计时板块统一展示项：可能来自纯 DDL，也可能来自勾了"加入倒计时"的单次任务。
 * 任务来源的项不另存数据，完成状态与任务共享，天然双向同步。
 */
data class CountdownItem(
    val key: String,            // "ddl:<id>" 或 "task:<id>"
    val name: String,
    val targetDate: LocalDate,
    val targetMin: Int?,        // 截止时间（分钟），可选
    val colorIndex: Int,
    val note: String,
    val done: Boolean,
    val fromTaskId: Long?,      // 非空 = 任务来源
    val deadlineId: Long?,      // 非空 = 纯 DDL 来源
) {
    /** 剩余整天数（目标日 − 今天）；负数表示已过 */
    fun daysLeft(today: LocalDate): Long = ChronoUnit.DAYS.between(today, targetDate)

    /** 排序键：未完成在前按剩余天数升序，已完成沉底 */
    fun sortKey(today: LocalDate): Long =
        if (done) 1_000_000L + daysLeft(today) else daysLeft(today)

    /** 临近一天内且有具体时间时，返回剩余小时数；否则 null */
    fun hoursLeftWithin1Day(now: LocalDateTime): Long? {
        if (targetMin == null) return null
        val target = targetDate.atTime(targetMin / 60, targetMin % 60)
        val mins = ChronoUnit.MINUTES.between(now, target)
        return if (mins in 0..24 * 60) mins / 60 else null
    }
}
