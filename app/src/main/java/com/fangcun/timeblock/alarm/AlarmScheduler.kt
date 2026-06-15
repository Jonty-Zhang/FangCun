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
 * 闹钟调度（v2）：
 * 每个任务实例最多两条提醒——到点提醒（type=0）和提前 15 分钟提醒（type=1）；
 * 另有每晚 22:00 的"未完成任务"检查。
 *
 * 在应用启动、数据变更、开机、每晚检查后都会重新调度，保证链条不断。
 * 任务被删除/修改后残留的旧闹钟会在触发时由 AlarmReceiver 校验后忽略。
 */
object AlarmScheduler {

    const val ACTION_REMIND = "com.fangcun.timeblock.action.REMIND"
    const val ACTION_NIGHT_CHECK = "com.fangcun.timeblock.action.NIGHT_CHECK"
    const val ACTION_DDL_REMIND = "com.fangcun.timeblock.action.DDL_REMIND"
    const val EXTRA_TASK_ID = "task_id"
    const val EXTRA_DATE = "date"
    const val EXTRA_TYPE = "type" // 0=到点提醒 1=提前15分钟
    const val EXTRA_DDL_ID = "ddl_id"

    const val TYPE_AT_START = 0
    const val TYPE_AHEAD = 1

    private const val NIGHT_REQUEST_CODE = 900001

    /** DDL 提醒的请求码命名空间，避开任务的请求码 */
    fun ddlRequestCode(id: Long): Int = 700_000 + (id % 100_000).toInt()

    fun refresh(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()

        for (off in 0L..1L) {
            val day = LocalDate.now().plusDays(off)
            for (t in TaskRepository.tasks.value) {
                if (!t.occursOn(day)) continue
                if (TaskRepository.isDone(t.id, day.toString())) continue
                if (t.remindAtStart) {
                    scheduleOne(am, context, now, zone, t.id, day, t.startMin, TYPE_AT_START)
                }
                if (t.remindAhead) {
                    scheduleOne(am, context, now, zone, t.id, day, t.startMin - 15, TYPE_AHEAD)
                }
            }
        }

        // —— DDL 提前 N 天提醒（当天 09:00；靠每晚 22:00 重排进入 26h 窗口）——
        for (d in TaskRepository.deadlines.value) {
            if (d.done || d.remindDaysBefore <= 0) continue
            val target = runCatching { LocalDate.parse(d.date) }.getOrNull() ?: continue
            val fire = target.minusDays(d.remindDaysBefore.toLong()).atTime(9, 0)
            if (fire.isBefore(now) || fire.isAfter(now.plusHours(26))) continue
            val intent = Intent(context, AlarmReceiver::class.java)
                .setAction(ACTION_DDL_REMIND)
                .putExtra(EXTRA_DDL_ID, d.id)
            val pi = PendingIntent.getBroadcast(
                context, ddlRequestCode(d.id), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setExact(am, fire.atZone(zone).toInstant().toEpochMilli(), pi)
        }

        // —— 每晚 22:00 未完成检查 ——
        var night = LocalDate.now().atTime(22, 0)
        if (!night.isAfter(now)) night = night.plusDays(1)
        val nightIntent = Intent(context, AlarmReceiver::class.java).setAction(ACTION_NIGHT_CHECK)
        val nightPi = PendingIntent.getBroadcast(
            context, NIGHT_REQUEST_CODE, nightIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setExact(am, night.atZone(zone).toInstant().toEpochMilli(), nightPi)
    }

    /** 同一任务、同一天、同一类型的请求码固定，重复调度会覆盖旧闹钟而不是叠加 */
    fun requestCode(taskId: Long, day: LocalDate, type: Int): Int =
        (((taskId % 100_000).toInt()) * 100 + (day.toEpochDay() % 100).toInt()) * 2 + type

    private fun scheduleOne(
        am: AlarmManager,
        context: Context,
        now: LocalDateTime,
        zone: ZoneId,
        taskId: Long,
        day: LocalDate,
        fireMinute: Int,
        type: Int,
    ) {
        val fire = day.atStartOfDay().plusMinutes(fireMinute.toLong())
        if (fire.isBefore(now) || fire.isAfter(now.plusHours(26))) return
        val intent = Intent(context, AlarmReceiver::class.java)
            .setAction(ACTION_REMIND)
            .putExtra(EXTRA_TASK_ID, taskId)
            .putExtra(EXTRA_DATE, day.toString())
            .putExtra(EXTRA_TYPE, type)
        val pi = PendingIntent.getBroadcast(
            context, requestCode(taskId, day, type), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setExact(am, fire.atZone(zone).toInstant().toEpochMilli(), pi)
    }

    private fun setExact(am: AlarmManager, triggerAtMillis: Long, pi: PendingIntent) {
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            // 未授予精确闹钟权限时退化为 10 分钟窗口的近似闹钟
            am.setWindow(AlarmManager.RTC_WAKEUP, triggerAtMillis, 10 * 60_000L, pi)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }
}
