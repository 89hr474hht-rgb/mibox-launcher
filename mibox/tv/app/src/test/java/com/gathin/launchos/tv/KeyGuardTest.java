package com.gathin.launchos.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.KeyEvent;

import org.junit.Test;

/** Which presses a screen may act on. */
public class KeyGuardTest {
    private static final int OK = KeyEvent.KEYCODE_DPAD_CENTER, LEFT = KeyEvent.KEYCODE_DPAD_LEFT, BACK = KeyEvent.KEYCODE_BACK;
    private final KeyGuard g = new KeyGuard();

    private boolean press(int key, long at) {
        return !g.drop(true, key, 0, at, at);
    }

    private boolean hold(int key, long at, long now) {
        return !g.drop(true, key, 1, at, now);
    }

    private boolean release(int key, long at) {
        return !g.drop(false, key, 0, at, at);
    }

    @Test
    public void aKeyBegunElsewhereDoesNothingHere() {
        assertFalse(release(OK, 10));
        assertFalse(hold(OK, 20, 20));
        assertTrue(press(OK, 30));
        assertTrue(release(OK, 40));
        assertFalse(release(OK, 50));
    }

    @Test
    public void whatWasHeldBeforeTheScreenCameBackIsOver() {
        assertTrue(press(OK, 0));
        g.back();
        assertFalse(hold(OK, 60, 60));
        assertFalse(release(OK, 80));
    }

    @Test
    public void aRepeatThatWaitedBehindASlowFrameIsDropped() {
        assertTrue(press(LEFT, 0));
        assertTrue(hold(LEFT, 400, 420));
        assertFalse(hold(LEFT, 450, 450 + KeyGuard.STALE_MS + 1));
        // A press is never dropped for being late: somebody meant it.
        assertTrue(!g.drop(true, OK, 0, 500, 5000));
    }

    @Test
    public void backActsOncePerPress() {
        assertTrue(press(BACK, 0));
        assertFalse(hold(BACK, 400, 400));
        assertTrue(release(BACK, 500));
    }

    @Test
    public void theRailNeedsAPressOfItsOwn() {
        press(LEFT, 0);
        assertTrue(g.deliberate());
        press(LEFT, 200);
        assertFalse(g.deliberate());
        hold(LEFT, 600, 600);
        assertFalse(g.deliberate());
        press(LEFT, 200 + KeyGuard.EDGE_MS);
        assertTrue(g.deliberate());
        // Another arrow just before says nothing about this one.
        press(OK, 5000);
        press(LEFT, 5050);
        assertTrue(g.deliberate());
    }

    @Test
    public void onePressOpensOneScreen() {
        assertTrue(g.open(100));
        assertFalse(g.open(300));
        assertTrue(g.open(100 + KeyGuard.TWICE_MS));
        g.back();
        assertTrue(g.open(1100));
        g.openFailed();
        assertTrue(g.open(1101));
    }

    @Test
    public void thePressThatEndedTheOpeningIsUsedUp() {
        assertTrue(press(OK, 0));
        g.forget(OK);
        assertFalse(hold(OK, 400, 400));
        assertFalse(release(OK, 500));
    }

    @Test
    public void otherKeysAreNeverHeldBack() {
        assertTrue(release(KeyEvent.KEYCODE_VOLUME_UP, 0));
        assertTrue(hold(KeyEvent.KEYCODE_MEDIA_PAUSE, 0, 9000));
        assertTrue(release(KeyEvent.KEYCODE_A, 0));
    }

    @Test
    public void pressesAreCountedAndArrowsWaitForTheChannel() {
        press(LEFT, 0);
        hold(LEFT, 10, 10);
        press(OK, 20);
        assertEquals(2, g.presses());
        assertFalse(KeyGuard.settled(1200, 1000));
        assertTrue(KeyGuard.settled(1000 + KeyGuard.SETTLE_MS, 1000));
    }
}
