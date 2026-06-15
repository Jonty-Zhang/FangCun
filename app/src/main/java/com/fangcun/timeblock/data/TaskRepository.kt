package com.fangcun.timeblock.data

import android.content.Context
import com.fangcun.timeblock.alarm.AlarmScheduler
import com.fangcun.timeblock.widget.WidgetRefresher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * 数据仓库：内存中持有全部任务，每次变更同步写入内部存储的 JSON 文件。
 * v4：增加学期设置（第一周周一日期 + 春/秋标签），供课程任务计算教学周。
 */
object TaskRepository {

    private const val FILE_NAME = "fangcun_data.json"

    /** v1 预置任务占用的 id 区间，用户创建的任务 id 是毫秒时间戳，不会冲突 */
    private val SEED_ID_RANGE = 1L..12L

    @Volatile
    private var initialized = false
    private lateinit var appContext: Context

    private val _tasks = MutableStateFlow<List<Task>>(emptyList())
    val tasks: StateFlow<List<Task>> = _tasks

    /** taskId -> 已完成的日期集合（重复任务按天记录完成） */
    private val _done = MutableStateFlow<Map<Long, Set<String>>>(emptyMap())
    val done: StateFlow<Map<Long, Set<String>>> = _done

    /** 学期第一周周一（null = 未设置） */
    private val _semesterStart = MutableStateFlow<LocalDate?>(null)
    val semesterStart: StateFlow<LocalDate?> = _semesterStart

    /** 学期标签："春季" / "秋季" */
    private val _semesterLabel = MutableStateFlow("春季")
    val semesterLabel: StateFlow<String> = _semesterLabel

    /** 纯 DDL 倒计时记录 */
    private val _deadlines = MutableStateFlow<List<Deadline>>(emptyList())
    val deadlines: StateFlow<List<Deadline>> = _deadlines

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        appContext = context.applicationContext
        load()
        initialized = true
    }

    fun isDone(taskId: Long, dateKey: String): Boolean =
        _done.value[taskId]?.contains(dateKey) == true

    fun upsert(task: Task) {
        _tasks.value = _tasks.value.filter { it.id != task.id } + task
        persist()
    }

    /** 批量添加（导入课表用，避免多次写盘） */
    fun upsertAll(list: List<Task>) {
        val ids = list.map { it.id }.toSet()
        _tasks.value = _tasks.value.filter { it.id !in ids } + list
        persist()
    }

    fun delete(taskId: Long) {
        _tasks.value = _tasks.value.filter { it.id != taskId }
        _done.value = _done.value - taskId
        persist()
    }

    fun toggleDone(taskId: Long, dateKey: String): Boolean {
        val map = _done.value.toMutableMap()
        val set = (map[taskId] ?: emptySet()).toMutableSet()
        val nowDone = if (dateKey in set) { set.remove(dateKey); false } else { set.add(dateKey); true }
        map[taskId] = set
        _done.value = map
        persist()
        return nowDone
    }

    fun setNote(taskId: Long, note: String) {
        _tasks.value = _tasks.value.map { if (it.id == taskId) it.copy(note = note) else it }
        persist()
    }

    /** 把单次任务移到另一天（保持原起止时间） */
    fun moveTo(taskId: Long, dateKey: String) {
        _tasks.value = _tasks.value.map {
            if (it.id == taskId && it.repeat == REPEAT_ONCE) it.copy(date = dateKey) else it
        }
        persist()
    }

    /**
     * 拖动调整任务：改起止时间；newDateKey 不为空且是单次任务时同时改日期。
     */
    fun reschedule(taskId: Long, newDateKey: String?, newStart: Int, newEnd: Int) {
        _tasks.value = _tasks.value.map {
            if (it.id == taskId) it.copy(
                startMin = newStart,
                endMin = newEnd,
                date = if (newDateKey != null && it.repeat == REPEAT_ONCE) newDateKey else it.date,
            ) else it
        }
        persist()
    }

    /* ---------------- 倒计时 / DDL ---------------- */

    fun upsertDeadline(d: Deadline) {
        _deadlines.value = _deadlines.value.filter { it.id != d.id } + d
        persist()
    }

    fun deleteDeadline(id: Long) {
        _deadlines.value = _deadlines.value.filter { it.id != id }
        persist()
    }

    fun toggleDeadlineDone(id: Long): Boolean {
        var now = false
        _deadlines.value = _deadlines.value.map {
            if (it.id == id) it.copy(done = !it.done).also { c -> now = c.done } else it
        }
        persist()
        return now
    }

    /**
     * 合并倒计时项：纯 DDL 记录 + 勾了 inCountdown 的单次任务。
     * 任务来源项的完成状态读自 done（按任务日期），与日程板块共享、双向同步。
     */
    fun countdownItems(): List<CountdownItem> {
        val out = mutableListOf<CountdownItem>()
        _deadlines.value.forEach { d ->
            val date = runCatching { LocalDate.parse(d.date) }.getOrNull() ?: return@forEach
            out.add(
                CountdownItem(
                    key = "ddl:${d.id}", name = d.name, targetDate = date,
                    targetMin = d.timeMin, colorIndex = d.colorIndex, note = d.note,
                    done = d.done, fromTaskId = null, deadlineId = d.id,
                )
            )
        }
        _tasks.value.forEach { t ->
            if (!t.inCountdown || t.repeat != REPEAT_ONCE || t.date == null) return@forEach
            val date = runCatching { LocalDate.parse(t.date) }.getOrNull() ?: return@forEach
            out.add(
                CountdownItem(
                    key = "task:${t.id}", name = t.name, targetDate = date,
                    targetMin = t.endMin, colorIndex = t.quadrant, note = t.note,
                    done = isDone(t.id, t.date), fromTaskId = t.id, deadlineId = null,
                )
            )
        }
        return out
    }

    /** 设置学期：任选日期自动对齐到该周周一 */
    fun setSemester(anyDayInFirstWeek: LocalDate, label: String) {
        _semesterStart.value =
            anyDayInFirstWeek.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        _semesterLabel.value = label
        persist()
    }

    /** 当前教学周（1..16），学期未设置或不在范围内返回 null */
    fun currentTeachingWeek(today: LocalDate): Int? {
        val sem = _semesterStart.value ?: return null
        val diff = ChronoUnit.DAYS.between(sem, today)
        if (diff < 0) return null
        val week = (diff / 7 + 1).toInt()
        return if (week in 1..SEMESTER_WEEKS) week else null
    }

    /**
     * 未完成任务清单：只看昨天及更早（最近 7 天内）的未完成单次任务。
     * 重复任务/课程会自然再次出现或自动完成，不列入。
     */
    fun unfinished(): List<Pair<Task, LocalDate>> {
        val today = LocalDate.now()
        val out = mutableListOf<Pair<Task, LocalDate>>()
        for (off in -1L downTo -7L) {
            val d = today.plusDays(off)
            for (t in _tasks.value) {
                if (t.repeat != REPEAT_ONCE) continue
                if (!t.occursOn(d) || isDone(t.id, d.toString())) continue
                out.add(t to d)
            }
        }
        return out
    }

    /* ---------------- 持久化 ---------------- */

    private fun file() = File(appContext.filesDir, FILE_NAME)

    private fun load() {
        val f = file()
        if (!f.exists()) {
            _tasks.value = emptyList()
            _done.value = emptyMap()
            return
        }
        try {
            val root = JSONObject(f.readText())
            val taskArr = root.optJSONArray("tasks") ?: JSONArray()
            val list = mutableListOf<Task>()
            for (i in 0 until taskArr.length()) list.add(Task.fromJson(taskArr.getJSONObject(i)))

            val doneObj = root.optJSONObject("done") ?: JSONObject()
            val map = mutableMapOf<Long, Set<String>>()
            for (key in doneObj.keys()) {
                val dates = mutableSetOf<String>()
                val arr = doneObj.getJSONArray(key)
                for (i in 0 until arr.length()) dates.add(arr.getString(i))
                map[key.toLong()] = dates
            }

            root.optJSONObject("semester")?.let { sem ->
                _semesterStart.value =
                    runCatching { LocalDate.parse(sem.optString("start")) }.getOrNull()
                _semesterLabel.value = sem.optString("label", "春季")
            }

            val ddlArr = root.optJSONArray("deadlines") ?: JSONArray()
            val ddls = mutableListOf<Deadline>()
            for (i in 0 until ddlArr.length()) ddls.add(Deadline.fromJson(ddlArr.getJSONObject(i)))
            _deadlines.value = ddls

            // 清除 v1 预置课表
            val purged = list.filter { it.id !in SEED_ID_RANGE }
            val purgedDone = map.filterKeys { it !in SEED_ID_RANGE }
            _tasks.value = purged
            _done.value = purgedDone
            if (purged.size != list.size || purgedDone.size != map.size) writeFile()
        } catch (e: Exception) {
            // 文件损坏时重置，避免应用无法启动
            _tasks.value = emptyList()
            _done.value = emptyMap()
        }
    }

    private fun writeFile() {
        val root = JSONObject()
        root.put("tasks", JSONArray().apply { _tasks.value.forEach { put(it.toJson()) } })
        root.put("done", JSONObject().apply {
            _done.value.forEach { (id, dates) -> put(id.toString(), JSONArray(dates.toList())) }
        })
        _semesterStart.value?.let {
            root.put("semester", JSONObject().apply {
                put("start", it.toString())
                put("label", _semesterLabel.value)
            })
        }
        root.put("deadlines", JSONArray().apply { _deadlines.value.forEach { put(it.toJson()) } })
        file().writeText(root.toString())
    }

    private fun persist() {
        writeFile()
        AlarmScheduler.refresh(appContext)
        WidgetRefresher.refresh(appContext)
    }
}
