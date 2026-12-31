package com.lifelog.app.ui

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lifelog.app.LifeLogApp
import com.lifelog.app.data.ActiveTimer
import com.lifelog.app.data.Activity
import com.lifelog.app.data.AppSettings
import com.lifelog.app.data.Category
import com.lifelog.app.data.LifeLogData
import com.lifelog.app.data.LogEntry
import com.lifelog.app.data.TimerMode
import com.lifelog.app.timer.TimerService
import com.lifelog.app.util.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    TODAY("今天"),
    ACTIVITIES("活动"),
    INSIGHTS("洞察"),
    CALENDAR("日历"),
}

sealed interface Overlay {
    data class Timer(val activityId: Long? = null, val initialMode: TimerMode? = null) : Overlay
    data class ActivityActions(val activityId: Long) : Overlay
    data class ActivityEditor(val activityId: Long? = null) : Overlay
    data class LogEditor(
        val logId: Long? = null,
        val activityId: Long? = null,
        val presetStartMs: Long? = null,
    ) : Overlay
    data object Settings : Overlay
}

data class AppUiState(
    val data: LifeLogData = LifeLogData(),
    val settings: AppSettings = AppSettings(),
    val nowMs: Long = System.currentTimeMillis(),
    val ready: Boolean = false,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as LifeLogApp
    private val repo = app.repository

    private val ticker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000L)
        }
    }

    val uiState: StateFlow<AppUiState> = combine(repo.data, repo.settings, repo.initialized, ticker) { data, settings, ready, now ->
        AppUiState(data = data, settings = settings, nowMs = now, ready = ready)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), AppUiState())

    private val _tab = MutableStateFlow(AppTab.TODAY)
    val tab: StateFlow<AppTab> = _tab.asStateFlow()

    private val _overlay = MutableStateFlow<Overlay?>(null)
    val overlay: StateFlow<Overlay?> = _overlay.asStateFlow()

    private val _activityDetailId = MutableStateFlow<Long?>(null)
    val activityDetailId: StateFlow<Long?> = _activityDetailId.asStateFlow()

    private val _activityManagerOpen = MutableStateFlow(false)
    val activityManagerOpen: StateFlow<Boolean> = _activityManagerOpen.asStateFlow()

    private var lastActiveTimer: ActiveTimer? = null

    init {
        viewModelScope.launch {
            repo.initialize()
            val timer = repo.data.value.activeTimer
            if (timer != null) {
                lastActiveTimer = timer
                TimerService.sync(app)
            }
        }
        viewModelScope.launch {
            repo.data.collect { newData ->
                val previous = lastActiveTimer
                lastActiveTimer = newData.activeTimer
                if (previous != null && newData.activeTimer == null && _overlay.value is Overlay.Timer) {
                    _overlay.value = null
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _tab.value = tab
    }

    fun closeOverlay() {
        _overlay.value = null
    }

    fun openTimer(activityId: Long? = null, initialMode: TimerMode? = null) {
        val running = repo.data.value.activeTimer
        if (running != null) {
            _overlay.value = Overlay.Timer(running.activityId)
            if (activityId != null && activityId != running.activityId) toast("先结束当前计时，再开始新的活动")
            return
        }
        if (activityId == null) {
            toast("先选择一个活动")
            return
        }
        _overlay.value = Overlay.Timer(activityId, initialMode)
    }

    fun openActivityActions(activityId: Long) {
        _overlay.value = Overlay.ActivityActions(activityId)
    }

    fun openActivityDetail(activityId: Long) {
        _activityManagerOpen.value = false
        _activityDetailId.value = activityId
        _overlay.value = null
    }

    fun closeActivityDetail() {
        _activityDetailId.value = null
    }

    fun openActivityManager() {
        _overlay.value = null
        _activityManagerOpen.value = true
    }

    fun closeActivityManager() {
        _activityManagerOpen.value = false
    }

    fun reorderActivities(orderedIds: List<Long>) {
        viewModelScope.launch {
            repo.reorderActivities(orderedIds)
        }
    }

    fun openActivityEditor(activityId: Long? = null) {
        _overlay.value = Overlay.ActivityEditor(activityId)
    }

    fun openLogEditor(logId: Long? = null, activityId: Long? = null, presetStartMs: Long? = null) {
        _overlay.value = Overlay.LogEditor(logId, activityId, presetStartMs)
    }

    fun openSettings() {
        _overlay.value = Overlay.Settings
    }

    // ------------------------------------------------------------- activities

    fun saveActivity(activity: Activity) {
        viewModelScope.launch {
            if (activity.name.isBlank()) {
                toast("请输入活动名称")
                return@launch
            }
            repo.saveActivity(activity)
            _overlay.value = null
            toast("活动已保存")
        }
    }

    fun deleteActivity(activityId: Long) {
        viewModelScope.launch {
            if (repo.data.value.activeTimer?.activityId == activityId) {
                toast("这个活动正在计时，请先结束计时")
                return@launch
            }
            if (repo.deleteActivity(activityId)) {
                _overlay.value = null
                toast("活动已删除")
            } else {
                toast("这个活动已有记录，请改为归档")
            }
        }
    }

    fun createCategory(name: String, color: Long, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            if (name.isBlank()) {
                toast("请输入分类名称")
                return@launch
            }
            val id = repo.saveCategory(Category(name = name.trim(), color = color, sortOrder = repo.data.value.categories.size))
            onCreated(id)
        }
    }

    // ------------------------------------------------------------------ logs

    fun saveLog(log: LogEntry) {
        viewModelScope.launch {
            if (log.endMs <= log.startMs) {
                toast("结束时间需要晚于开始时间")
                return@launch
            }
            if (log.durationMs <= 0L) {
                toast("记录时长需要大于 0")
                return@launch
            }
            repo.saveLog(log.copy(durationMs = log.endMs - log.startMs))
            _overlay.value = null
            toast("时间记录已保存")
        }
    }

    fun deleteLog(logId: Long) {
        viewModelScope.launch {
            repo.deleteLog(logId)
            _overlay.value = null
            toast("时间记录已删除")
        }
    }

    // ----------------------------------------------------------------- timer

    fun startTimer(activityId: Long, mode: TimerMode, countdownMinutes: Int, mood: String = "") {
        viewModelScope.launch {
            val timer = repo.startTimer(activityId, mode, countdownMinutes, System.currentTimeMillis(), mood)
            if (timer == null) {
                toast("无法开始计时")
            } else {
                TimerService.sync(app)
            }
        }
    }

    fun pauseTimer() {
        viewModelScope.launch {
            repo.pauseTimer(System.currentTimeMillis())
            TimerService.sync(app)
        }
    }

    fun resumeTimer() {
        viewModelScope.launch {
            repo.resumeTimer(System.currentTimeMillis())
            TimerService.sync(app)
        }
    }

    fun finishTimer() {
        viewModelScope.launch {
            val wasBreak = repo.data.value.activeTimer?.isPomodoroBreak == true
            val saved = repo.finishTimer(System.currentTimeMillis())
            TimerService.stop(app)
            _overlay.value = null
            when {
                saved != null -> toast("已记录 ${formatDuration(saved.durationMs)}")
                wasBreak -> toast("番茄钟已结束")
                else -> toast("计时太短，未记录")
            }
        }
    }

    fun discardTimer() {
        viewModelScope.launch {
            repo.discardTimer()
            TimerService.stop(app)
            if (_overlay.value is Overlay.Timer) _overlay.value = null
            toast("已放弃本次计时")
        }
    }

    fun setTimerMood(mood: String) {
        viewModelScope.launch { repo.setTimerMood(mood) }
    }

    // -------------------------------------------------------------- settings

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        repo.updateSettings(transform)
    }

    fun exportBackup(onReady: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val json = repo.exportJson()
            launch(Dispatchers.Main) { onReady(json) }
        }
    }

    fun importBackup(raw: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repo.importJson(raw)
            if (ok) {
                TimerService.stop(app)
                _overlay.value = null
                toast("备份已恢复")
            } else {
                toast("无法读取这个备份文件")
            }
            onDone(ok)
        }
    }

    private fun toast(message: String) {
        Toast.makeText(app, message, Toast.LENGTH_SHORT).show()
    }
}
