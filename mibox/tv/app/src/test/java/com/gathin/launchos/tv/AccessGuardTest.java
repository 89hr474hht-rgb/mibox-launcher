package com.gathin.launchos.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the sources: a screen that took its lists from Library would show what the parental code guards, and a stream
 * address in an Intent would carry the account around the system.
 */
public class AccessGuardTest {
    private static final File DIR = new File("src/main/java/com/gathin/launchos/tv");

    /** file: what it may read as it is, because it only counts, or because GuardedActivity judges it. */
    private static final List<String> ALLOWED = Arrays.asList("GroupsActivity.java:items", "SettingsActivity.java:all",
            "MovieActivity.java:find", "SeriesActivity.java:find");

    private static String read(File f) throws IOException {
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }

    private static File[] sources() {
        File[] files = DIR.listFiles((d, n) -> n.endsWith(".java"));
        assertTrue("sources not found from " + new File("").getAbsolutePath(), files != null && files.length > 50);
        return files;
    }

    @Test
    public void screensTakeTheirListsFromAccess() throws IOException {
        Pattern raw = Pattern.compile("(?:\\blib|Library\\.of\\([^)]*\\))\\s*\\.(all|items|recent|find)\\(");
        List<String> found = new ArrayList<>();
        for (File f : sources()) {
            if (f.getName().equals("Library.java") || f.getName().equals("Access.java")) continue;
            Matcher m = raw.matcher(read(f));
            while (m.find()) if (!ALLOWED.contains(f.getName() + ":" + m.group(1))) found.add(f.getName() + ":" + m.group());
        }
        assertEquals(new ArrayList<String>(), found);
    }

    @Test
    public void streamAddressesAreMadeOnlyInThePlayers() throws IOException {
        Pattern made = Pattern.compile("\\.(?:liveUrl|replayUrl|movieUrl|episodeUrl)\\(");
        List<String> files = new ArrayList<>();
        for (File f : sources()) if (made.matcher(read(f)).find()) files.add(f.getName());
        files.sort(null);
        assertEquals(Arrays.asList("LivePlayer.java", "PlayerActivity.java"), files);
    }

    @Test
    public void playersAskTheParentalCode() throws IOException {
        assertTrue(read(new File(DIR, "LivePlayer.java")).contains(".guarded("));
        for (String f : new String[]{"PlayerActivity.java", "MovieActivity.java", "SeriesActivity.java"}) {
            assertTrue(f, read(new File(DIR, f)).contains("extends GuardedActivity"));
        }
    }

    @Test
    public void noAddressNorAccountInIntents() throws IOException {
        Pattern extra = Pattern.compile("putExtra\\([^;]*?(?:Url\\(|\\.password|\\.user\\b|\\.server|EXTRA_URL)");
        for (File f : sources()) assertFalse(f.getName(), extra.matcher(read(f)).find());
    }

    /**
     * The home screen opens a title in a new task: without a task of its own and an address per launch, Android would
     * only bring back the title opened before.
     */
    @Test
    public void everyOpenAskedFromOutsideIsANewOne() throws IOException {
        String manifest = read(new File("src/main/AndroidManifest.xml"));
        String open = manifest.substring(manifest.indexOf("\".OpenActivity\""));
        assertTrue(open.substring(0, open.indexOf("</activity>")).contains("android:taskAffinity=\"\""));
        assertTrue(read(new File(DIR, "OpenActivity.java")).contains("startActivity(own(to))"));
    }
}
