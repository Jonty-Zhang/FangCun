package com.fangcun.timeblock.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.Toast
import com.fangcun.timeblock.data.TaskRepository

/**
 * 桌面小组件不支持原生双击手势，这里用"两次点击间隔 < 600ms"来模拟：
 * 第一次点击只记录并提示，短时间内再点同一色块才执行完成/恢复。
 */
object WidgetTapTracker {
    private var lastKey: String? = null
    private var lastAt = 0L

    @Synchronized
    fun isSecondTap(key: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        val second = lastKey == key && now - lastAt < 600
        if (second) {
            lastKey = null
        } else {
            lastKey = key
            lastAt = now
        }
        return second
    }
}

class WidgetClickReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_TOGGLE = "com.fangcun.timeblock.widget.TOGGLE"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_DATE = "date"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TOGGLE) return
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        val dateKey = intent.getStringExtra(EXTRA_DATE) ?: return
        TaskRepository.init(context)
        val task = TaskRepository.tasks.value.find { it.id == taskId } ?: return

        if (WidgetTapTracker.isSecondTap("$taskId@$dateKey")) {
            val nowDone = TaskRepository.toggleDone(taskId, dateKey)
            WidgetRefresher.refreshBlocking(context)
            Toast.makeText(
                context,
                if (nowDone) "「${task.name}」已完成 ✓" else "「${task.name}」恢复未完成",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(context, "再点一次完成/恢复「${task.name}」", Toast.LENGTH_SHORT).show()
        }
    }
}
