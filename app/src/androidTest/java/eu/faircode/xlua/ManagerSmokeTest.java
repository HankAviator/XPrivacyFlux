package eu.faircode.xlua;

import android.app.Dialog;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.view.LayoutInflater;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Build;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import androidx.lifecycle.Lifecycle;
import eu.faircode.xlua.x.ui.dialogs.TaskProgressDialog;

import eu.faircode.xlua.x.ui.activities.AdvancedSettingsActivity;
import eu.faircode.xlua.x.ui.dialogs.LogDialog;
import eu.faircode.xlua.x.xlua.hook.AssignmentPacket;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class ManagerSmokeTest {
    private final Instrumentation runner = InstrumentationRegistry.getInstrumentation();
    private final Context app = runner.getTargetContext();
    private ActivityBase activity;

    @Before public void isolatedPackage() {
        assumeTrue("Use -Psmoke to isolate manager preferences", app.getPackageName().endsWith(".smoke"));
    }

    private void launch(Class<? extends ActivityBase> screen, String theme, boolean monet) {
        PreferenceManager.getDefaultSharedPreferences(app).edit().putString("theme", theme)
                .putBoolean("monet_enabled", monet).commit();
        activity = (ActivityBase) runner.startActivitySync(new Intent(app, screen)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        runner.waitForIdleSync();
    }

    @After public void close() {
        if (activity != null) runner.runOnMainSync(activity::finish);
    }

    // Only capture fixture screens, never a user's apps, desktop or notifications.
    private void capture(View view, String name) {
        if (!"true".equals(InstrumentationRegistry.getArguments().getString("screenshots"))) return;
        Bitmap image = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(image));
        try (FileOutputStream stream = app.openFileOutput(name + ".png", Context.MODE_PRIVATE)) {
            assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, stream));
        } catch (IOException e) {
            throw new AssertionError(e);
        } finally {
            image.recycle();
        }
    }

    @Test public void failedProgressStaysFailedAcrossResume() throws Exception {
        launch(AdvancedSettingsActivity.class, "dark", false);
        CountDownLatch finished = new CountDownLatch(1);
        AtomicInteger runs = new AtomicInteger();
        TaskProgressDialog progress = TaskProgressDialog.create().setCancelableFlag(false)
                .addTask("Restore", callback -> {
                    runs.incrementAndGet();
                    callback.updateDetail("Rolled back");
                    return false;
                }).setCompletionListener(results -> finished.countDown());
        runner.runOnMainSync(() -> activity.getSupportFragmentManager().beginTransaction()
                .add(progress, "progress").commitNowAllowingStateLoss());
        assertTrue(finished.await(5, TimeUnit.SECONDS));
        runner.runOnMainSync(() -> {
            activity.getSupportFragmentManager().beginTransaction()
                    .setMaxLifecycle(progress, Lifecycle.State.CREATED).commitNowAllowingStateLoss();
            activity.getSupportFragmentManager().beginTransaction()
                    .setMaxLifecycle(progress, Lifecycle.State.RESUMED).commitNowAllowingStateLoss();
        });
        runner.waitForIdleSync();
        runner.runOnMainSync(() -> {
            Dialog dialog = progress.requireDialog();
            assertEquals(activity.getString(R.string.task_failed),
                    ((TextView) dialog.findViewById(R.id.tvTaskStatus)).getText().toString());
            assertEquals("Rolled back", ((TextView) dialog.findViewById(R.id.tvTaskDetail)).getText().toString());
            assertEquals(1, runs.get());
            progress.dismissNow();
        });
    }

    @Test public void logControlsAtLargeFontSize() {
        launch(AdvancedSettingsActivity.class, "light", false);
        runner.runOnMainSync(() -> {
            Configuration config = new Configuration(activity.getResources().getConfiguration());
            config.fontScale = 1.5f;
            Context scaled = new android.view.ContextThemeWrapper(
                    activity.createConfigurationContext(config), R.style.AppThemeLight);
            View content = LayoutInflater.from(scaled).inflate(R.layout.log_dialog, null);
            float density = scaled.getResources().getDisplayMetrics().density;
            content.measure(View.MeasureSpec.makeMeasureSpec(Math.round(320 * density), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(Math.round(560 * density), View.MeasureSpec.EXACTLY));
            content.layout(0, 0, content.getMeasuredWidth(), content.getMeasuredHeight());
            for (int id : new int[]{R.id.cbShowInstalled, R.id.cbNewToOld, R.id.etSearchLogs, R.id.spLogType}) {
                View control = content.findViewById(id);
                assertTrue(control.getHeight() >= Math.round(48 * density));
                assertTrue(control.getRight() <= content.getWidth());
                if (control instanceof CheckBox) {
                    CheckBox box = (CheckBox) control;
                    assertTrue(box.getText().length() > 0);
                    assertEquals(0, box.getLayout().getEllipsisCount(0));
                }
            }
            assertTrue(content.findViewById(R.id.rvLogs).getHeight() > 0);
        });
    }

    @Test public void setupAndDrawerNavigation() {
        launch(ActivityMain.class, "dark", false);
        runner.runOnMainSync(() -> {
            assertNotNull(activity.getSupportFragmentManager().findFragmentById(R.id.content_frame));
            DrawerLayout drawer = activity.findViewById(R.id.drawer_layout);
            View menu = activity.findViewById(R.id.drawer_container);
            drawer.openDrawer(menu, false);
            assertTrue(drawer.isDrawerOpen(menu));
            drawer.closeDrawer(menu, false);
            assertFalse(drawer.isDrawerOpen(menu));
        });
    }

    @Test public void darkPreferences() { preferences("dark", false, R.id.btn_theme_dark); }

    @Test public void lightDynamicPreferences() { preferences("light", true, R.id.btn_theme_light); }

    private void preferences(String theme, boolean monet, int button) {
        launch(AdvancedSettingsActivity.class, theme, monet);
        runner.runOnMainSync(() -> {
            assertEquals(theme, activity.getCurrentResolvedTheme());
            assertEquals(monet, activity.isMonetEnabled());
            View selected = activity.findViewById(button);
            assertTrue(((android.widget.Checkable) selected).isChecked());
            assertFalse(android.text.TextUtils.isEmpty(selected.getContentDescription()));
            assertTrue(selected.isClickable());
            assertEquals(Build.VERSION.SDK_INT >= 31, activity.findViewById(R.id.monet_section).getVisibility() == View.VISIBLE);
            capture(activity.getWindow().getDecorView(), "preferences-" + theme);
        });
    }

    @Test public void logSearchSortAndTypeUseDisplayedRows() {
        launch(AdvancedSettingsActivity.class, "dark", false);
        AssignmentPacket first = new AssignmentPacket();
        first.hook = "Example.Location";
        first.used = 1700000000000L;
        first.installed = first.used - 20000;
        first.oldValue = "Precise";
        first.newValue = "Approximate";
        AssignmentPacket second = new AssignmentPacket();
        second.hook = "Example.Device";
        second.used = first.used + 60000;
        second.oldValue = "Device name";
        second.newValue = "Android";
        second.exception = "Example error";
        LogDialog logs = LogDialog.create().setShowInstalled(false).setAssignments(Arrays.asList(first, second));
        runner.runOnMainSync(() -> activity.getSupportFragmentManager().beginTransaction()
                .add(logs, "logs").commitNowAllowingStateLoss());
        runner.waitForIdleSync();
        Dialog dialog = logs.requireDialog();
        runner.runOnMainSync(() -> {
            EditText search = dialog.findViewById(R.id.etSearchLogs);
            assertNotNull(search.getHint());
            search.setText("EXAMPLE.");
            Spinner type = dialog.findViewById(R.id.spLogType);
            assertEquals(View.VISIBLE, type.getVisibility());
            assertNotNull(type.getContentDescription());
            assertTrue(type.getMinimumHeight() >= Math.round(48 * app.getResources().getDisplayMetrics().density));
            type.setSelection(2);
        });
        checkRows(dialog, 2, "Example.Location");
        runner.runOnMainSync(() -> ((CheckBox) dialog.findViewById(R.id.cbNewToOld)).performClick());
        checkRows(dialog, 2, "Example.Device");
        runner.runOnMainSync(() -> {
            assertTrue(((CheckBox) dialog.findViewById(R.id.cbNewToOld)).isChecked());
            ((CheckBox) dialog.findViewById(R.id.cbNewToOld)).jumpDrawablesToCurrentState();
            capture(dialog.getWindow().getDecorView(), "logs");
            ((Spinner) dialog.findViewById(R.id.spLogType)).setSelection(1);
        });
        checkRows(dialog, 1, "Example.Device");
        runner.runOnMainSync(() -> ((Spinner) dialog.findViewById(R.id.spLogType)).setSelection(3));
        checkRows(dialog, 1, "Example.Location");
        runner.runOnMainSync(logs::dismissAllowingStateLoss);
    }

    private void checkRows(Dialog dialog, int count, String category) {
        runner.waitForIdleSync();
        runner.runOnMainSync(() -> {
            RecyclerView list = dialog.findViewById(R.id.rvLogs);
            assertEquals(count, list.getAdapter().getItemCount());
            View row = list.getLayoutManager().findViewByPosition(0);
            assertNotNull(row);
            assertEquals(category, ((TextView) row.findViewById(R.id.tvLogCategory)).getText().toString());
        });
    }
}
