package com.gathin.launchos.tv;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class VisionRulesTest {
    private static CatalogueDb.Hit hit(String category, String groupName, boolean adult) {
        return new CatalogueDb.Hit(Xtream.Section.MOVIES, "1", "Film", "", category, groupName, "", 2020, 0, adult);
    }

    private static boolean shown(CatalogueDb.Hit h, boolean code, boolean hideAdult, Boolean choice) {
        return VisionProvider.shows(h.adult, VisionProvider.group(h), code, hideAdult, choice);
    }

    @Test
    public void whatTheCodeGuardsNeverReachesTheHomeScreen() {
        assertTrue(shown(hit("1", "FR | Cinéma", false), true, true, null));
        assertFalse(shown(hit("1", "XXX Adultes", false), true, true, null));
        assertFalse("shown by hand in the app, still guarded", shown(hit("1", "XXX Adultes", false), true, true, false));
        assertFalse("marked by the panel", shown(hit("1", "FR | Cinéma", true), true, true, null));
        assertFalse("a group that is not known", shown(hit("1", null, false), true, true, null));
        assertTrue("in no group at all", shown(hit("", null, false), true, true, null));
    }

    @Test
    public void withoutACodeTheChoicesOfTheAppApply() {
        assertFalse(shown(hit("1", "XXX Adultes", false), false, true, null));
        assertTrue(shown(hit("1", "XXX Adultes", false), false, true, false));
        assertFalse("a group hidden by hand", shown(hit("1", "FR | Cinéma", false), false, false, true));
        assertTrue(shown(hit("1", "FR | Cinéma", false), false, false, null));
    }

    @Test
    public void theLatestFirstAndOneEpisodePerSeries() throws Exception {
        JSONObject o = new JSONObject()
                .put("m:1", new JSONObject().put("pos", 100).put("at", 10).put("name", "Film"))
                .put("e:7", new JSONObject().put("pos", 100).put("at", 30).put("name", "Épisode 7").put("series", "s"))
                .put("e:6", new JSONObject().put("pos", 100).put("at", 20).put("name", "Épisode 6").put("series", "s"))
                .put("e:9", new JSONObject().put("pos", 100).put("at", 40).put("name", "Sans série"));
        List<String> ids = new ArrayList<>();
        for (History.Entry e : VisionProvider.latest(o)) ids.add(e.id);
        assertEquals(Arrays.asList("7", "1"), ids);
    }

    @Test
    public void everyKindHasItsShareOfTheResults() {
        List<Integer> many = Collections.nCopies(30, 1), few = Collections.nCopies(2, 2), some = Collections.nCopies(9, 3);
        List<Integer> out = VisionProvider.shared(Arrays.asList(many, few, some), 20);
        assertEquals(20, out.size());
        assertEquals(2, Collections.frequency(out, 2));
        assertEquals(9, Collections.frequency(out, 3));
        assertEquals(9, Collections.frequency(out, 1));
        assertEquals("kept together", 0, out.indexOf(1));
        assertTrue(VisionProvider.shared(Arrays.asList(new ArrayList<Integer>(), new ArrayList<Integer>()), 20).isEmpty());
    }

    @Test
    public void theColumnsAreTheContractWithTheHomeScreen() {
        assertArrayEquals(new String[]{"id", "kind", "title", "subtitle", "position", "duration", "art"},
                VisionProvider.RESUME_COLUMNS);
        assertArrayEquals(new String[]{"id", "kind", "title", "subtitle"}, VisionProvider.SEARCH_COLUMNS);
        assertEquals(20, VisionProvider.MAX_RESULTS);
        assertEquals("com.gathin.launchos.tv.OPEN", OpenActivity.ACTION);
    }

    @Test
    public void aReminderRemembersWhatItNeeds() throws Exception {
        Item c = Item.live("12", "TF1 HD", "http://exemple.test/logo.png", 1, "3", false);
        Reminders.Reminder r = new Reminders.Reminder(c, "Le film du soir", 1_000_000, 1_006_000);
        assertEquals(1_000_000 - 120, r.ringsAt());
        String kept = r.json().toString();
        assertFalse("no address", kept.contains("http"));
        Reminders.Reminder back = Reminders.Reminder.of(kept);
        assertNotNull(back);
        assertEquals("12", back.channel.id);
        assertEquals("3", back.channel.categoryId);
        assertEquals("Le film du soir", back.title);
        assertEquals(r.id(), back.id());
        assertNull(Reminders.Reminder.of(""));
        assertNull(Reminders.Reminder.of("{}"));
    }

    @Test
    public void aReminderOnlyForWhatIsToCome() {
        assertTrue(Reminders.worth(1000, 900));
        assertFalse(Reminders.worth(1000, 1000));
        Reminders.Reminder r = new Reminders.Reminder(Item.live("1", "A", "", 0, "", false), "F", 1000, 1300);
        assertFalse(Reminders.late(r, 1200));
        assertTrue("over", Reminders.late(r, 1301));
        Reminders.Reminder longer = new Reminders.Reminder(Item.live("1", "A", "", 0, "", false), "F", 1000, 9000);
        assertTrue("ten minutes in", Reminders.late(longer, 1601));
    }
}
