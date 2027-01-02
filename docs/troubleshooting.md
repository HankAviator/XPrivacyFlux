# XPrivacyFlux troubleshooting

## Why does the manager open but changes have no effect?

Opening the manager alone does not verify activation. In LSPosed, check that XPrivacyFlux is enabled and **System Framework** is in scope. Reboot after installing or updating. Check the target package in the correct Android profile, confirm the value was saved and restart the target. Exercise the relevant feature before checking **Logs → Usage**.

## Why did scope stay the same?

Check for an outstanding LSPosed approval request. If needed, select the target manually in LSPosed. Removing a saved value can leave other active hooks, including manually assigned ones. Check the app’s assignments before removing scope. Keep System Framework selected.

## Why are the logs empty?

Clear the search, choose **All** and enable **Show Installed**. Reopen the target app and trigger the feature again. Usage reporting depends on the hook. A cached value or a different API can bypass that hook.

## Why did my import fail?

- **Invalid file** means validation failed before writing. Check that you chose an XPrivacyFlux export and that it contains complete sections. A truncated file, duplicate key or missing script can cause rejection.
- **Too large** means the restore exceeded 16 MiB of compact JSON or 512 KiB compressed. Export smaller sections separately. Each import commits independently.
- **Rolled back** means the database rejected a write. The reported count shows where it failed. Earlier writes from that import were undone.
- **Could not confirm** means the manager received no reliable result. Reboot after an update and inspect the current settings before retrying.
- **Scope synchronization failed** means the database was saved. Check affected packages in LSPosed before restarting them.

## How do I recover?

1. If one app crashes, temporarily remove it from XPrivacyFlux scope in LSPosed. Force-stop and reopen it.
2. Delete the last changed value or remove the problematic assignment. Alternatively, [restore a trusted backup](user-guide.md#restore-a-backup). Merging preserves extra entries, so remove a newly added bad entry explicitly.
3. If several apps or System UI are affected, disable XPrivacyFlux in LSPosed and reboot. If Android cannot start normally, follow your root manager’s documented module recovery procedure to disable LSPosed temporarily. Avoid clearing app data or deleting databases as a first step.
4. Re-enable only after isolating the change. Start with System Framework and one test app.

## What should I include in a bug report?

Use the [bug report form](https://github.com/HankAviator/XPrivacyFlux/issues/new?template=bug_report.yml). Include the smallest reproducible example. Remove identifiers, location, account data, tokens and unrelated package names. Never attach an entire backup.
