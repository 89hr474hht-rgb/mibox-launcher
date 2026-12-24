package com.gathin.launchos.tv;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.sqlite.SQLiteStatement;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The provider's lists as last read, kept on the box so the app shows them at once when it opens, even with the
 * server out of reach. One row per section in lists, with its groups and items under it, by the account's short name
 * ({@link AccountStore#key}, a hash): the account itself, and any picture address that carries it, never go in.
 *
 * <p>A section is written in one transaction: whoever reads meanwhile sees the old lists whole, and a cut in the
 * middle leaves them there. A file that cannot be read is deleted and made again; the lists then come from the
 * server as they did before. Nothing here is precious, so nothing here ever stops a screen. Any thread but the main
 * one.
 */
final class CatalogueDb extends SQLiteOpenHelper {
    static final String FILE = "catalogue.db";
    private static final int VERSION = 1;
    /** Read in slices: one long cursor starts the query over for every window it fills. */
    private static final int SLICE = 400;

    /** A section as it was kept. */
    static final class Kept {
        final List<Xtream.Category> categories;
        final List<Item> items;
        final long readAt;

        Kept(List<Xtream.Category> categories, List<Item> items, long readAt) {
            this.categories = categories;
            this.items = items;
            this.readAt = readAt;
        }
    }

    /** One line of a search, with what the parental rule needs to judge it. */
    static final class Hit {
        final Xtream.Section section;
        final String id, title, tag, categoryId, groupName, genre;
        final int year, num;
        final boolean adult;

        Hit(Xtream.Section section, String id, String title, String tag, String categoryId, String groupName,
            String genre, int year, int num, boolean adult) {
            this.section = section;
            this.id = id;
            this.title = title;
            this.tag = tag;
            this.categoryId = categoryId;
            this.groupName = groupName;
            this.genre = genre;
            this.year = year;
            this.num = num;
            this.adult = adult;
        }
    }

    @android.annotation.SuppressLint("StaticFieldLeak") // the application context only
    private static CatalogueDb instance;

    private final Context app;

    private CatalogueDb(Context app) {
        // A damaged file is deleted by Android's own handler while opening, and made again; see also rebuild.
        super(app, FILE, null, VERSION);
        this.app = app;
        setWriteAheadLoggingEnabled(true);
    }

    static synchronized CatalogueDb get(Context c) {
        if (instance == null) instance = new CatalogueDb(c.getApplicationContext());
        return instance;
    }

    /** Deletes the file, its journal and what was open on it. */
    private static void remove(Context app) {
        SQLiteDatabase.deleteDatabase(new File(app.getDatabasePath(FILE).getPath()));
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE lists (id INTEGER PRIMARY KEY, account TEXT NOT NULL, section TEXT NOT NULL, "
                + "read_at INTEGER NOT NULL, UNIQUE (account, section))");
        db.execSQL("CREATE TABLE groups (list INTEGER NOT NULL, pos INTEGER NOT NULL, id TEXT NOT NULL, "
                + "name TEXT NOT NULL, PRIMARY KEY (list, pos)) WITHOUT ROWID");
        db.execSQL("CREATE TABLE items (list INTEGER NOT NULL, pos INTEGER NOT NULL, id TEXT NOT NULL, "
                + "name TEXT NOT NULL, image TEXT NOT NULL, ext TEXT NOT NULL, num INTEGER NOT NULL, plot TEXT NOT NULL, "
                + "grp TEXT NOT NULL, added INTEGER NOT NULL, rating REAL NOT NULL, genre TEXT NOT NULL, "
                + "backdrop TEXT NOT NULL, adult INTEGER NOT NULL, archive INTEGER NOT NULL, title TEXT NOT NULL, "
                + "tag TEXT NOT NULL, year INTEGER NOT NULL, sort_key TEXT NOT NULL, PRIMARY KEY (list, pos)) "
                + "WITHOUT ROWID");
    }

    /** Another version of the app wrote it: the lists are read again rather than converted. */
    @Override
    public void onUpgrade(SQLiteDatabase db, int from, int to) {
        db.execSQL("DROP TABLE IF EXISTS lists");
        db.execSQL("DROP TABLE IF EXISTS groups");
        db.execSQL("DROP TABLE IF EXISTS items");
        onCreate(db);
    }

    @Override
    public void onDowngrade(SQLiteDatabase db, int from, int to) {
        onUpgrade(db, from, to);
    }

    // ---- lists ----

    /** What is kept of a section for this account; null when there is nothing (or nothing readable). */
    synchronized Kept read(String account, Xtream.Section s) {
        try {
            SQLiteDatabase db = getReadableDatabase();
            db.beginTransactionNonExclusive();   // the groups and the items of one and the same reading
            try {
                return read(db, account, s);
            } finally {
                db.endTransaction();
            }
        } catch (SQLiteException | IllegalStateException e) {
            Logs.failed("CatalogueDb.read", e);
            rebuild();
            return null;
        }
    }

    private static Kept read(SQLiteDatabase db, String account, Xtream.Section s) {
        long list, readAt;
        try (Cursor c = db.rawQuery("SELECT id, read_at FROM lists WHERE account = ? AND section = ?",
                new String[]{account, s.name()})) {
            if (!c.moveToFirst()) return null;
            list = c.getLong(0);
            readAt = c.getLong(1);
        }
        List<Xtream.Category> cats = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id, name FROM groups WHERE list = ? ORDER BY pos",
                new String[]{String.valueOf(list)})) {
            while (c.moveToNext()) cats.add(new Xtream.Category(c.getString(0), c.getString(1)));
        }
        Item.Kind kind = s == Xtream.Section.LIVE ? Item.Kind.LIVE
                : s == Xtream.Section.MOVIES ? Item.Kind.MOVIE : Item.Kind.SERIES;
        List<Item> items = new ArrayList<>();
        Map<String, String> shared = new HashMap<>();   // group ids, tags and genres come back thousands of times
        while (true) {
            int before = items.size();
            try (Cursor c = db.rawQuery("SELECT id, name, image, ext, num, plot, grp, added, rating, genre, backdrop, "
                    + "adult, archive, title, tag, year, sort_key FROM items WHERE list = ? AND pos >= ? ORDER BY pos "
                    + "LIMIT " + SLICE, new String[]{String.valueOf(list), String.valueOf(before)})) {
                while (c.moveToNext()) {
                    String name = c.getString(1), title = c.getString(13);
                    if (title.equals(name)) title = name;
                    items.add(Item.stored(kind, c.getString(0), name, c.getString(2), one(shared, c.getString(3)),
                            c.getInt(4), c.getString(5), one(shared, c.getString(6)), c.getLong(7), c.getFloat(8),
                            one(shared, c.getString(9)), c.getString(10), c.getInt(11) != 0, c.getInt(12), title,
                            one(shared, c.getString(14)), c.getInt(15), c.getString(16)));
                }
            }
            if (items.size() - before < SLICE) break;
        }
        return new Kept(cats, items, readAt);
    }

    private static String one(Map<String, String> shared, String s) {
        String known = shared.putIfAbsent(s, s);
        return known == null ? s : known;
    }

    /**
     * Puts a section just read in place of the one kept, in one transaction. Another account's lists for that section
     * go at the same time: one account at a time is kept.
     */
    synchronized void write(Account a, Xtream.Section s, List<Xtream.Category> cats, List<Item> items, long readAt) {
        String account = AccountStore.key(a);
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                SQLiteDatabase db = getWritableDatabase();
                db.beginTransactionNonExclusive();
                try {
                    write(db, account, a, s, cats, items, readAt);
                    db.setTransactionSuccessful();
                } finally {
                    db.endTransaction();
                }
                return;
            } catch (SQLiteException | IllegalStateException e) {
                Logs.failed("CatalogueDb.write", e);
                // No room left is not a damaged file: what is there stays.
                if (e instanceof android.database.sqlite.SQLiteFullException) return;
                rebuild();
            }
        }
    }

    private static void write(SQLiteDatabase db, String account, Account a, Xtream.Section s,
                              List<Xtream.Category> cats, List<Item> items, long readAt) {
        String[] section = {s.name()};
        db.execSQL("DELETE FROM items WHERE list IN (SELECT id FROM lists WHERE section = ?)", section);
        db.execSQL("DELETE FROM groups WHERE list IN (SELECT id FROM lists WHERE section = ?)", section);
        db.execSQL("DELETE FROM lists WHERE section = ?", section);
        db.execSQL("INSERT INTO lists (account, section, read_at) VALUES (?, ?, ?)",
                new Object[]{account, s.name(), readAt});
        long list;
        try (Cursor c = db.rawQuery("SELECT id FROM lists WHERE section = ?", section)) {
            c.moveToFirst();
            list = c.getLong(0);
        }
        try (SQLiteStatement g = db.compileStatement("INSERT INTO groups VALUES (?, ?, ?, ?)")) {
            for (int n = 0; n < cats.size(); n++) {
                g.bindLong(1, list);
                g.bindLong(2, n);
                g.bindString(3, cats.get(n).id);
                g.bindString(4, cats.get(n).name);
                g.executeInsert();
            }
        }
        try (SQLiteStatement st = db.compileStatement(
                "INSERT INTO items VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (int n = 0; n < items.size(); n++) {
                Item i = items.get(n);
                st.bindLong(1, list);
                st.bindLong(2, n);
                st.bindString(3, i.id);
                st.bindString(4, i.name);
                st.bindString(5, address(i.image, a));
                st.bindString(6, i.ext);
                st.bindLong(7, i.num);
                st.bindString(8, i.plot);
                st.bindString(9, i.categoryId);
                st.bindLong(10, i.added);
                st.bindDouble(11, i.rating);
                st.bindString(12, i.genre);
                st.bindString(13, address(i.backdrop, a));
                st.bindLong(14, i.adult ? 1 : 0);
                st.bindLong(15, i.archiveDays);
                st.bindString(16, i.title);
                st.bindString(17, i.tag);
                st.bindLong(18, i.year);
                st.bindString(19, i.key);
                st.executeInsert();
            }
        }
    }

    /** The server answered the same lists again: only when they were read changes. */
    synchronized void touch(String account, Xtream.Section s, long readAt) {
        try {
            getWritableDatabase().execSQL("UPDATE lists SET read_at = ? WHERE account = ? AND section = ?",
                    new Object[]{readAt, account, s.name()});
        } catch (SQLiteException | IllegalStateException e) {
            Logs.failed("CatalogueDb.touch", e);
        }
    }

    /** Forgets every list (the account was deleted). */
    synchronized void forgetAll() {
        rebuild();
    }

    /** Starts over with no file; the next use makes a new one. */
    private void rebuild() {
        try {
            close();
        } catch (SQLiteException | IllegalStateException e) {
            Logs.failed("CatalogueDb.close", e);
        }
        remove(app);
    }

    // ---- search ----

    /**
     * Titles of a section holding every word asked for (folded, {@link Names#fold}), those that start with them first.
     * At most max lines; what may be shown is the caller's to judge.
     */
    synchronized List<Hit> search(String account, Xtream.Section s, String folded, int max) {
        List<Hit> out = new ArrayList<>();
        if (folded.isEmpty()) return out;
        String[] words = folded.split(" ");
        StringBuilder sql = new StringBuilder("SELECT i.id, i.title, i.tag, i.grp, i.genre, i.year, i.num, i.adult, "
                + "(SELECT name FROM groups g WHERE g.list = i.list AND g.id = i.grp LIMIT 1) FROM items i JOIN lists l "
                + "ON l.id = i.list WHERE l.account = ? AND l.section = ?");
        List<String> args = new ArrayList<>();
        args.add(account);
        args.add(s.name());
        for (String w : words) {
            sql.append(" AND instr(i.sort_key, ?) > 0");
            args.add(w);
        }
        sql.append(" ORDER BY instr(i.sort_key, ?) = 1 DESC, length(i.sort_key), i.pos LIMIT ").append(max);
        args.add(folded);
        try (Cursor c = getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                out.add(new Hit(s, c.getString(0), c.getString(1), c.getString(2), c.getString(3),
                        c.isNull(8) ? null : c.getString(8), c.getString(4), c.getInt(5), c.getInt(6), c.getInt(7) != 0));
            }
        } catch (SQLiteException | IllegalStateException e) {
            Logs.failed("CatalogueDb.search", e);
            out.clear();
        }
        return out;
    }

    /** One item by its id, with its group's name; null when it is not kept. */
    synchronized Hit find(String account, Xtream.Section s, String id) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT i.title, i.tag, i.grp, i.genre, i.year, i.num, i.adult, "
                + "(SELECT name FROM groups g WHERE g.list = i.list AND g.id = i.grp LIMIT 1) FROM items i JOIN lists l "
                + "ON l.id = i.list WHERE l.account = ? AND l.section = ? AND i.id = ? LIMIT 1",
                new String[]{account, s.name(), id})) {
            if (!c.moveToFirst()) return null;
            return new Hit(s, id, c.getString(0), c.getString(1), c.getString(2), c.isNull(7) ? null : c.getString(7),
                    c.getString(3), c.getInt(4), c.getInt(5), c.getInt(6) != 0);
        } catch (SQLiteException | IllegalStateException e) {
            Logs.failed("CatalogueDb.find", e);
            return null;
        }
    }

    // ---- what never goes in ----

    /** A picture's address, or "" when it carries the account (some panels serve pictures behind it). */
    static String address(String url, Account a) {
        if (url == null || url.isEmpty()) return "";
        String u = url.toLowerCase(java.util.Locale.ROOT);
        if (u.contains("username=") || u.contains("password=")) return "";
        int host = url.indexOf("://"), path = url.indexOf('/', host < 0 ? 0 : host + 3);
        if (path < 0) return url;
        if (url.lastIndexOf('@', path) >= 0) return "";   // user:password@host
        String rest = url.substring(path);
        return holds(rest, a.password) || holds(rest, a.user) ? "" : url;
    }

    /** Whether one part of an address, between two separators, is exactly this. */
    private static boolean holds(String url, String secret) {
        if (secret == null || secret.isEmpty()) return false;
        for (String form : new String[]{secret, Xtream.enc(secret), Xtream.enc(secret).replace("+", "%20")}) {
            int from = 0, at;
            while ((at = url.indexOf(form, from)) >= 0) {
                boolean start = at == 0 || "/?&=:@".indexOf(url.charAt(at - 1)) >= 0;
                int end = at + form.length();
                if (start && (end == url.length() || "/?&:@.".indexOf(url.charAt(end)) >= 0)) return true;
                from = at + 1;
            }
        }
        return false;
    }
}
