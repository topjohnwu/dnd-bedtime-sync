# DNDSync

This app synchronizes **Do Not Disturb** (_DND_) and **Bedtime mode** (from [Digital Wellbeing](https://play.google.com/store/apps/details?id=com.google.android.apps.wellbeing&hl=en_US) or **Samsung Modes & Routines** Sleep mode) between an Android phone and a Wear OS watch.

### Features

| Mode | Phone → Watch | Watch → Phone |
| --- | --- | --- |
| **Do Not Disturb** | All phones | All phones |
| **Bedtime / Sleep mode** | All phones | Samsung phones only _(via Modes & Routines)_ |

- **Bidirectional DND sync:** Works in both directions on all phones, preserving _Priority only_, _Alarms only_, and _Total silence_ modes.
- **Bedtime / Sleep mode sync:**
  - **Samsung phones:** Full bidirectional sync. Phone → Watch observes Samsung Sleep mode directly, and Watch → Phone triggers Sleep mode through two preconfigured routines imported directly from the app into **Samsung Modes & Routines**.
  - **Other Android phones:** One-way (**Phone → Watch**) via Digital Wellbeing Bedtime notifications (_enabled / paused / disabled_). Because Android/Digital Wellbeing provides no API to toggle phone Bedtime mode, toggling Bedtime mode on your watch can only toggle **phone DND** instead.
- **Use Bedtime mode for DND:** Optionally enable Bedtime mode instead of DND on your watch whenever phone DND turns on.

### Confirmed Devices

- Samsung Galaxy Z TriFold (_Android 17_) paired with Pixel Watch 5 (_Wear OS 7.1_)
- Android emulator (_Android 17_) paired with Wear OS emulator (_Wear OS 7_)
- Nothing Phone (1) (_Android 13_) paired with Galaxy Watch 4 (_40mm_, _Wear OS 4.0_)
- OnePlus Nord N30 5G (_Android 14_) paired with Pixel Watch 1 (_Wear OS 5_)

## Setup

### Prerequisites

- Download `dndsync-mobile.apk` and `dndsync-wear.apk`.
- Keep Bedtime mode notifications enabled for Digital Wellbeing on non-Samsung phones (_enabled by default_). The mobile app detects Digital Wellbeing Bedtime mode via its notification because Digital Wellbeing has no public API (on Samsung devices, it observes `Settings.Global` directly).
- Have [Android Platform Tools (`adb`)](https://developer.android.com/tools/releases/platform-tools) installed.

### Phone

<p float="left">
  <img src="images/mobile.png" height="540" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="images/mobile_samsung.png" height="540" />
</p>

1. Enable **USB Debugging** in _Developer Options_ and connect your phone to your computer.
2. Install the mobile APK and grant Notification Listener and DND policy access via ADB:
   ```bash
   adb install -g dndsync-mobile.apk
   adb shell cmd notification allow_listener com.topjohnwu.dndsync/.DNDNotificationService
   adb shell cmd notification allow_dnd com.topjohnwu.dndsync
   ```
3. Disconnect your phone (and optionally disable **USB Debugging**).
4. Open **DND Sync** and verify that the status card shows **Watch connected** and **Ready to sync DND and Bedtime** (with no notification access warning banner).
5. **Samsung devices (optional):** To also toggle Samsung **Sleep mode** from watch Bedtime changes:
   - Ensure **Sync Bedtime to Sleep mode** is enabled in **DND Sync** (granting notification permission if prompted), then tap **Sleep ON** and **Sleep OFF** to import both trigger routines into Samsung Modes & Routines.
   - Enable **Notification access** for **Modes and Routines** so the imported `Notification received` routines can trigger. Modes and Routines will prompt you during import, or you can turn it on in **Settings → Apps → ⋮ (More options) → Special access → Notification access → Modes and Routines**.

### Watch

<img src="images/wear.png" width="200" />

Wear OS lacks UI screens for Notification Listener and Secure Settings permissions, so they must be granted via ADB.

1. Connect your watch to your computer via ADB over Wi-Fi by following Google's official [Debug a Wear OS app over Wi-Fi](https://developer.android.com/training/wearables/get-started/debug-wifi) guide.
2. Install the Wear OS APK and grant the required permissions:
   ```bash
   adb install -g dndsync-wear.apk
   adb shell cmd notification allow_listener com.topjohnwu.dndsync/.DNDNotificationService
   ```
   - `-g` grants `WRITE_SECURE_SETTINGS` (so the watch app can toggle Bedtime mode via `Settings.Global`).
   - `allow_listener` lets the watch app observe and change DND state.
3. Open **DNDSync** on the watch and confirm that **DND Permission** and **Secure Settings Permission** both show **Granted** (tap an item to refresh).

> [!IMPORTANT]
> Disable **ADB debugging** and **Debug over Wi-Fi** on the watch when finished to avoid battery drain.

## Settings

All settings are configured in the mobile app:

### Phone to Watch

- **Sync DND to watch:** Mirror phone Do Not Disturb changes (including filter granularity) to your watch.
- **Use Bedtime mode for DND:** Enable watch Bedtime mode instead of DND when phone DND turns on (useful on phones without Digital Wellbeing).
- **Sync Bedtime to watch:** Mirror Digital Wellbeing Bedtime mode (_enabled / paused / disabled_) or Samsung Sleep mode from your phone to your watch.
- **Vibrate watch on sync:** Vibrate the watch whenever its mode is updated from the phone.

### Watch to Phone

- **Sync DND to phone:** Mirror watch Do Not Disturb changes to phone DND.
- **Sync Bedtime as DND** _(non-Samsung phones)_: Enable phone Do Not Disturb when watch Bedtime mode turns on.
- **Sync Bedtime to Sleep mode** _(Samsung phones)_: Trigger Samsung Sleep mode via Modes & Routines when watch Bedtime changes, with inline **Sleep ON** / **Sleep OFF** routine import buttons once enabled.

## Developing

Both `:mobile` and `:wear` must be signed with the **same keystore** for Play Services Wear OS Data Layer communication to work.

- **Custom signing:** Copy [`signing.properties.sample`](signing.properties.sample) to `signing.properties` to sign both `debug` and `release` APKs for `:mobile` and `:wear` with your keystore. Otherwise, both build types fall back to Gradle's shared debug keystore automatically.
- **Build debug APKs:** `./gradlew assembleDebug`
- **Build release APKs:** `./gradlew assembleRelease` (uses R8 code minification and resource shrinking)
- **Run Android Lint:** `./gradlew lint`
- **Architecture:**
  - `:common`: Zero-dependency shared contract (`WatchState`, `SetWatchState`, `WatchStateReport`, shared icons and `wear.xml` capability).
  - `:mobile`: Jetpack Compose Material 3 UI, `SyncCoordinator` (all sync policy and echo suppression), and Samsung `.rtn` routine generation/triggers.
  - `:wear`: Wear Compose Material 3 UI and stateless `WatchStateController` (reads/applies `None`, `Dnd(filter)`, `Bedtime`).

## Credits

- [@rhaeus](https://github.com/rhaeus) — initial DNDSync app
- [@DreadedLama](https://github.com/DreadedLama) — Digital Wellbeing Bedtime mode implementation
- [@Silleellie](https://github.com/Silleellie) — language-independent Bedtime detection, Pixel Watch support, and centralized settings
- [@Turtlepaw](https://github.com/Turtlepaw) — Kotlin, Jetpack Compose, and Material 3 migration
- [@topjohnwu](https://github.com/topjohnwu) — Samsung Modes & Routines integration and architecture/UI overhaul
