package com.osintscope.app.core;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** Small on-device history (private storage, excluded from backups, parameterised queries only). */
public final class HistoryDb extends SQLiteOpenHelper {

    public static final class Item {
        public final String query;
        public final String type;
        public final long ts;
        public final int count;

        Item(String query, String type, long ts, int count) {
            this.query = query;
            this.type = type;
            this.ts = ts;
            this.count = count;
        }
    }

    public HistoryDb(Context c) {
        super(c.getApplicationContext(), "history.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE history(id INTEGER PRIMARY KEY AUTOINCREMENT, q TEXT NOT NULL, "
                + "type TEXT NOT NULL, ts INTEGER NOT NULL, cnt INTEGER NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        db.execSQL("DROP TABLE IF EXISTS history");
        onCreate(db);
    }

    public void add(String q, String type, int count) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("q", q);
        v.put("type", type);
        v.put("ts", System.currentTimeMillis());
        v.put("cnt", count);
        db.insert("history", null, v);
        db.execSQL("DELETE FROM history WHERE id NOT IN (SELECT id FROM history ORDER BY id DESC LIMIT 50)");
    }

    public List<Item> list() {
        List<Item> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("history", new String[]{"q", "type", "ts", "cnt"},
                null, null, null, null, "id DESC", "30")) {
            while (c.moveToNext()) out.add(new Item(c.getString(0), c.getString(1), c.getLong(2), c.getInt(3)));
        }
        return out;
    }

    public void clear() {
        getWritableDatabase().delete("history", null, null);
    }
}
