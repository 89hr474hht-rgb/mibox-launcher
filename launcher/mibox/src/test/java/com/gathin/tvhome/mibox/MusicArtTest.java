package com.gathin.tvhome.mibox;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

/** The pictures drawn for music that has none, and the light behind the pages. */
public class MusicArtTest {
    @Test
    public void initialsOfTheFirstTwoWords() {
        assertEquals("NB", MusicArt.initials("Nuits Bleues, live"));
        assertEquals("S", MusicArt.initials("sonate"));
        assertEquals("2V", MusicArt.initials("(2) - volume"));
        assertEquals("م", MusicArt.initials("مرحبا").substring(0, 1));
        assertEquals("", MusicArt.initials(" - "));
    }

    @Test
    public void anEvenPictureStaysEven() {
        int[] px = new int[64 * 36];
        Arrays.fill(px, 0xFF204060);
        int[] want = px.clone();
        MusicArt.blur(px, 64, 36, 7);
        assertArrayEquals(want, px);
    }

    @Test
    public void aSpotSpreadsAndKeepsItsPlace() {
        int[] px = new int[9 * 9];
        Arrays.fill(px, 0xFF000000);
        px[4 * 9 + 4] = 0xFFFFFFFF;
        MusicArt.blur(px, 9, 9, 1);
        int middle = px[4 * 9 + 4] & 0xFF, beside = px[4 * 9 + 5] & 0xFF, far = px[4 * 9 + 7] & 0xFF;
        assertTrue(middle > 0 && middle == beside);
        assertEquals(0, far);
    }
}
