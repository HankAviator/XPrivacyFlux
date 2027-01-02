package eu.faircode.xlua.x.ui.activities;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.signature.ObjectKey;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;

import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import eu.faircode.xlua.ActivityBase;
import eu.faircode.xlua.GlideApp;
import eu.faircode.xlua.x.ui.core.UserClientAppContext;
import eu.faircode.xlua.R;
import eu.faircode.xlua.x.xlua.commands.query.GetGlobalLogsCommand;
import eu.faircode.xlua.x.xlua.log.GlobalLogEntry;

import static eu.faircode.xlua.x.xlua.log.GlobalLogEntry.FIELD_EFFECTIVE;
import static eu.faircode.xlua.x.xlua.log.GlobalLogEntry.FIELD_ORIGINAL;
import static eu.faircode.xlua.x.xlua.log.GlobalLogEntry.FIELD_TIME;
import static eu.faircode.xlua.x.xlua.log.GlobalLogEntry.hasField;

/** Latest reported usage per app/hook: consolidates existing reports without creating new history. */
public final class GlobalLogsActivity extends ActivityBase {
    private static final String PREF_FIELDS = "visible_fields";
    private static final long[] HOURS = {0, 24, 168};

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable filterTask = this::applyFilters;
    private SharedPreferences prefs;
    private int fields;
    private int timeRange;
    private boolean capturedOnly;
    private boolean limited;
    private boolean loading;
    private boolean unavailable;
    private boolean writing;
    private int generation;

    private List<GlobalLogEntry> loaded = new ArrayList<>();
    // Keep only small resource IDs; decode icons lazily for visible rows.
    private Map<String, Integer> appIcons = new HashMap<>();
    private ObjectKey iconGeneration = new ObjectKey(java.util.UUID.randomUUID());
    private List<GlobalLogEntry> visible = new ArrayList<>();
    private TextInputEditText search;
    private TextView summary, status;
    private View state, progress, retry;
    private RecyclerView list;
    private EntryAdapter adapter;

    private ExportSnapshot pendingExport;
    private final ActivityResultLauncher<String> createDocument = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/json"), this::onDocumentCreated);

    @Override protected boolean useCustomToolbar() { return true; }
    @Override protected boolean useAdvancedSettingsTheme() { return true; }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.global_logs_activity);
        findViewById(R.id.global_logs_canvas).setBackgroundColor(resolveCanvasColor(this,
                THEME_DARK.equals(getCurrentResolvedTheme()), usesDynamicAccent()));
        setupCustomToolbar(R.id.toolbar_global_logs, R.id.app_bar_layout_global_logs,
                R.id.global_logs_content, R.string.menu_global_logs);
        prefs = getSharedPreferences("global_logs", MODE_PRIVATE);
        fields = prefs.getInt(PREF_FIELDS, GlobalLogEntry.DEFAULT_FIELDS) & GlobalLogEntry.ALL_FIELDS;
        if (saved != null) {
            timeRange = Math.max(0, Math.min(HOURS.length - 1, saved.getInt("time_range")));
            capturedOnly = saved.getBoolean("captured_only");
        }
        search = findViewById(R.id.global_logs_search);
        summary = findViewById(R.id.global_logs_summary);
        status = findViewById(R.id.global_logs_status);
        state = findViewById(R.id.global_logs_state);
        progress = findViewById(R.id.global_logs_progress);
        retry = findViewById(R.id.global_logs_retry);
        list = findViewById(R.id.global_logs_list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new EntryAdapter();
        list.setAdapter(adapter);
        retry.setOnClickListener(v -> {
            if (unavailable) load();
            else resetFilters();
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                main.removeCallbacks(filterTask);
                main.postDelayed(filterTask, 120);
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        load();
    }

    /**
     * Keep the list canvas at the lowest surface level in dark mode, with cards above it.
     * The legacy Monet theme maps both Surface and SurfaceContainer to neutral tone 20.
     * Do not change those shared theme roles for other screens.
     */
    @VisibleForTesting
    public static int resolveCanvasColor(@NonNull Context context, boolean dark, boolean monet) {
        int surface = MaterialColors.getColor(context, com.google.android.material.R.attr.colorSurface,
                "Global logs");
        if (!dark) return surface;
        if (monet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                return context.getColor(android.R.color.system_surface_container_lowest_dark);
            // Before API 34, use the app's darker Monet background (system_neutral1_900).
            return MaterialColors.getColor(context, android.R.attr.colorBackground, surface);
        }
        return MaterialColors.getColor(context,
                com.google.android.material.R.attr.colorSurfaceContainerLowest, surface);
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle out) {
        // Captured values, search text and pending export snapshots never go into saved instance state.
        out.putInt("time_range", timeRange);
        out.putBoolean("captured_only", capturedOnly);
        super.onSaveInstanceState(out);
    }

    private void load() {
        int request = ++generation;
        final boolean includeOriginal = hasField(fields, FIELD_ORIGINAL);
        loading = true;
        unavailable = false;
        loaded = new ArrayList<>();
        appIcons = new HashMap<>();
        iconGeneration = new ObjectKey(java.util.UUID.randomUUID());
        limited = false;
        applyFilters();
        Context context = getApplicationContext();
        worker.execute(() -> {
            List<GlobalLogEntry> rows = GetGlobalLogsCommand.get(context, includeOriginal);
            boolean capped = rows != null && rows.size() > GlobalLogEntry.LIMIT;
            List<GlobalLogEntry> labeled = new ArrayList<>();
            // Resolve one resource ID per package off the UI thread. No full-size drawables.
            Map<String, Integer> icons = new HashMap<>();
            if (rows != null) {
                Map<String, String> labels = new HashMap<>();
                PackageManager pm = context.getPackageManager();
                for (int i = 0; i < Math.min(rows.size(), GlobalLogEntry.LIMIT); i++) {
                    GlobalLogEntry row = rows.get(i);
                    String label = labels.get(row.packageName);
                    if (label == null) {
                        try {
                            ApplicationInfo info = pm.getApplicationInfo(row.packageName, 0);
                            label = pm.getApplicationLabel(info).toString();
                            if (info.icon > 0) icons.put(row.packageName, info.icon);
                        } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {
                            label = row.packageName;
                        }
                        labels.put(row.packageName, label);
                    }
                    labeled.add(new GlobalLogEntry(row.packageName, label, row.hookId, row.used,
                            row.effective, row.original, row.effectiveTruncated, row.originalTruncated));
                }
            }
            boolean failed = rows == null;
            main.post(() -> {
                if (isDestroyed() || request != generation) return;
                loaded = labeled;
                appIcons = icons;
                limited = capped;
                unavailable = failed;
                loading = false;
                applyFilters();
            });
        });
    }

    private void resetFilters() {
        timeRange = 0;
        capturedOnly = false;
        search.setText("");
        applyFilters();
    }

    private void applyFilters() {
        if (isDestroyed()) return;
        long since = timeRange == 0 ? 0
                : System.currentTimeMillis() - TimeUnit.HOURS.toMillis(HOURS[timeRange]);
        String query = search.getText() == null ? "" : search.getText().toString();
        visible = GlobalLogEntry.filter(loaded, query, since, capturedOnly, fields);
        adapter.notifyDataSetChanged();
        summary.setText(loading || unavailable ? getString(R.string.global_logs_snapshot)
                : getString(limited ? R.string.global_logs_summary_limited : R.string.global_logs_summary,
                visible.size(), loaded.size()));
        state.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        retry.setVisibility(View.GONE);
        if (loading) status.setText(R.string.global_logs_loading);
        else if (unavailable) {
            status.setText(R.string.global_logs_unavailable);
            ((TextView) retry).setText(R.string.global_logs_refresh);
            retry.setVisibility(View.VISIBLE);
        } else if (loaded.isEmpty()) {
            status.setText(R.string.global_logs_empty);
        } else if (visible.isEmpty()) {
            status.setText(R.string.global_logs_no_matches);
            ((TextView) retry).setText(R.string.global_logs_reset_filters);
            retry.setVisibility(View.VISIBLE);
        }
        invalidateOptionsMenu();
    }

    @Override public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.global_logs_menu, menu);
        return true;
    }

    @Override public boolean onPrepareOptionsMenu(Menu menu) {
        menu.findItem(R.id.global_logs_action_export).setEnabled(!visible.isEmpty() && !loading && !writing && pendingExport == null);
        menu.findItem(R.id.global_logs_action_refresh).setEnabled(!loading);
        return super.onPrepareOptionsMenu(menu);
    }

    @Override public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) { finish(); return true; }
        if (id == R.id.global_logs_action_filter) { showFilters(); return true; }
        if (id == R.id.global_logs_action_fields) { showFields(); return true; }
        if (id == R.id.global_logs_action_refresh) { load(); return true; }
        if (id == R.id.global_logs_action_export) { showExport(); return true; }
        if (id == R.id.global_logs_action_info) {
            new MaterialAlertDialogBuilder(this).setTitle(R.string.global_logs_about)
                    .setMessage(R.string.global_logs_explanation)
                    .setPositiveButton(android.R.string.ok, null).show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private LinearLayout dialogContent() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(24 * getResources().getDisplayMetrics().density);
        content.setPadding(padding, 0, padding, 0);
        return content;
    }

    private ScrollView scrollContent(LinearLayout content) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        return scroll;
    }

    private MaterialCheckBox checkbox(LinearLayout parent, int title, boolean checked) {
        MaterialCheckBox box = new MaterialCheckBox(this);
        box.setText(title);
        box.setChecked(checked);
        box.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
        parent.addView(box, new LinearLayout.LayoutParams(-1, -2));
        return box;
    }

    private void showFilters() {
        LinearLayout content = dialogContent();
        TextView label = new TextView(this);
        label.setText(R.string.global_logs_time_range);
        content.addView(label);
        RadioGroup group = new RadioGroup(this);
        int[] labels = {R.string.global_logs_all_time, R.string.global_logs_last_day, R.string.global_logs_last_week};
        int[] ids = new int[labels.length];
        for (int i = 0; i < labels.length; i++) {
            MaterialRadioButton radio = new MaterialRadioButton(this);
            ids[i] = View.generateViewId();
            radio.setId(ids[i]);
            radio.setText(labels[i]);
            radio.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
            group.addView(radio, new RadioGroup.LayoutParams(-1, -2));
        }
        group.check(ids[timeRange]);
        content.addView(group);
        MaterialCheckBox captured = checkbox(content, R.string.global_logs_captured_only, capturedOnly);
        new MaterialAlertDialogBuilder(this).setTitle(R.string.global_logs_filters)
                .setView(scrollContent(content))
                .setNegativeButton(android.R.string.cancel, null)
                .setNeutralButton(R.string.global_logs_reset_filters, (d, w) -> resetFilters())
                .setPositiveButton(R.string.global_logs_apply, (d, w) -> {
                    for (int i = 0; i < ids.length; i++) if (ids[i] == group.getCheckedRadioButtonId()) timeRange = i;
                    capturedOnly = captured.isChecked();
                    applyFilters();
                }).show();
    }

    private void showFields() {
        LinearLayout content = dialogContent();
        TextView note = new TextView(this);
        note.setText(R.string.global_logs_fields_explanation);
        content.addView(note);
        MaterialCheckBox time = checkbox(content, R.string.global_logs_field_time, hasField(fields, FIELD_TIME));
        MaterialCheckBox effective = checkbox(content, R.string.global_logs_field_effective, hasField(fields, FIELD_EFFECTIVE));
        MaterialCheckBox original = checkbox(content, R.string.global_logs_field_original, hasField(fields, FIELD_ORIGINAL));
        new MaterialAlertDialogBuilder(this).setTitle(R.string.global_logs_fields)
                .setView(scrollContent(content)).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.global_logs_apply, (d, w) -> {
                    int updated = (time.isChecked() ? FIELD_TIME : 0)
                            | (effective.isChecked() ? FIELD_EFFECTIVE : 0)
                            | (original.isChecked() ? FIELD_ORIGINAL : 0);
                    boolean reload = hasField(updated, FIELD_ORIGINAL) != hasField(fields, FIELD_ORIGINAL);
                    fields = updated;
                    prefs.edit().putInt(PREF_FIELDS, fields).apply();
                    if (reload) load();
                    else applyFilters();
                }).show();
    }

    private void showExport() {
        // Flush the currently typed search rather than using a debounced, stale selection.
        main.removeCallbacks(filterTask);
        applyFilters();
        if (visible.isEmpty() || loading || writing || pendingExport != null) return;
        ExportSnapshot selection = new ExportSnapshot(visible, fields, limited);
        String warning = getString(R.string.global_logs_export_warning, selection.rows.size());
        if (hasField(selection.fields, FIELD_ORIGINAL)) warning += "\n\n" + getString(R.string.global_logs_export_original_warning);
        new MaterialAlertDialogBuilder(this).setTitle(R.string.global_logs_export)
                .setMessage(warning).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.global_logs_export, (d, w) -> {
                    pendingExport = selection;
                    invalidateOptionsMenu();
                    try {
                        createDocument.launch("xpf-global-logs-" + System.currentTimeMillis() + ".json");
                    } catch (RuntimeException ignored) {
                        pendingExport = null;
                        invalidateOptionsMenu();
                        message(R.string.global_logs_export_failed);
                    }
                }).show();
    }

    private void onDocumentCreated(Uri uri) {
        ExportSnapshot selection = pendingExport;
        pendingExport = null;
        invalidateOptionsMenu();
        if (uri == null) return;
        if (selection == null) { message(R.string.global_logs_export_expired); return; }
        writing = true;
        invalidateOptionsMenu();
        Context context = getApplicationContext();
        worker.execute(() -> {
            boolean success = false;
            try {
                String json = GlobalLogEntry.export(selection.rows, selection.fields, selection.limited).toString(2);
                try (OutputStream stream = context.getContentResolver().openOutputStream(uri, "wt")) {
                    if (stream != null) {
                        try (OutputStreamWriter writer = new OutputStreamWriter(stream, StandardCharsets.UTF_8)) {
                            writer.write(json);
                        }
                        success = true;
                    }
                }
            } catch (Exception ignored) {
                // Logs and output URI content must not leak into diagnostic logs.
                success = false;
            }
            boolean saved = success;
            main.post(() -> {
                if (isDestroyed()) return;
                writing = false;
                invalidateOptionsMenu();
                message(saved ? R.string.global_logs_export_success : R.string.global_logs_export_failed);
            });
        });
    }

    private void message(int text) {
        Snackbar.make(findViewById(R.id.global_logs_content), text, Snackbar.LENGTH_LONG).show();
    }

    private String value(String text, boolean truncated) {
        String display = text == null ? getString(R.string.global_logs_value_unavailable)
                : text.isEmpty() ? getString(R.string.global_logs_value_empty) : text;
        return truncated ? getString(R.string.global_logs_value_truncated, display) : display;
    }

    private void bindHeader(TextView app, TextView packageView, ImageView icon, GlobalLogEntry row) {
        app.setText(row.appLabel);
        packageView.setText(row.packageName);
        Integer resource = appIcons.get(row.packageName);
        if (resource == null) {
            GlideApp.with(this).clear(icon);
            icon.setImageResource(android.R.drawable.sym_def_app_icon);
        } else {
            int size = Math.max(1, icon.getLayoutParams().width);
            GlideApp.with(this)
                    .load(UserClientAppContext.getIconUriFromAndroidResource(row.packageName, resource))
                    .signature(iconGeneration)
                    .placeholder(android.R.drawable.sym_def_app_icon)
                    .error(android.R.drawable.sym_def_app_icon)
                    .diskCacheStrategy(DiskCacheStrategy.NONE)
                    .override(size, size)
                    .into(icon);
        }
    }

    private String time(GlobalLogEntry row) {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM).format(new Date(row.used));
    }

    private void showEntry(GlobalLogEntry row) {
        LinearLayout content = dialogContent();
        // The app header replaces the redundant page title in the detail dialog.
        content.setPadding(content.getPaddingLeft(), content.getPaddingLeft(),
                content.getPaddingRight(), content.getPaddingBottom());
        ViewCompat.setAccessibilityPaneTitle(content, row.appLabel);
        View header = LayoutInflater.from(this).inflate(R.layout.global_log_header, content, false);
        ViewCompat.setAccessibilityHeading(header.findViewById(R.id.global_log_app), true);
        bindHeader(header.findViewById(R.id.global_log_app),
                header.findViewById(R.id.global_log_package),
                header.findViewById(R.id.global_log_icon), row);
        content.addView(header);
        appendDetailText(content, row.hookId);
        if (hasField(fields, FIELD_EFFECTIVE)) {
            View field = LayoutInflater.from(this).inflate(R.layout.global_log_effective_value, content, false);
            TextView effective = field.findViewById(R.id.global_log_effective);
            effective.setText(value(row.effective, row.effectiveTruncated));
            // The card is a preview; the detail dialog shows the complete retained value.
            effective.setMaxLines(Integer.MAX_VALUE);
            effective.setEllipsize(null);
            content.addView(field);
        }
        if (hasField(fields, FIELD_ORIGINAL))
            appendDetailText(content, getString(R.string.global_logs_original_line,
                    value(row.original, row.originalTruncated)));
        if (hasField(fields, FIELD_TIME)) appendDetailText(content, time(row));
        ImageView detailIcon = header.findViewById(R.id.global_log_icon);
        new MaterialAlertDialogBuilder(this)
                .setView(scrollContent(content))
                .setPositiveButton(android.R.string.ok, null)
                .setOnDismissListener(dialog ->
                        GlideApp.with(getApplicationContext()).clear(detailIcon)).show();
    }

    private void appendDetailText(LinearLayout content, CharSequence text) {
        TextView view = new TextView(this);
        view.setText(text);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = Math.round(8 * getResources().getDisplayMetrics().density);
        content.addView(view, params);
    }

    @Override protected void onStart() {
        super.onStart();
        if (list != null) list.setItemViewCacheSize(2);
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN && list != null) {
            list.setItemViewCacheSize(0);
            list.getRecycledViewPool().clear();
        }
    }

    @Override protected void onDestroy() {
        generation++;
        main.removeCallbacks(filterTask);
        if (list != null) {
            list.setAdapter(null);
            list.getRecycledViewPool().clear();
        }
        appIcons.clear();
        loaded = new ArrayList<>();
        visible = new ArrayList<>();
        worker.shutdown();
        pendingExport = null;
        super.onDestroy();
    }

    private static final class ExportSnapshot {
        final List<GlobalLogEntry> rows;
        final int fields;
        final boolean limited;
        ExportSnapshot(List<GlobalLogEntry> rows, int fields, boolean limited) {
            this.rows = new ArrayList<>(rows);
            this.fields = fields;
            this.limited = limited;
        }
    }

    private final class EntryAdapter extends RecyclerView.Adapter<EntryAdapter.Holder> {
        final class Holder extends RecyclerView.ViewHolder {
            final TextView app, packageView, hook, effective, original, time;
            final ImageView icon;
            final View effectiveContainer;
            Holder(View view) {
                super(view);
                app = view.findViewById(R.id.global_log_app);
                packageView = view.findViewById(R.id.global_log_package);
                icon = view.findViewById(R.id.global_log_icon);
                effectiveContainer = view.findViewById(R.id.global_log_effective_container);
                hook = view.findViewById(R.id.global_log_hook);
                effective = view.findViewById(R.id.global_log_effective);
                original = view.findViewById(R.id.global_log_original);
                time = view.findViewById(R.id.global_log_time);
            }
        }

        @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.global_log_item, parent, false));
        }

        @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
            GlobalLogEntry row = visible.get(position);
            bindHeader(holder.app, holder.packageView, holder.icon, row);
            holder.hook.setText(row.hookId);
            boolean effectiveVisible = hasField(fields, FIELD_EFFECTIVE);
            holder.effective.setText(effectiveVisible ? value(row.effective, row.effectiveTruncated) : "");
            holder.effectiveContainer.setVisibility(effectiveVisible ? View.VISIBLE : View.GONE);
            populate(holder.original, FIELD_ORIGINAL, getString(R.string.global_logs_original_line,
                    value(row.original, row.originalTruncated)));
            populate(holder.time, FIELD_TIME, time(row));
            holder.itemView.setOnClickListener(v -> showEntry(row));
        }

        private void populate(TextView view, int field, String text) {
            boolean displayed = hasField(fields, field);
            view.setText(displayed ? text : "");
            view.setVisibility(displayed ? View.VISIBLE : View.GONE);
        }

        @Override public void onViewRecycled(@NonNull Holder holder) {
            GlideApp.with(getApplicationContext()).clear(holder.icon);
            holder.icon.setImageDrawable(null);
            holder.itemView.setOnClickListener(null);
            super.onViewRecycled(holder);
        }

        @Override public int getItemCount() { return visible.size(); }
    }
}
