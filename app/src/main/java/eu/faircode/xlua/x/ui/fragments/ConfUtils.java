
package eu.faircode.xlua.x.ui.fragments;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.BufferedReader;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import eu.faircode.xlua.R;
import eu.faircode.xlua.x.data.utils.ArrayUtils;
import eu.faircode.xlua.x.ui.adapters.hooks.elements.XHook;
import eu.faircode.xlua.x.ui.adapters.hooks.elements.XHookIO;
import eu.faircode.xlua.x.ui.dialogs.ConfigCreateDialog;
import eu.faircode.xlua.x.xlua.configs.XPConfig;

public class ConfUtils {
    private static final String TAG = "ConfUtils";

    public static final int REQUEST_OPEN_CONFIG = 1001;
    public static final int REQUEST_SAVE_CONFIG = 1002;


    public static Intent createOpenConfigIntentEx() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*"); // Allow any file type initially
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        //final int takeFlags = data.getFlags()
        //        & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);

        // Grant read and persistable URI permissions
        //intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);

        return intent;
    }

      //public static Intent createOpenFileIntent() { return createOpenFileIntent("*/*"); }
    /*public static Intent createOpenFileIntent(String extension) {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType(extension); // Use "image/*" for images, "application/pdf" for PDF, etc.
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        return intent;
    }
     */


    /*
                            startActivityForResult(
                            Intent.createChooser(UiUtil.createOpenFileIntent(), getResources().getString(R.string.title_select_file)),
                                PICK_FILE_REQUEST_CODE);
     */




    public static Intent createOpenFileIntent(String extension) {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType(extension); // Use "image/*" for images, "application/pdf" for PDF, etc.
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        return intent;
    }


	//We use this now supports android 9+ and 6+
    public static Intent createOpenConfigIntent() {
        return createOpenFileIntent("*/*");
    }

    /**
     * Creates an intent for opening JSON files
     */
    public static Intent createOpenConfigIntentOldd() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        // Set MIME type to JSON and include fallbacks
        String[] mimeTypes = {
                "application/json",
                "text/json",
                "text/plain"
        };
        intent.setType("*/*"); // Allow any file type initially
        intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes); // Specify supported MIME types

        // Grant read and persistable URI permissions
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);

        return intent;
    }

    /**
     * Creates an intent for saving JSON files
     */
    public static Intent createSaveConfigIntent(String defaultName) {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        // Add fallback MIME types
        String[] mimeTypes = { "application/json", "text/plain", "text/json" };
        intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
        intent.putExtra(Intent.EXTRA_TITLE, defaultName + ".json");
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        return intent;
    }

    /**
     * Starts file picker for opening config JSON files
     */
    public static void startConfigFilePicker(@NonNull Fragment fragment) {
        try {
            Intent intent = Intent.createChooser(
                    createOpenConfigIntent(),
                    fragment.getString(R.string.title_select_file)
            );
            fragment.startActivityForResult(intent, REQUEST_OPEN_CONFIG);
        } catch (Exception e) {
            Log.e(TAG, "Error starting config file picker", e);
        }
    }

    /**
     * Starts file picker for saving config JSON files
     */
    public static void startConfigSavePicker(@NonNull Fragment fragment, String defaultName) {
        try {
            Intent intent = Intent.createChooser(
                    createSaveConfigIntent(defaultName),
                    fragment.getString(R.string.title_save_file)
            );
            fragment.startActivityForResult(intent, REQUEST_SAVE_CONFIG);
        } catch (Exception e) {
            Log.e(TAG, "Error starting config save picker", e);
        }
    }

    /**
     * Reads a config from JSON file
     */
    @Nullable
    public static XPConfig readConfigFromUri(@NonNull Context context, @NonNull Uri uri) {
        try (InputStream inputStream = context.getContentResolver().openInputStream(uri)) {
            if (inputStream == null) return null;
            StringBuilder contents = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null)
                    contents.append(line).append('\n');
            }

            // Unlike XPConfig.fromJsonString(), this import boundary must fail closed instead
            // of returning an empty/partially decoded config when a user selects the wrong file.
            JSONTokener tokener = new JSONTokener(contents.toString());
            Object data = tokener.nextValue();
            if (!(data instanceof JSONObject) || tokener.nextClean() != 0) return null;
            JSONObject object = (JSONObject) data;
            Object name = object.opt(XPConfig.FIELD_NAME);
            if (!(name instanceof String) || ((String) name).trim().isEmpty()) return null;

            // Both the existing exported stringified fields and native object/array fields
            // are supported. Validate their containers before XPConfig's tolerant decoding.
            String settings = object.optString(XPConfig.FIELD_SETTINGS, "");
            if (!settings.isEmpty()) new JSONObject(settings);
            String hooks = object.optString(XPConfig.FIELD_HOOKS, "");
            if (!hooks.isEmpty()) {
                JSONArray entries = new JSONArray(hooks);
                for (int i = 0; i < entries.length(); i++) {
                    if (!(entries.opt(i) instanceof String) || entries.getString(i).trim().isEmpty())
                        return null;
                }
            }

            XPConfig config = new XPConfig();
            config.fromJSONObject(object);
            return config;
        } catch (Exception e) {
            Log.e(TAG, "Error reading config from URI: " + uri, e);
            return null;
        }
    }



    /**
     * Reads XHook objects from a JSON file.
     * This method can handle three formats:
     * 1. A JSON array of XHook objects
     * 2. A JSON object with a "hooks" array property
     * 3. A single JSON object representing a XHook
     *
     * @param context The context
     * @param uri The URI of the JSON file
     * @return A list of XHook objects, or null if parsing failed
     */
    @Nullable
    public static List<XHook> readHooks(@NonNull Context context, @NonNull Uri uri) {
        try {
            InputStream inputStream = context.getContentResolver().openInputStream(uri);
            if (inputStream == null) return null;

            StringBuilder stringBuilder = new StringBuilder();
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(inputStream, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                stringBuilder.append(line);
            }

            inputStream.close();
            String data = stringBuilder.toString();

            List<XHook> hooks = new ArrayList<>();

            // Try parsing as JSONArray first
            try {
                JSONArray arr = new JSONArray(data);
                if (!ArrayUtils.isValid(arr)) throw new JSONException("Invalid array");

                // Parse each element in the array as XHook
                for (int i = 0; i < arr.length(); i++) {
                    try {
                        JSONObject hookObj = arr.getJSONObject(i);
                        XHook hook = XHook.create(hookObj);
                        if (hook != null)
                            hooks.add(hook);
                    } catch (Exception e) {
                        Log.w(TAG, "Error parsing hook at index " + i, e);
                        // Continue with next item
                    }
                }

                if (!hooks.isEmpty()) {
                    return hooks;
                }
            } catch (Exception ignored) {
                // Not a JSON array or failed to parse any hooks, try other formats
            }

            // Try parsing as JSONObject with "hooks" array
            try {
                JSONObject obj = new JSONObject(data);
                if (obj.has("hooks")) {
                    JSONArray hooksArray = obj.getJSONArray("hooks");

                    // Parse each element in the "hooks" array
                    for (int i = 0; i < hooksArray.length(); i++) {
                        try {
                            JSONObject hookObj = hooksArray.getJSONObject(i);
                            XHook hook = XHook.create(hookObj);
                            if (hook != null) {
                                hooks.add(hook);
                            }
                        } catch (Exception e) {
                            Log.w(TAG, "Error parsing hook at index " + i + " in hooks array", e);
                            // Continue with next item
                        }
                    }

                    if (!hooks.isEmpty()) {
                        return hooks;
                    }
                }
            } catch (Exception ignored) {
                // Not a JSON object with hooks array or failed to parse any hooks, try other format
            }

            // Finally, try parsing as a single XHook object
            try {
                JSONObject obj = new JSONObject(data);
                XHook hook = XHook.create(obj);
                if (hook != null) {
                    hooks.add(hook);
                    return hooks;
                }
            } catch (Exception e) {
                Log.e(TAG, "Error parsing single hook object", e);
            }

            // If we reached here with no hooks, parsing failed
            if (hooks.isEmpty()) {
                Log.e(TAG, "Failed to parse any valid hooks from JSON: " + uri);
                return null;
            }

            return hooks;

        } catch (Exception e) {
            Log.e(TAG, "Error reading hooks from URI: " + uri, e);
            return null;
        }
    }

    /**
     * Writes a config to JSON file
     */
    public static boolean writeConfigToUri(@NonNull Context context, @NonNull Uri uri,
                                           @NonNull XPConfig config) {
        try {
            // Providers may not truncate in "w" mode; stale bytes make JSON imports invalid.
            ParcelFileDescriptor pfd = context.getContentResolver()
                    .openFileDescriptor(uri, "wt");
            if (pfd == null) return false;
            FileOutputStream fileOutputStream =
                    new FileOutputStream(pfd.getFileDescriptor());
            fileOutputStream.write(config.toJSONString()
                    .getBytes(StandardCharsets.UTF_8));
            fileOutputStream.close();
            pfd.close();
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Error writing config to URI: " + uri, e);
            return false;
        }
    }


    public static boolean writeHookToUri(@NonNull Context context, @NonNull Uri uri,
                                           @NonNull XHook hook) {
        try {
            ParcelFileDescriptor pfd = context.getContentResolver()
                    .openFileDescriptor(uri, "w");
            if (pfd == null) return false;
            FileOutputStream fileOutputStream =
                    new FileOutputStream(pfd.getFileDescriptor());
            fileOutputStream.write(XHookIO.toJsonString(hook)
                    .getBytes(StandardCharsets.UTF_8));
            fileOutputStream.close();
            pfd.close();
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Error writing config to URI: " + uri, e);
            return false;
        }
    }

    /**
     * Opens config in ConfigCreateDialog for editing
     */
    public static void openConfigInEditor(XPConfig config, int uid, String packageName,
                                          FragmentManager fragmentManager, Context context) {
        ConfigCreateDialog.create()
                .setApp(uid, packageName)
                .setConfigs(context, false)
                .setSettings(config.settings)
                .setHookIds(config.hooks)
                .show(fragmentManager, context.getString(R.string.title_config_modify));
    }


    /**
     * Takes persistable URI permissions if needed
     */
    public static void takePersistablePermissions(@NonNull Context context, @NonNull Uri uri) {
        try {
            int takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION |
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
            context.getContentResolver().takePersistableUriPermission(uri, takeFlags);
        } catch (Exception e) {
            Log.e(TAG, "Error taking persistable permissions", e);
        }
    }
}