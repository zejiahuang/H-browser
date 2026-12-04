package com.h.browser.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public final class Db extends SQLiteOpenHelper {

    public static final long ROOT_FOLDER = 1L;

    private static Db instance;

    public static final class Item {
        public long id;
        public String title;
        public String url;
        public long time;
        public long folder;

        public Item(long id, String title, String url, long time) {
            this(id, title, url, time, ROOT_FOLDER);
        }

        public Item(long id, String title, String url, long time, long folder) {
            this.id = id;
            this.title = title;
            this.url = url;
            this.time = time;
            this.folder = folder;
        }
    }

    public static final class Folder {
        public long id;
        public String name;
        public long parent;
        public int position;

        public Folder(long id, String name, long parent, int position) {
            this.id = id;
            this.name = name;
            this.parent = parent;
            this.position = position;
        }
    }

    public static synchronized Db get(Context context) {
        if (instance == null) {
            instance = new Db(context.getApplicationContext());
        }
        return instance;
    }

    private Db(Context context) {
        super(context, "h.db", null, 2);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE bookmarks(_id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,url TEXT UNIQUE,"
                + "time INTEGER,folder INTEGER NOT NULL DEFAULT 1)");
        db.execSQL("CREATE TABLE folders(_id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,"
                + "parent INTEGER NOT NULL DEFAULT 0,position INTEGER NOT NULL DEFAULT 0,time INTEGER)");
        db.execSQL("CREATE TABLE history(_id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,url TEXT,time INTEGER)");
        db.execSQL("CREATE INDEX idx_history_time ON history(time)");
        db.execSQL("CREATE TABLE site_rules(host TEXT PRIMARY KEY,adblock INTEGER)");
        db.execSQL("INSERT INTO folders(_id,name,parent,position,time) VALUES(1,'书签栏',0,0,"
                + System.currentTimeMillis() + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.beginTransaction();
            try {
                db.execSQL("CREATE TABLE IF NOT EXISTS folders(_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + "name TEXT NOT NULL,parent INTEGER NOT NULL DEFAULT 0,"
                        + "position INTEGER NOT NULL DEFAULT 0,time INTEGER)");
                db.execSQL("ALTER TABLE bookmarks ADD COLUMN folder INTEGER NOT NULL DEFAULT 1");
                db.execSQL("INSERT OR IGNORE INTO folders(_id,name,parent,position,time) "
                        + "VALUES(1,'书签栏',0,0," + System.currentTimeMillis() + ")");
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }
    }

    public synchronized void addBookmark(String title, String url) {
        addBookmark(title, url, ROOT_FOLDER);
    }

    public synchronized void addBookmark(String title, String url, long folder) {
        ContentValues values = new ContentValues();
        values.put("title", title == null ? url : title);
        values.put("url", url);
        values.put("time", System.currentTimeMillis());
        values.put("folder", folder <= 0 ? ROOT_FOLDER : folder);
        getWritableDatabase().insertWithOnConflict("bookmarks", null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized void removeBookmark(String url) {
        getWritableDatabase().delete("bookmarks", "url=?", new String[]{url});
    }

    public synchronized void removeBookmark(long id) {
        getWritableDatabase().delete("bookmarks", "_id=?", new String[]{String.valueOf(id)});
    }

    /** 删除前取回书签内容，供撤销恢复使用。 */
    public synchronized Item bookmark(long id) {
        List<Item> items = query("SELECT _id,title,url,time,folder FROM bookmarks WHERE _id="
                + id + " LIMIT 1");
        return items.isEmpty() ? null : items.get(0);
    }

    /** 按网址取回书签，供「添加书签」对话框预填与更新。 */
    public synchronized Item bookmarkByUrl(String url) {
        List<Item> items = query("SELECT _id,title,url,time,folder FROM bookmarks WHERE url=? LIMIT 1",
                url == null ? "" : url);
        return items.isEmpty() ? null : items.get(0);
    }

    public synchronized void updateBookmark(long id, String title, String url) {
        ContentValues values = new ContentValues();
        values.put("title", title == null || title.trim().isEmpty() ? url : title);
        values.put("url", url);
        getWritableDatabase().update("bookmarks", values, "_id=?",
                new String[]{String.valueOf(id)});
    }

    public synchronized void moveBookmark(long id, long folder) {
        ContentValues values = new ContentValues();
        values.put("folder", folder <= 0 ? ROOT_FOLDER : folder);
        getWritableDatabase().update("bookmarks", values, "_id=?",
                new String[]{String.valueOf(id)});
    }

    public synchronized void renameBookmark(long id, String title) {
        if (title == null || title.trim().isEmpty()) {
            return;
        }
        ContentValues values = new ContentValues();
        values.put("title", title.trim());
        getWritableDatabase().update("bookmarks", values, "_id=?",
                new String[]{String.valueOf(id)});
    }

    public synchronized boolean isBookmarked(String url) {
        Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM bookmarks WHERE url=? LIMIT 1", new String[]{url});
        boolean exists = c.moveToFirst();
        c.close();
        return exists;
    }

    public synchronized List<Item> bookmarks(int limit) {
        return query("SELECT _id,title,url,time,folder FROM bookmarks ORDER BY time DESC LIMIT " + limit);
    }

    public synchronized List<Item> bookmarksInFolder(long folder) {
        return query("SELECT _id,title,url,time,folder FROM bookmarks WHERE folder=" + folder
                + " ORDER BY time DESC");
    }

    public synchronized List<Item> searchBookmarks(String keyword) {
        String like = "%" + keyword + "%";
        return query("SELECT _id,title,url,time,folder FROM bookmarks"
                + " WHERE (title LIKE ? OR url LIKE ?) ORDER BY time DESC LIMIT 500", like, like);
    }

    public synchronized long bookmarkFolder(long id) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT folder FROM bookmarks WHERE _id=?", new String[]{String.valueOf(id)});
        long folder = ROOT_FOLDER;
        if (c.moveToFirst()) {
            folder = c.getLong(0);
        }
        c.close();
        return folder;
    }

    public synchronized List<Folder> folders() {
        List<Folder> result = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,name,parent,position FROM folders ORDER BY parent,position,_id", null);
        while (c.moveToNext()) {
            result.add(new Folder(c.getLong(0), c.getString(1), c.getLong(2), c.getInt(3)));
        }
        c.close();
        return result;
    }

    public synchronized Folder folder(long id) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,name,parent,position FROM folders WHERE _id=?",
                new String[]{String.valueOf(id)});
        Folder folder = null;
        if (c.moveToFirst()) {
            folder = new Folder(c.getLong(0), c.getString(1), c.getLong(2), c.getInt(3));
        }
        c.close();
        return folder;
    }

    public synchronized long addFolder(String name, long parent) {
        ContentValues values = new ContentValues();
        values.put("name", name == null || name.trim().isEmpty() ? "新建分组" : name.trim());
        values.put("parent", parent);
        values.put("position", nextFolderPosition(parent));
        values.put("time", System.currentTimeMillis());
        return getWritableDatabase().insert("folders", null, values);
    }

    /** 找不到同名分组时新建，用于备份恢复与 HTML 导入。 */
    public synchronized long folderByName(String name, long parent) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id FROM folders WHERE name=? AND parent=? LIMIT 1",
                new String[]{name, String.valueOf(parent)});
        long id = -1;
        if (c.moveToFirst()) {
            id = c.getLong(0);
        }
        c.close();
        return id > 0 ? id : addFolder(name, parent);
    }

    public synchronized void renameFolder(long id, String name) {
        if (id <= ROOT_FOLDER || name == null || name.trim().isEmpty()) {
            return;
        }
        ContentValues values = new ContentValues();
        values.put("name", name.trim());
        getWritableDatabase().update("folders", values, "_id=?",
                new String[]{String.valueOf(id)});
    }

    public synchronized void deleteFolder(long id) {
        if (id <= ROOT_FOLDER) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues values = new ContentValues();
            values.put("folder", ROOT_FOLDER);
            db.update("bookmarks", values, "folder=?", new String[]{String.valueOf(id)});
            db.update("folders", values, "parent=?", new String[]{String.valueOf(id)});
            db.delete("folders", "_id=?", new String[]{String.valueOf(id)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private int nextFolderPosition(long parent) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT MAX(position) FROM folders WHERE parent=?",
                new String[]{String.valueOf(parent)});
        int position = 0;
        if (c.moveToFirst()) {
            position = c.getInt(0) + 1;
        }
        c.close();
        return position;
    }

    public synchronized void addHistory(String title, String url) {
        ContentValues values = new ContentValues();
        values.put("title", title == null ? url : title);
        values.put("url", url);
        values.put("time", System.currentTimeMillis());
        getWritableDatabase().insert("history", null, values);
        getWritableDatabase().execSQL("DELETE FROM history WHERE _id NOT IN (SELECT _id FROM history ORDER BY time DESC LIMIT 3000)");
    }

    /** 备份恢复用：保留原时间，按 (url,time) 去重。 */
    public synchronized void addHistoryAt(String title, String url, long time) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT 1 FROM history WHERE url=? AND time=? LIMIT 1",
                new String[]{url, String.valueOf(time)});
        boolean exists = c.moveToFirst();
        c.close();
        if (exists) {
            return;
        }
        ContentValues values = new ContentValues();
        values.put("title", title == null ? url : title);
        values.put("url", url);
        values.put("time", time);
        getWritableDatabase().insert("history", null, values);
    }

    public synchronized List<Item> history(int limit) {
        return query("SELECT _id,title,url,time FROM history ORDER BY time DESC LIMIT " + limit);
    }

    /**
     * 常用站点：取最近 300 条历史按 host 聚合，访问次数降序、次数相同取更近的一条。
     * 返回的代表 URL 与标题取该 host 最近一次访问。
     */
    public synchronized List<Item> topSites(int limit) {
        List<Item> raw = history(300);
        java.util.LinkedHashMap<String, Item> pick = new java.util.LinkedHashMap<>();
        java.util.HashMap<String, Integer> hits = new java.util.HashMap<>();
        for (Item item : raw) {
            if (item.url == null) {
                continue;
            }
            String host = android.net.Uri.parse(item.url).getHost();
            if (host == null || host.isEmpty()) {
                continue;
            }
            host = host.toLowerCase(java.util.Locale.ROOT);
            if (host.startsWith("www.")) {
                host = host.substring(4);
            }
            Integer count = hits.get(host);
            if (count == null) {
                hits.put(host, 1);
                pick.put(host, item);
            } else {
                hits.put(host, count + 1);
            }
        }
        List<Item> list = new ArrayList<>(pick.values());
        list.sort((a, b) -> {
            int ca = hits.getOrDefault(hostOf(a.url), 0);
            int cb = hits.getOrDefault(hostOf(b.url), 0);
            if (ca != cb) {
                return cb - ca;
            }
            return Long.compare(b.time, a.time);
        });
        if (list.size() > limit) {
            return new ArrayList<>(list.subList(0, Math.max(0, limit)));
        }
        return list;
    }

    private static String hostOf(String url) {
        if (url == null) {
            return "";
        }
        String host = android.net.Uri.parse(url).getHost();
        if (host == null) {
            return "";
        }
        host = host.toLowerCase(java.util.Locale.ROOT);
        return host.startsWith("www.") ? host.substring(4) : host;
    }

    public synchronized List<Item> searchHistory(String query, int limit) {
        String like = "%" + query + "%";
        return query("SELECT _id,title,url,time FROM history WHERE (title LIKE ? OR url LIKE ?) ORDER BY time DESC LIMIT " + limit, like, like);
    }

    public synchronized void removeHistory(long id) {
        getWritableDatabase().delete("history", "_id=?", new String[]{String.valueOf(id)});
    }

    /** 删除前取回历史条目，供撤销恢复使用。 */
    public synchronized Item historyItem(long id) {
        List<Item> items = query("SELECT _id,title,url,time FROM history WHERE _id="
                + id + " LIMIT 1");
        return items.isEmpty() ? null : items.get(0);
    }

    public synchronized void clearHistory() {
        getWritableDatabase().delete("history", null, null);
    }

    public synchronized long historyCount() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM history", null);
        long count = c.moveToFirst() ? c.getLong(0) : 0;
        c.close();
        return count;
    }

    public synchronized boolean siteAdblock(String host, boolean fallback) {
        Cursor c = getReadableDatabase().rawQuery("SELECT adblock FROM site_rules WHERE host=?", new String[]{host});
        boolean value = fallback;
        if (c.moveToFirst()) {
            value = c.getInt(0) == 1;
        }
        c.close();
        return value;
    }

    public synchronized void setSiteAdblock(String host, boolean enabled) {
        ContentValues values = new ContentValues();
        values.put("host", host);
        values.put("adblock", enabled ? 1 : 0);
        getWritableDatabase().insertWithOnConflict("site_rules", null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    private List<Item> query(String sql, String... args) {
        List<Item> items = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(sql, args);
        while (c.moveToNext()) {
            long folder = c.getColumnCount() > 4 ? c.getLong(4) : ROOT_FOLDER;
            items.add(new Item(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3), folder));
        }
        c.close();
        return items;
    }
}
