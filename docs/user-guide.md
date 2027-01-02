# Using XPrivacyFlux

Start with [installation and your first app](../README.md#install). The examples here follow the development build. Older releases may have different backup and log controls.

## Choose where a change applies

Use the settings icon on an app row to edit just that app. Confirm the package name before saving. The drawer’s **Setting Values** screen is for global settings. A global value can affect several apps.

A setting stores a value. A hook intercepts a particular call. An assignment connects a hook to an app. LSPosed scope determines which apps can load the module.

Saving an app-specific value can assign the hooks it needs. When you delete the last relevant value, XPrivacyFlux can release automatic assignments. Manual assignments remain until you remove them. Restart the target app after changing scope.

## Read an app’s logs

Open **Logs** from the app’s settings. Search matches hook names and message text, ignoring case. Select **New to Old** to show recent entries first.

| Filter | What it shows |
| --- | --- |
| All | Matching entries across types. **Show Installed** includes deployment entries. |
| Error | Recorded exceptions. Check these first if the target crashes. |
| Usage | Recorded calls and any available old and new values. |
| Deploy | Installation timestamps, even when **Show Installed** is off in All. |

The viewer uses the last recorded information per assignment. One hook can appear in several filters. Reopen the viewer to refresh. An installation entry alone cannot confirm that an app read a spoofed value.

## Save a backup

1. Open the navigation drawer and choose **Export Settings**.
2. Give the file a recognizable name. Select **Settings** for saved values and **Assignments** for app-to-hook links. Include **Definitions** for custom hooks. **All Hooks** also includes built-in hooks and can make a much larger file.
3. Choose **Export**, pick a private location and wait for confirmation. Keep your previous file until you have checked the new one.

The JSON file can contain identifiers, app names, recorded values and executable Lua. Keep it private. Only restore files you trust. Manager appearance preferences and LSPosed scope are managed separately.

## Restore a backup

1. Export the current state to a different file. Reboot first if you have just updated XPrivacyFlux.
2. Choose **Import Settings**, open the JSON file and review the counts. Check only the sections you want.
3. Leave **Replace all existing data in the selected sections** off to merge matching entries and keep unrelated ones. Turning it on removes entries absent from the file **across all apps in each selected section**. Use it only for a complete snapshot.
4. Tap **Apply** and check the result. A database failure rolls back all selected sections together. If the result is unknown, check the current data before retrying.
5. Verify scope in LSPosed, approve any requests and restart the affected apps. Framework approval happens separately from the database restore.

## Appearance

In **Preferences**, choose system, light or dark mode. **Monet** uses wallpaper colors on Android 12 and later. See the [screenshots](../README.md#screenshots).

[Recovery and common questions](troubleshooting.md)
