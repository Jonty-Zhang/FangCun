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
import com.fangcun.timeblock.ui.EditorRequest
import com.fangcun.timeblock.ui.FangCunRoot
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_UNFINISHED = "open_unfinished"
        const val EXTRA_NEW_DATE = "new_date"
        const val EXTRA_NEW_START = "new_start"
        const val EXTRA_NEW_END = "new_end"

        /** 通知点击 -> 打开未完成面板 的信号 */
        val openUnfinishedSignal = MutableStateFlow(false)

        /** 小组件点击空白时段 -> 打开预填的新建表单 的信号 */
        val openEditorSignal = MutableStateFlow<EditorRequest?>(null)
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
        val dateStr = intent?.getStringExtra(EXTRA_NEW_DATE)
        if (dateStr != null) {
            val d = runCatching { LocalDate.parse(dateStr) }.getOrNull()
            if (d != null) {
                openEditorSignal.value = EditorRequest(
                    date = d,
                    presetStart = intent.getIntExtra(EXTRA_NEW_START, 19 * 60),
                    presetEnd = intent.getIntExtra(EXTRA_NEW_END, 20 * 60),
                )
            }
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
