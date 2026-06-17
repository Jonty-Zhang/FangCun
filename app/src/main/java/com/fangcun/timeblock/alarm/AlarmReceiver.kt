package com.fangcun.timeblock.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fangcun.timeblock.data.TaskRepository
import java.time.LocalDate

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        TaskRepository.init(context)
        NotificationHelper.ensureChannel(context)
        when (intent.action) {
            AlarmScheduler.ACTION_FIRE -> when (intent.getStringExtra(AlarmScheduler.EXTRA_KIND)) {
                AlarmScheduler.KIND_TASK -> {
                    val taskId = intent.getLongExtra(AlarmScheduler.EXTRA_TASK_ID, -1L)
                    val dateKey = intent.getStringExtra(AlarmScheduler.EXTRA_DATE) ?: return
                    val type = intent.getIntExtra(AlarmScheduler.EXTRA_TYPE, AlarmScheduler.TYPE_AT_START)
                    val task = TaskRepository.tasks.value.find { it.id == taskId } ?: return
                    val day = runCatching { LocalDate.parse(dateKey) }.getOrNull() ?: return
                    // 校验：任务可能在闹钟设定后被修改/删除/完成
                    if (!task.occursOn(day)) return
                    if (type == AlarmScheduler.TYPE_AT_START && !task.remindAtStart) return
                    if (type == AlarmScheduler.TYPE_AHEAD && !task.remindAhead) return
                    if (TaskRepository.isDone(taskId, dateKey)) return
                    NotificationHelper.notifyReminder(context, task, dateKey, type)
                }
                AlarmScheduler.KIND_DDL -> {
                    val ddlId = intent.getLongExtra(AlarmScheduler.EXTRA_DDL_ID, -1L)
                    val d = TaskRepository.deadlines.value.find { it.id == ddlId } ?: return
                    if (d.done || d.remindDaysBefore <= 0) return
                    val target = runCatching { LocalDate.parse(d.date) }.getOrNull() ?: return
                    val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), target)
                    NotificationHelper.notifyDeadline(context, d, daysLeft)
                }
            }
            AlarmScheduler.ACTION_NIGHT_CHECK -> {
                val items = TaskRepository.unfinished()
                if (items.isNotEmpty()) NotificationHelper.notifyUnfinished(context, items)
                // 续上明天的闹钟链，并让小组件跨天刷新
                AlarmScheduler.refresh(context)
                com.fangcun.timeblock.widget.WidgetRefresher.refreshBlocking(context)
            }
        }
    }
}
