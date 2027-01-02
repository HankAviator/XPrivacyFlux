package eu.faircode.xlua.x.ui.dialogs;


import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDialogFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import eu.faircode.xlua.DebugUtil;
import eu.faircode.xlua.R;
import eu.faircode.xlua.x.Str;
import eu.faircode.xlua.x.data.utils.ListUtil;
import eu.faircode.xlua.x.ui.adapters.LogAdapter;
import eu.faircode.xlua.x.ui.core.UserClientAppContext;
import eu.faircode.xlua.x.xlua.LibUtil;
import eu.faircode.xlua.x.xlua.commands.query.GetAssignmentsCommand;
import eu.faircode.xlua.x.xlua.hook.AssignmentPacket;
import eu.faircode.xlua.x.xlua.log.LogPacket;

public class LogDialog extends AppCompatDialogFragment {
    private static final String TAG = LibUtil.generateTag(LogDialog.class);

    public static LogDialog create() { return new LogDialog(); }

    private String currentSearchQuery = ""; // To maintain search state


    public static final String SPECIAL_PREFIX  = "Setting:";
    private Context context;
    private RecyclerView rvLogs;
    private EditText etSearchLogs;
    private CheckBox cbNewToOld, cbShowInstalled;
    private Spinner spLogType;
    private static final int ERROR = 1, USAGE = 2, DEPLOY = 3;
    private final List<LogPacket> visible = new ArrayList<>();
    private LogAdapter logAdapter;
    private final List<LogPacket> logs = new ArrayList<>();

    private UserClientAppContext app;
    public LogDialog setApp(UserClientAppContext app) {
        this.app = app;
        return this;
    }

    private boolean initialShowInstalled = true;

    public LogDialog setShowInstalled(boolean showInstalled) {
        this.initialShowInstalled = showInstalled;
        return this;
    }


    public LogDialog refresh(Context context) {
        List<AssignmentPacket> assignments = GetAssignmentsCommand.get(context, true, app.appUid, app.appPackageName, 3);
        if(DebugUtil.isDebug())
            Log.d(TAG, "Got Assignments=" + ListUtil.size(assignments));

        return setAssignments(assignments);
    }

    public LogDialog setAssignments(List<AssignmentPacket> assignments) {
        logs.clear();
        if (assignments == null) return this;
        for (AssignmentPacket packet : assignments) {
            String id = packet.getHookId();
            if (Str.isEmpty(id)) continue;
            if (id.startsWith(SPECIAL_PREFIX)) id = id.substring(SPECIAL_PREFIX.length());
            if (!Str.isEmpty(packet.exception))
                addLog(id, ERROR, Math.max(packet.used, packet.installed), packet.exception);
            if (packet.used > 0 || !Str.isEmpty(packet.oldValue) || !Str.isEmpty(packet.newValue))
                addLog(id, USAGE, packet.used, "New:\n" + java.util.Objects.toString(packet.newValue, "")
                        + "\n\nOld:\n" + java.util.Objects.toString(packet.oldValue, ""));
            if (packet.installed > 0)
                addLog(id, DEPLOY, packet.installed, "Installed");
        }
        return this;
    }

    private void addLog(String category, int type, long time, String message) {
        LogPacket log = new LogPacket();
        log.category = category;
        log.type = type;
        log.time = time;
        log.message = message;
        logs.add(log);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        LayoutInflater inflater = LayoutInflater.from(context);
        View view = inflater.inflate(R.layout.log_dialog, null);

        initializeUI(view);
        setupRecyclerView();
        setupSearchFunctionality();

        cbShowInstalled.setChecked(initialShowInstalled);
        filterLogs(Str.EMPTY);

        builder.setView(view)
                .setTitle(getString(R.string.title_logs))
                .setNegativeButton(getString(R.string.option_close), (dialog, which) -> dismiss());

        return builder.create();
    }

    private void initializeUI(View view) {
        etSearchLogs = view.findViewById(R.id.etSearchLogs);
        cbNewToOld = view.findViewById(R.id.cbNewToOld);
        cbShowInstalled = view.findViewById(R.id.cbShowInstalled);
        spLogType = view.findViewById(R.id.spLogType);
        rvLogs = view.findViewById(R.id.rvLogs);


        spLogType.setAdapter(ArrayAdapter.createFromResource(context, R.array.log_types,
                android.R.layout.simple_spinner_dropdown_item));
        spLogType.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View v, int position, long id) {
                cbShowInstalled.setVisibility(position == 0 ? View.VISIBLE : View.GONE);
                filterLogs(currentSearchQuery);
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
        cbNewToOld.setOnCheckedChangeListener((button, checked) -> filterLogs(currentSearchQuery));
        cbShowInstalled.setOnCheckedChangeListener((button, checked) -> filterLogs(currentSearchQuery));
    }

    private void setupRecyclerView() {
        rvLogs.setLayoutManager(new LinearLayoutManager(context));
        logAdapter = new LogAdapter(context, visible, app);
        rvLogs.setAdapter(logAdapter);
    }

    private void setupSearchFunctionality() {
        etSearchLogs.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                // No action needed
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                // No action needed
            }

            @Override
            public void afterTextChanged(Editable s) {
                filterLogs(s.toString());
            }
        });
    }

    private void filterLogs(String query) {
        currentSearchQuery = query;
        String needle = query.toLowerCase(java.util.Locale.ROOT);
        int type = spLogType.getSelectedItemPosition();
        visible.clear();
        for (LogPacket log : logs) {
            if (type > 0 && log.type != type) continue;
            if (type <= 0 && log.type == DEPLOY && !cbShowInstalled.isChecked()) continue;
            if (needle.isEmpty() || log.message.toLowerCase(java.util.Locale.ROOT).contains(needle)
                    || log.category.toLowerCase(java.util.Locale.ROOT).contains(needle))
                visible.add(log);
        }
        Comparator<LogPacket> byDate = Comparator.comparingLong(log -> log.time);
        visible.sort(cbNewToOld.isChecked() ? byDate.reversed() : byDate);
        logAdapter.notifyDataSetChanged();
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        this.context = context;
    }
}
