package eu.faircode.xlua.x.xlua.commands.call;

import android.content.Context;
import android.os.Bundle;
import android.util.Log;
import android.os.Process;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import eu.faircode.xlua.x.xlua.hook.SettingHookOwnership;
import eu.faircode.xlua.xposed.api101.LsposedScope;

import org.json.JSONObject;

import eu.faircode.xlua.DebugUtil;
import eu.faircode.xlua.api.XProxyContent;
import eu.faircode.xlua.x.Str;
import eu.faircode.xlua.x.xlua.LibUtil;
import eu.faircode.xlua.x.xlua.commands.CallCommandHandlerEx;
import eu.faircode.xlua.x.xlua.commands.packet.CallPacket;
import eu.faircode.xlua.x.xlua.database.A_CODE;
import eu.faircode.xlua.x.xlua.database.DatabaseHelpEx;
import eu.faircode.xlua.x.xlua.hook.AssignmentPacket;

public class PutAssignmentCommand extends CallCommandHandlerEx {
    private static final String TAG = LibUtil.generateTag(PutAssignmentCommand.class);

    public static final String COMMAND_NAME = "putAssignmentEx";
    public static final String FIELD_DATA = "raw";

    public PutAssignmentCommand() {
        name = COMMAND_NAME;
        requiresPermissionCheck = true;
    }

    @Override
    public Bundle handle(CallPacket commandData) throws Throwable {
        String json = commandData.getExtraString(FIELD_DATA);
        if(json == null || Str.isEmpty(json)) {
            Log.e(TAG, "Failed to put Assignment, JSON Data is null or empty!");
            return A_CODE.FAILED.toBundle();
        }

        try {
            //Init Cache or ?
            if(!DatabaseHelpEx.ensureTableIsReady_locked(AssignmentPacket.TABLE_INFO, commandData.getDatabase())) {
                Log.e(TAG, "Failed to Prepare Database! Table=" + AssignmentPacket.TABLE_NAME);
                return A_CODE.FAILED.toBundle();
            }

            AssignmentPacket val = new AssignmentPacket();
            val.fromJSONObject(new JSONObject(json));
            if(DebugUtil.isDebug())
                Log.d(TAG, Str.fm("Pushing (%s) Assignment: %s",
                        val.getObjectId(),
                        Str.toStringOrNull(Str.ensureNoDoubleNewLines(json))));

            if(Str.isEmpty(val.getHookId()))
                return A_CODE.FAILED.toBundle();

            boolean result = DatabaseHelpEx.insertItem(commandData.getDatabase(), AssignmentPacket.TABLE_NAME, val);
            if(DebugUtil.isDebug())
                Log.d(TAG, Str.fm("Hook [%s] was Pushed ? (%s)\nAssignment=%s",
                        val.getObjectId(),
                        result,
                        Str.ensureNoDoubleNewLines(Str.toStringOrNull(val))));

            return A_CODE.result(result).toBundle();
        }catch (Exception e) {
            Log.e(TAG, "Error Putting Assignment, Error=" + e);
            return A_CODE.FAILED.toBundle();
        }
    }

    public static A_CODE put(Context context, AssignmentPacket assignmentPacket) {
        try {
            Bundle send = new Bundle();
            String assignmentJson = assignmentPacket.toJSONString();
            if(DebugUtil.isDebug())
                Log.d(TAG, "Putting Assignment=" + Str.ensureNoDoubleNewLines(assignmentJson));

            send.putString(FIELD_DATA, assignmentJson);
            Bundle result = XProxyContent.luaCall(context, COMMAND_NAME, send);
            A_CODE code = A_CODE.fromBundle(result);
            if (A_CODE.isSuccessful(code)) afterImport(context, Collections.singletonList(assignmentPacket));
            return code;
        }catch (Exception e) {
            Log.e(TAG, "Failed to Put Assignment, Error=" + e);
            return A_CODE.FAILED;
        }
    }

    // Reconcile each package only once, after the entire transaction committed.
    public static void afterImport(Context context, List<AssignmentPacket> assignments) {
        Map<String, List<String>> byPackage = new HashMap<>();
        for (AssignmentPacket row : assignments) {
            if (row.getUserId(true) == Process.myUid() / 100000)
                byPackage.computeIfAbsent(row.getCategory(), ignored -> new ArrayList<>()).add(row.getHookId());
        }
        for (Map.Entry<String, List<String>> entry : byPackage.entrySet()) {
            String pkg = entry.getKey();
            try {
                int uid = context.getPackageManager().getPackageUid(pkg, 0);
                SettingHookOwnership.update(context, uid, pkg, entry.getValue(), false);
                LsposedScope.synchronize(context, uid, pkg);
            } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
                // A backup may include packages that are not installed on this device.
            }
        }
    }
}
