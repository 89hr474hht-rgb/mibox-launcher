package com.gathin.launchos.tv;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** When a refresh's answer replaces the lists on screen, and when they are kept. */
public class LibraryTest {
    @Test
    public void aCompleteAnswerReplaces() {
        assertFalse(Library.keepOld(-1, -1, 10, 500));
        assertFalse(Library.keepOld(10, 500, 12, 480));
        assertFalse("shorter is still an answer", Library.keepOld(10, 500, 1, 1));
    }

    @Test
    public void anEmptyOrCutAnswerIsDropped() {
        assertTrue("no category any more", Library.keepOld(10, 500, 0, 500));
        assertTrue("no item any more", Library.keepOld(10, 500, 10, 0));
        assertTrue("the whole list was refused", Library.keepOld(10, 500, 10, -1));
    }

    @Test
    public void withoutAWholeListBeforeNothingIsLost() {
        assertFalse("first read, one category at a time", Library.keepOld(-1, -1, 10, -1));
        assertFalse("still one category at a time", Library.keepOld(10, -1, 10, -1));
        assertFalse("an empty section", Library.keepOld(-1, -1, 0, 0));
        assertFalse("still empty", Library.keepOld(0, 0, 0, 0));
    }
}
