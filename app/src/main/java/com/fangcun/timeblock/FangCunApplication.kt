package com.fangcun.timeblock

import android.app.Application
import com.fangcun.timeblock.alarm.AlarmScheduler
import com.fangcun.timeblock.alarm.NotificationHelper
import com.fangcun.timeblock.data.TaskRepository

class FangCunApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        TaskRepository.init(this)
        NotificationHelper.ensureChannel(this)
        AlarmScheduler.refresh(this)
    }
}
