package com.fangcun.timeblock.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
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

/** 课程：按学期周数重复（weekdays 单元素 + weeks 周数集合 + semStart 第一周周一） */
const val REPEAT_COURSE = "course"

/** 学期周数 */
const val SEMESTER_WEEKS = 16

/** 节数 -> 上课时间（分钟）。一门课基本一次上两节，第 11 节单独一节 */
val COURSE_PERIODS: List<Pair<String, Pair<Int, Int>>> = listOf(
    "1-2节" to (8 * 60 to 9 * 60 + 30),       // 8:00-9:30
    "3-4节" to (10 * 60 to 11 * 60 + 30),     // 10:00-11:30
    "5-6节" to (13 * 60 + 30 to 15 * 60),     // 13:30-15:00
    "7-8节" to (15 * 60 + 30 to 17 * 60),     // 15:30-17:00
    "9-10节" to (18 * 60 + 30 to 20 * 60),    // 18:30-20:00
    "11节" to (20 * 60 to 21 * 60),           // 20:00-21:00
)

data class Task(
    val id: Long,
    val name: String,
    val startMin: Int,
    val endMin: Int,
    /** 1=重要紧急(红) 2=重要不紧急(黄) 3=紧急不重要(蓝) 4=不重要不紧急(绿) */
    val quadrant: Int,
    val repeat: String,
    /** 每周重复时勾选的星期，ISO 表示：1=周一 … 7=周日；课程任务也用它存上课的星期 */
    val weekdays: Set<Int>,
    /** 单次任务的日期 yyyy-MM-dd */
    val date: String?,
    /** 到点提醒（默认开） */
    val remindAtStart: Boolean,
    /** 提前 15 分钟提醒（默认关） */
    val remindAhead: Boolean,
    val note: String,
    /** 课程任务：上课的教学周集合（1..16） */
    val weeks: Set<Int> = emptySet(),
    /** 课程任务：所属学期第一周周一的日期 yyyy-MM-dd */
    val semStart: String? = null,
    /** 每天/每周循环：生效起始日期（含），null = 不限 */
    val startDate: String? = null,
    /** 每天/每周循环：截止日期（含），null = 永不结束 */
    val endDate: String? = null,
    /** 加入倒计时清单（仅单次任务有效，以任务当天结束时间为截止） */
    val inCountdown: Boolean = false,
) {
    val hasReminder: Boolean get() = remindAtStart || remindAhead

    private fun inRange(d: LocalDate): Boolean {
        startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?.let { if (d.isBefore(it)) return false }
        endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?.let { if (d.isAfter(it)) return false }
        return true
    }

    fun occursOn(d: LocalDate): Boolean = when (repeat) {
        REPEAT_DAILY -> inRange(d)
        REPEAT_WEEKLY -> d.dayOfWeek.value in weekdays && inRange(d)
        REPEAT_COURSE -> {
            val sem = semStart?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (sem == null) false
            else {
                val diff = ChronoUnit.DAYS.between(sem, d)
                if (diff < 0) false
                else {
                    val week = (diff / 7 + 1).toInt()
                    week in weeks && d.dayOfWeek.value in weekdays
                }
            }
        }
        else -> date == d.toString()
    }

    /** 课程任务：上课时间一过即自动视为完成 */
    fun autoCompleted(day: LocalDate, today: LocalDate, nowMinute: Int): Boolean {
        if (repeat != REPEAT_COURSE) return false
        return day.isBefore(today) || (day == today && endMin <= nowMinute)
    }

    /** 每天/每周循环的周期描述，如 "至 6月30日" / "无限期" */
    fun recurRangeText(): String {
        val s = startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val e = endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val from = s?.let { "${it.monthValue}月${it.dayOfMonth}日起" } ?: ""
        val to = e?.let { "至${it.monthValue}月${it.dayOfMonth}日" } ?: "无限期"
        return listOf(from, to).filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** 课程周数的可读描述，如 "第1-16周" / "第4-8周(单)" */
    fun courseWeeksText(): String {
        if (weeks.isEmpty()) return ""
        val sorted = weeks.sorted()
        val a = sorted.first()
        val b = sorted.last()
        return when {
            sorted == (a..b).toList() -> "第${a}-${b}周"
            sorted == (a..b).filter { it % 2 == 1 } -> "第${a}-${b}周(单)"
            sorted == (a..b).filter { it % 2 == 0 } -> "第${a}-${b}周(双)"
            else -> "第${a}-${b}周中的${sorted.size}周"
        }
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
        put("weeks", JSONArray(weeks.toList()))
        put("semStart", semStart ?: JSONObject.NULL)
        put("startDate", startDate ?: JSONObject.NULL)
        put("endDate", endDate ?: JSONObject.NULL)
        put("inCountdown", inCountdown)
    }

    companion object {
        fun fromJson(o: JSONObject): Task {
            fun intSet(key: String): Set<Int> {
                val out = mutableSetOf<Int>()
                val arr = o.optJSONArray(key) ?: JSONArray()
                for (i in 0 until arr.length()) out.add(arr.getInt(i))
                return out
            }
            return Task(
                id = o.getLong("id"),
                name = o.getString("name"),
                startMin = o.getInt("s"),
                endMin = o.getInt("e"),
                quadrant = o.getInt("q"),
                repeat = o.getString("repeat"),
                weekdays = intSet("wds"),
                date = if (o.isNull("date")) null else o.getString("date"),
                // v1 数据只有 remind（提前15分钟）一个字段，迁移：到点提醒默认开
                remindAtStart = if (o.has("remindAtStart")) o.getBoolean("remindAtStart") else true,
                remindAhead = if (o.has("remindAhead")) o.getBoolean("remindAhead")
                else o.optBoolean("remind", false),
                note = o.optString("note", ""),
                weeks = intSet("weeks"),
                semStart = if (o.isNull("semStart")) null else o.optString("semStart"),
                startDate = if (o.isNull("startDate")) null else o.optString("startDate"),
                endDate = if (o.isNull("endDate")) null else o.optString("endDate"),
                inCountdown = o.optBoolean("inCountdown", false),
            )
        }
    }
}
