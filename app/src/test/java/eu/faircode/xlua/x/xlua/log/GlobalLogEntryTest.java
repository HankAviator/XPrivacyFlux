package eu.faircode.xlua.x.xlua.log;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static eu.faircode.xlua.x.xlua.log.GlobalLogEntry.*;
import static org.junit.Assert.*;

public class GlobalLogEntryTest {
    private final GlobalLogEntry missing = new GlobalLogEntry("a.pkg", "Alpha",
            "Privacy.Identifier", 100, null, "PRIVATE", false, false);
    private final GlobalLogEntry empty = new GlobalLogEntry("b.pkg", "Beta",
            "Privacy.Model", 200, "", "SECRET", false, false);
    private final GlobalLogEntry text = new GlobalLogEntry("c.pkg", "Camera",
            "Privacy.IMEI", 300, "=1+2\n\"value\"\\path", "SECRET", true, false);

    @Test public void searchIsLocaleStableAndOmittedOriginalsAreNotSearchable() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            List<GlobalLogEntry> source = Arrays.asList(missing, empty, text);
            assertEquals(Arrays.asList(text), filter(source, "imei", 0, false, DEFAULT_FIELDS));
            assertEquals(Arrays.asList(missing), filter(source, "identifier", 0, false, DEFAULT_FIELDS));
            assertEquals(Arrays.asList(text), filter(source, "camera", 0, false, DEFAULT_FIELDS));
            assertTrue(filter(source, "secret", 0, false, DEFAULT_FIELDS).isEmpty());
            assertEquals(Arrays.asList(text, empty), filter(source, "secret", 0, false, ALL_FIELDS));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test public void filterByTimeCapturedValueAndNewestFirstPreservesEmptyString() {
        List<GlobalLogEntry> source = Arrays.asList(missing, empty, text);
        assertEquals(Arrays.asList(text, empty, missing), filter(source, "", 0, false, DEFAULT_FIELDS));
        assertEquals(Arrays.asList(text, empty), filter(source, "", 0, true, DEFAULT_FIELDS));
        assertEquals(Arrays.asList(text), filter(source, "", 201, false, DEFAULT_FIELDS));
        assertTrue(filter(source, "value", 0, false, FIELD_TIME).isEmpty());
    }

    @Test public void jsonExportsOnlySelectedFieldsAndPreservesEscapingAndNulls() throws Exception {
        List<GlobalLogEntry> source = Arrays.asList(missing, empty, text);
        JSONObject document = new JSONObject(export(source, DEFAULT_FIELDS, true).toString());
        assertTrue(document.getBoolean("snapshot_limit_reached"));
        JSONArray rows = document.getJSONArray("records");
        assertEquals(3, rows.length());
        assertTrue(rows.getJSONObject(0).isNull("effective"));
        assertEquals("", rows.getJSONObject(1).getString("effective"));
        assertEquals(text.effective, rows.getJSONObject(2).getString("effective"));
        assertTrue(rows.getJSONObject(2).getBoolean("effective_truncated"));
        for (int i = 0; i < rows.length(); i++) {
            assertFalse(rows.getJSONObject(i).has("original"));
            assertFalse(rows.getJSONObject(i).has("original_truncated"));
        }
        assertFalse(document.toString().contains("PRIVATE"));
        assertFalse(document.toString().contains("SECRET"));
        JSONObject originalOnly = export(Arrays.asList(text), FIELD_ORIGINAL, false)
                .getJSONArray("records").getJSONObject(0);
        assertFalse(originalOnly.has("effective"));
        assertFalse(originalOnly.has("used_epoch_ms"));
        assertEquals("SECRET", originalOnly.getString("original"));
        assertEquals("c.pkg", originalOnly.getString("app"));
        assertEquals("Privacy.IMEI", originalOnly.getString("hook"));
    }
}
