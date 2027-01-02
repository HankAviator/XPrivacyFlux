package eu.faircode.xlua.x.xlua.commands.query;

import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Binder;

import java.util.ArrayList;
import java.util.List;

import eu.faircode.xlua.BuildConfig;
import eu.faircode.xlua.api.XProxyContent;
import eu.faircode.xlua.x.xlua.commands.QueryCommandHandlerEx;
import eu.faircode.xlua.x.xlua.commands.packet.QueryPacket;
import eu.faircode.xlua.x.xlua.database.sql.SQLDatabase;
import eu.faircode.xlua.x.xlua.hook.AssignmentPacket;
import eu.faircode.xlua.x.xlua.hook.AssignmentUtils;
import eu.faircode.xlua.x.xlua.identity.UserIdentityUtils;
import eu.faircode.xlua.x.xlua.log.GlobalLogEntry;

/** Narrow, read-only manager query. Never exposes other users' assignments or unbounded dumps. */
public final class GetGlobalLogsCommand extends QueryCommandHandlerEx {
    public static final String COMMAND_NAME = "getGlobalLogs";
    private static final String[] COLUMNS = {"app", "hook", "used", "effective",
            "original", "effective_truncated", "original_truncated"};

    public GetGlobalLogsCommand() {
        name = COMMAND_NAME;
        requiresPermissionCheck = true;
        // Binder calling UID must remain the original caller, not an executor thread's UID.
        requiresSingleThread = true;
    }

    @Override
    public Cursor handle(QueryPacket data) {
        int caller = Binder.getCallingUid();
        String[] packages;
        long identity = Binder.clearCallingIdentity();
        try {
            packages = data.getContext().getPackageManager().getPackagesForUid(caller);
        } finally {
            Binder.restoreCallingIdentity(identity);
        }
        // The global snapshot is intentionally manager-only, in addition to the bridge signature check.
        boolean manager = false;
        if (packages != null) {
            for (String packageName : packages) {
                if (BuildConfig.APPLICATION_ID.equals(packageName)) manager = true;
            }
        }
        if (!manager) throw new SecurityException("Global logs require the manager");

        int userId = UserIdentityUtils.getUserId(caller);
        boolean includeOriginal = "1".equals(data.getSelectionAt(0));
        SQLDatabase db = data.getDatabase();
        if (db == null || !db.isOpen()) return null;
        return db.executeWithReadLock(() -> {
            if (!db.hasTable(AssignmentPacket.TABLE_NAME)) return new MatrixCursor(COLUMNS);
            return readLatest(db.getDatabase(), userId, includeOriginal);
        });
    }

    // Package-private for an isolated in-memory database test; callers cannot supply a user id to the bridge.
    static Cursor readLatest(SQLiteDatabase db, int userId, boolean includeOriginal) {
        String limit = String.valueOf(GlobalLogEntry.VALUE_LIMIT);
        String[] projection = {
                "substr(category,1,1024)", "substr(hook,1,1024)", "used",
                "substr(\"new\",1," + limit + ")",
                includeOriginal ? "substr(\"old\",1," + limit + ")" : "NULL",
                "length(\"new\")>" + limit + " OR instr(\"new\",char(0))>0",
                includeOriginal ? "length(\"old\")>" + limit + " OR instr(\"old\",char(0))>0" : "0"
        };
        StringBuilder where = new StringBuilder("user=? AND used>0 AND category IS NOT NULL AND length(hook)>3");
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(userId));
        // Exclude the same implementation-only filter hooks as the existing per-app Logs page.
        if (!AssignmentUtils.BAD_ASSIGNMENTS.isEmpty()) {
            where.append(" AND hook NOT IN (");
            for (String hook : AssignmentUtils.BAD_ASSIGNMENTS) {
                if (args.size() > 1) where.append(',');
                where.append('?');
                args.add(hook);
            }
            where.append(')');
        }
        MatrixCursor results = new MatrixCursor(COLUMNS);
        try (Cursor cursor = db.query(AssignmentPacket.TABLE_NAME, projection, where.toString(),
                args.toArray(new String[0]), null, null,
                "used DESC, category ASC, hook ASC", String.valueOf(GlobalLogEntry.LIMIT + 1))) {
            while (cursor.moveToNext()) {
                results.addRow(new Object[]{cursor.getString(0), cursor.getString(1), cursor.getLong(2),
                        cursor.getString(3), cursor.getString(4), cursor.getInt(5), cursor.getInt(6)});
            }
        }
        return results;
    }

    /** Null denotes an unavailable/failed bridge, unlike an empty successful result. */
    public static List<GlobalLogEntry> get(Context context, boolean includeOriginal) {
        try (Cursor cursor = XProxyContent.luaQuery(context, COMMAND_NAME,
                new String[]{includeOriginal ? "1" : "0"})) {
            if (cursor == null || cursor.getColumnIndex("effective") < 0) return null;
            List<GlobalLogEntry> rows = new ArrayList<>();
            while (rows.size() <= GlobalLogEntry.LIMIT && cursor.moveToNext()) {
                rows.add(new GlobalLogEntry(cursor.getString(0), cursor.getString(1), cursor.getLong(2),
                        cursor.getString(3), cursor.getString(4), cursor.getInt(5) != 0, cursor.getInt(6) != 0));
            }
            return rows;
        } catch (RuntimeException ignored) {
            // Do not write captured data or provider exception contents into diagnostics.
            return null;
        }
    }
}
