package com.gathin.launchos.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The modules of Accueil, Films and Séries, from the lists alone. */
public class HubTest {
    private static Item film(String id, String name, String group, long added, float rating, String genre) {
        return Item.listed(Item.Kind.MOVIE, id, name, "http://x/" + id + ".jpg", "mp4", 0, "", group, added, rating, genre, "", 0, false);
    }

    private static String ids(List<Item> l) {
        StringBuilder b = new StringBuilder();
        for (Item i : l) b.append(b.length() == 0 ? "" : " ").append(i.id);
        return b.toString();
    }

    private static String tiles(List<Hub.Tile> l) {
        StringBuilder b = new StringBuilder();
        for (Hub.Tile t : l) b.append(b.length() == 0 ? "" : " ").append(t.key).append(':').append(t.count);
        return b.toString();
    }

    @Test
    public void newestFirstButThePanelsOrderWhenItDatesNothing() {
        assertEquals("b c", ids(Hub.newest(Arrays.asList(film("a", "A", "1", 1, 0, ""), film("b", "B", "1", 9, 0, ""),
                film("c", "C", "1", 5, 0, "")), 2)));
        assertEquals("z a", ids(Hub.newest(Arrays.asList(film("z", "Z", "1", 0, 0, ""), film("a", "A", "1", 0, 0, "")), 9)));
    }

    @Test
    public void bestLeavesOutUnratedDefaultsAndDoubles() {
        List<Item> l = Arrays.asList(film("ten", "Dix", "1", 1, 10f, ""), film("none", "Rien", "1", 1, 0f, ""),
                film("old", "Vieux", "1", 1, 8f, ""), film("new", "Neuf", "1", 2, 8f, ""), film("top", "Haut", "1", 1, 9f, ""),
                film("copy", "Haut", "2", 1, 9f, ""));
        assertEquals("top new old", ids(Hub.best(l, 10)));
    }

    @Test
    public void topNeedsTen() {
        List<Item> l = new ArrayList<>();
        for (int i = 0; i < 9; i++) l.add(film("f" + i, "Film " + (char) ('a' + i), "1", i, 7f, ""));
        assertTrue(Hub.top(l).isEmpty());
        l.add(film("f9", "Autre", "1", 9, 9f, ""));
        assertEquals(10, Hub.top(l).size());
        assertEquals("f9", Hub.top(l).get(0).id);
        assertEquals(10, Hub.top(l, new ArrayList<>()).size());
    }

    @Test
    public void surpriseIsWellRatedAndNeverTheOneShown() {
        List<Item> l = Arrays.asList(film("good", "Bon", "1", 1, 8f, ""), film("fine", "Bien", "1", 1, 7f, ""),
                film("bad", "Bof", "1", 1, 3f, ""));
        for (long seed = 0; seed < 40; seed++) {
            assertEquals("fine", Hub.surprise(l, "good", seed).id);
            assertNotEquals("bad", Hub.surprise(l, "", seed).id);
        }
        // Nothing rated well: any title is better than none. Nothing else at all: none.
        assertEquals("bad", Hub.surprise(Collections.singletonList(l.get(2)), "x", 1).id);
        assertNull(Hub.surprise(Collections.singletonList(l.get(2)), "bad", 1));
    }

    @Test
    public void genresAreReadHoweverTheyAreWritten() {
        assertEquals(Arrays.asList("Action", "Comédie"), Hub.genres("Comedy / Action"));
        assertEquals(Arrays.asList("Science-fiction"), Hub.genres("VOD | Sci-Fi"));
        assertEquals(Arrays.asList("Comédie"), Hub.genres("|FR| COMÉDIES"));
        assertEquals(Collections.emptyList(), Hub.genres("Transaction"));
        assertEquals(Collections.emptyList(), Hub.genres(""));
    }

    @Test
    public void aTitleWithoutGenreHasItsGroups() {
        Map<String, String> groups = new HashMap<>();
        groups.put("1", "VOD | Comédie");
        groups.put("2", "Nouveautés 2024");
        Hub.Genres g = new Hub.Genres(groups);
        assertEquals(Arrays.asList("Comédie"), g.of(film("a", "A", "1", 0, 0, "")));
        assertEquals(Arrays.asList("Drame"), g.of(film("b", "B", "1", 0, 0, "Drame")));
        assertEquals(Collections.emptyList(), g.of(film("c", "C", "2", 0, 0, "")));
        List<Item> l = Arrays.asList(film("a", "A", "1", 0, 0, ""), film("b", "B", "1", 0, 0, ""), film("c", "C", "1", 0, 0, ""),
                film("d", "D", "2", 0, 0, "Drama"), film("e", "E", "2", 0, 0, "Drame"), film("f", "F", "2", 0, 0, "Western"));
        assertEquals("Comédie:3 Drame:2", tiles(Hub.genres(l, g)));
        // A single genre is no choice.
        assertTrue(Hub.genres(l.subList(0, 3), g).isEmpty());
    }

    @Test
    public void decadesLatestFirst() {
        assertEquals(1990, Hub.decade(1994));
        assertEquals(0, Hub.decade(0));
        assertEquals(0, Hub.decade(20));
        List<Item> l = new ArrayList<>();
        for (int y : new int[]{1994, 1999, 2021, 2024, 2020, 1975, 0}) l.add(film("y" + y, "Film (" + y + ")", "1", 0, 0, ""));
        assertEquals("2020:3 1990:2", tiles(Hub.decades(l)));
        assertTrue(Hub.decades(l.subList(0, 2)).isEmpty());
    }

    @Test
    public void onlyFourK() {
        assertEquals("a", ids(Hub.uhd(Arrays.asList(film("a", "Un film 4K", "1", 1, 0, ""), film("b", "Un film FHD", "1", 2, 0, "")), 9)));
    }

    @Test
    public void progressIsSeenAsSoonAsItStarts() {
        assertEquals(0f, Watched.part(0, 100), 0);
        assertEquals(0f, Watched.part(10, 0), 0);
        assertEquals(0.04f, Watched.part(1, 1000), 0.0001f);
        assertEquals(0.5f, Watched.part(500, 1000), 0.0001f);
        assertEquals(1f, Watched.part(1500, 1000), 0);
    }
}
