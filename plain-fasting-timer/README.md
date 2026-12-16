# Plain Fasting Timer

A free, open-source intermittent fasting timer for Android and iOS. It:

- times a fast to the second, with a ring that fills toward the goal
- has every plan built in (12:12, 14:10, 16:8, 18:6, 20:4, 23:1, 24, 36, 48 and 72 hours) and any custom
  goal from 1 to 120 hours
- notifies you when you reach your goal, with an End fast action (on Android it can also keep a quiet timer
  notification while you fast)
- can remind you to start fasting at a set time on the days you choose, with a Start fast action
- lets you change the start time, goal or note of a running fast
- keeps the full history with stats: current streak, average of the last 7, longest fast, goals met, and a
  chart of the last 7
- lets you add, edit and delete past fasts, each with an optional note
- keeps a simple weight log (kg or lb) with the current weight, the change over 30 days and a 90-day chart
- exports and imports fasts as CSV (`start,end,goal_minutes,note`, ISO 8601 with offset; files without the
  note column still import) and the weight log as CSV (`time,weight_kg`)

No accounts, ads, analytics or network access. Fasts and weights are stored only on the device.

```
android/   Kotlin + Jetpack Compose (minSdk 26, targetSdk 36)
ios/       Swift + SwiftUI (iOS 17+), generated with XcodeGen
store/     Store listing text and translations, privacy policy, Play icon, feature graphic, screenshots
tools/     Translations, icon, store graphics and emulator capture scripts
```

## How the goal notification works

**Android.** While a fast is running, the app keeps one `AlarmManager.setAndAllowWhileIdle()` alarm at the
goal time. It is re-armed after a reboot, an app update, and time or time-zone changes. When it fires, the
app posts the goal notification (if turned on) and updates the ongoing timer notification. No exact-alarm
permission is needed, so the notification can arrive a few minutes late in deep Doze.

**iOS.** A local notification is scheduled for the goal time and rescheduled whenever the fast or the goal
changes.

The app asks for notification permission the first time you start a fast, not on first launch. If it is off,
the timer shows a banner that links to the system setting.

## Translations

`tools/i18n.py` holds the English strings, and `tools/i18n_langs/` holds one file per language (22 languages).
Running `python tools/i18n.py` writes the Android `values*/strings.xml` files and the iOS
`Localizable.xcstrings`. Store listing translations are in `store/translations/`; check their lengths with
`python tools/check_translations.py`.

## Android

Requirements: JDK 17+ and the Android SDK (API 36). Gradle is provided by the wrapper.

```sh
cd android
./gradlew testDebugUnitTest      # fast, CSV and localization tests
./gradlew installDebug           # run on a connected phone
```

### Release build

1. Create an upload key once. Keep it and its passwords safe:
   ```sh
   keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
   ```
2. Create `android/keystore.properties`. It is git-ignored:
   ```properties
   storeFile=upload.jks
   storePassword=...
   keyAlias=upload
   keyPassword=...
   ```
3. `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`

Bump `versionCode`/`versionName` in `android/app/build.gradle.kts` for every upload.

### Google Play submission checklist

- Create the app in Play Console. Package: `com.libreware.plainfastingtimer`. Enable Play App Signing.
- Store listing: use the text in `store/listing.md` and `store/translations/`, `store/android/icon-512.png`,
  the feature graphics and the screenshots in `store/android/`.
- App content:
  - **Privacy policy**: link to `store/privacy-policy.md`.
  - **Data safety**: no data collected, no data shared.
  - **Health apps declaration**: a fasting timer; it stores fasting times on the device only.
  - **Ads**: no ads. **Target audience**: 18+ is the safest choice for a fasting app. **Content rating**:
    complete the questionnaire.
- Upload the AAB to an internal or closed test track first.

## iOS

Requirements: a Mac with Xcode 16+ and [XcodeGen](https://github.com/yonaskolb/XcodeGen).

```sh
cd ios
brew install xcodegen
xcodegen                          # creates PlainFastingTimer.xcodeproj
open PlainFastingTimer.xcodeproj
```

Select your team under *Signing & Capabilities*, or set `DEVELOPMENT_TEAM` in `project.yml` and re-run
`xcodegen`. Run the tests with ⌘U.

### App Store submission checklist

- In App Store Connect create the app with bundle ID `com.libreware.plainfastingtimer`.
- Product → Archive → Distribute App → App Store Connect.
- Listing: text from `store/listing.md`, 6.9" iPhone screenshots, privacy policy URL, support URL.
- **App Privacy**: Data Not Collected. Export compliance is pre-answered (`ITSAppUsesNonExemptEncryption = NO`).

## Generated assets

```sh
python tools/make_icons.py                   # iOS app icon, Play hi-res icon
python tools/capture_android.py              # raw screens from an emulator, every store language
python tools/store_graphics.py               # Play screenshots + feature graphics from the raw screens
python tools/store_graphics.py --ios <dir>   # App Store 6.9" screenshots from iOS captures
```

CI (`.github/workflows/plain-fasting-timer.yml`) builds and tests both apps on every push. A push whose
commit message contains `[capture]` also captures every language on four emulators at once, renders
the store graphics and commits them back to the branch.
