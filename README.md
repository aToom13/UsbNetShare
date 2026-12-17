# USB Net Share

Open USB tethering settings from one screen or a Quick Settings tile. Android handles the actual switch, so you stay in control of when your computer uses your phone’s connection.

<img src="docs/media/demo.gif" width="300" alt="USB Net Share opens Hotspot and tethering, then requests a Quick Settings tile on Android 16">

## Get started

1. Look for a signed APK on the [Releases page](https://github.com/aToom13/UsbNetShare/releases), or build the debug APK below.
2. Connect your phone to your computer with a USB data cable.
3. Tap **Open USB Tethering Settings** and turn on **USB tethering**. If Android opens a broader settings page, search for “tethering”.
4. On Android 13 or later, tap **Add Quick Settings Tile** and confirm. On Android 11 and 12, swipe down twice, tap **Edit**, and drag **USB tethering** into the panel.

The tile opens Settings. It does not enable sharing silently. A charge-only cable, carrier restriction or device policy can disable tethering. Changing USB mode may briefly interrupt ADB.

## Device support

Android 11 or later (API 30+). The app checks that a system activity is available and accessible before starting it. It tries the following targets in order and skips unavailable or restricted screens.

1. `android.settings.TETHER_SETTINGS` in `com.android.settings`, including Samsung One UI’s tethering screen.
2. `com.android.settings/.TetherSettings`.
3. A system handler for the same tethering action on other Android builds.
4. Wireless settings, then general settings.

**Settings target** shows the first accessible component. The status panel reports the default network transport and USB connection while the app is visible. On Android 16+, the app also checks reported tethered interfaces for USB, RNDIS and NCM. **USB network detected** means the phone reports a USB network function. It does not guarantee internet access. Some devices omit USB state or use different interface names, so the app may show **Unknown** or miss an active connection.

The demo was recorded on an Android 16 emulator without physical USB passthrough. The USB switch is disabled there. Device-specific screens and physical data sharing depend on your phone.

## Privacy

The app uses `ACCESS_NETWORK_STATE` for local status. It requests no internet permission, root access or Shizuku access. It has no analytics or background polling.

## Build and install

Use JDK 17, Android SDK Platform 37.0 and Build Tools 35.0.0 and 36.0.0.

Set `ANDROID_HOME` or put your SDK location in an untracked `local.properties` as `sdk.dir=/path/to/sdk`. Use the included Gradle wrapper.

```sh
./gradlew assembleDebug testDebugUnitTest lint assembleRelease
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
```

Replace `emulator-5554` with your emulator serial. Android only permits an in-place update signed by the same key. Use a fresh emulator if the existing installation has a different signature.

### Release signing

Without `keystore.properties`, Gradle builds `app/build/outputs/apk/release/app-release-unsigned.apk`. Sign it before installation or distribution. To sign during the build, create a private `keystore.properties` in the repository root with `storeFile` (absolute or relative to the repository root), `storePassword`, `keyAlias` and `keyPassword`. Keep the key outside the repository. Never commit signing credentials.

GitHub Actions runs a clean build, unit tests and lint. Its artifact contains a debug APK, an unsigned release APK and `SHA256SUMS`. After extracting the artifact, run `sha256sum -c SHA256SUMS` in its root.

## License

[MIT](LICENSE) © 2026 Atom13.
