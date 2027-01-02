package eu.faircode.xlua.xposed.api101;

import android.content.Context;
import android.database.Cursor;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.widget.Toast;
import android.util.Log;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;

import eu.faircode.xlua.BuildConfig;
import eu.faircode.xlua.R;
import eu.faircode.xlua.x.xlua.commands.query.GetAssignedHooksExCommand;
import eu.faircode.xlua.api.XProxyContent;
import eu.faircode.xlua.x.xlua.hook.AppXpPacket;
import eu.faircode.xlua.x.xlua.identity.UserIdentity;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

/** Module-app side only: the settings bridge executes in system_server. */
public final class LsposedScope {
    private static final String TAG = "XLua.Scope";
    private static final ScheduledExecutorService WORKER = Executors.newSingleThreadScheduledExecutor();
    private static final ScopeRequestQueue QUEUE = new ScopeRequestQueue();
    private static XposedService service;
    private static Context application;
    private static Set<String> unassigned;

    private LsposedScope() { }

    public static synchronized void initialize(Context context) {
        if (application != null)
            return;
        application = context.getApplicationContext();
        XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener() {
            @Override
            public void onServiceBind(XposedService bound) {
                WORKER.execute(() -> {
                    if (service != null && service != bound)
                        QUEUE.disconnected();
                    service = bound;
                    pruneUnused();
                    flush();
                });
            }

            @Override
            public void onServiceDied(XposedService dead) {
                WORKER.execute(() -> {
                    if (service == dead) {
                        service = null;
                        QUEUE.disconnected();
                    }
                });
            }
        });
    }

    /** Reuse the manager list. Never treat missing packages as unassigned. */
    public static void checkUnusedApps(List<AppXpPacket> apps) {
        Set<String> candidates = new HashSet<>();
        for (AppXpPacket app : apps) {
            if (app.uid / 100000 == Process.myUid() / 100000 && app.assignments.isEmpty()
                    && !"system".equals(app.packageName) && !"android".equals(app.packageName))
                candidates.add(app.packageName);
        }
        WORKER.execute(() -> {
            unassigned = candidates;
            if (service != null && pruneUnused())
                flush();
        });
    }

    private static boolean pruneUnused() {
        if (unassigned == null)
            return false;
        boolean changed = false;
        try {
            for (String pkg : service.getScope()) {
                // A user edit may have overtaken the app-list snapshot.
                if (unassigned.contains(pkg) && Boolean.FALSE.equals(hasActiveHooks(Process.myUid(), pkg))) {
                    QUEUE.remove(pkg);
                    changed = true;
                }
            }
            unassigned = null;
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not check existing scope", e);
        }
        return changed;
    }

    public static void synchronize(Context context, int uid, String packageName) {
        // Service requests affect the calling Android user, not an arbitrary profile.
        if (!BuildConfig.APPLICATION_ID.equals(context.getPackageName())
                || uid < 0 || uid / 100000 != Process.myUid() / 100000)
            return;
        if (packageName == null || packageName.isEmpty() || "global".equals(packageName))
            return;
        initialize(context);
        WORKER.execute(() -> {
            Boolean active = hasActiveHooks(uid, packageName);
            if (active == null)
                return;
            if (active)
                QUEUE.add(packageName);
            else
                QUEUE.remove(packageName);
            flush();
        });
    }

    private static Boolean hasActiveHooks(int uid, String pkg) {
        // This bridge query resolves the profile from the uid and the app from pkg.
        // Old bridges ignore the third argument and return the actual hook rows.
        try (Cursor cursor = XProxyContent.luaQuery(application, "getExAssignedHooks2",
                UserIdentity.createSnakeQueryUID(uid, pkg)
                        .whereColumn("scope", GetAssignedHooksExCommand.CHECK_SCOPE).asSnake())) {
            if (cursor != null && (cursor.getColumnIndex("active") >= 0 || cursor.getColumnIndex("blob") >= 0))
                return cursor.getCount() > 0;
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot check active hooks for " + pkg, e);
        }
        return null;
    }

    private static void notifyUser(int text) {
        new Handler(Looper.getMainLooper()).post(() ->
                Toast.makeText(application, text, Toast.LENGTH_LONG).show());
    }

    private static void flush() {
        if (service == null)
            return;
        Set<String> removals = QUEUE.takeRemovals();
        if (!removals.isEmpty()) {
            try {
                service.removeScope(new ArrayList<>(removals));
                removals.retainAll(service.getScope());
                if (!removals.isEmpty()) {
                    QUEUE.retryRemovals(removals);
                    Log.w(TAG, "Scope still present: " + removals);
                    notifyUser(R.string.scope_remove_failed);
                }
            } catch (RuntimeException e) {
                QUEUE.retryRemovals(removals);
                Log.w(TAG, "Could not remove LSPosed scope", e);
                notifyUser(R.string.scope_remove_failed);
            }
        }
        Set<String> request = new HashSet<>();
        try {
            request.addAll(QUEUE.take(new HashSet<>(service.getScope())));
            if (request.isEmpty())
                return;
            Set<String> submitted = new HashSet<>(request);
            XposedService submittingService = service;
            service.requestScope(new ArrayList<>(request), new XposedService.OnScopeEventListener() {
                @Override
                public void onScopeRequestApproved(List<String> approved) {
                    WORKER.execute(() -> {
                        if (service == submittingService) {
                            QUEUE.complete(submitted);
                            flush();
                        }
                        Log.i(TAG, "Scope approved: " + approved);
                        WORKER.schedule(() -> verify(submittingService, submitted), 500, TimeUnit.MILLISECONDS);
                    });
                }

                @Override
                public void onScopeRequestFailed(String message) {
                    WORKER.execute(() -> {
                        if (service == submittingService) {
                            QUEUE.complete(submitted);
                            flush();
                        }
                        Log.w(TAG, "Scope request failed: " + message);
                        notifyUser(R.string.scope_request_failed);
                    });
                }
            });
            notifyUser(R.string.scope_request_pending);
        } catch (RuntimeException e) {
            // Scope failure must not turn a successful hook assignment into a failure.
            QUEUE.complete(request);
            for (String scope : request)
                QUEUE.add(scope);
            Log.w(TAG, "Could not request LSPosed scope", e);
            notifyUser(R.string.scope_request_failed);
        }
    }

    private static void verify(XposedService bound, Set<String> submitted) {
        if (service != bound)
            return;
        try {
            submitted.removeAll(bound.getScope());
            for (String pkg : submitted) {
                if (QUEUE.isWanted(pkg)) {
                    Log.w(TAG, "Approved scope absent: " + pkg);
                    notifyUser(R.string.scope_request_failed);
                    break;
                }
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not verify LSPosed scope", e);
        }
    }
}
