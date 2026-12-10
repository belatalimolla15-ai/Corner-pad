# CornerPad Android Accessibility App (Full Mobile Control)

This native Android (Kotlin) project automatically asks for **Display Over Other Apps** and **Accessibility Service** permission on app launch so you can control **every app on your phone** (Home Screen, WhatsApp, YouTube, Instagram, Chrome, Settings).

## Synced Settings Included
- Pointer Speed: 2.15x
- Scroll Speed: 2.20x
- Corner Dock Side: Bottom-right
- Trackpad Size: 188dp

## Option A: Build APK Without a PC (Free via GitHub Actions)
1. Unzip this folder and upload all files to a new GitHub repository.
2. Open the **Actions** tab in GitHub and run **Build CornerPad Android APK**.
3. Download **CornerPad-Mouse-APK** (`app-debug.apk`) directly onto your phone and install it.

## Option B: Build APK on PC (Android Studio)
1. Unzip and open the folder in **Android Studio**.
2. Click **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
3. Install the APK on your phone and open **CornerPad Mouse** — it will immediately prompt for:
   - **Step 1**: Allow Display over other apps
   - **Step 2**: Enable CornerPad PC Mouse in Accessibility Settings

> Android 13/14/15 Tip: If Android shows "Restricted setting" for sideloaded APKs, open **Settings > Apps > CornerPad Mouse > ⋮ (top right) > Allow restricted settings**, then switch Accessibility ON.
