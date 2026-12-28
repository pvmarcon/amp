package com.pvmarcon.amp.player

import com.pvmarcon.amp.domain.model.SleepTimerMode
import com.pvmarcon.amp.domain.model.SleepTimerState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SleepTimerManagerTest {

    @Test
    fun `countdown ticks every second and invokes callback upon expiration`() = runTest(StandardTestDispatcher()) {
        val manager = SleepTimerManager(this)
        var expiredCount = 0

        manager.start(SleepTimerMode.MINUTES_15) {
            expiredCount++
        }

        val totalMs = 15L * 60L * 1000L
        assertEquals(SleepTimerMode.MINUTES_15, manager.state.value.mode)
        assertEquals(totalMs, manager.state.value.remainingMs)
        assertTrue(manager.state.value.isActive)

        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(totalMs - 5_000L, manager.state.value.remainingMs)
        assertEquals(0, expiredCount)

        advanceTimeBy(totalMs - 5_000L)
        runCurrent()
        assertEquals(1, expiredCount)
        assertEquals(SleepTimerState(SleepTimerMode.OFF, null), manager.state.value)
        assertFalse(manager.state.value.isActive)
    }

    @Test
    fun `cancel stops countdown and prevents callback invocation`() = runTest(StandardTestDispatcher()) {
        val manager = SleepTimerManager(this)
        var expired = false

        manager.start(SleepTimerMode.MINUTES_30) {
            expired = true
        }

        advanceTimeBy(10_000L)
        runCurrent()
        manager.cancel()

        assertEquals(SleepTimerState(SleepTimerMode.OFF, null), manager.state.value)

        advanceTimeBy(30L * 60L * 1000L)
        runCurrent()
        assertFalse(expired)
    }

    @Test
    fun `end of track mode triggers once on track finished and resets to OFF`() = runTest(StandardTestDispatcher()) {
        val manager = SleepTimerManager(this)
        var expired = false

        manager.start(SleepTimerMode.END_OF_TRACK) {
            expired = true
        }

        assertEquals(SleepTimerMode.END_OF_TRACK, manager.state.value.mode)
        assertNull(manager.state.value.remainingMs)
        assertTrue(manager.state.value.isActive)

        assertTrue(manager.onTrackFinished())
        assertEquals(SleepTimerState(SleepTimerMode.OFF, null), manager.state.value)
        assertFalse(manager.onTrackFinished())
        assertFalse(expired)
    }

    @Test
    fun `starting OFF mode cancels an active countdown`() = runTest(StandardTestDispatcher()) {
        val manager = SleepTimerManager(this)
        var expired = false

        manager.start(SleepTimerMode.MINUTES_60) {
            expired = true
        }
        advanceTimeBy(60_000L)
        runCurrent()

        manager.start(SleepTimerMode.OFF) {
            expired = true
        }
        assertEquals(SleepTimerState(SleepTimerMode.OFF, null), manager.state.value)

        advanceTimeBy(60L * 60L * 1000L)
        runCurrent()
        assertFalse(expired)
    }
}
