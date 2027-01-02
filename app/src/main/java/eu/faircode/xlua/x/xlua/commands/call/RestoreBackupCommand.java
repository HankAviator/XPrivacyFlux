package eu.faircode.xlua.x.xlua.commands.call;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import eu.faircode.xlua.XLegacyCore;
import eu.faircode.xlua.api.XProxyContent;
import eu.faircode.xlua.x.ui.adapters.hooks.elements.XHook;
import eu.faircode.xlua.x.xlua.commands.CallCommandHandlerEx;
import eu.faircode.xlua.x.xlua.commands.packet.CallPacket;
import eu.faircode.xlua.x.xlua.database.sql.SQLDatabase;
import eu.faircode.xlua.x.xlua.hook.AssignmentPacket;
import eu.faircode.xlua.x.xlua.settings.data.SettingPacket;
import eu.faircode.xlua.x.xlua.settings.data.XBackup;

/** One authenticated bridge call. Never span a transaction across Binder calls. */
public final class RestoreBackupCommand extends CallCommandHandlerEx {
    private static final String COMMAND = "restoreBackup";
    private static final int MAX_JSON = 16 * 1024 * 1024;
    private static final int MAX_REQUEST = 512 * 1024;

    public RestoreBackupCommand() {
        name = COMMAND;
        requiresPermissionCheck = true;
    }

    public static Bundle request(XBackup backup) throws Exception {
        byte[] json = backup.toJSONObject().toString().getBytes(StandardCharsets.UTF_8);
        if (json.length > MAX_JSON) throw new IOException("Backup too large");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
            gzip.write(json);
        }
        if (bytes.size() > MAX_REQUEST) throw new IOException("Backup too large");
        Bundle args = new Bundle();
        args.putByteArray("data", bytes.toByteArray());
        args.putBoolean("replace", backup.dropOld);
        return args;
    }

    public static Bundle call(Context context, Bundle args) {
        return XProxyContent.luaCall(context, COMMAND, args);
    }

    private static XBackup decode(Bundle args) throws Exception {
        byte[] data = args.getByteArray("data");
        if (data == null || data.length > MAX_REQUEST) throw new IOException();
        ByteArrayOutputStream json = new ByteArrayOutputStream();
        try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(data))) {
            byte[] chunk = new byte[8192];
            int count;
            while ((count = gzip.read(chunk)) != -1) {
                if (json.size() + count > MAX_JSON) throw new IOException();
                json.write(chunk, 0, count);
            }
        }
        XBackup backup = new XBackup();
        backup.fromJSONObject(new JSONObject(json.toString("UTF-8")));
        backup.dropOld = args.getBoolean("replace");
        return backup;
    }

    @Override
    public Bundle handle(CallPacket command) {
        SQLDatabase store = command.getDatabase();
        Bundle result = restore(store.getDatabase(), command.extras, store);
        // Reload only committed definitions, outside the DB lock (cache has its own lock).
        if (result.getBoolean("committed") && result.getBoolean("definitions"))
            XLegacyCore.initializeFromJsons(command.getContext(), store, true);
        return result;
    }

    public static Bundle restore(SQLiteDatabase db, Bundle args) {
        return restore(db, args, null);
    }

    private static Bundle restore(SQLiteDatabase db, Bundle args, SQLDatabase store) {
        Bundle result = new Bundle();
        XBackup backup;
        try {
            backup = decode(args);
        } catch (Exception invalid) {
            result.putBoolean("invalid", true);
            return result;
        }
        result.putBoolean("definitions", !backup.getDefinitions().isEmpty());
        // Decompress and validate before blocking any bridge readers.
        if (store != null) store.writeLock();
        try {
            return commit(db, backup, result);
        } finally {
            if (store != null) store.writeUnlock();
        }
    }

    private static Bundle commit(SQLiteDatabase db, XBackup backup, Bundle result) {
        db.beginTransaction();
        try {
            write(db, SettingPacket.TABLE_NAME, backup.getSettings(), SettingPacket::toContentValues, backup.dropOld, result);
            write(db, XHook.TABLE_NAME, backup.getDefinitions(), XHook::toContentValues, backup.dropOld, result);
            write(db, AssignmentPacket.TABLE_NAME, backup.getAssignments(), AssignmentPacket::toContentValues, backup.dropOld, result);
            db.setTransactionSuccessful();
        } catch (RuntimeException failed) {
            result.putBoolean("rolledBack", true);
            return result;
        } finally {
            db.endTransaction();
        }
        result.putBoolean("committed", true);
        return result;
    }

    private static <T> void write(SQLiteDatabase db, String table, List<T> rows,
                                  java.util.function.Function<T, ContentValues> values,
                                  boolean replace, Bundle progress) {
        if (rows.isEmpty()) return;
        progress.putString("table", table);
        progress.putInt("written", 0);
        progress.putInt("total", rows.size());
        if (replace) db.delete(table, null, null);
        int written = 0;
        for (T row : rows) {
            if (db.insertWithOnConflict(table, null, values.apply(row), SQLiteDatabase.CONFLICT_REPLACE) == -1)
                throw new IllegalStateException("Insert failed");
            progress.putInt("written", ++written);
        }
    }
}
