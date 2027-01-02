package eu.faircode.xlua;

import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import eu.faircode.xlua.x.xlua.commands.call.RestoreBackupCommand;
import eu.faircode.xlua.x.xlua.settings.data.XBackup;

import static org.junit.Assert.*;

public class BackupSmokeTest {
    private static final String SETTING = "{'user':0,'category':'example.app','name':'sample','value':'new'}";

    private XBackup backup(String text) throws Exception {
        XBackup backup = new XBackup();
        backup.fromJSONObject(new JSONObject(text));
        return backup;
    }

    private SQLiteDatabase database() {
        SQLiteDatabase db = SQLiteDatabase.create(null);
        db.execSQL("CREATE TABLE settings(user INTEGER, category TEXT, name TEXT, value TEXT, PRIMARY KEY(user,category,name))");
        db.execSQL("INSERT INTO settings VALUES(0,'example.app','original','old')");
        return db;
    }

    @Test public void exportRoundTripMergeAndReplace() throws Exception {
        XBackup saved = backup("{'setting':[" + SETTING + "]}");
        XBackup restored = backup(saved.toJSON());
        try (SQLiteDatabase db = database()) {
            assertTrue(RestoreBackupCommand.restore(db, RestoreBackupCommand.request(restored)).getBoolean("committed"));
            assertEquals(2, DatabaseUtils.queryNumEntries(db, "settings"));
            restored.dropOld = true;
            assertTrue(RestoreBackupCommand.restore(db, RestoreBackupCommand.request(restored)).getBoolean("committed"));
            assertEquals(1, DatabaseUtils.queryNumEntries(db, "settings"));
            assertEquals("new", DatabaseUtils.stringForQuery(db, "SELECT value FROM settings", null));
        }
    }

    @Test public void laterFailureRollsBackDeletesAndEarlierWrites() throws Exception {
        XBackup saved = backup("{'setting':[" + SETTING + "], 'assignment':[" +
                "{'user':0,'category':'example.app','hook':'test.first'}," +
                "{'user':0,'category':'example.app','hook':'test.fail'}]}");
        saved.dropOld = true;
        try (SQLiteDatabase db = database()) {
            db.execSQL("CREATE TABLE assignments(user,category,hook,installed,used,restricted,exception,old,new)");
            db.execSQL("CREATE TRIGGER fail BEFORE INSERT ON assignments WHEN NEW.hook='test.fail' " +
                    "BEGIN SELECT RAISE(ABORT,'forced failure'); END");
            Bundle result = RestoreBackupCommand.restore(db, RestoreBackupCommand.request(saved));
            assertFalse(result.getBoolean("committed"));
            assertTrue(result.getBoolean("rolledBack"));
            assertEquals(1, result.getInt("written"));
            assertEquals(0, DatabaseUtils.queryNumEntries(db, "assignments"));
            assertEquals("old", DatabaseUtils.stringForQuery(db, "SELECT value FROM settings", null));
        }
    }

    @Test public void resolvesScriptsAndLeavesUnselectedSectionsAlone() throws Exception {
        String definition = "{'definition':[{'collection':'Example','name':'Test','luaScript':'@example.lua'}]";
        try {
            backup(definition + "}");
            fail("Accepted a missing script");
        } catch (JSONException expected) { }
        XBackup saved = backup(definition + ",'script':[{'name':'example','code':'return true'}]}");
        saved.dropOld = true;
        try (SQLiteDatabase db = database()) {
            db.execSQL("CREATE TABLE hook(id TEXT PRIMARY KEY, definition TEXT)");
            Bundle result = RestoreBackupCommand.restore(db, RestoreBackupCommand.request(saved));
            assertTrue(result.getBoolean("committed"));
            String hook = DatabaseUtils.stringForQuery(db, "SELECT definition FROM hook", null);
            assertEquals("return true", new JSONObject(hook).getString("luaScript"));
            assertEquals("old", DatabaseUtils.stringForQuery(db, "SELECT value FROM settings", null));
        }
    }

    @Test public void invalidRowsCannotSilentlyDisappear() throws Exception {
        for (String invalid : new String[]{"null", "{}", SETTING, SETTING.replace("'new'", "null"),
                SETTING.replace("'user':0,", "")}) {
            try {
                backup("{'setting':[" + SETTING + "," + invalid + "]}");
                fail("Accepted a malformed or duplicate row");
            } catch (JSONException expected) { }
        }
        try (SQLiteDatabase db = database()) {
            Bundle request = new Bundle();
            request.putBoolean("replace", true);
            assertTrue(RestoreBackupCommand.restore(db, request).getBoolean("invalid"));
            assertEquals("old", DatabaseUtils.stringForQuery(db, "SELECT value FROM settings", null));
        }
    }
}
