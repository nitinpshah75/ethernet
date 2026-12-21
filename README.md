# Galaxy Ethernet Auto-Tether (prototype 0.1)

Target: Samsung Galaxy A14 5G, Android 15, mobile data -> USB-C hub Ethernet.

## Important scope / limitation

This is a **prototype Android Studio source project**, not a verified APK. It monitors the Ethernet network transport and includes an Accessibility Service that can click the Samsung "Ethernet tethering" row **when that row is visible in Samsung Settings**.

Android does not expose a normal third-party permission that grants silent control of the tethering toggle. `TETHER_PRIVILEGED` is restricted; ADB or Shizuku does not magically grant that signature/system permission. This prototype therefore does not yet guarantee zero-touch enablement from a fully closed/background state. The next device-test step is to determine whether the A14 firmware permits the accessibility service to bring up the relevant Settings screen under Android's background-activity-launch rules, and to tune the exact Samsung UI node hierarchy.

Do not rely on this prototype for unattended networking until tested on the actual handset and USB-C hub.

## Build

1. Install Android Studio with Android SDK Platform 35 and JDK 17.
2. Open this folder in Android Studio.
3. Allow Gradle sync.
4. Build > Build Bundle(s) / APK(s) > Build APK(s).
5. Install the debug APK on the A14 5G.

## First-run setup

1. Open the app and grant notification permission.
2. Tap "Open Accessibility settings".
3. Enable "Galaxy Ethernet Auto-Tether" under Installed apps / Accessibility.
4. Return to the app and tap "Start automatic monitoring".
5. Connect the USB-C Ethernet hub and cable.
6. Inspect the notification and test Samsung Settings behaviour.

Samsung battery settings: set the app to Unrestricted and ensure it is not in Sleeping apps / Deep sleeping apps.

## Manual stop

Use the Stop action in the persistent notification. Re-open the app and start monitoring to resume.

## Current prototype behaviour

- Registers an Ethernet-only ConnectivityManager network callback.
- Starts a foreground service with an ongoing notification.
- Attempts to click the Ethernet tethering row when Samsung Settings is already visible.
- Restarts monitoring on BOOT_COMPLETED and app update broadcasts.

## Known gaps before a reliable release

- Automatic launch of Settings from the background may be blocked by Android.
- Samsung UI text / hierarchy may differ by One UI build and language.
- Adapter link detection depends on the USB-C hub and Ethernet chipset.
- Boot auto-start and foreground-service policy must be tested on the exact firmware.
- No automated device test has been run yet.


## App screen: Start / Stop

The app screen now has explicit START AUTOMATIC TETHERING and STOP AUTOMATIC
TETHERING buttons. Pressing STOP stores the disabled state, so the boot receiver
will not restart monitoring after reboot or app update. Press START to enable
monitoring and automatic boot recovery again. The notification Stop action also
clears the saved enabled state.
