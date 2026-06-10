package com.fangcun.timeblock

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.fangcun.timeblock.alarm.AlarmScheduler
import com.fangcun.timeblock.alarm.NotificationHelper
import com.fangcun.timeblock.data.TaskRepository
import com.fangcun.timeblock.ui.FangCunRoot
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_UNFINISHED = "open_unfinished"

        /** 通知点击 -> 打开未完成面板 的信号 */
        val openUnfinishedSignal = MutableStateFlow(false)
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* 拒绝也能用，只是没提醒 */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        TaskRepository.init(this)
        NotificationHelper.ensureChannel(this)
        AlarmScheduler.refresh(this)
        requestNotificationPermissionIfNeeded()
        handleIntent(intent)
        setContent { FangCunRoot() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_UNFINISHED, false) == true) {
            openUnfinishedSignal.value = true
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
