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
 * 闹钟调度：
 * 1. 未来 26 小时内所有开启提醒的任务实例，在开始前 15 分钟触发一条通知；
 * 2. 每晚 22:00 触发一次"未完成任务"检查。
 *
 * 在应用启动、数据变更、开机、每晚检查后都会重新调度，保证链条不断。
 * 任务被删除后残留的旧闹钟会在触发时由 AlarmReceiver 校验后忽略。
 */
object AlarmScheduler {

    const val ACTION_REMIND = "com.fangcun.timeblock.action.REMIND"
    const val ACTION_NIGHT_CHECK = "com.fangcun.timeblock.action.NIGHT_CHECK"
    const val EXTRA_TASK_ID = "task_id"
    const val EXTRA_DATE = "date"

    private const val NIGHT_REQUEST_CODE = 900001
    private const val REMIND_AHEAD_MIN = 15L

    fun refresh(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()

        // —— 任务开始前 15 分钟的提醒 ——
        for (off in 0L..1L) {
            val day = LocalDate.now().plusDays(off)
            for (t in TaskRepository.tasks.value) {
                if (!t.remind || !t.occursOn(day)) continue
                if (TaskRepository.isDone(t.id, day.toString())) continue
                val fire = day.atStartOfDay().plusMinutes(t.startMin - REMIND_AHEAD_MIN)
                if (fire.isBefore(now) || fire.isAfter(now.plusHours(26))) continue
                val millis = fire.atZone(zone).toInstant().toEpochMilli()
                setExact(am, millis, remindPendingIntent(context, t.id, day.toString()))
            }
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

    private fun remindPendingIntent(context: Context, taskId: Long, dateKey: String): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
            .setAction(ACTION_REMIND)
            .putExtra(EXTRA_TASK_ID, taskId)
            .putExtra(EXTRA_DATE, dateKey)
        // 同一任务同一天的请求码固定，重复调度会覆盖旧闹钟而不是叠加
        val requestCode = ((taskId % 100_000).toInt()) * 100 +
                (LocalDate.parse(dateKey).toEpochDay() % 100).toInt()
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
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
