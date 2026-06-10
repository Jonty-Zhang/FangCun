package com.fangcun.timeblock.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.fangcun.timeblock.MainActivity
import com.fangcun.timeblock.R
import com.fangcun.timeblock.data.Task
import com.fangcun.timeblock.data.fmtMin
import java.time.LocalDate

object NotificationHelper {

    const val CHANNEL_ID = "fangcun_reminder"
    private const val UNFINISHED_NOTIFICATION_ID = 990001

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID, "任务提醒", NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "任务开始前提醒，以及每晚 22:00 的未完成任务提醒"
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun notifyReminder(context: Context, task: Task, dateKey: String) {
        val pi = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val timeText = "${fmtMin(task.startMin)}–${fmtMin(task.endMin)}" +
                if (task.note.isNotBlank()) " · ${task.note}" else ""
        val n = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_fangcun)
            .setContentTitle("「${task.name}」15 分钟后开始")
            .setContentText(timeText)
            .setStyle(Notification.BigTextStyle().bigText(timeText))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        val id = ((task.id % 100_000).toInt()) * 100 +
                (LocalDate.parse(dateKey).toEpochDay() % 100).toInt()
        notifySafe(context, id, n)
    }

    fun notifyUnfinished(context: Context, items: List<Pair<Task, LocalDate>>) {
        val pi = PendingIntent.getActivity(
            context, 1,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_UNFINISHED, true)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val names = items.joinToString("、") { it.first.name }
        val n = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_fangcun)
            .setContentTitle("还有 ${items.size} 项任务未完成")
            .setContentText(names)
            .setStyle(Notification.BigTextStyle().bigText("$names\n点击查看，可一键安排到明天"))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        notifySafe(context, UNFINISHED_NOTIFICATION_ID, n)
    }

    private fun notifySafe(context: Context, id: Int, n: Notification) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        context.getSystemService(NotificationManager::class.java).notify(id, n)
    }
}
