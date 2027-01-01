# Tidely for Android

Native Kotlin + Jetpack Compose client for Tidely. Tide predictions are computed on-device from the bundled Neaps harmonic database, matching the Rust web app. Place search uses the public Open-Meteo and Nominatim APIs. An optional Tidely backend URL can be set if you prefer to reuse a NAS instance.

The same APK runs on phones, tablets, Amazon Fire tablets, and Fire TV. Fire TV uses a 10-foot layout with D-pad focus. There are no Google Play Services, Firebase, or Play Billing dependencies.

## Build

```bash
cd android
./gradlew testPlayDebugUnitTest testAmazonDebugUnitTest
./gradlew assemblePlayDebug assembleAmazonDebug
```

Debug APKs:

- `app/build/outputs/apk/play/debug/app-play-debug.apk`
- `app/build/outputs/apk/amazon/debug/app-amazon-debug.apk`

Requires JDK 17+ and an Android SDK with platform 36.

`play` and `amazon` are product flavors with the same `store` dimension used by Orbitly. Tidely currently ships the same code in both flavors; the split keeps Amazon Fire builds independent of any future Play-only libraries.

## Debug signing

Debug builds are signed with the repo-tracked keystore `keystore/tidely-debug.jks` (alias `tidely-debug`, store and key password `android`). Every machine therefore produces identically signed debug APKs, so a newer sideloaded build can install over the previous one.

This key is for sideloaded debug builds only. It is intentionally public. Store releases must use a separate private key that is never committed.

SHA-256 certificate digest of the debug signing key:

```text
ff6f4d33583768230191e734776135db5ca1b1a5dd9c3b4a99cb2e0fa430c99d
```

## Release signing

Put the private release keystore path and passwords in `keystore.properties` (gitignored) or in these environment variables:

| Variable | `keystore.properties` |
|---|---|
| `TIDELY_KEYSTORE_FILE` | `storeFile` |
| `TIDELY_KEYSTORE_PASSWORD` | `storePassword` |
| `TIDELY_KEY_ALIAS` | `keyAlias` |
| `TIDELY_KEY_PASSWORD` | `keyPassword` |

```bash
./gradlew assembleAmazonRelease
```

The Amazon release APK is `app/build/outputs/apk/amazon/release/app-amazon-release.apk`. Release builds are left unsigned when no private keystore is configured; they never fall back to the public debug key.

## Device layout

The UI adapts to the Galaxy Z Fold6 cover display and the unfolded inner display, including tap/drag scrubbing on the 96-hour tide curve. Tide-day cards use one column on compact phones, two columns on the Fold inner display and tablets, and four columns only when the window is wide enough for each HIGH/LOW row to stay on one line. Tablets use the same layout at a larger width. Fire TV uses a landscape 10-foot layout: large type, visible D-pad focus, a full-width tide curve, today's highs and lows, the next 3 days, and shore selection with the remote. Every Fire TV section is a D-pad focus target and scrolls fully into view when focused. Vertical drags that start on the tide curve still scroll the page on phones and Fire tablets.

Location hardware is optional. Fire tablets and Fire TVs without GPS can still search for a shore. The Fire TV layout does not request location.

## Home-screen widget

Add the **Tidely** tide curve widget from the launcher. It follows the shore selected in the app, or you can pin a recent shore when the widget is added. The widget is resizable from a 3×1 curve with the next high and low up to a larger 24-hour curve with labels, and it refreshes about every 30 minutes so the now-marker stays current. Predictions are computed on-device from the bundled harmonic database. The widget uses Glance and WorkManager only; it does not need Google Play Services. Amazon's stock Fire tablet launcher does not expose a widget picker, so the widget is available when a widget-capable launcher is used.
