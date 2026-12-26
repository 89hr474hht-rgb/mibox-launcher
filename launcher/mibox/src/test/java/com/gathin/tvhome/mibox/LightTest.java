package com.gathin.tvhome.mibox;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/** The first Mi Box S: its light edition, and its one-time cleaning. */
public class LightTest {
    @Test
    public void onlyTheFirstMiBoxSIsLight() {
        assertTrue(Light.is("oneday"));
        assertFalse(Light.is("jaws"));
        assertFalse(Light.is(null));
        assertFalse(BuildConfig.FORCE_LIGHT);
        assertFalse(Light.ON);
    }

    @Test
    public void theLightEditionHasThreeStillWallpapers() {
        Scenes.Scene[] few = Scenes.offered(true);
        assertEquals(3, few.length);
        for (Scenes.Scene s : few) {
            assertTrue(s.key, Files.isRegularFile(Paths.get("src/main/res/drawable-nodpi/mibox_still_" + s.key + ".webp")));
            assertNotEquals(s.key, 0, Still.picture(s.key));
        }
        assertEquals("prisme", few[0].key);   // the original value of the setting
        assertEquals(0, Still.picture(Scenes.NONE));
        assertEquals(13, Scenes.offered(false).length);
    }

    @Test
    public void theLightSleepScreenNeverNeedsAWallpaper() {
        Option o = Vision.ambient(true);
        assertEquals("horloge", o.def);
        assertEquals("horloge", o.valid("vision"));   // chosen on the other box, then imported
        for (String v : o.values) assertTrue(v, Arrays.asList(Vision.ambient(false).values).contains(v));
    }

    @Test
    public void theCleaningIsTheListInTheRepository() throws Exception {
        List<String> file = new ArrayList<>(), app = new ArrayList<>();
        for (String l : Files.readAllLines(Paths.get("../../mibox/lists/oneday-nettoyage.txt"), StandardCharsets.UTF_8)) {
            if (!l.isEmpty() && !l.startsWith("#")) file.add(l.trim());
        }
        for (Care.Group g : Care.GROUPS) if (!g.asked) app.addAll(Arrays.asList(g.packages));
        assertEquals(file, app);
        assertEquals(app.size(), new HashSet<>(app).size());
        assertTrue(app.indexOf(Care.UPDATER) < app.indexOf(Care.PATCHWALL));
    }

    /** What the box, the remote and the family need: never in the list. */
    @Test
    public void theCleaningLeavesWhatTheBoxNeeds() {
        String[] never = {"com.mi.bluetooth", "com.android.bluetooth", "com.droidlogic", "mitv.service", "com.google.android.gms", "com.android.vending",
                "com.google.android.webview", "com.google.android.inputmethod", "com.google.android.tv.remote.service", "com.google.android.apps.mediashell",
                "com.google.android.youtube", "com.amazon", "com.mitv.tvhome.mitvplus", "com.android.systemui", "com.android.shell", "com.android.settings",
                "com.android.tv.settings", "com.android.providers", "com.google.android.tungsten.setupwraith", "com.xiaomi.android.tvsetup",
                "com.gathin", "com.google.android.packageinstaller", "com.android.packageinstaller", "com.google.android.ext"};
        for (Care.Group g : Care.GROUPS) {
            for (String p : g.packages) {
                assertTrue(p, p.matches("[a-zA-Z0-9_.]+"));
                for (String n : never) assertFalse(p, p.startsWith(n));
                assertNotEquals("com.google.android.tv", p);
                assertEquals("pm disable-user --user 0 " + p, Care.disable(p));
            }
            if (Arrays.asList(g.packages).contains("com.netflix.ninja")) assertTrue(g.asked);
        }
    }

    @Test
    public void onlyAndroidsOwnWordsCountAsDone() {
        assertTrue(Care.disabled("Package com.xm.webcontent new state: disabled-user"));
        assertFalse(Care.disabled("Package com.xm.webcontent new state: enabled"));
        assertFalse(Care.disabled("Error: java.lang.SecurityException: Shell cannot change component state"));
        assertFalse(Care.disabled(""));
    }

    @Test
    public void messagesToTheDebuggingPort() {
        byte[] m = LocalAdb.message(0x4e45504f, 1, 0, new byte[]{'a', (byte) 0xFF});
        ByteBuffer b = ByteBuffer.wrap(m).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals("OPEN", new String(m, 0, 4, StandardCharsets.US_ASCII));
        assertEquals(1, b.getInt(4));
        assertEquals(2, b.getInt(12));
        assertEquals('a' + 0xFF, b.getInt(16));
        assertEquals(~b.getInt(0), b.getInt(20));
        assertEquals(26, m.length);
    }

    /** The key as Android reads it: lengths, modulus, and the two values it computes with. */
    @Test
    public void theKeyIsWrittenAsAndroidReadsIt() {
        java.util.Random dice = new java.util.Random(3);
        BigInteger n = BigInteger.probablePrime(1024, dice).multiply(BigInteger.probablePrime(1024, dice)), word = BigInteger.ONE.shiftLeft(32);
        byte[] k = LocalAdb.encode(n, BigInteger.valueOf(65537));
        ByteBuffer b = ByteBuffer.wrap(k).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(524, k.length);
        assertEquals(64, b.getInt(0));
        BigInteger inverse = BigInteger.valueOf(b.getInt(4) & 0xFFFFFFFFL);
        assertEquals(word.subtract(BigInteger.ONE), inverse.multiply(n).mod(word));
        assertEquals(n, number(k, 8));
        assertEquals(BigInteger.valueOf(2).modPow(BigInteger.valueOf(4096), n), number(k, 264));
        assertEquals(65537, b.getInt(520));
        assertArrayEquals(k, LocalAdb.encode(n, BigInteger.valueOf(65537)));
    }

    private static BigInteger number(byte[] k, int from) {
        byte[] high = new byte[256];
        for (int i = 0; i < 256; i++) high[i] = k[from + 255 - i];
        return new BigInteger(1, high);
    }
}
