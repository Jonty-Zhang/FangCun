package com.fangcun.timeblock.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.fangcun.timeblock.AlarmActivity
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
        val day = runCatching { LocalDate.parse(dateKey) }.getOrNull() ?: LocalDate.now()
        val id = AlarmScheduler.requestCode(task.id, day, type)
        val n = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_fangcun)
            .setContentTitle(title)
            .setContentText(timeText)
            .setStyle(Notification.BigTextStyle().bigText(timeText))
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(pi)
            // 全屏意图：亮屏使用时 = 悬浮横幅；熄屏/锁屏时 = 点亮屏幕弹出提醒页
            .setFullScreenIntent(fullScreenPendingIntent(context, id, title, timeText), true)
            .setAutoCancel(true)
            .build()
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
        val title = "有 ${items.size} 项之前的任务未完成"
        val n = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_fangcun)
            .setContentTitle(title)
            .setContentText(names)
            .setStyle(Notification.BigTextStyle().bigText("$names\n点击查看，可拖动安排到今后的空闲时段"))
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(pi)
            .setFullScreenIntent(
                fullScreenPendingIntent(context, UNFINISHED_NOTIFICATION_ID, title, names),
                true
            )
            .setAutoCancel(true)
            .build()
        notifySafe(context, UNFINISHED_NOTIFICATION_ID, n)
    }

    fun notifyDeadline(context: Context, d: com.fangcun.timeblock.data.Deadline, daysLeft: Long) {
        val pi = PendingIntent.getActivity(
            context, 2,
            Intent(context, MainActivity::class.java)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = when {
            daysLeft <= 0 -> "「${d.name}」就在今天"
            else -> "距离「${d.name}」还有 $daysLeft 天"
        }
        val body = "${d.date}${if (d.note.isNotBlank()) " · ${d.note}" else ""}"
        val id = AlarmScheduler.ddlRequestCode(d.id)
        val n = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_fangcun)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(pi)
            .setFullScreenIntent(fullScreenPendingIntent(context, id, title, body), true)
            .setAutoCancel(true)
            .build()
        notifySafe(context, id, n)
    }

    /** 熄屏全屏提醒页的 PendingIntent */
    private fun fullScreenPendingIntent(
        context: Context,
        requestCode: Int,
        title: String,
        body: String,
    ): PendingIntent {
        val intent = Intent(context, AlarmActivity::class.java)
            .putExtra(AlarmActivity.EXTRA_TITLE, title)
            .putExtra(AlarmActivity.EXTRA_BODY, body)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context, requestCode + 500_000, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun notifySafe(context: Context, id: Int, n: Notification) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        context.getSystemService(NotificationManager::class.java).notify(id, n)
    }
}
