package eu.faircode.xlua.x.xlua.settings.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.os.Bundle;
import android.os.Parcel;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import eu.faircode.xlua.BuildConfig;
import eu.faircode.xlua.DebugUtil;
import eu.faircode.xlua.api.xstandard.interfaces.IJsonSerial;
import eu.faircode.xlua.x.Str;
import eu.faircode.xlua.x.data.utils.ListUtil;
import eu.faircode.xlua.x.ui.adapters.hooks.elements.XHook;
import eu.faircode.xlua.x.xlua.LibUtil;
import eu.faircode.xlua.x.xlua.hook.AssignmentPacket;

public class XBackup implements IJsonSerial {
    private final String TAG = LibUtil.generateTag(XBackup.class);

    //Make it options to encode / PGP / Encrypt, later (low on list to do)
    public static final String FIELD_NAME = "name";
    public static final String FIELD_APP_VERSION = "appVersion";
    public static final String FIELD_DATE = "date";

    public static final String FIELD_DEFINITION = "definition";
    public static final String FIELD_SCRIPT = "script";

    public static final String FIELD_ASSIGNMENTS = "assignment";
    public static final String FIELD_SETTINGS = "setting";

    private String name;
    private String appVersion;
    private long date;

    public boolean dropOld = false;

    private final List<XHook> definitions = new ArrayList<>();
    private final List<XScript> scripts = new ArrayList<>();
    private final List<AssignmentPacket> assignments = new ArrayList<>();
    private final List<SettingPacket> settings = new ArrayList<>();

    public String getName() { return name; }
    public String getAppVersion() { return appVersion;  }
    public long getDate() { return date; }

    // Add these getter methods to XBackup.java

    // Getters
    public List<XHook> getDefinitions() { return definitions; }
    public List<XScript> getScripts() { return scripts; }
    public List<AssignmentPacket> getAssignments() { return assignments; }
    public List<SettingPacket> getSettings() { return settings; }

    // Setter for name since dialog needs to set it
    public void setName(String name) { this.name = name; }
    public void setDate(long date) { this.date = date; }
    public void setAppVersion(String version) { this.appVersion = version; }

    // Utility count methods (optional, if you want to use them)
    public int getDefinitionsCount() { return ListUtil.size(definitions); }
    public int getScriptsCount() { return ListUtil.size(scripts); }
    public int getAssignmentsCount() { return ListUtil.size(assignments); }
    public int getSettingsCount() { return ListUtil.size(settings); }

    // Utility clear methods
    public void clearDefinitions() { definitions.clear(); }
    public void clearScripts() { scripts.clear(); }
    public void clearAssignments() { assignments.clear(); }
    public void clearSettings() { settings.clear(); }

    // Add/Remove methods (optional, for finer control)
    public void addDefinition(XHook hook) { if (hook != null) definitions.add(hook); }
    public void addScript(XScript script) { if (script != null) scripts.add(script); }
    public void addAssignment(AssignmentPacket assignment) { if (assignment != null) assignments.add(assignment); }
    public void addSetting(SettingPacket setting) { if (setting != null) settings.add(setting); }

    // Validation helper (used by dialog to check if content exists)
    public boolean hasContent() { return ListUtil.isValid(definitions) || ListUtil.isValid(scripts) || ListUtil.isValid(assignments) || ListUtil.isValid(settings); }

    public XBackup() { }
    public XBackup(Parcel in) {  }

    public void reset() {
        this.name = null;
        this.appVersion = null;
        this.date = 0;
        this.definitions.clear();
        this.scripts.clear();
        this.assignments.clear();
        this.settings.clear();
    }

    public void copyFrom(XBackup from) {
        if(from != null) {
            this.name = from.name;
            this.appVersion = from.appVersion;
            this.date = from.date;
            this.dropOld = from.dropOld;
            ListUtil.addAll(this.definitions, from.definitions, true);
            ListUtil.addAll(this.scripts, from.scripts, true);
            ListUtil.addAll(this.assignments, from.assignments, true);
            ListUtil.addAll(this.settings, from.settings, true);
            if(DebugUtil.isDebug())
                Log.d(TAG, Str.fm("Backup Copied!\n > From:([%s])\n > This:([%s])",
                        Str.toStringOrNull(Str.noNL(from.dumpLog())),
                        Str.toStringOrNull(Str.noNL(dumpLog()))));
        }
    }

    /**
     * Creates a new XBackup instance containing only the specified lists
     */
    public XBackup createFilteredCopy(boolean includeDefinitions,
                                      boolean includeScripts,
                                      boolean includeAssignments,
                                      boolean includeSettings) {
        XBackup filtered = new XBackup();
        filtered.name = Str.ensureIsNotNullOrDefault(this.name, "null");
        filtered.appVersion = Str.ensureIsNotNullOrDefault(this.appVersion, "null-version");
        filtered.date = this.date;
        filtered.dropOld = this.dropOld;

        if (includeDefinitions && ListUtil.isValid(definitions))
            filtered.definitions.addAll(definitions);

        if (includeScripts && ListUtil.isValid(scripts))
            filtered.scripts.addAll(scripts);

        if (includeAssignments && ListUtil.isValid(assignments))
            filtered.assignments.addAll(assignments);

        if (includeSettings && ListUtil.isValid(settings))
            filtered.settings.addAll(settings);

        if(DebugUtil.isDebug())
            Log.d(TAG, Str.fm("Filtering, Include Definitions (%s) Include Scripts (%s) Include Assignments (%s) Include Settings (%s).\n > Current Dump=([%s])\n > Copy Dump=([%s])",
                    includeDefinitions,
                    includeScripts,
                    includeAssignments,
                    includeSettings,
                    Str.toStringOrNull(Str.noNL(dumpLog())),
                    Str.toStringOrNull(Str.noNL(filtered.dumpLog()))));

        return filtered;
    }

    public String dumpLog() {
        return Str.fm(" Name [%s] App Version [%s] Data [%s] Definitions Count [%s] Scripts Count [%s] Assignment Count [%s] Settings Count [%s]",
                Str.ensureIsNotNullOrDefault(name, "null"),
                Str.ensureIsNotNullOrDefault(appVersion, "null-version"),
                String.valueOf(date),
                ListUtil.size(definitions),
                ListUtil.size(scripts),
                ListUtil.size(assignments),
                ListUtil.size(scripts));
    }

    @Override
    public String toJSON() throws JSONException { return toJSONObject().toString(2); }

    @Override
    public JSONObject toJSONObject() throws JSONException {
        JSONObject obj = new JSONObject();

        obj.put(FIELD_NAME, Str.getNonNullString(name, "null"));
        obj.put(FIELD_APP_VERSION, Str.getNonNullString(appVersion, BuildConfig.VERSION_NAME));
        obj.put(FIELD_DATE, date > 0 ? date : System.currentTimeMillis());
        if (!definitions.isEmpty()) {
            JSONArray rows = new JSONArray();
            for (XHook hook : definitions) rows.put(hook.toJSONObject());
            obj.put(FIELD_DEFINITION, rows);
        }
        if (!scripts.isEmpty()) {
            JSONArray rows = new JSONArray();
            for (XScript script : scripts) rows.put(script.toJSONObject());
            obj.put(FIELD_SCRIPT, rows);
        }
        if (!assignments.isEmpty()) {
            JSONArray rows = new JSONArray();
            for (AssignmentPacket assignment : assignments) rows.put(assignment.toJSONObject());
            obj.put(FIELD_ASSIGNMENTS, rows);
        }
        if (!settings.isEmpty()) {
            JSONArray rows = new JSONArray();
            for (SettingPacket setting : settings) rows.put(setting.toJSONObject());
            obj.put(FIELD_SETTINGS, rows);
        }
        return obj;
    }

    private static JSONArray rows(JSONObject obj, String key) throws JSONException {
        return obj.has(key) ? obj.getJSONArray(key) : new JSONArray();
    }

    private static String required(JSONObject row, String field) throws JSONException {
        Object value = row.get(field);
        if (!(value instanceof String) || ((String) value).trim().isEmpty())
            throw new JSONException("Invalid " + field);
        return (String) value;
    }

    private static void checkKey(Set<String> keys, JSONObject row, String field) throws JSONException {
        Object user = row.get("user");
        if (!(user instanceof Integer) || (int) user < 0)
            throw new JSONException("Invalid user");
        String key = new JSONArray().put(user).put(required(row, "category")).put(required(row, field)).toString();
        if (!keys.add(key)) throw new JSONException("Duplicate " + field);
    }

    @Override
    public void fromJSONObject(JSONObject obj) throws JSONException {
        reset();
        name = obj.optString(FIELD_NAME, "null");
        appVersion = obj.optString(FIELD_APP_VERSION, BuildConfig.VERSION_NAME);
        date = obj.optLong(FIELD_DATE, System.currentTimeMillis());
        Set<String> keys = new HashSet<>();
        JSONArray data = rows(obj, FIELD_SETTINGS);
        for (int i = 0; i < data.length(); i++) {
            JSONObject row = data.getJSONObject(i);
            checkKey(keys, row, "name");
            if (!(row.get("value") instanceof String)) throw new JSONException("Invalid setting value");
            SettingPacket setting = new SettingPacket();
            setting.fromJSONObject(row);
            settings.add(setting);
        }
        keys.clear();
        data = rows(obj, FIELD_ASSIGNMENTS);
        for (int i = 0; i < data.length(); i++) {
            JSONObject row = data.getJSONObject(i);
            checkKey(keys, row, "hook");
            AssignmentPacket assignment = new AssignmentPacket();
            assignment.fromJSONObject(row);
            if (assignment.getHookId() == null) throw new JSONException("Invalid assignment");
            assignments.add(assignment);
        }
        Map<String, String> sources = new HashMap<>();
        data = rows(obj, FIELD_SCRIPT);
        for (int i = 0; i < data.length(); i++) {
            JSONObject row = data.getJSONObject(i);
            String key = scriptKey(required(row, "name"));
            if (key.isEmpty() || sources.put(key, required(row, "code")) != null)
                throw new JSONException("Invalid or duplicate script");
            XScript script = new XScript();
            script.fromJSONObject(row);
            scripts.add(script);
        }
        keys.clear();
        data = rows(obj, FIELD_DEFINITION);
        for (int i = 0; i < data.length(); i++) {
            JSONObject row = data.getJSONObject(i);
            required(row, "collection");
            required(row, "name");
            String source = required(row, "luaScript");
            XHook hook = XHook.create(row);
            if (hook == null || !hook.isValid() || !keys.add(hook.getObjectId()))
                throw new JSONException("Invalid or duplicate definition");
            if (source.startsWith("@") || (!source.contains("\n") && source.endsWith(".lua"))) {
                source = sources.get(scriptKey(source));
                if (source == null) throw new JSONException("Missing Lua script");
            }
            hook.luaScript = source;
            definitions.add(hook);
        }
        if (settings.isEmpty() && definitions.isEmpty() && assignments.isEmpty())
            throw new JSONException("No data to restore");
    }

    private static String scriptKey(String name) {
        String key = name.trim();
        if (key.startsWith("@")) key = key.substring(1);
        return key.endsWith(".lua") ? key.substring(0, key.length() - 4) : key;
    }

    @Override
    public ContentValues createContentValues() { return null; }

    @Override
    public List<ContentValues> createContentValuesList() { return Collections.emptyList(); }

    @Override
    public void fromContentValuesList(List<ContentValues> contentValues) { }

    @Override
    public void fromContentValues(ContentValues contentValue) { }

    @Override
    public void fromCursor(Cursor cursor) { }

    @Override
    public Bundle toBundle() { return null; }

    @Override
    public void fromBundle(Bundle bundle) { }

    @Override
    public void fromParcel(Parcel in) { }

    @Override
    public void writeToParcel(Parcel dest, int flags) { }
}
