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

## Device layout

The UI adapts to the Galaxy Z Fold6 cover display and the unfolded inner display, including tap/drag scrubbing on the 96-hour tide curve.
