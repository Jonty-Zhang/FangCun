package com.fangcun.timeblock.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.fangcun.timeblock.data.TaskRepository
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 闹钟调度（v5.2 重写）：
 * 一次性把未来 HORIZON_DAYS 天内的所有提醒都排成精确闹钟，按真实系统时间触发——
 * 不再依赖"26 小时窗口 + 每晚滚动接力"，链断也不丢提醒。
 *
 * 请求码用「连续唯一编号」(BASE_RC+index)，每次刷新先整批取消上次的再重排，
 * 彻底避免旧的请求码碰撞/残留（旧版用时间戳取模算请求码会撞车，导致漏提醒）。
 * 触发时 AlarmReceiver 再次校验任务是否仍存在/未完成/仍开提醒，过期闹钟自动忽略。
 */
object AlarmScheduler {

    const val ACTION_FIRE = "com.fangcun.timeblock.action.FIRE"
    const val ACTION_NIGHT_CHECK = "com.fangcun.timeblock.action.NIGHT_CHECK"

    const val EXTRA_KIND = "kind"
    const val EXTRA_TASK_ID = "task_id"
    const val EXTRA_DATE = "date"
    const val EXTRA_TYPE = "type" // 0=到点提醒 1=提前15分钟
    const val EXTRA_DDL_ID = "ddl_id"

    const val KIND_TASK = "task"
    const val KIND_DDL = "ddl"
    const val TYPE_AT_START = 0
    const val TYPE_AHEAD = 1

    private const val PREFS = "fc_alarm_sched"
    private const val KEY_COUNT = "scheduled_count"
    private const val BASE_RC = 100_000   // 提醒批次请求码起点
    private const val NIGHT_RC = 990_001  // 夜检固定请求码
    private const val HORIZON_DAYS = 7L

    /** 通知 id（仅用于通知去重/全屏意图，与闹钟请求码独立） */
    fun requestCode(taskId: Long, day: LocalDate, type: Int): Int =
        (((taskId % 90_000).toInt()) * 100 + (day.toEpochDay() % 100).toInt()) * 2 + type
    fun ddlRequestCode(id: Long): Int = 700_000 + (id % 100_000).toInt()

    private data class Fire(val millis: Long, val intent: Intent)

    fun refresh(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.now()
        val nowMillis = now.atZone(zone).toInstant().toEpochMilli()
        val today = now.toLocalDate()
        val horizonMillis = now.plusDays(HORIZON_DAYS).atZone(zone).toInstant().toEpochMilli()

        val fires = mutableListOf<Fire>()

        fun addTask(taskId: Long, day: LocalDate, fireMinute: Int, type: Int) {
            val millis = day.atStartOfDay().plusMinutes(fireMinute.toLong())
                .atZone(zone).toInstant().toEpochMilli()
            if (millis <= nowMillis || millis > horizonMillis) return
            fires.add(
                Fire(
                    millis,
                    Intent(context, AlarmReceiver::class.java)
                        .setAction(ACTION_FIRE)
                        .putExtra(EXTRA_KIND, KIND_TASK)
                        .putExtra(EXTRA_TASK_ID, taskId)
                        .putExtra(EXTRA_DATE, day.toString())
                        .putExtra(EXTRA_TYPE, type)
                )
            )
        }

        for (off in 0L..HORIZON_DAYS) {
            val day = today.plusDays(off)
            for (t in TaskRepository.tasks.value) {
                if (!t.occursOn(day)) continue
                if (TaskRepository.isDone(t.id, day.toString())) continue
                if (t.remindAtStart) addTask(t.id, day, t.startMin, TYPE_AT_START)
                if (t.remindAhead) addTask(t.id, day, t.startMin - 15, TYPE_AHEAD)
            }
        }

        for (d in TaskRepository.deadlines.value) {
            if (d.done || d.remindDaysBefore <= 0) continue
            val target = runCatching { LocalDate.parse(d.date) }.getOrNull() ?: continue
            val millis = target.minusDays(d.remindDaysBefore.toLong()).atTime(9, 0)
                .atZone(zone).toInstant().toEpochMilli()
            if (millis <= nowMillis || millis > horizonMillis) continue
            fires.add(
                Fire(
                    millis,
                    Intent(context, AlarmReceiver::class.java)
                        .setAction(ACTION_FIRE)
                        .putExtra(EXTRA_KIND, KIND_DDL)
                        .putExtra(EXTRA_DDL_ID, d.id)
                )
            )
        }

        fires.sortBy { it.millis }

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // 整批取消上次排的闹钟，避免残留/碰撞
        val prevCount = prefs.getInt(KEY_COUNT, 0)
        for (i in 0 until prevCount) cancelRc(context, am, BASE_RC + i)

        fires.forEachIndexed { i, f ->
            val pi = PendingIntent.getBroadcast(
                context, BASE_RC + i, f.intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setExact(am, f.millis, pi)
        }
        prefs.edit().putInt(KEY_COUNT, fires.size).apply()

        // 每晚 22:00：未完成检查 + 跨天重排（兜底，把 horizon 往后滚）
        var night = today.atTime(22, 0)
        if (!night.isAfter(now)) night = night.plusDays(1)
        val nightPi = PendingIntent.getBroadcast(
            context, NIGHT_RC,
            Intent(context, AlarmReceiver::class.java).setAction(ACTION_NIGHT_CHECK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setExact(am, night.atZone(zone).toInstant().toEpochMilli(), nightPi)
    }

    private fun cancelRc(context: Context, am: AlarmManager, rc: Int) {
        // action 相同、不带 data → filterEquals 与排程时一致，同请求码可命中取消
        val pi = PendingIntent.getBroadcast(
            context, rc,
            Intent(context, AlarmReceiver::class.java).setAction(ACTION_FIRE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
        pi.cancel()
    }

    private fun setExact(am: AlarmManager, triggerAtMillis: Long, pi: PendingIntent) {
        val canExact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (canExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } else {
            // 未授予精确闹钟权限时退化为 5 分钟窗口
            am.setWindow(AlarmManager.RTC_WAKEUP, triggerAtMillis, 5 * 60_000L, pi)
        }
    }
}
