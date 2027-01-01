package eu.faircode.xlua.x.xlua.root;

import android.util.Log;

import com.topjohnwu.superuser.Shell;
import com.topjohnwu.superuser.ShellUtils;

public final class RootManager {
    private static final String TAG = "XLua.RootManager";

    public boolean copyFiles(String fromDirectory, String toDirectory) {
        try {
            // Reuse the authorized KernelSU or other libsu shell and its SELinux domain.
            Shell shell = Shell.getShell();
            if (!shell.isRoot())
                return false;

            String target = ShellUtils.escapedString(toDirectory);
            String source = ShellUtils.escapedString(fromDirectory);
            return shell.newJob().add("mkdir -p " + target + " && cp -r " + source + " " + target)
                    .exec().isSuccess();
        } catch (RuntimeException e) {
            Log.e(TAG, "Profile backup failed", e);
            return false;
        }
    }
}
