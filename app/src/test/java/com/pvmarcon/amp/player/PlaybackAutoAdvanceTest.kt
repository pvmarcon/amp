package com.pvmarcon.amp.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackAutoAdvanceTest {

    @Test
    fun `ignores duplicate STATE_ENDED while next track is still loading`() {
        val initial = PlaybackAutoPlayState()
        assertFalse(initial.shouldIgnoreTrackEnded())

        val loading = initial.onTrackLoadStarted()
        assertTrue(loading.isLoadingTrack)
        assertTrue(loading.pendingAutoPlay)
        assertTrue(loading.shouldIgnoreTrackEnded())
    }

    @Test
    fun `allows STATE_ENDED once track handoff completes while keeping pendingAutoPlay`() {
        val handedOff = PlaybackAutoPlayState()
            .onTrackLoadStarted()
            .onTrackHandedOff()

        assertFalse(handedOff.isLoadingTrack)
        assertTrue(handedOff.pendingAutoPlay)
        assertFalse(handedOff.shouldIgnoreTrackEnded())
    }

    @Test
    fun `triggers resume on STATE_READY when paused with pendingAutoPlay`() {
        val handedOff = PlaybackAutoPlayState()
            .onTrackLoadStarted()
            .onTrackHandedOff()

        val (afterReady, shouldResume) = handedOff.onReadyState(isPlaying = false)
        assertTrue(shouldResume)
        assertTrue(afterReady.pendingAutoPlay)
        assertEquals(1, afterReady.resumeAttempts)
    }

    @Test
    fun `clears pendingAutoPlay when STATE_READY arrives already playing`() {
        val handedOff = PlaybackAutoPlayState()
            .onTrackLoadStarted()
            .onTrackHandedOff()

        val (afterReady, shouldResume) = handedOff.onReadyState(isPlaying = true)
        assertFalse(shouldResume)
        assertFalse(afterReady.pendingAutoPlay)
        assertEquals(0, afterReady.resumeAttempts)
    }

    @Test
    fun `clears pendingAutoPlay when onIsPlayingChanged confirms playback started`() {
        val handedOff = PlaybackAutoPlayState()
            .onTrackLoadStarted()
            .onTrackHandedOff()

        val (afterPlaying, shouldResume) = handedOff.onIsPlayingChanged(
            isPlaying = true,
            isReady = true
        )
        assertFalse(shouldResume)
        assertFalse(afterPlaying.pendingAutoPlay)
        assertEquals(0, afterPlaying.resumeAttempts)

        // Subsequent pause after playback started should not trigger auto-resume
        val (_, resumeAfterLaterPause) = afterPlaying.onIsPlayingChanged(
            isPlaying = false,
            isReady = true
        )
        assertFalse(resumeAfterLaterPause)
    }

    @Test
    fun `resumes when onIsPlayingChanged(false) arrives in STATE_READY with pendingAutoPlay`() {
        val handedOff = PlaybackAutoPlayState()
            .onTrackLoadStarted()
            .onTrackHandedOff()

        val (nextState, shouldResume) = handedOff.onIsPlayingChanged(
            isPlaying = false,
            isReady = true
        )
        assertTrue(shouldResume)
        assertTrue(nextState.pendingAutoPlay)
        assertEquals(1, nextState.resumeAttempts)
    }

    @Test
    fun `does not resume when onIsPlayingChanged(false) arrives before STATE_READY`() {
        val handedOff = PlaybackAutoPlayState()
            .onTrackLoadStarted()
            .onTrackHandedOff()

        val (nextState, shouldResume) = handedOff.onIsPlayingChanged(
            isPlaying = false,
            isReady = false
        )
        assertFalse(shouldResume)
        assertTrue(nextState.pendingAutoPlay)
        assertEquals(0, nextState.resumeAttempts)
    }

    @Test
    fun `manual pause or stop clears pendingAutoPlay and prevents auto-resume`() {
        val paused = PlaybackAutoPlayState()
            .onTrackLoadStarted()
            .onTrackHandedOff()
            .onManualPauseOrStop()

        assertFalse(paused.pendingAutoPlay)
        assertFalse(paused.isLoadingTrack)
        assertFalse(paused.shouldIgnoreTrackEnded())

        val (_, resumeOnReady) = paused.onReadyState(isPlaying = false)
        assertFalse(resumeOnReady)

        val (_, resumeOnNotPlaying) = paused.onIsPlayingChanged(isPlaying = false, isReady = true)
        assertFalse(resumeOnNotPlaying)
    }

    @Test
    fun `caps auto-resume attempts to avoid infinite loops when audio focus is denied`() {
        var state = PlaybackAutoPlayState()
            .onTrackLoadStarted()
            .onTrackHandedOff()

        repeat(PlaybackAutoPlayState.MAX_AUTO_RESUME_ATTEMPTS) {
            val (next, shouldResume) = state.onReadyState(isPlaying = false)
            assertTrue(shouldResume)
            state = next
        }

        val (_, shouldResumeAfterCap) = state.onReadyState(isPlaying = false)
        assertFalse(shouldResumeAfterCap)

        // Starting a new track load resets the attempt counter
        val reloaded = state.onTrackLoadStarted().onTrackHandedOff()
        val (_, shouldResumeNewTrack) = reloaded.onReadyState(isPlaying = false)
        assertTrue(shouldResumeNewTrack)
    }
}
