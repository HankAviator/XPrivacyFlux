package eu.faircode.xlua;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertFalse;
import static org.junit.Assume.assumeTrue;

public class StoragePermissionSmokeTest {
    @Test public void installedSmokeManagerDoesNotRequestLegacyStoragePermissions() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assumeTrue(app.getPackageName().endsWith(".smoke"));
        String[] permissions = app.getPackageManager()
                .getPackageInfo(app.getPackageName(), PackageManager.GET_PERMISSIONS).requestedPermissions;
        if (permissions == null) return;
        assertFalse(Arrays.asList(permissions).contains(Manifest.permission.READ_EXTERNAL_STORAGE));
        assertFalse(Arrays.asList(permissions).contains(Manifest.permission.WRITE_EXTERNAL_STORAGE));
    }
}
