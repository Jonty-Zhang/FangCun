package com.fangcun.timeblock.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

/** 时间轴范围：7:45 – 23:15，以"自 0 点起的分钟数"表示 */
const val DAY_START = 7 * 60 + 45   // 465
const val DAY_END = 23 * 60 + 15    // 1395
const val DAY_TOTAL = DAY_END - DAY_START // 930

/** 10 个固定时段的边界 */
val SLOT_BOUNDS = listOf(465, 585, 705, 750, 795, 915, 1035, 1095, 1215, 1335, 1395)

fun fmtMin(m: Int): String = String.format(Locale.US, "%02d:%02d", m / 60, m % 60)

/** 短格式，如 7:45，用于周视图窄刻度 */
fun fmtMinShort(m: Int): String = String.format(Locale.US, "%d:%02d", m / 60, m % 60)

const val REPEAT_ONCE = "once"
const val REPEAT_DAILY = "daily"
const val REPEAT_WEEKLY = "weekly"

data class Task(
    val id: Long,
    val name: String,
    val startMin: Int,
    val endMin: Int,
    /** 1=重要紧急(红) 2=重要不紧急(黄) 3=紧急不重要(蓝) 4=不重要不紧急(绿) */
    val quadrant: Int,
    val repeat: String,
    /** 每周重复时勾选的星期，ISO 表示：1=周一 … 7=周日 */
    val weekdays: Set<Int>,
    /** 单次任务的日期 yyyy-MM-dd */
    val date: String?,
    /** 到点提醒（默认开） */
    val remindAtStart: Boolean,
    /** 提前 15 分钟提醒（默认关） */
    val remindAhead: Boolean,
    val note: String,
) {
    val hasReminder: Boolean get() = remindAtStart || remindAhead

    fun occursOn(d: LocalDate): Boolean = when (repeat) {
        REPEAT_DAILY -> true
        REPEAT_WEEKLY -> d.dayOfWeek.value in weekdays
        else -> date == d.toString()
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("s", startMin)
        put("e", endMin)
        put("q", quadrant)
        put("repeat", repeat)
        put("wds", JSONArray(weekdays.toList()))
        put("date", date ?: JSONObject.NULL)
        put("remindAtStart", remindAtStart)
        put("remindAhead", remindAhead)
        put("note", note)
    }

    companion object {
        fun fromJson(o: JSONObject): Task {
            val wds = mutableSetOf<Int>()
            val arr = o.optJSONArray("wds") ?: JSONArray()
            for (i in 0 until arr.length()) wds.add(arr.getInt(i))
            return Task(
                id = o.getLong("id"),
                name = o.getString("name"),
                startMin = o.getInt("s"),
                endMin = o.getInt("e"),
                quadrant = o.getInt("q"),
                repeat = o.getString("repeat"),
                weekdays = wds,
                date = if (o.isNull("date")) null else o.getString("date"),
                // v1 数据只有 remind（提前15分钟）一个字段，迁移：到点提醒默认开
                remindAtStart = if (o.has("remindAtStart")) o.getBoolean("remindAtStart") else true,
                remindAhead = if (o.has("remindAhead")) o.getBoolean("remindAhead")
                else o.optBoolean("remind", false),
                note = o.optString("note", ""),
            )
        }
    }
}
