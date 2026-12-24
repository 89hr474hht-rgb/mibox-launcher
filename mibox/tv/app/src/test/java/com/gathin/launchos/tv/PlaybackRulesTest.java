package com.gathin.launchos.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

public class PlaybackRulesTest {
    @After
    public void timerOff() {
        SleepTimer.off();
    }

    @Test
    public void aChannelThatNeverPlayedIsTriedInBothFormatsThenGivenUp() {
        Relaunch r = new Relaunch();
        long waited = 0;
        int formats = 0, steps = 0;
        Relaunch.Step s;
        while (!(s = r.next()).givesUp()) {
            assertTrue("no wait shorter than a second", s.waitMs >= 1000);
            waited += s.waitMs;
            if (s.otherFormat) formats++;
            steps++;
        }
        assertEquals(1, formats);
        assertEquals(4, steps);
        assertTrue(waited < 15_000);
        assertTrue("stays given up", r.next().givesUp());
        r.reset();
        assertFalse(r.next().givesUp());
    }

    @Test
    public void aChannelThatPlayedKeepsItsFormatAndWaitsLongerEachTime() {
        Relaunch r = new Relaunch();
        r.steady();
        long before = 0;
        int steps = 0;
        Relaunch.Step s;
        while (!(s = r.next()).givesUp()) {
            assertFalse(s.otherFormat);
            assertTrue(s.waitMs > before);
            before = s.waitMs;
            steps++;
        }
        assertEquals(5, steps);
        r.steady();
        assertEquals(1500, r.next().waitMs);
    }

    @Test
    public void aStillPictureIsStuckAPausedOneIsNot() {
        Freeze f = new Freeze();
        assertFalse(f.stuck(0, true, false, 1000));
        assertFalse(f.stuck(4000, true, false, 5000));
        assertFalse(f.stuck(11_000, true, false, 5000));
        assertTrue(f.stuck(12_000, true, false, 5000));
        f.reset();
        assertFalse(f.stuck(13_000, true, false, 5000));
        assertFalse(f.stuck(60_000, false, false, 5000));
        assertFalse(f.stuck(61_000, true, false, 5000));
        assertTrue(f.stuck(69_000, true, false, 5000));
    }

    @Test
    public void loadingHasMoreTime() {
        Freeze f = new Freeze();
        assertFalse(f.stuck(0, true, true, 0));
        assertFalse(f.stuck(14_000, true, true, 0));
        assertTrue(f.stuck(15_000, true, true, 0));
        // It started playing in between: the count starts again.
        f.reset();
        assertFalse(f.stuck(20_000, true, true, 0));
        assertFalse(f.stuck(30_000, true, false, 0));
        assertFalse(f.stuck(36_000, true, false, 6000));
    }

    @Test
    public void theTimerEndsOnce() {
        SleepTimer.in(15 * 60_000L, 1000);
        assertTrue(SleepTimer.on());
        assertEquals(15, SleepTimer.minutesLeft(1000));
        assertEquals(1, SleepTimer.minutesLeft(15 * 60_000L));
        assertFalse(SleepTimer.due(15 * 60_000L));
        assertTrue(SleepTimer.due(15 * 60_000L + 1000));
        assertFalse(SleepTimer.on());
        assertFalse(SleepTimer.due(99 * 60_000L));
    }

    @Test
    public void theEndOfTheFilmStopsOnce() {
        SleepTimer.in(1000, 0);
        SleepTimer.atEnd();
        assertFalse("the minutes are dropped", SleepTimer.due(5000));
        assertTrue(SleepTimer.endReached());
        assertFalse(SleepTimer.endReached());
    }

    @Test
    public void theRefreshRateIsAMultipleOfTheFilms() {
        float[][] modes = {{1920, 1080, 59.94f}, {1920, 1080, 50}, {1920, 1080, 23.976f}, {3840, 2160, 24}, {1920, 1080, 24}};
        assertEquals(2, FrameRate.pick(23.976f, modes, 0));
        assertEquals(4, FrameRate.pick(24f, modes, 0));
        assertEquals(1, FrameRate.pick(25f, modes, 0));
        assertEquals("already fits", -1, FrameRate.pick(29.97f, modes, 0));
        assertEquals("unknown rate", -1, FrameRate.pick(-1f, modes, 0));
        assertEquals("the box offers one mode only", -1, FrameRate.pick(25f, new float[][]{{1920, 1080, 59.94f}}, 0));
    }

    @Test
    public void theBufferStaysUnderItsCap() {
        assertEquals(64 * 1024 * 1024, Players.bufferBytes(192L * 1024 * 1024));
        assertEquals(100 * 1024 * 1024, Players.bufferBytes(512L * 1024 * 1024));
        assertEquals(32 * 1024 * 1024, Players.bufferBytes(64L * 1024 * 1024));
    }
}
