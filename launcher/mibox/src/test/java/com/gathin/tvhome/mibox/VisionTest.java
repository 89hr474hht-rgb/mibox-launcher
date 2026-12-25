package com.gathin.tvhome.mibox;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** LaunchOS Vision's plain parts: settings, wallpapers, tabs, safety net, backup, fade. */
public class VisionTest {
    private static HomeApps.App app(String pkg, String name, int category) {
        return new HomeApps.App(pkg + "/.Main", pkg, name, category);
    }

    private static final List<HomeApps.App> ALL = Arrays.asList(app("com.spotify.tv.android", "Spotify", -1), app("com.netflix.ninja", "Netflix", -1),
            app("org.example.game", "Jeu", 0), app("com.example.radio", "Une radio", 1), app("com.example.films", "Films", 2));

    // ---- settings ----

    @Test
    public void anUpdatedAppHasAnotherPicture() {
        HomeApps.App before = new HomeApps.App("a/.Main", "a", "A", -1, "/data/app/one/base.apk");
        HomeApps.App after = new HomeApps.App("a/.Main", "a", "A", -1, "/data/app/two/base.apk");
        assertEquals(before.id, after.id);
        assertFalse(before.picture.equals(after.picture));
    }

    @Test
    public void everySettingHasItsOwnKeyAndAValidOriginalValue() {
        Set<String> keys = new HashSet<>();
        for (Option o : Vision.all()) {
            assertTrue(o.key, keys.add(o.key));
            assertTrue(o.key, o.indexOf(o.def) >= 0);
            assertEquals(o.key, o.values.length, new HashSet<>(Arrays.asList(o.values)).size());
            for (String n : o.names) assertFalse(o.key, n.isEmpty());
        }
    }

    @Test
    public void aDamagedSettingFallsBackToTheOriginalValue() {
        assertEquals(Vision.BAR_STYLE.def, Vision.BAR_STYLE.valid("gone"));
        assertEquals(Vision.BAR_STYLE.def, Vision.BAR_STYLE.valid(null));
        assertEquals("filet", Vision.BAR_STYLE.valid("filet"));
        assertEquals("Filet", Vision.BAR_STYLE.nameOf("filet"));
        // A style of an earlier version is not one any more.
        assertEquals("epure", Vision.BAR_STYLE.valid("lentille"));
    }

    @Test
    public void everyFamilyIsSearchable() {
        for (int f = 0; f < VisionSettingsActivity.FAMILIES.length; f++) assertNotNull(VisionSearchActivity.options(f));
        assertEquals(10, VisionSettingsActivity.FAMILIES.length);
    }

    /** Android 11's bar stands from 20 to 60 dp off the right edge and is 267 dp high: none of it may show. */
    @Test
    public void theBarCoversAndroidsWhateverItsStyleAndSize() {
        for (String style : new String[]{"epure", "colonne", "filet", "chiffre"}) {
            for (float size : new float[]{0.85f, 1f, 1.22f}) {
                float middle = BarView.Look.coverEdge(style, size) * size, half = BarView.Look.coverWidth(style, size) * size / 2;
                assertTrue(style + size, middle - half < 20 && middle + half > 60);
                assertTrue(style + size, middle - half > 5);   // and it stays on the screen
                float high = BarView.Look.coverHeight(size) * size;
                assertTrue(style + size, high > 270 && high < 440);
            }
        }
    }

    @Test
    public void androidsInterfaceIsWatchedOnlyToCoverItsBar() {
        assertEquals(0, RemoteKeysService.watchedApps(new String[0], false).length);
        assertEquals("com.android.systemui", RemoteKeysService.watchedApps(new String[]{"a"}, true)[1]);
        assertEquals(1, RemoteKeysService.watchedApps(new String[]{"a"}, false).length);
    }

    @Test
    public void theBarAnswersAKeyThatMovesNothing() {
        assertTrue(VolumeBar.atEnd(15, 15, true));
        assertTrue(VolumeBar.atEnd(0, 15, false));
        assertFalse(VolumeBar.atEnd(15, 15, false));
        assertFalse(VolumeBar.atEnd(14, 15, true));
    }

    @Test
    public void nightCrossesMidnight() {
        assertTrue(Vision.night(23, 22, 7));
        assertTrue(Vision.night(3, 22, 7));
        assertFalse(Vision.night(7, 22, 7));
        assertFalse(Vision.night(21, 22, 7));
        assertTrue(Vision.night(2, 1, 5));
    }

    // ---- wallpapers ----

    @Test
    public void everySceneIsInTheShaderFile() throws Exception {
        String[] source = new String(Files.readAllBytes(Paths.get("src/main/res/raw/vision_scenes.glsl")), StandardCharsets.UTF_8).split("(?m)^#");
        for (Scenes.Scene s : Scenes.ALL) {
            String body = SceneView.block(source, s.key);
            assertNotNull(s.key, body);
            assertTrue(s.key, body.contains("vec3 scene(vec2 u,vec2 p)"));
            assertEquals(4, s.colors.length);
        }
        assertNotNull(SceneView.block(source, "noir"));
        assertNull(SceneView.block(source, "absent"));
        assertTrue(source[source.length - 1].contains("void main()"));
    }

    @Test
    public void everyPaletteAndEffectOfTheSettingsExists() {
        Scenes.Scene s = Scenes.ALL[0];
        for (String p : Vision.PALETTE.values) assertEquals(p, 4, Scenes.colors(s, p, 0xE50914, 14).length);
        for (int i = 0; i < Vision.EFFECT.values.length; i++) assertEquals(Vision.EFFECT.values[i], i, Scenes.effect(Vision.EFFECT.values[i]));
        assertArrayEquals(s.colors, Scenes.colors(s, Scenes.PALETTE_APP, 0, 14));
        assertNotEquals(Scenes.colors(s, Scenes.PALETTE_HOUR, 0, 9)[1], Scenes.colors(s, Scenes.PALETTE_HOUR, 0, 20)[1]);
    }

    @Test
    public void themesTurnEachDayOrHour() {
        assertEquals("soie", Scenes.turn("soie", "fixe", 20_000, 5));
        assertNotEquals(Scenes.turn("soie", "jour", 20_000, 5), Scenes.turn("soie", "jour", 20_001, 5));
        assertEquals(Scenes.turn("soie", "jour", 20_000, 5), Scenes.turn("soie", "jour", 20_000, 9));
        assertNotEquals(Scenes.turn("soie", "heure", 20_000, 5), Scenes.turn("soie", "heure", 20_000, 6));
        assertEquals(Scenes.NONE, Scenes.turn(Scenes.NONE, "heure", 20_000, 5));
    }

    // ---- home ----

    @Test
    public void tabsSortAppsByKind() {
        assertEquals("Netflix", HomeApps.tab("video", ALL, Collections.emptyList(), Collections.emptyList()).get(0).name);
        assertEquals(2, HomeApps.tab("video", ALL, Collections.emptyList(), Collections.emptyList()).size());
        assertEquals(2, HomeApps.tab("musique", ALL, Collections.emptyList(), Collections.emptyList()).size());
        assertEquals(5, HomeApps.tab("toutes", ALL, Collections.emptyList(), Collections.emptyList()).size());
    }

    @Test
    public void favoritesKeepTheirOrderAndForgetWhatIsGone() {
        List<HomeApps.App> f = HomeApps.tab("favoris", ALL, Arrays.asList("org.example.game/.Main", "gone/.Main", "com.netflix.ninja/.Main"), Collections.emptyList());
        assertEquals(2, f.size());
        assertEquals("Jeu", f.get(0).name);
    }

    @Test
    public void firstFavoritesFollowTheClassicOrder() {
        List<String> order = HomeApps.classicOrder(Arrays.asList("tvhome-order 1", "dock com.netflix.ninja,com.a.b", "org.example.game/.Main", "com.netflix.ninja/.Main"));
        assertEquals(2, order.size());
        List<String> f = HomeApps.firstFavorites(order, ALL);
        assertEquals("org.example.game/.Main", f.get(0));
        assertEquals("com.netflix.ninja/.Main", f.get(1));
        assertEquals(5, f.size());
    }

    @Test
    public void recentsAndMoves() {
        List<String> r = Collections.emptyList();
        for (int i = 0; i < 20; i++) r = HomeApps.opened(r, "a" + i % 15);
        assertEquals("a4", r.get(0));
        assertEquals(HomeApps.RECENT_MAX, r.size());
        assertEquals(Arrays.asList("b", "a", "c"), HomeApps.moved(Arrays.asList("a", "b", "c"), "a", 1));
        assertEquals(Arrays.asList("a", "b", "c"), HomeApps.moved(Arrays.asList("a", "b", "c"), "c", 5));
        assertEquals(Arrays.asList("a", "b"), HomeApps.split(HomeApps.join(Arrays.asList("a", "b"))));
    }

    @Test
    public void toneIgnoresGrey() {
        assertEquals(0, HomeApps.tone(new int[]{0xFF808080, 0xFFFFFFFF, 0xFF000000}));
        int t = HomeApps.tone(new int[]{0xFFE50914, 0xFFFFFFFF, 0xFF000000, 0xFFE50914});
        assertTrue((t >> 16) > 200 && (t & 0xFF) < 40);
    }

    // ---- safety, backup, fade ----

    @Test
    public void onlyCrashesOfTheLastMinutesCount() {
        long now = 10_000_000;
        assertEquals(2, SafetyNet.recent((now - 1000) + " " + (now - SafetyNet.WINDOW_MS + 1) + " " + (now - SafetyNet.WINDOW_MS) + " x " + (now + 5000) + " ", now).size());
        assertEquals(0, SafetyNet.recent("", now).size());
    }

    @Test
    public void migrationCarriesWhatItCan() {
        assertEquals("aucune", Backup.carried(false, "DATE").get(Vision.MOTION.key));
        assertTrue(Backup.carried(true, "DATE").isEmpty());
        assertTrue(Backup.carried(null, "CLOCK").isEmpty());
        assertEquals("noir", Backup.carried(3, "BLACK").get(Vision.AMBIENT.key));
    }

    @Test
    public void importShowsItsDifferencesAndRefusesOtherFiles() throws Exception {
        JSONObject now = new JSONObject().put("format", 1).put("vision", new JSONObject().put("bar_style", "epure").put("scene", "prisme"));
        JSONObject file = Backup.parse("{\"format\":1,\"vision\":{\"bar_style\":\"filet\",\"scene\":\"prisme\",\"inconnu\":\"x\"}}");
        assertNotNull(file);
        assertEquals(Collections.singletonList("Style : Épure, puis Filet"), Backup.differences(now, file));
        assertNull(Backup.parse("{\"format\":9,\"vision\":{}}"));
        assertNull(Backup.parse("{\"autre\":1}"));
        assertNull(Backup.parse("pas du json"));
        assertEquals(0, Backup.differences(now, Backup.parse("{\"format\":1,\"vision\":{\"bar_style\":\"casse\"}}")).size());
    }

    @Test
    public void readyMadeSetsHoldValidValues() {
        for (String s : new String[]{"quotidien", "cinema", "nuit"}) {
            for (Map.Entry<Option, String> e : Backup.set(s).entrySet()) assertTrue(s + e.getKey().key, e.getKey().indexOf(e.getValue()) >= 0);
        }
    }

    @Test
    public void theFadeGoesDownAndNeverUp() {
        int last = 12;
        for (long left = 30_000; left >= 0; left -= 1000) {
            int v = SleepWarningActivity.faded(12, left);
            assertTrue(v <= last);
            last = v;
        }
        assertEquals(12, SleepWarningActivity.faded(12, 30_000));
        assertEquals(0, last);
    }

    @Test
    public void searchIgnoresAccentsAndOrder() {
        assertTrue(VisionSearchActivity.matches("Démarrage", "demar"));
        assertTrue(VisionSearchActivity.matches("Style de la barre", "barre style"));
        assertFalse(VisionSearchActivity.matches("Veille", "volume"));
    }

    @Test
    public void timeLeftReadsWell() {
        assertEquals("Reste 1 min", TvLink.left(0, 20_000));
        assertEquals("Reste 42 min", TvLink.left(0, 42 * 60_000));
        assertEquals("Reste 1 h 05", TvLink.left(0, 65 * 60_000));
    }

    @Test
    public void choicesGoRound() {
        assertEquals(10, VisionSettingsActivity.next(new int[]{5, 10, 15}, 5));
        assertEquals(5, VisionSettingsActivity.next(new int[]{5, 10, 15}, 15));
        assertEquals(5, VisionSettingsActivity.next(new int[]{5, 10, 15}, -1));
    }

    @Test
    public void onlyWhatTheFamilyInstalledCanBeUninstalled() {
        assertTrue(HomeApps.removable("org.example.game", false));
        assertFalse(HomeApps.removable("org.example.game", true));
        assertFalse(HomeApps.removable("com.sfr.androidtv.launcher", false));
        assertFalse(HomeApps.removable("com.gathin.launchos.tv", false));
    }

    @Test
    public void aHeavyWallpaperIsDrawnSmaller() {
        int pixels = 640 * 360;
        assertEquals(1f, SceneView.share(20, pixels, 20), 0);       // 4.6 ms of the 12.5 allowed
        assertEquals(0.52f, SceneView.share(200, pixels, 20), 0.01); // 46 ms: a quarter of the pixels
        assertEquals(0.45f, SceneView.share(5000, pixels, 20), 0);
    }

    @Test
    public void theMonitorReadsTheProcessorFromItsSleep() {
        assertEquals(25f, Vitals.busy(750_000, 1_000_000), 0.01);
        assertEquals(0f, Vitals.busy(1_002_000, 1_000_000), 0);     // the two clocks are not read at the same instant
        assertTrue(Float.isNaN(Vitals.busy(10, 0)));
        assertEquals(100_000f, Vitals.ceiling(3_000, 100_000), 0);
        assertEquals(500_000f, Vitals.ceiling(240_000, 100_000), 1);
        assertEquals(1_000_000f, Vitals.ceiling(700_000, 100_000), 1);
        assertEquals("1,5 Mo/s", Vitals.rate(1_500_000));
        assertEquals("…", Vitals.rate(Float.NaN));
        Vitals.Track t = new Vitals.Track();
        t.add(4);
        t.add(9);
        assertEquals(9f, t.last(), 0);
        assertEquals(9f, t.max(), 0);
        assertTrue(Float.isNaN(t.v[0]));
    }

    @Test
    public void everyIconGestureStartsAndEndsAtRest() {
        float[] pose = new float[4];
        for (com.gathin.launchos.design.IconMotion m : com.gathin.launchos.design.IconMotion.values()) {
            for (float t : new float[]{0f, 1f}) {
                m.pose(t, pose);
                assertEquals(m + " across", 0f, pose[0], 0.001f);
                assertEquals(m + " down", 0f, pose[1], 0.001f);
                assertEquals(m + " scale", 1f, pose[2], 0.001f);
                assertEquals(m + " angle", 0f, pose[3] % 360, 0.01f);
            }
            for (float t = 0; t <= 1; t += 0.05f) {
                m.pose(t, pose);
                assertTrue(m + " stays near its place", Math.abs(pose[0]) < 0.3f && Math.abs(pose[1]) < 0.3f && pose[2] > 0.7f && pose[2] < 1.3f);
            }
        }
    }

    @Test
    public void anIconGetsTheGestureOfWhatItShows() {
        assertEquals(com.gathin.launchos.design.IconMotion.TURN, com.gathin.launchos.design.IconMotion.of("mibox_sym_settings"));
        assertEquals(com.gathin.launchos.design.IconMotion.SWING, com.gathin.launchos.design.IconMotion.of("mibox_ic_bedtime"));
        assertEquals(com.gathin.launchos.design.IconMotion.PULSE, com.gathin.launchos.design.IconMotion.of("mibox_sym_wifi"));
        assertEquals(com.gathin.launchos.design.IconMotion.POP, com.gathin.launchos.design.IconMotion.of("anything"));
        assertEquals(com.gathin.launchos.design.IconMotion.SPIN, com.gathin.launchos.design.IconMotion.of("ic_restart"));
        assertEquals(com.gathin.launchos.design.IconMotion.NUDGE, com.gathin.launchos.design.IconMotion.of("mibox_ic_tune"));
        assertEquals(com.gathin.launchos.design.IconMotion.DROP, com.gathin.launchos.design.IconMotion.of("mibox_tile_box"));
    }

    @Test
    public void theRowsSpringArrivesWithoutPassingItsGoal() {
        float at = 0, speed = 0;
        for (int i = 0; i < 40; i++) {
            float[] p = Strip.spring(at, speed, 1, 15, 1 / 60f);
            assertTrue("forward and never past", p[0] >= at && p[0] <= 1);
            at = p[0];
            speed = p[1];
        }
        assertEquals(1, at, 0.002f);
        // The same place, however many pictures it took.
        float[] once = Strip.spring(0, 0, 1, 15, 0.1f), half = Strip.spring(0, 0, 1, 15, 0.05f), twice = Strip.spring(half[0], half[1], 1, 15, 0.05f);
        assertEquals(once[0], twice[0], 0.0001f);
    }
}
