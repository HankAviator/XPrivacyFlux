package eu.faircode.xlua.x.xlua.log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** One latest recorded usage report, not a chronological invocation. */
public final class GlobalLogEntry {
    public static final int LIMIT = 500;
    public static final int VALUE_LIMIT = 4096;
    public final String packageName;
    public final String appLabel;
    public final String hookId;
    public final long used;
    public final String effective;
    public final String original;
    public final boolean effectiveTruncated;
    public final boolean originalTruncated;

    public GlobalLogEntry(String packageName, String hookId, long used,
                          String effective, String original,
                          boolean effectiveTruncated, boolean originalTruncated) {
        this(packageName, packageName, hookId, used, effective, original, effectiveTruncated, originalTruncated);
    }

    public GlobalLogEntry(String packageName, String appLabel, String hookId, long used,
                          String effective, String original,
                          boolean effectiveTruncated, boolean originalTruncated) {
        this.packageName = packageName;
        this.appLabel = appLabel;
        this.hookId = hookId;
        this.used = used;
        this.effective = effective;
        this.original = original;
        this.effectiveTruncated = effectiveTruncated;
        this.originalTruncated = originalTruncated;
    }

    public static final Comparator<GlobalLogEntry> NEWEST_FIRST =
            Comparator.comparingLong((GlobalLogEntry row) -> row.used).reversed()
                    .thenComparing(row -> row.packageName).thenComparing(row -> row.hookId);

    public static final int FIELD_TIME = 1;
    public static final int FIELD_EFFECTIVE = 2;
    public static final int FIELD_ORIGINAL = 4;
    public static final int DEFAULT_FIELDS = FIELD_TIME | FIELD_EFFECTIVE;
    public static final int ALL_FIELDS = DEFAULT_FIELDS | FIELD_ORIGINAL;

    // Identity is always shown; additional fields can be independently selected.
    public static boolean hasField(int fields, int field) {
        return (fields & field) != 0;
    }

    private static boolean contains(String haystack, String needle) {
        return haystack != null && haystack.toLowerCase(Locale.ROOT).contains(needle);
    }

    public static List<GlobalLogEntry> filter(List<GlobalLogEntry> source, String query,
                                               long since, boolean capturedOnly, int fields) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<GlobalLogEntry> result = new ArrayList<>();
        for (GlobalLogEntry row : source) {
            if (row.used < since || (capturedOnly && row.effective == null)) continue;
            if (needle.isEmpty() || contains(row.packageName, needle) || contains(row.appLabel, needle) || contains(row.hookId, needle)
                    || (hasField(fields, FIELD_EFFECTIVE) && contains(row.effective, needle))
                    || (hasField(fields, FIELD_ORIGINAL) && contains(row.original, needle))) {
                result.add(row);
            }
        }
        result.sort(NEWEST_FIRST);
        return result;
    }

    /**
     * JSON avoids spreadsheet formula injection and preserves null versus empty strings.
     * A JSON null means no value was captured (the underlying report cannot distinguish nil).
     * Truncated values carry an explicit flag. Hidden fields are omitted, including originals.
     */
    public static JSONObject export(List<GlobalLogEntry> rows, int fields, boolean limitReached)
            throws JSONException {
        JSONObject document = new JSONObject();
        document.put("kind", "latest_hook_usage");
        document.put("snapshot_limit", LIMIT);
        document.put("snapshot_limit_reached", limitReached);
        document.put("null_meaning", "No value captured; may also represent a Lua nil");
        JSONArray records = new JSONArray();
        for (GlobalLogEntry row : rows) {
            JSONObject item = new JSONObject();
            item.put("app", row.packageName);
            item.put("app_label", row.appLabel);
            item.put("hook", row.hookId);
            if (hasField(fields, FIELD_TIME)) item.put("used_epoch_ms", row.used);
            if (hasField(fields, FIELD_EFFECTIVE)) {
                item.put("effective", row.effective == null ? JSONObject.NULL : row.effective);
                item.put("effective_truncated", row.effectiveTruncated);
            }
            if (hasField(fields, FIELD_ORIGINAL)) {
                item.put("original", row.original == null ? JSONObject.NULL : row.original);
                item.put("original_truncated", row.originalTruncated);
            }
            records.put(item);
        }
        document.put("records", records);
        return document;
    }
}
