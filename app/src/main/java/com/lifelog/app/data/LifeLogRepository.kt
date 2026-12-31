package com.lifelog.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * The single source of truth for LifeLog. All writes are serialized and then
 * republished as immutable snapshots, so both the UI and the timer service see
 * the same state without a second cache.
 */
class LifeLogRepository(context: Context) {

    private val appContext = context.applicationContext
    private val helper = LifeLogDb(appContext)
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mutex = Mutex()

    private val _data = MutableStateFlow(LifeLogData())
    val data: StateFlow<LifeLogData> = _data.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _initialized = MutableStateFlow(false)
    val initialized: StateFlow<Boolean> = _initialized.asStateFlow()

    suspend fun initialize() {
        if (_initialized.value) return
        mutex.withLock {
            if (_initialized.value) return
            withContext(Dispatchers.IO) {
                seedIfNeeded()
                reloadLocked()
            }
        }
    }

    private fun seedIfNeeded() {
        val db = helper.readableDatabase
        val count = db.rawQuery("SELECT COUNT(*) FROM categories", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
        if (count > 0) return

        val writable = helper.writableDatabase
        writable.beginTransaction()
        try {
            val health = insertCategory(writable, Category(name = "健康", color = 0xFF2A9D8F, sortOrder = 0))
            val study = insertCategory(writable, Category(name = "学习", color = 0xFF457B9D, sortOrder = 1))
            val work = insertCategory(writable, Category(name = "工作", color = 0xFF6C7A5C, sortOrder = 2))
            insertCategory(writable, Category(name = "生活", color = 0xFFE9B44C, sortOrder = 3))
            insertCategory(writable, Category(name = "娱乐", color = 0xFF8A5A9E, sortOrder = 4))

            insertActivity(
                writable,
                Activity(name = "阅读", icon = "menu_book", color = 0xFF2A9D8F, categoryId = study, goalPeriod = GoalPeriod.DAILY, goalKind = GoalKind.TARGET, goalMinutes = 30, sortOrder = 0)
            )
            insertActivity(
                writable,
                Activity(name = "运动", icon = "directions_run", color = 0xFFE76F51, categoryId = health, goalPeriod = GoalPeriod.WEEKLY, goalKind = GoalKind.TARGET, goalMinutes = 150, sortOrder = 1)
            )
            insertActivity(
                writable,
                Activity(name = "专注工作", icon = "work", color = 0xFF457B9D, categoryId = work, goalPeriod = GoalPeriod.DAILY, goalKind = GoalKind.TARGET, goalMinutes = 240, sortOrder = 2)
            )
            insertActivity(
                writable,
                Activity(name = "冥想", icon = "self_improvement", color = 0xFFE9B44C, categoryId = health, goalPeriod = GoalPeriod.DAILY, goalKind = GoalKind.TARGET, goalMinutes = 10, sortOrder = 3)
            )
            writable.setTransactionSuccessful()
        } finally {
            writable.endTransaction()
        }
    }

    private fun reloadLocked() {
        val db = helper.readableDatabase
        val categories = db.rawQuery("SELECT id, name, color, sort_order FROM categories ORDER BY sort_order, id", null).use { c ->
            buildList {
                while (c.moveToNext()) add(Category(c.getLong(0), c.getString(1), c.getLong(2), c.getInt(3)))
            }
        }
        val activities = db.rawQuery(
            "SELECT id, name, icon, color, category_id, goal_period, goal_kind, goal_minutes, archived, sort_order FROM activities ORDER BY sort_order, id",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(readActivity(c))
            }
        }
        val logs = db.rawQuery("SELECT id, activity_id, start_ms, end_ms, duration_ms, note, mood FROM logs ORDER BY start_ms DESC, id DESC", null).use { c ->
            buildList {
                while (c.moveToNext()) add(readLog(c))
            }
        }
        _data.value = LifeLogData(categories, activities, logs, readTimer())
        _initialized.value = true
    }

    private fun readActivity(c: Cursor): Activity = Activity(
        id = c.getLong(0),
        name = c.getString(1),
        icon = c.getString(2),
        color = c.getLong(3),
        categoryId = if (c.isNull(4)) null else c.getLong(4),
        goalPeriod = runCatching { GoalPeriod.valueOf(c.getString(5)) }.getOrDefault(GoalPeriod.NONE),
        goalKind = runCatching { GoalKind.valueOf(c.getString(6)) }.getOrDefault(GoalKind.TARGET),
        goalMinutes = c.getInt(7),
        archived = c.getInt(8) != 0,
        sortOrder = c.getInt(9),
    )

    private fun readLog(c: Cursor): LogEntry = LogEntry(
        id = c.getLong(0),
        activityId = c.getLong(1),
        startMs = c.getLong(2),
        endMs = c.getLong(3),
        durationMs = c.getLong(4),
        note = c.getString(5) ?: "",
        mood = c.getString(6) ?: "",
    )

    private fun insertCategory(db: SQLiteDatabase, category: Category): Long {
        val values = ContentValues().apply {
            put("name", category.name)
            put("color", category.color)
            put("sort_order", category.sortOrder)
        }
        return db.insert("categories", null, values)
    }

    private fun insertActivity(db: SQLiteDatabase, activity: Activity): Long {
        val values = ContentValues().apply {
            put("name", activity.name)
            put("icon", activity.icon)
            put("color", activity.color)
            if (activity.categoryId == null) putNull("category_id") else put("category_id", activity.categoryId)
            put("goal_period", activity.goalPeriod.name)
            put("goal_kind", activity.goalKind.name)
            put("goal_minutes", activity.goalMinutes)
            put("archived", if (activity.archived) 1 else 0)
            put("sort_order", activity.sortOrder)
        }
        return db.insert("activities", null, values)
    }

    private fun activityValues(activity: Activity): ContentValues = ContentValues().apply {
        put("name", activity.name.trim())
        put("icon", activity.icon)
        put("color", activity.color)
        if (activity.categoryId == null) putNull("category_id") else put("category_id", activity.categoryId)
        put("goal_period", activity.goalPeriod.name)
        put("goal_kind", activity.goalKind.name)
        put("goal_minutes", activity.goalMinutes.coerceAtLeast(0))
        put("archived", if (activity.archived) 1 else 0)
        put("sort_order", activity.sortOrder)
    }

    suspend fun saveCategory(category: Category): Long = withContext(Dispatchers.IO) {
        mutex.withLock {
            val db = helper.writableDatabase
            val id = if (category.id == 0L) insertCategory(db, category) else {
                db.update("categories", ContentValues().apply {
                    put("name", category.name.trim())
                    put("color", category.color)
                    put("sort_order", category.sortOrder)
                }, "id = ?", arrayOf(category.id.toString()))
                category.id
            }
            reloadLocked()
            id
        }
    }

    suspend fun saveActivity(activity: Activity): Long = withContext(Dispatchers.IO) {
        mutex.withLock {
            val db = helper.writableDatabase
            val id = if (activity.id == 0L) {
                insertActivity(db, activity)
            } else {
                db.update("activities", activityValues(activity), "id = ?", arrayOf(activity.id.toString()))
                activity.id
            }
            reloadLocked()
            id
        }
    }

    /** Applies the visible home order; archived activities are kept after the active items. */
    suspend fun reorderActivities(orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val db = helper.writableDatabase
            val all = _data.value.activities
            val activeById = all.filter { !it.archived }.associateBy { it.id }
            val orderedActive = orderedIds.mapNotNull { activeById[it] }.distinctBy { it.id }
            val orderedActiveIds = orderedActive.map { it.id }.toSet()
            val remainingActive = activeById.values.filter { it.id !in orderedActiveIds }.sortedBy { it.sortOrder }
            val archived = all.filter { it.archived }.sortedBy { it.sortOrder }

            db.beginTransaction()
            try {
                (orderedActive + remainingActive + archived).forEachIndexed { index, activity ->
                    db.update(
                        "activities",
                        ContentValues().apply { put("sort_order", index) },
                        "id = ?",
                        arrayOf(activity.id.toString()),
                    )
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            reloadLocked()
        }
    }

    /** Refuses to delete an activity that owns history; archiving keeps that history instead. */
    suspend fun deleteActivity(activityId: Long): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val db = helper.writableDatabase
            val logCount = db.rawQuery("SELECT COUNT(*) FROM logs WHERE activity_id = ?", arrayOf(activityId.toString())).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
            if (logCount > 0) return@withLock false
            db.delete("activities", "id = ?", arrayOf(activityId.toString()))
            reloadLocked()
            true
        }
    }

    suspend fun saveLog(log: LogEntry): Long = withContext(Dispatchers.IO) {
        mutex.withLock {
            val db = helper.writableDatabase
            val values = ContentValues().apply {
                put("activity_id", log.activityId)
                put("start_ms", log.startMs)
                put("end_ms", log.endMs)
                put("duration_ms", log.durationMs.coerceAtLeast(0L))
                put("note", log.note.trim())
                put("mood", log.mood)
            }
            val id = if (log.id == 0L) db.insert("logs", null, values) else {
                db.update("logs", values, "id = ?", arrayOf(log.id.toString()))
                log.id
            }
            reloadLocked()
            id
        }
    }

    suspend fun deleteLog(logId: Long) = withContext(Dispatchers.IO) {
        mutex.withLock {
            helper.writableDatabase.delete("logs", "id = ?", arrayOf(logId.toString()))
            reloadLocked()
        }
    }

    // ---------------------------------------------------------------- timer

    /** Starts a timer only when none is active. The existing timer is returned otherwise. */
    suspend fun startTimer(activityId: Long, mode: TimerMode, countdownMinutes: Int, nowMs: Long, mood: String = ""): ActiveTimer? = withContext(Dispatchers.IO) {
        mutex.withLock {
            _data.value.activeTimer?.let { return@withLock it }
            val activity = _data.value.activities.firstOrNull { it.id == activityId && !it.archived } ?: return@withLock null
            val minutes = countdownMinutes.coerceIn(1, 600)
            val focusMs = minutes * 60_000L
            val timer = ActiveTimer(
                activityId = activity.id,
                mode = mode,
                startedAtMs = nowMs,
                accumulatedMs = 0L,
                paused = false,
                targetMs = if (mode == TimerMode.COUNTDOWN || mode == TimerMode.POMODORO) focusMs else null,
                countdownMinutes = minutes,
                sessionStartMs = nowMs,
                mood = mood,
                pomodoroRound = 1,
                pomodoroRounds = 4,
                pomodoroBreak = false,
                pomodoroFocusMs = focusMs,
                pomodoroBreakMs = 5 * 60_000L,
            )
            writeTimer(timer)
            _data.value = _data.value.copy(activeTimer = timer)
            timer
        }
    }

    suspend fun pauseTimer(nowMs: Long): ActiveTimer? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val timer = _data.value.activeTimer ?: return@withLock null
            if (timer.paused) return@withLock timer
            val paused = timer.copy(accumulatedMs = timer.elapsedMs(nowMs), startedAtMs = 0L, paused = true)
            writeTimer(paused)
            _data.value = _data.value.copy(activeTimer = paused)
            paused
        }
    }

    suspend fun resumeTimer(nowMs: Long): ActiveTimer? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val timer = _data.value.activeTimer ?: return@withLock null
            if (!timer.paused) return@withLock timer
            val resumed = timer.copy(startedAtMs = nowMs, paused = false)
            writeTimer(resumed)
            _data.value = _data.value.copy(activeTimer = resumed)
            resumed
        }
    }

    /**
     * Finishes the active timer and writes one log. Timers shorter than one
     * second are discarded. Countdown sessions never log more than their target.
     */
    suspend fun finishTimer(nowMs: Long): LogEntry? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val timer = _data.value.activeTimer ?: return@withLock null
            if (timer.isPomodoroBreak) {
                clearTimerLocked()
                return@withLock null
            }
            val elapsed = timer.elapsedMs(nowMs)
            val logged = if (timer.mode == TimerMode.COUNTDOWN || timer.mode == TimerMode.POMODORO) {
                elapsed.coerceAtMost(timer.targetMs ?: elapsed)
            } else elapsed
            if (logged < 1_000L) {
                clearTimerLocked()
                return@withLock null
            }
            val entry = LogEntry(
                activityId = timer.activityId,
                startMs = timer.sessionStartMs,
                endMs = nowMs.coerceAtLeast(timer.sessionStartMs),
                durationMs = logged,
                note = "",
                mood = timer.mood,
            )
            val saved = insertLogLocked(entry)
            clearTimerLocked()
            reloadLocked()
            saved
        }
    }

    /**
     * Advances a finished Pomodoro phase. Focus segments are logged as they
     * end; breaks are not. The timer service calls this from its foreground
     * ticker so a Pomodoro can continue while the UI is not visible.
     */
    suspend fun advancePomodoro(nowMs: Long): PomodoroAdvance = withContext(Dispatchers.IO) {
        mutex.withLock {
            val timer = _data.value.activeTimer ?: return@withLock PomodoroAdvance.NONE
            if (timer.mode != TimerMode.POMODORO || timer.paused || !timer.isFinished(nowMs)) {
                return@withLock PomodoroAdvance.NONE
            }
            if (timer.pomodoroBreak) {
                if (timer.pomodoroRound >= timer.pomodoroRounds) {
                    clearTimerLocked()
                    return@withLock PomodoroAdvance.SESSION_FINISHED
                }
                val next = timer.copy(
                    startedAtMs = nowMs,
                    accumulatedMs = 0L,
                    paused = false,
                    targetMs = timer.pomodoroFocusMs,
                    pomodoroRound = timer.pomodoroRound + 1,
                    pomodoroBreak = false,
                    sessionStartMs = nowMs,
                )
                writeTimer(next)
                reloadLocked()
                return@withLock PomodoroAdvance.FOCUS_STARTED
            }

            val logged = timer.elapsedMs(nowMs).coerceAtMost(timer.pomodoroFocusMs)
            insertLogLocked(
                LogEntry(
                    activityId = timer.activityId,
                    startMs = timer.sessionStartMs,
                    endMs = nowMs.coerceAtLeast(timer.sessionStartMs),
                    durationMs = logged,
                    mood = timer.mood,
                )
            )
            if (timer.pomodoroRound >= timer.pomodoroRounds) {
                clearTimerLocked()
                reloadLocked()
                return@withLock PomodoroAdvance.SESSION_FINISHED
            }
            val next = timer.copy(
                startedAtMs = nowMs,
                accumulatedMs = 0L,
                paused = false,
                targetMs = timer.pomodoroBreakMs,
                pomodoroBreak = true,
                sessionStartMs = nowMs,
            )
            writeTimer(next)
            reloadLocked()
            PomodoroAdvance.BREAK_STARTED
        }
    }

    suspend fun discardTimer(): Unit = withContext(Dispatchers.IO) {
        mutex.withLock { clearTimerLocked() }
    }

    suspend fun setTimerMood(mood: String): Unit = withContext(Dispatchers.IO) {
        mutex.withLock {
            val timer = _data.value.activeTimer ?: return@withLock
            val updated = timer.copy(mood = mood)
            writeTimer(updated)
            _data.value = _data.value.copy(activeTimer = updated)
        }
    }

    private fun insertLogLocked(entry: LogEntry): LogEntry {
        val id = helper.writableDatabase.insert("logs", null, ContentValues().apply {
            put("activity_id", entry.activityId)
            put("start_ms", entry.startMs)
            put("end_ms", entry.endMs)
            put("duration_ms", entry.durationMs)
            put("note", entry.note)
            put("mood", entry.mood)
        })
        return entry.copy(id = id)
    }

    private fun clearTimerLocked() {
        prefs.edit().remove(KEY_ACTIVE_TIMER).commit()
        _data.value = _data.value.copy(activeTimer = null)
    }

    suspend fun finishTimer(): LogEntry? = finishTimer(System.currentTimeMillis())

    private fun writeTimer(timer: ActiveTimer) {
        prefs.edit().putString(KEY_ACTIVE_TIMER, timerToJson(timer).toString()).commit()
    }

    private fun readTimer(): ActiveTimer? {
        val raw = prefs.getString(KEY_ACTIVE_TIMER, null) ?: return null
        return runCatching { timerFromJson(JSONObject(raw)) }.getOrNull()
    }

    private fun timerToJson(timer: ActiveTimer): JSONObject = JSONObject().apply {
        put("activityId", timer.activityId)
        put("mode", timer.mode.name)
        put("startedAtMs", timer.startedAtMs)
        put("accumulatedMs", timer.accumulatedMs)
        put("paused", timer.paused)
        put("targetMs", timer.targetMs ?: JSONObject.NULL)
        put("countdownMinutes", timer.countdownMinutes)
        put("sessionStartMs", timer.sessionStartMs)
        put("mood", timer.mood)
        put("pomodoroRound", timer.pomodoroRound)
        put("pomodoroRounds", timer.pomodoroRounds)
        put("pomodoroBreak", timer.pomodoroBreak)
        put("pomodoroFocusMs", timer.pomodoroFocusMs)
        put("pomodoroBreakMs", timer.pomodoroBreakMs)
    }

    private fun timerFromJson(json: JSONObject): ActiveTimer = ActiveTimer(
        activityId = json.getLong("activityId"),
        mode = runCatching { TimerMode.valueOf(json.optString("mode", TimerMode.STOPWATCH.name)) }.getOrDefault(TimerMode.STOPWATCH),
        startedAtMs = json.optLong("startedAtMs", 0L),
        accumulatedMs = json.optLong("accumulatedMs", 0L),
        paused = json.optBoolean("paused", false),
        targetMs = if (json.isNull("targetMs")) null else json.optLong("targetMs"),
        countdownMinutes = json.optInt("countdownMinutes", 25),
        sessionStartMs = json.optLong("sessionStartMs", json.optLong("startedAtMs", 0L)),
        mood = json.optString("mood", ""),
        pomodoroRound = json.optInt("pomodoroRound", 1),
        pomodoroRounds = json.optInt("pomodoroRounds", 4),
        pomodoroBreak = json.optBoolean("pomodoroBreak", false),
        pomodoroFocusMs = json.optLong("pomodoroFocusMs", 25 * 60_000L),
        pomodoroBreakMs = json.optLong("pomodoroBreakMs", 5 * 60_000L),
    )

    // ------------------------------------------------------------- settings

    private fun loadSettings(): AppSettings {
        return AppSettings(
            themeMode = ThemeModeOption.fromName(prefs.getString(KEY_THEME, null)),
            use24Hour = if (prefs.contains(KEY_USE_24H)) prefs.getBoolean(KEY_USE_24H, true) else true,
            weekStartsMonday = prefs.getBoolean(KEY_WEEK_START, true),
            haptics = prefs.getBoolean(KEY_HAPTICS, true),
            keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false),
            navStyle = NavStyleOption.fromName(prefs.getString(KEY_NAV_STYLE, null)),
        )
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        prefs.edit()
            .putString(KEY_THEME, updated.themeMode.name)
            .putBoolean(KEY_USE_24H, updated.use24Hour)
            .putBoolean(KEY_WEEK_START, updated.weekStartsMonday)
            .putBoolean(KEY_HAPTICS, updated.haptics)
            .putBoolean(KEY_KEEP_SCREEN_ON, updated.keepScreenOn)
            .putString(KEY_NAV_STYLE, updated.navStyle.name)
            .apply()
        _settings.value = updated
    }

    // --------------------------------------------------------------- backup

    fun exportJson(): String {
        val snapshot = _data.value
        val root = JSONObject()
        root.put("format", "lifelog-backup")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("settings", JSONObject().apply {
            put("themeMode", settings.value.themeMode.name)
            put("use24Hour", settings.value.use24Hour)
            put("weekStartsMonday", settings.value.weekStartsMonday)
            put("haptics", settings.value.haptics)
            put("keepScreenOn", settings.value.keepScreenOn)
            put("navStyle", settings.value.navStyle.name)
        })
        root.put("categories", JSONArray().apply {
            snapshot.categories.forEach { category ->
                put(JSONObject().apply {
                    put("id", category.id)
                    put("name", category.name)
                    put("color", category.color)
                    put("sortOrder", category.sortOrder)
                })
            }
        })
        root.put("activities", JSONArray().apply {
            snapshot.activities.forEach { activity ->
                put(JSONObject().apply {
                    put("id", activity.id)
                    put("name", activity.name)
                    put("icon", activity.icon)
                    put("color", activity.color)
                    put("categoryId", activity.categoryId ?: JSONObject.NULL)
                    put("goalPeriod", activity.goalPeriod.name)
                    put("goalKind", activity.goalKind.name)
                    put("goalMinutes", activity.goalMinutes)
                    put("archived", activity.archived)
                    put("sortOrder", activity.sortOrder)
                })
            }
        })
        root.put("logs", JSONArray().apply {
            snapshot.logs.forEach { log ->
                put(JSONObject().apply {
                    put("id", log.id)
                    put("activityId", log.activityId)
                    put("startMs", log.startMs)
                    put("endMs", log.endMs)
                    put("durationMs", log.durationMs)
                    put("note", log.note)
                    put("mood", log.mood)
                })
            }
        })
        return root.toString(2)
    }

    /**
     * Replaces all user data with a validated LifeLog backup. The current timer
     * is cleared because its activity might not exist after the restore.
     */
    suspend fun importJson(raw: String): Boolean = withContext(Dispatchers.IO) {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return@withContext false
        if (root.optString("format") != "lifelog-backup") return@withContext false
        val parsed = runCatching {
            val categories = root.optJSONArray("categories")?.let { array ->
                (0 until array.length()).map { i ->
                    val o = array.getJSONObject(i)
                    Category(o.getLong("id"), o.getString("name"), o.getLong("color"), o.optInt("sortOrder", i))
                }
            } ?: emptyList()
            val activities = root.optJSONArray("activities")?.let { array ->
                (0 until array.length()).map { i ->
                    val o = array.getJSONObject(i)
                    Activity(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        icon = o.optString("icon", "circle"),
                        color = o.getLong("color"),
                        categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                        goalPeriod = runCatching { GoalPeriod.valueOf(o.optString("goalPeriod", "NONE")) }.getOrDefault(GoalPeriod.NONE),
                        goalKind = runCatching { GoalKind.valueOf(o.optString("goalKind", "TARGET")) }.getOrDefault(GoalKind.TARGET),
                        goalMinutes = o.optInt("goalMinutes", 0),
                        archived = o.optBoolean("archived", false),
                        sortOrder = o.optInt("sortOrder", i),
                    )
                }
            } ?: emptyList()
            val logs = root.optJSONArray("logs")?.let { array ->
                (0 until array.length()).map { i ->
                    val o = array.getJSONObject(i)
                    LogEntry(
                        id = o.getLong("id"),
                        activityId = o.getLong("activityId"),
                        startMs = o.getLong("startMs"),
                        endMs = o.getLong("endMs"),
                        durationMs = o.optLong("durationMs", (o.getLong("endMs") - o.getLong("startMs")).coerceAtLeast(0L)),
                        note = o.optString("note", ""),
                        mood = o.optString("mood", ""),
                    )
                }
            } ?: emptyList()
            val s = root.optJSONObject("settings")
            val settings = AppSettings(
                themeMode = ThemeModeOption.fromName(s?.optString("themeMode")),
                use24Hour = s?.optBoolean("use24Hour", true) ?: true,
                weekStartsMonday = s?.optBoolean("weekStartsMonday", true) ?: true,
                haptics = s?.optBoolean("haptics", true) ?: true,
                keepScreenOn = s?.optBoolean("keepScreenOn", false) ?: false,
                navStyle = NavStyleOption.fromName(s?.optString("navStyle")),
            )
            ParsedBackup(categories, activities, logs, settings)
        }.getOrNull() ?: return@withContext false

        if (parsed.categories.isEmpty()) return@withContext false
        val activityIds = parsed.activities.map { it.id }.toSet()
        if (parsed.logs.any { it.activityId !in activityIds }) return@withContext false

        mutex.withLock {
            withContext(Dispatchers.IO) {
                val db = helper.writableDatabase
                db.beginTransaction()
                try {
                    db.delete("logs", null, null)
                    db.delete("activities", null, null)
                    db.delete("categories", null, null)
                    db.execSQL("DELETE FROM sqlite_sequence WHERE name IN ('categories', 'activities', 'logs')")
                    parsed.categories.forEach { c ->
                        db.insertOrThrow("categories", null, ContentValues().apply {
                            put("id", c.id); put("name", c.name); put("color", c.color); put("sort_order", c.sortOrder)
                        })
                    }
                    parsed.activities.forEach { a ->
                        db.insertOrThrow("activities", null, activityValues(a).apply { put("id", a.id) })
                    }
                    parsed.logs.forEach { l ->
                        db.insertOrThrow("logs", null, ContentValues().apply {
                            put("id", l.id); put("activity_id", l.activityId); put("start_ms", l.startMs)
                            put("end_ms", l.endMs); put("duration_ms", l.durationMs); put("note", l.note); put("mood", l.mood)
                        })
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                clearTimerLocked()
                prefs.edit()
                    .putString(KEY_THEME, parsed.settings.themeMode.name)
                    .putBoolean(KEY_USE_24H, parsed.settings.use24Hour)
                    .putBoolean(KEY_WEEK_START, parsed.settings.weekStartsMonday)
                    .putBoolean(KEY_HAPTICS, parsed.settings.haptics)
                    .putBoolean(KEY_KEEP_SCREEN_ON, parsed.settings.keepScreenOn)
                    .putString(KEY_NAV_STYLE, parsed.settings.navStyle.name)
                    .apply()
                _settings.value = parsed.settings
                reloadLocked()
            }
        }
        true
    }

    private data class ParsedBackup(
        val categories: List<Category>,
        val activities: List<Activity>,
        val logs: List<LogEntry>,
        val settings: AppSettings,
    )

    companion object {
        const val PREFS_NAME = "lifelog_prefs"
        private const val KEY_ACTIVE_TIMER = "active_timer"
        private const val KEY_THEME = "theme"
        private const val KEY_USE_24H = "use_24h"
        private const val KEY_WEEK_START = "week_start"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_NAV_STYLE = "nav_style"
    }
}
