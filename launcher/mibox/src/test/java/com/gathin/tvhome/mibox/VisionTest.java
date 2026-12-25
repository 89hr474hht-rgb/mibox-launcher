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
        assertEquals(13, VisionSettingsActivity.FAMILIES.length);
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
}
