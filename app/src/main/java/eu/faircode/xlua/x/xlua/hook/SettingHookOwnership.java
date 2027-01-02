package eu.faircode.xlua.x.xlua.hook;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import eu.faircode.xlua.x.ui.core.UserClientAppContext;
import eu.faircode.xlua.x.xlua.commands.call.AssignHooksCommand;
import eu.faircode.xlua.x.xlua.commands.query.GetSettingsExCommand;
import eu.faircode.xlua.x.xlua.settings.data.SettingPacket;
import eu.faircode.xlua.xposed.api101.LsposedScope;

/** Keep manual and pre-existing assignments independent of Setting Values edits. */
public final class SettingHookOwnership {
    private SettingHookOwnership() { }

    private static SharedPreferences store(Context context) {
        return context.getSharedPreferences("auto_assigned_hooks", Context.MODE_PRIVATE);
    }

    private static String key(int uid, String pkg) {
        return uid + ":" + pkg;
    }

    public static synchronized void update(Context context, int uid, String pkg,
                                           List<String> ids, boolean automatic) {
        SharedPreferences prefs = store(context);
        String key = key(uid, pkg);
        Set<String> owned = new HashSet<>(prefs.getStringSet(key, Collections.emptySet()));
        if (!(automatic ? owned.addAll(ids) : owned.removeAll(ids)))
            return;
        if (owned.isEmpty())
            prefs.edit().remove(key).apply();
        else
            prefs.edit().putStringSet(key, owned).apply();
    }

    static List<String> unused(Set<String> owned, List<String> required) {
        List<String> result = new ArrayList<>(owned);
        result.removeAll(required);
        return result;
    }

    // Called once after a successful delete batch, including Reset All.
    public static void afterDelete(Context context, UserClientAppContext app) {
        if (app == null || app.isGlobal() || app.appUid <= 0)
            return;
        int uid = app.appUid;
        String pkg = app.appPackageName;
        Set<String> owned = store(context).getStringSet(key(uid, pkg), Collections.emptySet());
        if (!owned.isEmpty()) {
            List<SettingPacket> settings = GetSettingsExCommand.get(context, true, uid, pkg,
                    GetSettingsExCommand.FLAG_ONE);
            // The query includes the complete settings catalog. An empty response
            // indicates that the bridge failed, not that every value was deleted.
            if (settings == null || settings.isEmpty())
                return;
            List<String> remaining = new ArrayList<>();
            for (SettingPacket setting : settings)
                if (setting.value != null)
                    remaining.add(setting.name);
            List<String> remove = unused(owned, HooksSettingsGlobal.getHookIdsForSettingGroups(
                    context, uid, pkg, remaining));
            if (!remove.isEmpty()) {
                AssignHooksCommand.call(context, AssignmentsPacket.create(uid, pkg, remove, true, false));
                return;
            }
        }
        LsposedScope.synchronize(context, uid, pkg);
    }
}
