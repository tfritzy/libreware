# Simple Repeat Alarm

A free, open-source alarm clock for Android and iOS. Each alarm can:

- ring **once**, or **repeat on chosen weekdays**
- **ring repeatedly** every N minutes (1 min – 12 h) until an end time, including windows that cross midnight
- have a label and a snooze length (or no snooze)
- on Android also: any ringtone or silent, vibration, gradually increasing volume, and how long each ring
  lasts (5 seconds to 30 minutes, default 1 minute)

No accounts, ads, analytics or network access. Alarms are stored only on the device.

```
android/   Kotlin + Jetpack Compose (minSdk 26, targetSdk 36)
ios/       Swift + SwiftUI + AlarmKit (iOS 26+), generated with XcodeGen
store/     Store listing text, privacy policy, Play icon and feature graphic
tools/     Scripts that generate the icons and the fallback alarm tone
```

## How alarms ring

**Android.** Each alarm keeps exactly one pending `AlarmManager.setAlarmClock()` alarm for its next ring.
This is exact, exempt from Doze, and shows the alarm icon in the status bar. When it fires, a receiver
schedules the following ring and starts a foreground service. The service plays the sound on the alarm
stream, vibrates, and posts a full-screen notification that opens the ring screen over the lock screen.
Alarms are stored in device-protected storage, so they are re-armed and ring after a reboot even before
the phone is unlocked. They are also re-armed after app updates and time or time-zone changes. If the
chosen ringtone can't be played, the service falls back to the default alarm sound and then to a tone
bundled in the app.

**iOS.** Alarms are scheduled with AlarmKit (iOS 26), so they ring in Silent mode and through Focus,
with the system alarm UI on the Lock Screen and in the Dynamic Island. Each ring of a series is its own
system alarm. Repeating alarms use weekly schedules that the system keeps firing even if the app is never
opened again. One-time alarms use fixed dates and turn themselves off afterwards. Snooze uses AlarmKit's
countdown, shown by the bundled Live Activity extension. A series is limited to 100 rings on iOS.

**Permissions.** On first launch the app guides the user through every permission it needs and ticks each
one off when they return from Settings. On Android these are notifications, full-screen alarms (Android 14+),
exact alarms (Android 12), and optionally unrestricted battery use. On iOS the only one is alarm access.
If anything is missing later, a banner on the alarm list links back to setup. Android also warns when the
alarm volume is muted.

## Android

Requirements: JDK 17+ and the Android SDK (API 36). Gradle is provided by the wrapper.

```sh
cd android
./gradlew testDebugUnitTest      # schedule logic tests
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

- Create the app in Play Console. Package: `com.libreware.simplerepeatalarm`. Enable Play App Signing.
- Store listing: use the text in `store/listing.md`, `store/android/icon-512.png`,
  `store/android/feature-graphic-1024x500.png`, and the five images in `store/android/screenshots/`.
- App content:
  - **Privacy policy**: host `store/privacy-policy.md` somewhere public (e.g. GitHub Pages) and paste the URL.
  - **Data safety**: no data collected, no data shared.
  - **Ads**: no ads. **Target audience**: 13+ (or general). **Content rating**: complete the questionnaire.
    It's a utility with no user content.
  - **Exact alarm permission (`USE_EXACT_ALARM`)**: declare the core use case as *Alarm clock*.
  - **Full-screen intent (`USE_FULL_SCREEN_INTENT`)**: declare *Alarm clock*.
  - **`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`**: only used by the optional "Run in background" setup step.
    Justify it as an alarm clock whose core function (ringing on time) breaks if the system pauses the app.
  - **Foreground service (`mediaPlayback`)**: say it plays the alarm sound while an alarm rings,
    started by the user's scheduled alarm. Play asks for a short video showing an alarm ringing.
- Upload the AAB to an internal or closed test track first. New personal developer accounts must run a
  closed test with testers before production access is granted.

## iOS

Requirements: a Mac with Xcode 26+ and [XcodeGen](https://github.com/yonaskolb/XcodeGen).

```sh
cd ios
brew install xcodegen
xcodegen                          # creates SimpleRepeatAlarm.xcodeproj
open SimpleRepeatAlarm.xcodeproj
```

In Xcode, select your team under *Signing & Capabilities* for both the `SimpleRepeatAlarm` and
`AlarmWidget` targets. Alternatively, set `DEVELOPMENT_TEAM` in `project.yml` and re-run `xcodegen`.
Run the tests with ⌘U. AlarmKit only rings on a real device, not in the Simulator.

### App Store submission checklist

- In App Store Connect create the app with bundle ID `com.libreware.simplerepeatalarm`. The widget uses
  `com.libreware.simplerepeatalarm.widget`, and Xcode's automatic signing registers both.
- Product → Archive → Distribute App → App Store Connect.
- Listing: text from `store/listing.md`, 6.9" iPhone screenshots, privacy policy URL, support URL.
- **App Privacy**: Data Not Collected. Export compliance is pre-answered (`ITSAppUsesNonExemptEncryption = NO`).
- Age rating questionnaire: all "None".

## Generated assets

```sh
python tools/make_icons.py .      # iOS app icon, Play hi-res icon
python tools/store_graphics.py    # Play screenshots + feature graphic, from store/android/raw/
python tools/store_graphics.py --ios <dir>   # App Store 6.9" screenshots from iOS captures
python tools/make_tone.py android/app/src/main/res/raw/fallback_alarm.wav
```
