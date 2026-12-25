package com.gathin.tvhome.mibox;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The library's names, order and search. */
public class MusicLibraryTest {
    @Test
    public void filesSortAsPeopleExpect() {
        List<String> l = new ArrayList<>(Arrays.asList("10 - Ten.mp3", "2 - Two.mp3", "001 - One.mp3", "b.mp3", "A.mp3"));
        l.sort(MusicLibrary::naturalCompare);
        assertEquals(Arrays.asList("001 - One.mp3", "2 - Two.mp3", "10 - Ten.mp3", "A.mp3", "b.mp3"), l);
    }

    @Test
    public void accentsDoNotChangeTheOrder() {
        assertTrue(MusicLibrary.naturalCompare("Été", "Ete") == 0);
        assertTrue(MusicLibrary.naturalCompare("école", "Zèbre") < 0);
    }

    @Test
    public void titleFromTagsOrFileName() {
        assertEquals("A song", MusicLibrary.title("A song", "03 - Whatever.mp3"));
        assertEquals("Whatever", MusicLibrary.title("", "03 - Whatever.mp3"));
        assertEquals("Whatever", MusicLibrary.title("03 - Whatever", "03 - Whatever.mp3"));
        assertEquals("Song", MusicLibrary.title("<unknown>", "Song.flac"));
    }

    @Test
    public void searchFindsWordsAndNumbers() {
        assertTrue(MusicLibrary.matches("La Fête · Été indien", "112 - La Fete.mp3", "ete indien"));
        assertTrue(MusicLibrary.matches("La Fête · Été indien", "112 - La Fete.mp3", "112"));
        assertTrue(MusicLibrary.matches("Track", "002 - Track.mp3", "2"));
        assertFalse(MusicLibrary.matches("Track", "012 - Track.mp3", "2"));
        assertFalse(MusicLibrary.matches("Ouverture", "001 - Ouverture.mp3", "fete"));
        assertTrue(MusicLibrary.matches("Anything", "x.mp3", "  "));
    }

    @Test
    public void aFavouriteIsItsFolderAndFileName() {
        assertEquals("Albums/01 - Song.mp3", MusicLibrary.favoriteKey("/storage/1A2B-3C4D/Albums/01 - Song.mp3"));
        assertEquals("Albums/01 - Song.mp3", MusicLibrary.favoriteKey("/storage/emulated/0/Albums/01 - Song.mp3"));
        assertEquals("", MusicLibrary.favoriteKey(null));
    }

    @Test
    public void aCollectionTakesTheAlbumNameMostTracksGive() {
        java.util.Map<String, Integer> counts = new java.util.HashMap<>();
        assertEquals("", MusicLibrary.mostOf(null));
        assertEquals("", MusicLibrary.mostOf(counts));
        counts.put("مرحبا بالعالم", 3);
        counts.put("Live", 1);
        assertEquals("مرحبا بالعالم", MusicLibrary.mostOf(counts));
        counts.put("Best of", 3);
        assertEquals("Best of", MusicLibrary.mostOf(counts));   // a tie goes to the first in order
    }

    @Test
    public void aTagThatCannotBeReadGivesWayToTheFileName() {
        assertEquals("Été", MusicLibrary.title("\u4DCD\uFFFD", "12 - Été.mp3"));
    }

    private static MusicLibrary.Track track(String title, String artist, String album, String path) {
        return new MusicLibrary.Track(null, title, artist, album, path.substring(path.lastIndexOf('/') + 1), path, 60_000, 0);
    }

    @Test
    public void artistsGatherTheirTracksFromEveryFolder() {
        List<MusicLibrary.Collection> folders = Arrays.asList(
                new MusicLibrary.Collection("1", "One", "", Arrays.asList(
                        track("a", "Zoé", "One", "/m/One/a.mp3"), track("b", "Zoe feat. Bob", "One", "/m/One/b.mp3"))),
                new MusicLibrary.Collection("2", "Two", "", Arrays.asList(
                        track("c", "Bob", "Two", "/m/Two/c.mp3"), track("d", "ZOÉ", "Two", "/m/Two/d.mp3"), track("e", "", "", "/m/Two/e.mp3"))));
        List<MusicLibrary.Collection> by = MusicLibrary.byArtist(folders);
        assertEquals(2, by.size());
        assertEquals("Bob", by.get(0).name);
        assertEquals("Zoé", by.get(1).name);
        assertEquals(3, by.get(1).tracks.size());
        assertEquals("AC/DC", MusicLibrary.mainArtist("AC/DC"));
        assertEquals("Featherweight", MusicLibrary.mainArtist("Featherweight"));
    }

    @Test
    public void aCollectionNamesItsArtistOnlyWhenMostTracksAgree() {
        assertEquals("A", new MusicLibrary.Collection("1", "x", "", Arrays.asList(
                track("a", "A", "", "/m/x/a.mp3"), track("b", "A", "", "/m/x/b.mp3"), track("c", "B", "", "/m/x/c.mp3"))).artist());
        assertEquals("", new MusicLibrary.Collection("1", "x", "", Arrays.asList(
                track("a", "A", "", "/m/x/a.mp3"), track("b", "B", "", "/m/x/b.mp3"))).artist());
    }

    @Test
    public void aTrackWithoutAnAlbumSaysItsFolder() {
        assertEquals("Tapes", track("a", "", "", "/m/Tapes/a.mp3").record());
        assertEquals("Live", track("a", "", "Live", "/m/Tapes/a.mp3").record());
    }
}
