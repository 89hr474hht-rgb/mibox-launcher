package com.gathin.launchos.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;

/** The rule for what may be shown and played: parental code, Réglages' switch, the owner's choice per group. */
public class AccessTest {
    private static final Access.Adult NO = Access.Adult.NO, YES = Access.Adult.YES, UNKNOWN = Access.Adult.UNKNOWN;

    @Test
    public void whileLockedNothingForAdultsShowsWhateverWasChosen() {
        for (boolean hideAdult : new boolean[]{true, false}) {
            for (Boolean choice : new Boolean[]{null, true, false}) {
                assertTrue(Access.hidden(false, YES, true, hideAdult, choice));
                assertTrue(Access.hidden(true, NO, true, hideAdult, choice));
                assertTrue("not known: closed", Access.hidden(false, UNKNOWN, true, hideAdult, choice));
            }
        }
    }

    @Test
    public void whileLockedTheRestStaysAsChosen() {
        assertFalse(Access.hidden(false, NO, true, true, null));
        assertFalse(Access.hidden(false, NO, true, true, false));
        assertTrue(Access.hidden(false, NO, true, true, true));
    }

    @Test
    public void withoutACodeTheSwitchAndTheOwnerDecide() {
        assertTrue(Access.hidden(false, YES, false, true, null));
        assertTrue(Access.hidden(true, NO, false, true, null));
        assertFalse(Access.hidden(false, YES, false, false, null));
        assertFalse("shown one by one", Access.hidden(false, YES, false, true, false));
        assertTrue("hidden one by one", Access.hidden(false, NO, false, false, true));
        assertFalse("not known, no code: as before", Access.hidden(false, UNKNOWN, false, true, null));
    }

    @Test
    public void playingNeedsTheCodeForAdultsAndForWhatIsNotKnown() {
        assertFalse(Access.needsCode(false, NO));
        assertTrue(Access.needsCode(true, NO));
        assertTrue(Access.needsCode(false, YES));
        assertTrue(Access.needsCode(false, UNKNOWN));
    }

    @Test
    public void groupsAreSafeByTheirName() {
        assertEquals(new HashSet<>(Arrays.asList("1", "4")), Groups.safe(Arrays.asList(
                new Xtream.Category("1", "FR | TNT"), new Xtream.Category("2", "XXX"), new Xtream.Category("3", "Films"),
                new Xtream.Category("3", "Films +18"), new Xtream.Category("4", "Adult Swim"))));
    }

    @Test
    public void onlyAChannelIsJudgedByItsOwnName() {
        assertTrue(Item.live("1", "Dorcel TV HD", "", 0, "5").adult);
        assertFalse(Item.live("1", "TF1", "", 0, "5").adult);
        assertFalse(Item.movie("1", "xXx (2002)", "", "mkv", "5", false).adult);
        assertTrue(Item.movie("1", "Un film", "", "mkv", "5", true).adult);
    }
}
