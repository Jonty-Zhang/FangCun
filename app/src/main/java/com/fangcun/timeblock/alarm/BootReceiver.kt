package com.fangcun.timeblock.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fangcun.timeblock.data.TaskRepository
import com.fangcun.timeblock.widget.WidgetRefresher

/** 手机重启后所有闹钟都会丢失，开机时重新调度 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        TaskRepository.init(context)
        AlarmScheduler.refresh(context)
        WidgetRefresher.refreshBlocking(context)
    }
}
