package com.gathin.launchos.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** What may go into the catalogue kept on the box. The database itself is checked on the emulator. */
public class CatalogueDbTest {
    private static final Account A = new Account("http://h.example:8080", "marie", "p w+1");

    @Test
    public void ordinaryPicturesAreKept() {
        for (String url : new String[]{"", "http://img.example/logo.png", "https://marie.example/a/b.jpg?w=300",
                "http://h.example:8080/images/mariette.png"}) {
            assertEquals(url, CatalogueDb.address(url, A));
        }
    }

    @Test
    public void picturesBehindTheAccountAreNot() {
        for (String url : new String[]{"http://h.example:8080/images/marie/p%20w%2B1/7.png",
                "http://h.example:8080/marie/7.png", "http://h.example:8080/i.php?username=x&id=7",
                "http://h.example:8080/i.php?u=marie", "http://marie:p@h.example/7.png",
                "http://h.example:8080/x/p+w%2B1/7.png"}) {
            assertEquals(url, "", CatalogueDb.address(url, A));
        }
    }

    @Test
    public void storedItemsKeepTheirCleanName() {
        Item i = Item.stored(Item.Kind.LIVE, "7", "FR: TF1 FHD", "", "", 1, "", "2", 0, 0f, "", "", true, 3, "TF1", "FHD",
                0, "tf1");
        assertEquals("TF1", i.title);
        assertEquals("FHD", i.tag);
        assertEquals("tf1", i.key);
        assertEquals(3, i.archiveDays);
        assertTrue(i.adult);
        Item fresh = Item.live("7", "FR: TF1 FHD", "", 1, "2");
        assertEquals(fresh.title, i.title);
        assertEquals(fresh.key, i.key);
        assertFalse(fresh.adult);
    }

    /** Lists are named by the account's hash; the file never sees the server, the name or the password. */
    @Test
    public void theAccountIsOnlyReadToKeepItOut() throws IOException {
        String s = new String(Files.readAllBytes(Paths.get("src/main/java/com/gathin/launchos/tv/CatalogueDb.java")),
                StandardCharsets.UTF_8);
        String body = s.substring(0, s.indexOf("what never goes in"));
        assertFalse(body.contains(".password") || body.contains(".user") || body.contains(".server"));
    }
}
