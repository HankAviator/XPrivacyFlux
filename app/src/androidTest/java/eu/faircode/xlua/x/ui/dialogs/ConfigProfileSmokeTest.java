package eu.faircode.xlua.x.ui.dialogs;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Process;
import android.os.SystemClock;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.widget.NestedScrollView;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import eu.faircode.xlua.R;
import eu.faircode.xlua.x.ui.activities.AdvancedSettingsActivity;
import eu.faircode.xlua.x.ui.adapters.SettingSmallAdapter;
import eu.faircode.xlua.x.ui.adapters.SettingsSearchAdapter;
import eu.faircode.xlua.x.ui.core.UserClientAppContext;
import eu.faircode.xlua.x.ui.core.view_registry.SharedRegistry;
import eu.faircode.xlua.x.ui.fragments.ConfUtils;
import eu.faircode.xlua.x.xlua.configs.AppProfile;
import eu.faircode.xlua.x.xlua.configs.PathDetails;
import eu.faircode.xlua.x.xlua.configs.XPConfig;
import eu.faircode.xlua.x.xlua.database.A_CODE;
import eu.faircode.xlua.x.xlua.settings.NameInformation;
import eu.faircode.xlua.x.xlua.settings.SettingHolder;
import eu.faircode.xlua.x.xlua.settings.data.SettingPacket;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Runs only against -Psmoke. All records and submissions are fixtures, not bridge data. */
public class ConfigProfileSmokeTest {
    private static final int ROWS = 80;
    private static final String FIXTURE_PACKAGE = "com.example.xpf.fixture";
    private final Instrumentation runner = InstrumentationRegistry.getInstrumentation();
    private final Context app = runner.getTargetContext();
    private final List<File> files = new ArrayList<>();
    private AdvancedSettingsActivity activity;

    @Before public void launch() {
        assumeTrue("Use -Psmoke", app.getPackageName().endsWith(".smoke"));
        activity = (AdvancedSettingsActivity) runner.startActivitySync(new Intent(app, AdvancedSettingsActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        runner.waitForIdleSync();
    }

    @After public void close() {
        if (activity != null) runner.runOnMainSync(activity::finish);
        for (File file : files) file.delete();
    }

    private List<SettingPacket> settings() {
        List<SettingPacket> records = new ArrayList<>();
        for (int i = 0; i < ROWS; i++)
            records.add(new SettingPacket("fixture.setting.identifier." + i, "Fixture value " + i));
        return records;
    }

    private XPConfig fixture() {
        XPConfig config = new XPConfig();
        config.name = "Fixture config";
        config.author = "Fixture author";
        config.version = "1.0";
        config.setTags(Collections.singletonList("custom"));
        config.settings.addAll(settings());
        for (int i = 0; i < ROWS; i++) config.hooks.add("Fixture.Hook." + i);
        return config;
    }

    private ConfigCreateDialog editor(XPConfig config, AtomicReference<XPConfig> saved) {
        return ConfigCreateDialog.create().setApp(Process.myUid(), FIXTURE_PACKAGE)
                .setConfigs(Collections.emptyList(), null, false).consumeFileConfig(config)
                .setConfigStore(record -> { saved.set(record); return A_CODE.SUCCESS; });
    }

    private ProfileDialog profile(AtomicReference<AppProfile> saved) {
        List<PathDetails> paths = new ArrayList<>();
        for (int i = 0; i < ROWS; i++)
            paths.add(new PathDetails("Fixture " + i, "/fixture/not-a-real-directory/" + i));
        UserClientAppContext client = new UserClientAppContext().setAppUid(Process.myUid())
                .setAppName("Fixture app").setAppPackageName(FIXTURE_PACKAGE);
        return ProfileDialog.create().setApp(client, paths).setSettingPackets(settings())
                .setProfileStore(record -> { saved.set(record); return A_CODE.SUCCESS; });
    }

    @Test public void configEditorSelectionAndSubmissionUseFixtureStore() {
        AtomicReference<XPConfig> saved = new AtomicReference<>();
        ConfigCreateDialog editor = editor(fixture(), saved);
        runner.runOnMainSync(() -> editor.showNow(activity.getSupportFragmentManager(), "editor"));
        runner.waitForIdleSync();
        AlertDialog dialog = (AlertDialog) editor.requireDialog();
        runner.runOnMainSync(() -> {
            ((EditText) dialog.findViewById(R.id.tiConfigName)).setText("");
            assertFalse(dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled());
            ((EditText) dialog.findViewById(R.id.tiConfigName)).setText("New fixture");
            assertTrue(dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled());
            dialog.findViewById(R.id.ivExpanderConfigSettings).performClick();
            dialog.findViewById(R.id.ivExpanderConfigHooks).performClick();
            dialog.findViewById(R.id.cbCheckSettingsBulk).performClick();
            dialog.findViewById(R.id.cbCheckHooksBulk).performClick();
            assertFalse(((CheckBox) dialog.findViewById(R.id.cbCheckSettingsBulk)).isChecked());
            assertFalse(((CheckBox) dialog.findViewById(R.id.cbCheckHooksBulk)).isChecked());
            ListView hooks = dialog.findViewById(R.id.listviewHooks);
            assertEquals(ROWS, hooks.getCount());
            hooks.setSelection(ROWS - 1);
            ((NestedScrollView) dialog.findViewById(R.id.dialogScroll)).fullScroll(View.FOCUS_DOWN);
        });
        runner.waitForIdleSync();
        runner.runOnMainSync(() -> {
            ListView hooks = dialog.findViewById(R.id.listviewHooks);
            assertEquals(ROWS - 1, hooks.getLastVisiblePosition());
            View last = hooks.getChildAt(ROWS - 1 - hooks.getFirstVisiblePosition());
            assertNotNull(last);
            hooks.performItemClick(last, ROWS - 1, hooks.getItemIdAtPosition(ROWS - 1));
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        });
        runner.waitForIdleSync();
        assertNotNull(saved.get());
        assertEquals("New fixture", saved.get().name);
        assertTrue(saved.get().settings.isEmpty());
        assertEquals(Collections.singletonList("Fixture.Hook." + (ROWS - 1)), saved.get().hooks);
    }

    @Test public void configAndProfileCancellationNeverWrites() {
        AtomicReference<XPConfig> configSaved = new AtomicReference<>();
        ConfigCreateDialog editor = editor(fixture(), configSaved);
        runner.runOnMainSync(() -> editor.showNow(activity.getSupportFragmentManager(), "cancel-config"));
        runner.waitForIdleSync();
        runner.runOnMainSync(() -> ((AlertDialog) editor.requireDialog())
                .getButton(AlertDialog.BUTTON_NEGATIVE).performClick());
        runner.waitForIdleSync();
        assertNull(configSaved.get());

        AtomicReference<AppProfile> profileSaved = new AtomicReference<>();
        ProfileDialog profile = profile(profileSaved);
        runner.runOnMainSync(() -> profile.showNow(activity.getSupportFragmentManager(), "cancel-profile"));
        runner.waitForIdleSync();
        runner.runOnMainSync(() -> {
            AlertDialog dialog = (AlertDialog) profile.requireDialog();
            ((EditText) dialog.findViewById(R.id.tiProfileName)).setText("Unsubmitted");
            assertTrue(dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled());
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        });
        runner.waitForIdleSync();
        assertNull(profileSaved.get());
    }

    @Test public void configEditorRetainsSelectionAndInputAcrossRotation() {
        AtomicReference<XPConfig> saved = new AtomicReference<>();
        ConfigCreateDialog editor = editor(fixture(), saved);
        runner.runOnMainSync(() -> editor.showNow(activity.getSupportFragmentManager(), "rotate-config"));
        runner.waitForIdleSync();
        AlertDialog dialog = (AlertDialog) editor.requireDialog();
        AtomicInteger original = new AtomicInteger();
        AtomicInteger target = new AtomicInteger();
        runner.runOnMainSync(() -> {
            ((EditText) dialog.findViewById(R.id.tiConfigName)).setText("Rotated config");
            dialog.findViewById(R.id.ivExpanderConfigHooks).performClick();
            dialog.findViewById(R.id.cbCheckHooksBulk).performClick();
            original.set(activity.getRequestedOrientation());
            target.set(activity.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE
                    ? Configuration.ORIENTATION_PORTRAIT : Configuration.ORIENTATION_LANDSCAPE);
            activity.setRequestedOrientation(target.get() == Configuration.ORIENTATION_LANDSCAPE
                    ? ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        });
        try {
            awaitOrientation(target.get());
            runner.runOnMainSync(() -> {
                assertSame(dialog, editor.requireDialog());
                assertEquals("Rotated config", ((EditText) dialog.findViewById(R.id.tiConfigName)).getText().toString());
                assertFalse(((CheckBox) dialog.findViewById(R.id.cbCheckHooksBulk)).isChecked());
                assertEquals(View.VISIBLE, dialog.findViewById(R.id.listviewHooks).getVisibility());
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
            });
            runner.waitForIdleSync();
            assertNull(saved.get());
        } finally {
            runner.runOnMainSync(() -> activity.setRequestedOrientation(original.get()));
        }
    }

    @Test public void profileRetainsSelectionAndNameAcrossRotation() {
        AtomicReference<AppProfile> saved = new AtomicReference<>();
        ProfileDialog profile = profile(saved);
        runner.runOnMainSync(() -> profile.showNow(activity.getSupportFragmentManager(), "profile"));
        runner.waitForIdleSync();
        AlertDialog dialog = (AlertDialog) profile.requireDialog();
        AtomicInteger original = new AtomicInteger();
        AtomicInteger target = new AtomicInteger();
        runner.runOnMainSync(() -> {
            assertFalse(dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled());
            ((EditText) dialog.findViewById(R.id.tiProfileName)).setText("Rotated fixture");
            ((EditText) dialog.findViewById(R.id.tiProfileDescription)).setText("Pure fixture");
            dialog.findViewById(R.id.ivExpanderProfileSettings).performClick();
            dialog.findViewById(R.id.cbCheckSettingsBulk).performClick();
            ListView directories = dialog.findViewById(R.id.listviewDirectories);
            assertEquals(ROWS, directories.getCount());
            directories.setItemChecked(0, false);
            original.set(activity.getRequestedOrientation());
            target.set(activity.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE
                    ? Configuration.ORIENTATION_PORTRAIT : Configuration.ORIENTATION_LANDSCAPE);
            activity.setRequestedOrientation(target.get() == Configuration.ORIENTATION_LANDSCAPE
                    ? ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        });
        try {
            awaitOrientation(target.get());
            runner.runOnMainSync(() -> {
                assertSame(dialog, profile.requireDialog());
                assertEquals("Rotated fixture", ((EditText) dialog.findViewById(R.id.tiProfileName)).getText().toString());
                assertEquals("Pure fixture", ((EditText) dialog.findViewById(R.id.tiProfileDescription)).getText().toString());
                assertFalse(((ListView) dialog.findViewById(R.id.listviewDirectories)).isItemChecked(0));
                assertFalse(((CheckBox) dialog.findViewById(R.id.cbCheckSettingsBulk)).isChecked());
                NestedScrollView scroll = dialog.findViewById(R.id.dialogScroll);
                assertTrue(scroll.canScrollVertically(1) || scroll.canScrollVertically(-1));
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            });
            runner.waitForIdleSync();
            assertNotNull(saved.get());
            assertEquals("Rotated fixture", saved.get().name);
            assertEquals(ROWS - 1, saved.get().fileBackups.size());
            assertTrue(saved.get().config.settings.isEmpty());
        } finally {
            runner.runOnMainSync(() -> activity.setRequestedOrientation(original.get()));
        }
    }

    private void awaitOrientation(int target) {
        AtomicInteger current = new AtomicInteger();
        long deadline = SystemClock.elapsedRealtime() + 10000;
        do {
            runner.waitForIdleSync();
            runner.runOnMainSync(() -> current.set(activity.getResources().getConfiguration().orientation));
            if (current.get() == target) return;
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < deadline);
        assertEquals("Device did not rotate", target, current.get());
    }

    @Test public void longListsAtLargeFontSizeHaveNestedScrollHandoffAndReadableRows() {
        runner.runOnMainSync(() -> {
            Configuration config = new Configuration(activity.getResources().getConfiguration());
            config.fontScale = 1.5f;
            Context scaled = new ContextThemeWrapper(activity.createConfigurationContext(config), R.style.AppThemeLight);
            float density = scaled.getResources().getDisplayMetrics().density;
            for (int layout : new int[]{R.layout.create_config_dialog, R.layout.profile_dialog}) {
                NestedScrollView outer = (NestedScrollView) LayoutInflater.from(scaled).inflate(layout, null);
                ListView list = outer.findViewById(R.id.listviewSettings);
                list.setAdapter(new SettingSmallAdapter(scaled, settings(), new SharedRegistry(), () -> {}));
                outer.measure(View.MeasureSpec.makeMeasureSpec(Math.round(320 * density), View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(Math.round(360 * density), View.MeasureSpec.EXACTLY));
                outer.layout(0, 0, outer.getMeasuredWidth(), outer.getMeasuredHeight());
                assertTrue(outer.canScrollVertically(1));
                assertEquals(ROWS, list.getCount());
                assertTrue(list.isNestedScrollingEnabled());
                assertTrue(list.canScrollVertically(1));
                View row = list.getChildAt(0);
                assertNotNull(row);
                TextView name = row.findViewById(R.id.tvSettingName);
                CheckBox check = row.findViewById(R.id.cbSetting);
                assertTrue(name.getRight() <= check.getLeft());
                assertTrue(check.getHeight() >= Math.round(48 * density));
                // A nested list reports scroll it could not consume to the outer form.
                outer.scrollTo(0, 0);
                assertTrue(list.startNestedScroll(View.SCROLL_AXIS_VERTICAL));
                assertTrue(list.dispatchNestedScroll(0, 0, 0, Math.round(60 * density), null));
                list.stopNestedScroll();
                assertTrue(outer.getScrollY() > 0);
                list.setSelection(ROWS - 1);
                // Detached fixture views have no window traversal to apply the pending selection.
                list.measure(View.MeasureSpec.makeMeasureSpec(list.getWidth(), View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(list.getHeight(), View.MeasureSpec.EXACTLY));
                list.layout(list.getLeft(), list.getTop(), list.getRight(), list.getBottom());
                assertEquals(ROWS - 1, list.getLastVisiblePosition());
            }
        });
    }

    @Test public void settingsSearchMatchesDescriptionsAndContainersInTurkish() throws Exception {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            SettingHolder byDescription = new SettingHolder(NameInformation.createRaw("device.model"),
                    "fixture", "Device Model Identifier");
            SettingHolder byContainer = new SettingHolder(NameInformation.createRaw("fixture.container"),
                    "fixture", null) {
                @Override public String getContainerName() {
                    return "Identifier Inventory";
                }
            };
            SettingHolder noMatch = new SettingHolder(NameInformation.createRaw("fixture.other"),
                    "fixture", null);
            List<SettingHolder> candidates = new ArrayList<>();
            candidates.add(byDescription);
            candidates.add(byContainer);
            candidates.add(noMatch);
            CountDownLatch filtered = new CountDownLatch(1);
            AtomicReference<SettingsSearchAdapter> adapter = new AtomicReference<>();
            runner.runOnMainSync(() -> {
                adapter.set(new SettingsSearchAdapter(app, candidates, new ArrayList<>()));
                adapter.get().getFilter().filter("Identifier", count -> filtered.countDown());
            });
            assertTrue(filtered.await(5, TimeUnit.SECONDS));
            runner.runOnMainSync(() -> {
                assertEquals(2, adapter.get().getCount());
                assertSame(byDescription, adapter.get().getItem(0));
                assertSame(byContainer, adapter.get().getItem(1));
            });
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test public void pickerCancellationInvalidImportValidImportAndExport() throws Exception {
        XPConfig data = fixture();
        File valid = file(data.toJSONString());
        File invalid = file("not a JSON configuration");
        File missingName = file("{}");
        File malformedFields = file("{\"name\":\"Wrong\",\"hooks\":\"not-an-array\"}");
        File nativeFields = file("{\"name\":\"Native fixture\",\"settings\":{\"example\":\"value\"},\"hooks\":[\"Fixture.Hook\"]}");
        XPConfig previousExport = fixture();
        previousExport.name = "Older, substantially longer fixture configuration";
        previousExport.hooks.add("Fixture.Hook.LegacyTail");
        File exported = file(previousExport.toJSONString());
        long expectedExportSize = data.toJSONString().getBytes(StandardCharsets.UTF_8).length;
        assertTrue("Fixture must start longer than the replacement", exported.length() > expectedExportSize);
        File trailingContent = file(data.toJSONString() + " corrupt tail");
        assertNull(ConfUtils.readConfigFromUri(app, Uri.fromFile(trailingContent)));
        XPConfig nativeConfig = ConfUtils.readConfigFromUri(app, Uri.fromFile(nativeFields));
        assertNotNull(nativeConfig);
        assertEquals(1, nativeConfig.settings.size());
        assertEquals(Collections.singletonList("Fixture.Hook"), nativeConfig.hooks);
        assertNull(ConfUtils.readConfigFromUri(app, Uri.fromFile(invalid)));
        assertNull(ConfUtils.readConfigFromUri(app, Uri.fromFile(missingName)));
        assertNull(ConfUtils.readConfigFromUri(app, Uri.fromFile(malformedFields)));
        assertEquals(Intent.ACTION_GET_CONTENT, ConfUtils.createOpenConfigIntent().getAction());
        Intent save = ConfUtils.createSaveConfigIntent(data.name);
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, save.getAction());
        assertEquals(data.name + ".json", save.getStringExtra(Intent.EXTRA_TITLE));

        AtomicInteger importLookups = new AtomicInteger();
        ConfigDialog manager = ConfigDialog.create().setApp(Process.myUid(), FIXTURE_PACKAGE)
                .setImportConfigSource(() -> {
                    importLookups.incrementAndGet();
                    return Collections.singletonList(data);
                });
        manager.internalSetConfigs(Collections.singletonList(data), data.name);
        runner.runOnMainSync(() -> manager.showNow(activity.getSupportFragmentManager(), "manager"));
        runner.waitForIdleSync();
        AlertDialog dialog = (AlertDialog) manager.requireDialog();

        // Intercept the chooser at the activity-launch boundary so no real files are exposed.
        Instrumentation.ActivityMonitor monitor = runner.addMonitor(new IntentFilter(Intent.ACTION_CHOOSER),
                new Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null), true);
        try {
            runner.runOnMainSync(() -> dialog.findViewById(R.id.btnFromFile).performClick());
            runner.waitForIdleSync();
            assertEquals(1, monitor.getHits());
            runner.runOnMainSync(() -> dialog.findViewById(R.id.btnToFile).performClick());
            runner.waitForIdleSync();
            assertEquals(2, monitor.getHits());
        } finally {
            runner.removeMonitor(monitor);
        }
        String editorTag = activity.getString(R.string.title_config_modify);
        runner.runOnMainSync(() -> {
            assertNull(activity.getSupportFragmentManager().findFragmentByTag(editorTag));
            assertEquals(data.name, manager.getChecked().name);
            manager.onActivityResult(ConfUtils.REQUEST_OPEN_CONFIG, Activity.RESULT_OK,
                    new Intent().setData(Uri.fromFile(invalid)));
        });
        runner.waitForIdleSync();
        runner.runOnMainSync(() -> {
            assertNull(activity.getSupportFragmentManager().findFragmentByTag(editorTag));
            assertEquals(data.name, manager.getChecked().name);
            assertEquals(0, importLookups.get());
            manager.onActivityResult(ConfUtils.REQUEST_SAVE_CONFIG, Activity.RESULT_OK,
                    new Intent().setData(Uri.fromFile(exported)));
        });
        // Importing an existing config while the manager filters it out must still offer Update.
        CountDownLatch filtered = new CountDownLatch(1);
        runner.runOnMainSync(() -> {
            ListView configs = dialog.findViewById(R.id.lvConfigs);
            ((android.widget.Filterable) configs.getAdapter()).getFilter()
                    .filter("no matching config", count -> filtered.countDown());
        });
        assertTrue(filtered.await(5, TimeUnit.SECONDS));
        runner.waitForIdleSync();
        runner.runOnMainSync(() -> {
            assertEquals(0, ((ListView) dialog.findViewById(R.id.lvConfigs)).getCount());
            manager.onActivityResult(ConfUtils.REQUEST_OPEN_CONFIG, Activity.RESULT_OK,
                    new Intent().setData(Uri.fromFile(valid)));
        });
        runner.waitForIdleSync();
        runner.runOnMainSync(() -> {
            assertEquals(1, importLookups.get());
            ConfigCreateDialog imported = (ConfigCreateDialog) activity.getSupportFragmentManager().findFragmentByTag(editorTag);
            assertNotNull(imported);
            AlertDialog importedDialog = (AlertDialog) imported.requireDialog();
            assertEquals(data.name, ((EditText) importedDialog.findViewById(R.id.tiConfigName)).getText().toString());
            assertEquals(ROWS, ((ListView) importedDialog.findViewById(R.id.listviewHooks)).getCount());
            assertEquals(activity.getString(R.string.option_update),
                    importedDialog.getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
            importedDialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        });
        runner.waitForIdleSync();
        assertEquals("Overwrite must truncate stale JSON bytes", expectedExportSize, exported.length());
        XPConfig roundTrip = ConfUtils.readConfigFromUri(app, Uri.fromFile(exported));
        assertNotNull(roundTrip);
        assertEquals(data.name, roundTrip.name);
        assertEquals(data.hooks, roundTrip.hooks);
        assertEquals(ROWS, roundTrip.settings.size());
    }

    private File file(String contents) throws Exception {
        File file = File.createTempFile("xpf-fixture-", ".json", app.getCacheDir());
        files.add(file);
        try (FileOutputStream stream = new FileOutputStream(file)) {
            stream.write(contents.getBytes(StandardCharsets.UTF_8));
        }
        return file;
    }
}
