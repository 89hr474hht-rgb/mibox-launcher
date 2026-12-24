package com.gathin.launchos.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class LiveRulesTest {
    private static Item channel(String id, int num) {
        return Item.live(id, "Chaîne " + id, "", num, "1", false);
    }

    private static final Item A = channel("a", 1), B = channel("b", 2), C = channel("c", 27);

    @Test
    public void theChannelBeforeIsTheOneThatWasWatched() {
        LastChannel l = new LastChannel();
        l.playing(A, 0, false);
        assertNull(l.before());
        l.playing(B, 60_000, false);
        l.playing(C, 61_000, false);   // B was only crossed
        assertSame(A, l.before());
        l.playing(A, 62_000, true);
        assertSame("the two swap, however short it was", C, l.before());
        l.playing(C, 62_500, true);
        assertSame(A, l.before());
        l.clear();
        assertNull(l.before());
    }

    @Test
    public void theSameChannelAgainChangesNothing() {
        LastChannel l = new LastChannel();
        l.playing(A, 0, false);
        l.playing(B, 60_000, false);
        l.playing(B, 90_000, false);
        assertSame(A, l.before());
        l.playing(A, 120_000, false);
        assertSame(B, l.before());
    }

    @Test
    public void digitsMakeANumber() {
        Dial d = new Dial();
        d.add(0);
        assertEquals("", d.text());
        d.add(2);
        d.add(7);
        assertEquals(27, d.number());
        d.erase();
        assertEquals(2, d.number());
        d.add(0);
        d.add(0);
        d.add(0);
        assertTrue(d.full());
        assertEquals(2000, d.number());
        d.add(5);
        assertEquals("a fifth digit starts again", 5, d.number());
        d.erase();
        d.erase();
        assertEquals(0, d.number());
    }

    @Test
    public void aNumberFindsItsChannel() {
        List<Item> l = Arrays.asList(A, B, C);
        assertSame(C, Dial.find(l, i -> i.num, 27));
        assertNull(Dial.find(l, i -> i.num, 3));
        assertNull(Dial.find(l, i -> 0, 0));
    }

    @Test
    public void onlyWhatTheProviderKeepsStartsAgain() {
        Item kept = Item.listed(Item.Kind.LIVE, "k", "K", "", "", 1, "", "1", 0, 0f, "", "", 0, false, 2);
        Epg.Programme p = new Epg.Programme("Film", "", 1_000_000, 1_006_000);
        assertTrue(Replay.possible(kept, p, 1_000_600));
        assertFalse("not started", Replay.possible(kept, p, 999_000));
        assertFalse("too old", Replay.possible(kept, p, 1_000_000 + 3 * 86_400));
        assertFalse("nothing kept", Replay.possible(A, p, 1_000_600));
        assertFalse(Replay.possible(kept, null, 1_000_600));
    }

    @Test
    public void theRecordingIsAskedByTheMinute() {
        Replay r = new Replay(new Epg.Programme("Film", "", 1_000_000, 1_006_000));
        assertEquals(0, r.startMinute());
        assertEquals(101, r.minutes());
        assertTrue(r.moveTo(12 * 60_000 + 40_000, 1_003_000));
        assertEquals(12, r.startMinute());
        assertEquals(12 * 60_000 + 5000, r.at(5000));
        assertEquals(89, r.minutes());
        assertTrue(r.moveTo(-60_000, 1_003_000));
        assertEquals(0, r.startMinute());
        assertFalse("caught up with the present", r.moveTo(2950_000, 1_003_000));
    }

    @Test
    public void theRecordingStartsAtThePanelsOwnTime() {
        assertEquals("2026-11-06:20-05", Xtream.replayStart("2026-11-06 20:00:00", 0, 5));
        assertEquals("2026-11-07:00-10", Xtream.replayStart("2026-11-06 23:50:00", 0, 20));
        // A change of hour in the box's zone does not move it.
        assertEquals("2026-03-29:03-30", Xtream.replayStart("2026-03-29 02:30:00", 0, 60));
        assertEquals("without it, the box's time", 16, Xtream.replayStart("", 1_000_000, 0).length());
    }

    @Test
    public void theRecordingsAddress() {
        Xtream x = new Xtream(new Account("http://exemple.test:80", "u s", "p/w"));
        assertEquals("http://exemple.test:80/timeshift/u%20s/p%2Fw/90/2026-11-06:20-05/a.ts",
                x.replayUrl(A, "2026-11-06:20-05", 90, false));
        assertTrue(x.replayUrl(A, "2026-11-06:20-05", 0, true).contains("/1/2026-11-06:20-05/a.m3u8"));
    }

    @Test
    public void aCorrectionMovesTheTimesNotTheRecording() {
        Epg.Programme p = Epg.shift(Arrays.asList(new Epg.Programme("F", "", 100, 200, "2026-11-06 20:00:00")), 3600).get(0);
        assertEquals(3700, p.start);
        assertEquals("2026-11-06 20:00:00", p.panelStart);
        Epg.shiftChannels(java.util.Collections.singletonMap("a", 30));
        assertEquals(1800, Epg.shiftSeconds("a"));
        assertEquals(0, Epg.shiftSeconds("b"));
        Epg.shiftChannels(new java.util.HashMap<>());
    }
}
