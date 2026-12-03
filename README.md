# DNDSync

This app synchronizes **Do Not Disturb** (_DND_) and **Bedtime mode** from [Digital Wellbeing](https://play.google.com/store/apps/details?id=com.google.android.apps.wellbeing&hl=en_US) between an Android phone and a Wear OS watch.

### Features

- **1-way or 2-way DND sync** (preserving _Priority only_, _Alarms only_, and _Total silence_ modes).
- **Bedtime mode sync (Phone → Watch):** Automatically turns Bedtime mode on, pauses it, or turns it off on your watch to match Digital Wellbeing on your phone.
- **Bedtime mode on DND:** Optionally activate Bedtime mode on your watch whenever DND is enabled on your phone (useful on phones without Digital Wellbeing).
- **Watch → Phone sync:** Turning DND or Bedtime mode on/off on your watch can also toggle DND on your phone.

Majority of the credits go to [@rhaeus](https://github.com/rhaeus) for the initial app and to [@DreadedLama](https://github.com/DreadedLama) for developing the Bedtime Mode implementation.

### Confirmed Devices

- Nothing Phone (1) (_Android 13_) paired with Galaxy Watch 4 (_40mm_, _Wear OS 4.0_)
- OnePlus Nord N30 5G (_Android 14_) paired with Pixel Watch 1 (_Wear OS 5_)
- Android emulator (_Android 15_) paired with Wear OS emulator (_Wear OS 5_)

## Setup

**Installation and permission grants are done via ADB.**

### Prerequisites

- Build the APKs yourself (see [Developing](#developing)) or download `dndsync-mobile.apk` and `dndsync-wear.apk`.
- Keep Bedtime mode notifications enabled for Digital Wellbeing on your phone (_enabled by default_). The mobile app detects Bedtime mode via its notification because Digital Wellbeing has no public API.
- Have [Android Platform Tools (`adb`)](https://developer.android.com/tools/releases/platform-tools) installed.

### Phone

<p float="left">
  <img src="images/mobile.png" width="300" />
</p>

1. Enable **USB Debugging** in _Developer Options_ and connect your phone to your computer.
2. Install the mobile APK and grant Notification Listener and DND policy access via ADB (no UI navigation or Restricted Settings steps required):
   ```bash
   adb install dndsync-mobile.apk
   adb shell cmd notification allow_listener com.topjohnwu.dndsync/com.topjohnwu.dndsync.DNDNotificationService
   adb shell cmd notification allow_dnd com.topjohnwu.dndsync
   ```
3. Disconnect your phone (and optionally disable **USB Debugging**).
4. Open **DND Sync** and verify that **Notification Permission** shows **Notification access granted**.

> [!NOTE]
> If you prefer granting Notification Access manually from the phone UI instead of ADB and the toggle is greyed out on Android 13+, go to **Settings → Apps → DND Sync → ⋮ (top right) → Allow restricted settings** first.

### Watch

<img src="images/wear.png" width="200" />

Wear OS lacks UI screens for Notification Listener and Secure Settings permissions, so they must be granted via ADB.

1. Connect your watch to your computer via ADB over Wi-Fi by following Google's official [Debug a Wear OS app over Wi-Fi](https://developer.android.com/training/wearables/get-started/debug-wifi) guide.
2. Install the Wear OS APK and grant the required permissions:
   ```bash
   adb install dndsync-wear.apk
   adb shell cmd notification allow_listener com.topjohnwu.dndsync/com.topjohnwu.dndsync.DNDNotificationService
   adb shell pm grant com.topjohnwu.dndsync android.permission.WRITE_SECURE_SETTINGS
   ```
   - `allow_listener` lets the watch app observe and change DND state.
   - `WRITE_SECURE_SETTINGS` lets the watch app toggle Bedtime mode via `Settings.Global`.
3. Open **DNDSync** on the watch and confirm that **DND Permission** and **Secure Settings Permission** both show **Granted** (tap an item to refresh).

> [!IMPORTANT]
> Disable **ADB debugging** and **Debug over Wi-Fi** on the watch when finished to avoid battery drain.

## Settings

All settings are configured in the mobile app:

### Phone preferences

- **Sync DND state to watch:** Mirrors phone DND changes (including filter granularity) to the watch.
- **Enable Bedtime mode on DND sync:** Activates Bedtime mode instead of DND on the watch whenever DND is turned on on the phone (useful on phones without Digital Wellbeing).
- **Sync Bedtime mode to watch:** Mirrors Digital Wellbeing Bedtime mode (_enabled / paused / disabled_) from the phone to the watch.

### Watch preferences

- **Sync DND state to phone:** Mirrors DND (and Bedtime mode) changes from the watch to phone DND.
- **Vibrate on sync:** Vibrates the watch whenever its mode is synced from the phone.

## Developing

- **Build debug APKs:** `./gradlew assembleDebug`
  - Both `:mobile` and `:wear` use Gradle's default debug keystore automatically, so they share the same signing certificate required by Play Services Wear OS Data Layer.
- **Build release APKs:** `./gradlew assembleRelease`
  - Release builds use R8 code minification and resource shrinking and output unsigned APKs. Sign both APKs with the **same keystore** before installing.
- **Run Android Lint:** `./gradlew lint`
- **Architecture:**
  - `:common`: Zero-dependency shared contract (`WatchState`, `SetWatchState`, `WatchStateReport`, shared icons and `wear.xml` capability).
  - `:mobile`: Jetpack Compose Material 3 UI and `SyncCoordinator` (all sync policy and echo suppression).
  - `:wear`: Wear Compose Material 3 UI and stateless `WatchStateController` (reads/applies `None`, `Dnd(filter)`, `Bedtime`).
