# EtherBoot — Android 15 Auto Ethernet Tethering

Mode: **Accessibility Automation (No Root, Works After Reboot)**
Target: **Samsung Galaxy A14 (Android 15 / One UI 7, non-rooted)**
Package: `com.etherboot.autostart`

## Build the APK (No Android Studio Required)

1. Create a new repository on GitHub.
2. Upload all files from this folder (including the hidden `.github/workflows/build-apk.yml` folder).
3. Open the **Actions** tab on GitHub and wait ~2 minutes for **Build Android APK** to finish.
4. Download the **EtherBoot-debug-apk** artifact, unzip it, and install `app-debug.apk` on your Samsung A14.

## Build with Android Studio

1. Open this folder in Android Studio.
2. Wait for Gradle Sync to finish.
3. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. Copy `app/build/outputs/apk/debug/app-debug.apk` to your phone and install.

## Samsung Galaxy A14 (Android 15 / One UI 7) Post-Install Steps

1. Open **Settings → Apps → EtherBoot**.
2. Tap the **⋮** menu (top right) → **Allow restricted settings**.
3. Open **Settings → Accessibility → Installed apps → EtherBoot** and turn it **ON**.
4. Open **Settings → Apps → EtherBoot → Battery** → choose **Unrestricted**.
5. Open **Settings → Device care → Battery → Background usage limits → Never auto sleeping apps** → add **EtherBoot**.
6. Allow **Notifications** so the foreground monitor stays active.
7. Plug in your USB-to-Ethernet adapter and tap **Test Enable Ethernet Tethering Now**, then test a full reboot.

## Important Android 15 Note

On non-rooted Android 15, third-party apps cannot silently flip Ethernet tethering using standard APIs because `TETHER_PRIVILEGED` is restricted to system/shell apps. This build works around that safely by waiting for boot/unlock or USB plug-in, opening Samsung Tethering Settings, flipping the Ethernet tethering switch ON automatically, and returning you to the previous screen.
