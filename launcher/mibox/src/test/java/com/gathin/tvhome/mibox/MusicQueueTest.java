package com.gathin.tvhome.mibox;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

/** The order tracks are played in. */
public class MusicQueueTest {
    private static MusicQueue<String> queue(int start, String... tracks) {
        MusicQueue<String> q = new MusicQueue<>(new Random(7));
        q.set(Arrays.asList(tracks), start);
        return q;
    }

    @Test
    public void playsToTheEndAndStops() {
        MusicQueue<String> q = queue(1, "a", "b", "c");
        assertEquals("b", q.now());
        assertTrue(q.over());
        assertEquals("c", q.now());
        assertFalse(q.hasNext());
        assertFalse(q.over());
        assertEquals("c", q.now());
    }

    @Test
    public void anEmptyQueueAnswersNothing() {
        MusicQueue<String> q = queue(0);
        assertNull(q.now());
        assertFalse(q.step(1));
        assertFalse(q.over());
        q.next("a");
        q.shuffle(true);
        assertTrue(q.coming().isEmpty());
    }

    @Test
    public void repeats() {
        MusicQueue<String> q = queue(2, "a", "b", "c");
        q.repeat(MusicQueue.ALL);
        assertTrue(q.over());
        assertEquals("a", q.now());
        assertTrue(q.step(-1));
        assertEquals("c", q.now());
        q.repeat(MusicQueue.ONE);
        assertTrue(q.over());
        assertEquals("c", q.now());
        assertFalse("the remote still leaves a repeated track, but not past the end", q.step(1));
        assertTrue(q.step(-1));
        assertEquals("b", q.now());
    }

    @Test
    public void shuffleKeepsTheTrackPlayingAndForgetsNone() {
        List<String> all = new ArrayList<>();
        for (int i = 0; i < 40; i++) all.add("t" + i);
        MusicQueue<String> q = new MusicQueue<>(new Random(3));
        q.set(all, 12);
        q.shuffle(true);
        assertEquals("t12", q.now());
        List<String> heard = new ArrayList<>(Collections.singletonList(q.now()));
        while (q.over()) heard.add(q.now());
        assertEquals(40, heard.size());
        assertEquals(new HashSet<>(all), new HashSet<>(heard));
        assertFalse(all.equals(heard));
        String now = q.now();
        q.shuffle(false);
        assertEquals(now, q.now());
        assertEquals(all.subList(all.indexOf(now) + 1, 40), q.coming());
    }

    @Test
    public void nextAndLastMoveATrackRatherThanDoubleIt() {
        MusicQueue<String> q = queue(1, "a", "b", "c", "d");
        q.next("d");
        assertEquals(Arrays.asList("d", "c"), q.coming());
        q.next("a");
        assertEquals("b", q.now());
        assertEquals(Arrays.asList("a", "d", "c"), q.coming());
        q.last("d");
        assertEquals(Arrays.asList("a", "c", "d"), q.coming());
        q.last("e");
        assertEquals(Arrays.asList("a", "c", "d", "e"), q.coming());
        q.next("b");
        assertEquals("b", q.now());
        assertEquals(5, q.size());
    }

    @Test
    public void aTrackAddedWhileShuffledStaysAfterwards() {
        MusicQueue<String> q = queue(0, "a", "b", "c");
        q.shuffle(true);
        q.next("x");
        assertEquals("x", q.coming().get(0));
        q.shuffle(false);
        assertEquals(Arrays.asList("x", "b", "c"), q.coming());
    }

    @Test
    public void aFolderReadAgain() {
        MusicQueue<String> q = queue(1, "a", "b", "c");
        q.refresh(Arrays.asList("0", "a", "b", "d"));
        assertEquals("b", q.now());
        assertEquals(Collections.singletonList("d"), q.coming());
        q.shuffle(true);
        q.refresh(Arrays.asList("a", "b", "z"));
        assertEquals("b", q.now());
        assertEquals(new HashSet<>(Arrays.asList("a", "z")), new HashSet<>(q.coming()));
        q.refresh(Arrays.asList("a", "z"));
        assertEquals("a drive read half way does not stop the music", "b", q.now());
    }
}
