package eu.faircode.xlua.x.xlua.commands.query;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.junit.Test;

import eu.faircode.xlua.x.xlua.hook.AssignmentUtils;
import eu.faircode.xlua.x.xlua.log.GlobalLogEntry;

import static org.junit.Assert.*;

/** Exercises only a private in-memory database, never the active bridge or system assignments. */
public class GlobalLogQuerySmokeTest {
    @Test public void currentUserLatestBoundedAndOriginalOptIn() {
        GetGlobalLogsCommand command = new GetGlobalLogsCommand();
        assertTrue(command.requiresPermissionCheck());
        assertTrue(command.requiresSingleThread());
        try (SQLiteDatabase db = SQLiteDatabase.create(null)) {
            db.execSQL("CREATE TABLE assignments(user INTEGER, category TEXT, hook TEXT, used INTEGER, \"new\" TEXT, \"old\" TEXT)");
            for (int i = 0; i < GlobalLogEntry.LIMIT + 10; i++)
                add(db, 10, "example.pkg", "Privacy.Hook" + i, i + 1, "", "private");
            add(db, 11, "other.user", "Privacy.Newer", 999999, "other", "other");
            add(db, 10, "example.pkg", AssignmentUtils.BAD_ASSIGNMENTS.get(0), 999998, "internal", "internal");
            add(db, 10, "example.pkg", "Privacy.Unused", -1, "unused", "unused");
            String longValue = new String(new char[GlobalLogEntry.VALUE_LIMIT + 10]).replace('\0', 'x');
            add(db, 10, "example.pkg", "Privacy.Latest", 999997, longValue, "private");
            add(db, 10, "example.pkg", "Setting:fixture", 999996, null, null);
            add(db, 10, "example.pkg", "Privacy.Nul", 999995, "abc" + '\0' + "def", "private");
            try (Cursor reports = GetGlobalLogsCommand.readLatest(db, 10, false)) {
                assertEquals(GlobalLogEntry.LIMIT + 1, reports.getCount());
                assertTrue(reports.moveToFirst());
                assertEquals("Privacy.Latest", reports.getString(1));
                assertEquals(GlobalLogEntry.VALUE_LIMIT, reports.getString(3).length());
                assertTrue(reports.isNull(4));
                assertEquals(1, reports.getInt(5));
                assertEquals(0, reports.getInt(6));
                assertTrue(reports.moveToNext());
                assertEquals("Setting:fixture", reports.getString(1));
                assertTrue(reports.isNull(3));
                assertTrue(reports.moveToNext());
                assertEquals("Privacy.Nul", reports.getString(1));
                assertEquals("abc", reports.getString(3));
                assertEquals(1, reports.getInt(5));
                assertTrue(reports.moveToNext());
                assertEquals("", reports.getString(3));
                while (reports.moveToNext()) {
                    assertEquals("example.pkg", reports.getString(0));
                    assertTrue(reports.getString(1).startsWith("Privacy.Hook"));
                    assertTrue(reports.isNull(4));
                }
            }
            try (Cursor reports = GetGlobalLogsCommand.readLatest(db, 10, true)) {
                assertTrue(reports.moveToFirst());
                assertEquals("private", reports.getString(4));
            }
            try (Cursor reports = GetGlobalLogsCommand.readLatest(db, 11, false)) {
                assertEquals(1, reports.getCount());
                assertTrue(reports.moveToFirst());
                assertEquals("other.user", reports.getString(0));
            }
        }
    }

    private static void add(SQLiteDatabase db, int user, String app, String hook, long used,
                            String effective, String original) {
        ContentValues values = new ContentValues();
        values.put("user", user); values.put("category", app); values.put("hook", hook);
        values.put("used", used); values.put("new", effective); values.put("old", original);
        db.insertOrThrow("assignments", null, values);
    }
}
