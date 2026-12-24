package com.gathin.launchos.tv;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class HomeRulesTest {
    private static Item film(String id, long added) {
        return Item.listed(Item.Kind.MOVIE, id, "Film " + id, "", "mkv", 0, "", "1", added, 0, "", "", 0, false);
    }

    private static Item series(String id, long added) {
        return Item.series(id, "Série " + id, "", added, "2", false);
    }

    private static String ids(List<Item> l) {
        StringBuilder b = new StringBuilder();
        for (Item i : l) b.append(i.kind == Item.Kind.MOVIE ? "f" : "s").append(i.id).append(' ');
        return b.toString().trim();
    }

    @Test
    public void noveltiesMixFilmsAndSeriesByDate() {
        List<Item> f = Arrays.asList(film("1", 50), film("2", 30)), s = Arrays.asList(series("1", 40), series("2", 10));
        assertEquals("f1 s1 f2 s2", ids(HomePage.newest(f, s, 30)));
        assertEquals("f1 s1", ids(HomePage.newest(f, s, 2)));
        assertEquals("s1 s2", ids(HomePage.newest(new ArrayList<>(), s, 30)));
    }

    @Test
    public void withoutDatesOneOfEachInTurn() {
        List<Item> f = Arrays.asList(film("1", 0), film("2", 0), film("3", 0)), s = Arrays.asList(series("1", 0));
        assertEquals("f1 s1 f2 f3", ids(HomePage.newest(f, s, 30)));
    }

    @Test
    public void aFavouriteIsKeptWithItsGroupSoItCanBeJudged() {
        Item f = Item.movie("12", "FR - Un film", "http://exemple.test/a.jpg", "mkv", "7", true);
        JSONObject o = Saved.json(f, "", 5);
        Item back = Saved.item("m:12", o);
        assertEquals("12", back.id);
        assertEquals("7", back.categoryId);
        assertTrue(back.adult);
        assertEquals("", back.image);
        assertEquals(Item.Kind.SERIES, Saved.item("s:3", o).kind);
        assertNull(Saved.item("m:", o));
    }

    private static double light(int c) {
        double[] v = {(c >> 16 & 255) / 255.0, (c >> 8 & 255) / 255.0, (c & 255) / 255.0};
        for (int i = 0; i < 3; i++) v[i] = v[i] <= 0.03928 ? v[i] / 12.92 : Math.pow((v[i] + 0.055) / 1.055, 2.4);
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }

    @Test
    public void textReadsOnATitlesOwnColours() {
        double text = light(0xF4F3F0);
        for (int[] pair : Tint.PAIRS) for (int c : pair) assertTrue((text + 0.05) / (light(c) + 0.05) >= 4.5);
        assertArrayEquals(Tint.pair("Un film"), Tint.pair("Un film"));
    }
}
