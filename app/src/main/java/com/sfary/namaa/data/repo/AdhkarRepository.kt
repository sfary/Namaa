package com.sfary.namaa.data.repo

import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sfary.namaa.R
import com.sfary.namaa.adhkar.AdhkarContent
import com.sfary.namaa.adhkar.AdhkarItem
import com.sfary.namaa.adhkar.AdhkarSessionKind
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.dao.DhikrGoalRow
import com.sfary.namaa.data.db.dao.DhikrRow
import com.sfary.namaa.data.db.entity.AdhkarProgressEntity
import com.sfary.namaa.data.db.entity.DhikrCountEntity
import com.sfary.namaa.data.db.entity.DhikrCounterEntity
import com.sfary.namaa.data.db.entity.DhikrEntity
import com.sfary.namaa.data.db.entity.DhikrGoalEntity
import com.sfary.namaa.data.db.entity.DhikrPeriod
import com.sfary.namaa.domain.adhkar.CounterState
import com.sfary.namaa.domain.adhkar.DhikrMath
import com.sfary.namaa.domain.adhkar.GoalSpan
import com.sfary.namaa.domain.adhkar.SessionProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

fun DhikrPeriod.span(): GoalSpan = when (this) {
    DhikrPeriod.DAILY -> GoalSpan.DAY
    DhikrPeriod.MONTHLY -> GoalSpan.MONTH
    DhikrPeriod.YEARLY -> GoalSpan.YEAR
}

/** Text of a dhikr: built-in texts come from AdhkarContent, custom ones from the database. */
fun dhikrText(builtInKey: String?, text: String?): String = builtInKey?.let(AdhkarContent::counterText) ?: text.orEmpty()

fun DhikrRow.text(): String = dhikrText(dhikr.builtInKey, dhikr.text)

data class CounterView(val dhikrId: Long?, val text: String, val state: CounterState, val todayCount: Int)

data class GoalView(val row: DhikrGoalRow, val text: String, val percent: Int, val reached: Boolean, val streak: Int?)

data class SessionItemView(val item: AdhkarItem, val count: Int) {
    val done: Boolean get() = count >= item.repeat
}

data class SessionView(val kind: AdhkarSessionKind, val items: List<SessionItemView>, val percent: Int, val complete: Boolean)

class AdhkarRepository(
    private val dbProvider: () -> NamaaDatabase,
    private val time: TimeProvider,
    private val onChanged: () -> Unit = {},
) {
    private val db get() = dbProvider()
    private val dao get() = db.adhkarDao()

    /** Taps arrive faster than writes finish; one at a time keeps every tap counted. */
    private val mutex = Mutex()

    // ---------------- Dhikr list ----------------
    fun observeDhikrs(): Flow<List<DhikrRow>> = dao.observeDhikrs(time.today())

    suspend fun addCustomDhikr(text: String): Long {
        val t = text.trim()
        if (t.isEmpty()) throw ValidationException(R.string.error_required)
        if (t.length > MAX_TEXT) throw ValidationException(R.string.adhkar_error_too_long)
        return dao.insertDhikr(DhikrEntity(text = t, sortOrder = dao.maxSortOrder() + 1, createdAt = time.nowMillis()))
    }

    /** Only custom dhikrs can be deleted; their counts and goals go with them. */
    suspend fun deleteCustomDhikr(id: Long): Boolean = (dao.deleteCustomDhikr(id) > 0).also { if (it) onChanged() }

    // ---------------- Tasbeeh counter ----------------
    fun observeCounter(): Flow<CounterView> = dao.observeCounter().map { row -> view(row) }

    private suspend fun view(row: DhikrCounterEntity?): CounterView {
        val dhikr = row?.dhikrId?.let { dao.dhikr(it) } ?: dao.firstDhikr()
        val state = row?.let { CounterState(it.count, it.target, it.continued) } ?: CounterState()
        val today = dhikr?.let { dao.countOn(it.id, time.today()) } ?: 0
        return CounterView(dhikr?.id, dhikr?.let { dhikrText(it.builtInKey, it.text) }.orEmpty(), state, today)
    }

    private suspend fun current(): Pair<Long?, CounterState> {
        val row = dao.counter()
        val id = row?.dhikrId ?: dao.firstDhikr()?.id
        return id to (row?.let { CounterState(it.count, it.target, it.continued) } ?: CounterState())
    }

    private suspend fun save(id: Long?, s: CounterState) = dao.upsertCounter(DhikrCounterEntity(dhikrId = id, target = s.target, count = s.count, continued = s.continued))

    private suspend fun addToToday(dhikrId: Long, delta: Int) {
        val today = time.today()
        val now = dao.countOn(dhikrId, today) ?: 0
        dao.upsertCount(DhikrCountEntity(dhikrId, today, (now + delta).coerceAtLeast(0)))
    }

    /** Counts one dhikr. Returns true when this tap completed the round (reached the target). */
    suspend fun tap(): Boolean = mutex.withLock {
        val completed = db.withTransaction {
            val (id, s) = current()
            val t = s.tap()
            save(id, t.state)
            if (id != null) addToToday(id, 1)
            t.completed
        }
        if (completed) onChanged()
        completed
    }

    /** Takes back the last tap of the round, also from today's statistics. */
    suspend fun undo() = mutex.withLock {
        db.withTransaction {
            val (id, s) = current()
            if (s.count == 0) return@withTransaction
            save(id, s.undo())
            if (id != null) addToToday(id, -1)
        }
    }

    /** Starts the round again from zero. What was already said stays in the statistics. */
    suspend fun restart() = mutex.withLock { val (id, s) = current(); save(id, s.restart()) }

    suspend fun continuePastTarget() = mutex.withLock { val (id, s) = current(); save(id, s.continuePastTarget()) }

    suspend fun setTarget(target: Int) {
        if (target !in CounterState.TARGET_RANGE) throw ValidationException(R.string.adhkar_error_target)
        mutex.withLock { val (id, s) = current(); save(id, s.withTarget(target)) }
    }

    /** Switching to another dhikr starts a new round with the same target. */
    suspend fun selectDhikr(dhikrId: Long) = mutex.withLock {
        val (id, s) = current()
        if (id != dhikrId) save(dhikrId, s.restart())
    }

    /** Called when the counter screen closes, so reminders reflect what was said. */
    fun flush() = onChanged()

    // ---------------- Goals and statistics ----------------
    fun observeGoals(): Flow<List<GoalView>> {
        val today = time.today()
        return dao.observeGoals(today, today.withDayOfMonth(1), today.withDayOfYear(1)).map { rows ->
            rows.map { r ->
                val streak = if (r.goal.period == DhikrPeriod.DAILY) {
                    DhikrMath.streak(dao.dailyCounts(r.goal.dhikrId, today.minusDays(STREAK_LOOKBACK_DAYS)).associate { it.date to it.count }, r.goal.target, today)
                } else null
                GoalView(r, dhikrText(r.builtInKey, r.text), DhikrMath.percent(r.done, r.goal.target.toLong()), r.done >= r.goal.target, streak)
            }
        }
    }

    suspend fun saveGoal(g: DhikrGoalEntity): Long {
        if (g.target !in 1..MAX_GOAL) throw ValidationException(R.string.adhkar_error_target)
        if (dao.dhikr(g.dhikrId) == null) throw ValidationException(R.string.error_required)
        val clean = if (g.period == DhikrPeriod.DAILY) g else g.copy(reminderMinutes = null)
        val id = if (g.id == 0L) dao.insertGoal(clean.copy(createdAt = time.nowMillis()))
        else { dao.updateGoal(clean.copy(createdAt = dao.goal(g.id)?.createdAt ?: time.nowMillis())); g.id }
        onChanged()
        return id
    }

    suspend fun deleteGoal(id: Long) { dao.deleteGoal(id); onChanged() }

    /** Progress of a goal on [date]'s period; used by the reminder planner. */
    suspend fun goalDone(g: DhikrGoalEntity, date: java.time.LocalDate): Long {
        val (from, to) = DhikrMath.range(g.period.span(), date)
        return dao.sum(g.dhikrId, from, to)
    }

    fun observeTotals() = time.today().let { dao.observeTotals(it, it.withDayOfMonth(1), it.withDayOfYear(1)) }

    // ---------------- Morning and evening adhkar ----------------
    fun observeSession(kind: AdhkarSessionKind): Flow<SessionView> =
        dao.observeProgress(time.today(), kind).map { rows -> sessionView(kind, rows) }

    suspend fun session(kind: AdhkarSessionKind, date: java.time.LocalDate = time.today()): SessionView = sessionView(kind, dao.progress(date, kind))

    private fun sessionView(kind: AdhkarSessionKind, rows: List<AdhkarProgressEntity>): SessionView {
        val items = AdhkarContent.session(kind)
        val counts = rows.associate { it.itemKey to it.count }
        val repeats = items.associate { it.key to it.repeat }
        return SessionView(kind, items.map { SessionItemView(it, counts[it.key] ?: 0) }, SessionProgress.percent(repeats, counts), SessionProgress.isComplete(repeats, counts))
    }

    /** Counts one repetition of an item (never above its repetitions). Returns true when the whole list became complete. */
    suspend fun tapItem(kind: AdhkarSessionKind, key: String): Boolean = mutex.withLock {
        val item = AdhkarContent.session(kind).firstOrNull { it.key == key } ?: return@withLock false
        val today = time.today()
        val becameComplete = db.withTransaction {
            val before = session(kind, today)
            val current = before.items.first { it.item.key == key }.count
            dao.upsertProgress(AdhkarProgressEntity(today, kind, key, SessionProgress.tap(current, item.repeat)))
            !before.complete && session(kind, today).complete
        }
        if (becameComplete) onChanged()
        becameComplete
    }

    suspend fun resetSession(kind: AdhkarSessionKind) { dao.clearProgress(time.today(), kind); onChanged() }

    companion object {
        const val MAX_TEXT = 1000
        const val MAX_GOAL = 10_000_000
        const val STREAK_LOOKBACK_DAYS = 400L

        /** Inserts the built-in counter dhikrs; used when the database is created and by the v2 → v3 migration. */
        fun seedBuiltIns(db: SupportSQLiteDatabase) {
            AdhkarContent.counter.forEachIndexed { i, d ->
                db.execSQL("INSERT OR IGNORE INTO dhikrs (builtInKey, text, isArchived, sortOrder, createdAt) VALUES (?, NULL, 0, ?, 0)", arrayOf<Any?>(d.key, i))
            }
        }
    }
}
