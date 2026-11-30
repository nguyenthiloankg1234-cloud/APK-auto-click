# Hold Macro (Android Studio project)

This is an Android Studio source project for a simple hold-to-repeat screen tap utility.

## What it does
- Shows a floating `GIỮ ĐỂ CLICK` control.
- Holding the floating control repeatedly taps a configured screen coordinate.
- Releasing the control stops the repeat loop.
- The interval is configurable in milliseconds (60–5000 ms).

## Build
1. Open this folder in Android Studio.
2. Allow Gradle sync to finish.
3. Build > Build Bundle(s) / APK(s) > Build APK(s).
4. Android Studio creates the APK under `app/build/outputs/apk/debug/`.

## First run
1. Open Hold Macro.
2. Enable its Accessibility service in Android Settings > Accessibility.
3. Grant "Display over other apps".
4. Enter the target X/Y coordinate and interval, then tap "Lưu và bật nút macro".
5. Open the target app/game and hold the floating button to repeat taps. Release to stop.

## Important
- This project provides source code, not a prebuilt APK. Building requires Android Studio/Android SDK.
- Accessibility permission is powerful. Enable it only for this app if you understand and accept the permission.
- The floating control's default position and the target tap coordinate are separate. Adjust X/Y for your screen resolution and desired target.
- Android may restrict accessibility gestures in secure screens or some apps. Test in a harmless screen first.
- Minimum interval is 60 ms to avoid an excessively aggressive tap rate.
