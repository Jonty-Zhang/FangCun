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

    // v2 换了新的渠道 id：渠道一旦创建属性就锁死，换 id 才能让高优先级/震动等设置生效
    const val CHANNEL_ID = "fangcun_reminder_v2"
    private const val OLD_CHANNEL_ID = "fangcun_reminder"
    private const val UNFINISHED_NOTIFICATION_ID = 990001

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel(OLD_CHANNEL_ID)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID, "任务提醒", NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "任务开始/开始前提醒，以及每晚 22:00 的未完成任务提醒"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 150, 300)
                enableLights(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun notifyReminder(context: Context, task: Task, dateKey: String, type: Int) {
        val pi = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (type == AlarmScheduler.TYPE_AT_START)
            "「${task.name}」现在开始" else "「${task.name}」15 分钟后开始"
        val timeText = "${fmtMin(task.startMin)}–${fmtMin(task.endMin)}" +
                if (task.note.isNotBlank()) " · ${task.note}" else ""
        val n = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_fangcun)
            .setContentTitle(title)
            .setContentText(timeText)
            .setStyle(Notification.BigTextStyle().bigText(timeText))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        val day = runCatching { LocalDate.parse(dateKey) }.getOrNull() ?: LocalDate.now()
        notifySafe(context, AlarmScheduler.requestCode(task.id, day, type), n)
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
            .setContentTitle("有 ${items.size} 项之前的任务未完成")
            .setContentText(names)
            .setStyle(Notification.BigTextStyle().bigText("$names\n点击查看，可拖动安排到今后的空闲时段"))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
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
