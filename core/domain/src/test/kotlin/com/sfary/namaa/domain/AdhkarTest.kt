package com.sfary.namaa.domain

import com.sfary.namaa.domain.adhkar.CounterState
import com.sfary.namaa.domain.adhkar.DhikrMath
import com.sfary.namaa.domain.adhkar.GoalSpan
import com.sfary.namaa.domain.adhkar.SessionProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AdhkarTest {
    private fun d(day: Int, month: Int = 12, year: Int = 2026) = LocalDate.of(year, month, day)

    @Test fun counterCompletesExactlyOnceAtTheTarget() {
        var s = CounterState(target = 10)
        repeat(9) { val t = s.tap(); assertFalse(t.completed); s = t.state }
        val tenth = s.tap()
        assertTrue(tenth.completed)
        assertEquals(10, tenth.state.count)
        assertEquals(100, tenth.state.percent)
    }

    @Test fun continuingPastTheTargetNeverCompletesAgain() {
        var s = CounterState(count = 10, target = 10).continuePastTarget()
        repeat(15) { val t = s.tap(); assertFalse(t.completed); s = t.state }
        assertEquals(25, s.count)
        assertEquals(100, s.percent)
    }

    @Test fun restartGoesBackToZeroAndRearms() {
        val s = CounterState(count = 33, target = 33, continued = true).restart()
        assertEquals(0, s.count)
        assertFalse(s.continued)
        var x = s
        repeat(32) { x = x.tap().state }
        assertTrue(x.tap().completed)
    }

    @Test fun undoNeverGoesBelowZeroAndRearmsBelowTheTarget() {
        assertEquals(0, CounterState(count = 0, target = 10).undo().count)
        val past = CounterState(count = 10, target = 10, continued = true)
        val back = past.undo()
        assertEquals(9, back.count)
        assertFalse(back.continued)
        assertTrue(back.tap().completed) // reaching 10 again completes again
        assertTrue(CounterState(count = 12, target = 10, continued = true).undo().continued)
    }

    @Test fun changingTheTargetKeepsTheCount() {
        val s = CounterState(count = 40, target = 33, continued = true).withTarget(100)
        assertEquals(40, s.count)
        assertFalse(s.continued)
        assertEquals(40, s.percent)
    }

    @Test(expected = IllegalArgumentException::class) fun zeroTargetIsRejected() { CounterState(target = 0) }

    @Test fun presetsMatchTheRequestedCounts() = assertEquals(listOf(10, 33, 100, 1000), CounterState.PRESETS)

    @Test fun goalPeriodsCoverDayMonthAndYear() {
        assertEquals(d(15) to d(15), DhikrMath.range(GoalSpan.DAY, d(15)))
        assertEquals(d(1, 2) to d(28, 2), DhikrMath.range(GoalSpan.MONTH, d(10, 2)))
        assertEquals(d(1, 2, 2028) to d(29, 2, 2028), DhikrMath.range(GoalSpan.MONTH, d(29, 2, 2028)))
        assertEquals(d(1, 1) to d(31, 12), DhikrMath.range(GoalSpan.YEAR, d(30, 6)))
    }

    @Test fun percentIsWholeAndCapped() {
        assertEquals(0, DhikrMath.percent(0, 100))
        assertEquals(33, DhikrMath.percent(1, 3))
        assertEquals(100, DhikrMath.percent(250, 100))
        assertEquals(0, DhikrMath.percent(5, 0))
    }

    @Test fun streakCountsConsecutiveDaysAndToleratesAnUnfinishedToday() {
        val counts = mapOf(d(10) to 100, d(11) to 120, d(12) to 100, d(13) to 40)
        assertEquals(3, DhikrMath.streak(counts, 100, d(13))) // today (13th) not finished yet
        assertEquals(0, DhikrMath.streak(counts, 100, d(15))) // the 14th was missed
        assertEquals(4, DhikrMath.streak(counts + (d(13) to 100), 100, d(13)))
        assertEquals(2, DhikrMath.streak(mapOf(d(31, 12, 2026) to 5, d(1, 1, 2027) to 5), 5, d(1, 1, 2027)))
    }

    @Test fun sessionProgressIgnoresExtraTapsAndCompletesWhenEveryItemIsDone() {
        val repeats = mapOf("a" to 1, "b" to 3, "c" to 100)
        assertEquals(0, SessionProgress.percent(repeats, emptyMap()))
        assertEquals(3, SessionProgress.percent(repeats, mapOf("a" to 5, "b" to 3))) // 4 of 104
        assertFalse(SessionProgress.isComplete(repeats, mapOf("a" to 1, "b" to 3, "c" to 99)))
        assertTrue(SessionProgress.isComplete(repeats, mapOf("a" to 1, "b" to 3, "c" to 100)))
        assertEquals(3, SessionProgress.tap(3, 3))
        assertEquals(1, SessionProgress.tap(0, 3))
    }
}
