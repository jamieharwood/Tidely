# Tidely for Android

Native Kotlin + Jetpack Compose client for Tidely. Tide predictions are computed on-device from the bundled Neaps harmonic database, matching the Rust web app. Place search uses the public Open-Meteo and Nominatim APIs. An optional Tidely backend URL can be set if you prefer to reuse a NAS instance.

## Build

```bash
cd android
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

Requires JDK 17+ and an Android SDK with platform 35.

## Debug signing

Debug builds are signed with the repo-tracked keystore `keystore/tidely-debug.jks` (alias `tidely-debug`, store and key password `android`). Every machine therefore produces identically signed debug APKs, so a newer sideloaded build can install over the previous one.

This key is for sideloaded debug builds only. It is intentionally public. Any future Play Store release must use a separate private upload key that is never committed.

SHA-256 certificate digest of the debug signing key:

```text
ff6f4d33583768230191e734776135db5ca1b1a5dd9c3b4a99cb2e0fa430c99d
```

## Device layout

The UI adapts to the Galaxy Z Fold6 cover display and the unfolded inner display, including tap/drag scrubbing on the 96-hour tide curve.

## Home-screen widget

Add the **Tidely** tide curve widget from the launcher. It follows the shore selected in the app, or you can pin a recent shore when the widget is added. The widget is resizable from a 3×1 curve with the next high and low up to a larger 24-hour curve with labels, and it refreshes about every 30 minutes so the now-marker stays current. Predictions are computed on-device from the bundled harmonic database.
