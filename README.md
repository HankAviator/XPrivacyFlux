# XPrivacyFlux

![Ginger cat with a leaf, the XPrivacyFlux banner](docs/xprivacyflux-banner.png)

XPrivacyFlux (XpF) lets you change what individual Android apps receive when they ask for device information. Try one value in one app and check the result in its logs.

[Download the APK](https://github.com/HankAviator/XPrivacyFlux/releases/latest) · [User guide](docs/user-guide.md) · [Troubleshooting](docs/troubleshooting.md) · [Report a bug](https://github.com/HankAviator/XPrivacyFlux/issues/new?template=bug_report.yml)

## Install

- The APK requires Android 8.0 (API 26) or later. Your framework may require a newer Android version.
- You need working LSPosed with modern Xposed API 101 or 102 support. The module targets API 102. Follow the root and injection requirements of your framework.
- Before updating, use **Export Settings** and keep a private copy of your backup.

1. Install the signed APK from Releases.
2. In LSPosed, enable **XPrivacyFlux** and keep **System Framework** (`system`) selected. This loads the service the manager uses to read and save settings.
3. Reboot after installation or an update so the manager and service run the same code.

## Try one app

1. Search for a nonessential app in XPrivacyFlux. Tap the settings icon on its row.
2. Change one value and save it. Approve the LSPosed scope request if prompted. Verify the target app is selected alongside System Framework.
3. Force-stop and reopen the target app. Use the feature that reads the value, then return to its **Logs** and choose **Usage**.
4. To undo the change, delete the saved value and restart the app. Check for remaining manual hook assignments if the app stays in scope.

## Screenshots

<p>
  <img src="docs/screenshots/preferences-dark.png" width="30%" alt="Preferences with dark theme selected">
  <img src="docs/screenshots/preferences-light.png" width="30%" alt="Light theme with wallpaper colors enabled">
  <img src="docs/screenshots/logs.png" width="30%" alt="Usage logs filtered by a search term and ordered newest first">
</p>

Captured on Android 16 from the development build with sample log entries. See the [guide](docs/user-guide.md) for backup options and filter behavior.

## Limits and recovery

Only calls covered by active hooks can change. Apps may cache information or read it through another API, native code or a server. Keep Android permissions configured appropriately. Avoid experimenting on critical system components.

If an app breaks, remove that app from XPrivacyFlux scope in LSPosed and restart it. If the problem affects the whole phone, disable XPrivacyFlux in LSPosed and reboot. See [recovery instructions](docs/troubleshooting.md#how-do-i-recover) before deleting data.

## Development

See the [developer documentation](docs/development.md) for maintained references and test guidance.

Use `dev` for changes and testing. Releases come from `master`. With JDK 21, Android SDK platform 37.0 and build tools 37.0.0 installed, run these commands from the repository root.

```sh
./gradlew lintDebug testReleaseUnitTest assembleRelease
./gradlew -Psmoke connectedDebugAndroidTest
```

Use `gradlew.bat` on Windows. The second command needs an emulator or connected Android device. The smoke package has a separate application ID and uses an in-memory database. Leave it disabled in LSPosed. CI checks lint against the existing error baseline, runs unit tests and builds the instrumentation APK.

## Credits

XPrivacyFlux is based on [XPL-EX-NEXT v1.6.7 by Mobilelegends74](https://github.com/Mobilelegends74/XPL-EX/tree/3c2093a9c2003e7e43582ccded52a488c84e5f30). That project builds on [XPL-EX by 0bbedCode](https://github.com/0bbedCode/XPL-EX), which extended [XPrivacyLua by M66B](https://github.com/M66B/XPrivacyLua).
