<p align="center">
  <img src="design/final-icon.svg" alt="WOD Timer logo" width="128" height="128">
</p>

<h1 align="center">WOD Timer</h1>

<p align="center">
  A focused, offline CrossFit and functional-fitness timer for Android.
</p>

<p align="center">
  <a href="https://github.com/xichen-de/wod-timer/actions/workflows/android-ci.yml"><img src="https://github.com/xichen-de/wod-timer/actions/workflows/android-ci.yml/badge.svg?branch=main" alt="Android CI"></a>
</p>

WOD Timer is a local Android timer for CrossFit and functional-fitness workouts. It supports For Time, AMRAP, EMOM, and work/rest intervals, combines them into one Mix workout, and saves any setup as a preset.

## Screenshots

<table>
  <tr>
    <td align="center"><strong>Start again or pick a mode</strong></td>
    <td align="center"><strong>Combine blocks into a Mix</strong></td>
    <td align="center"><strong>Read it from across the gym</strong></td>
    <td align="center"><strong>Light and dark themes</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/home.png" alt="Home screen with the last workout, the five modes and saved presets" width="220"></td>
    <td><img src="docs/screenshots/mix-setup.png" alt="Setup of a Mix workout with AMRAP, rest, EMOM and For Time blocks" width="220"></td>
    <td><img src="docs/screenshots/active-timer.png" alt="Interval workout in its work phase, with the colored area showing the time left" width="220"></td>
    <td><img src="docs/screenshots/home-dark.png" alt="Home screen in the dark theme" width="220"></td>
  </tr>
</table>

## What it supports

- For Time with an optional time cap, AMRAP, EMOM with any interval length, and work/rest intervals
- Mix workouts: put any modes and rests in a row, repeat the whole sequence, and move on early with **Next block** (which can be undone for 10 seconds)
- One tap to repeat the last workout
- Tap-to-count rounds with split times for For Time and AMRAP
- Full-screen phase colors: orange to get ready, green for work, blue for rest; the brighter area sinks as time runs out
- A clock sized to be read from across the gym
- Quick +/- setup that remembers the last settings of each mode
- Reusable presets with backup and restore
- Sound and vibration cues, also with the screen locked, and an optional final-seconds warning
- Pause, resume, and reset; an accidental For Time finish can be undone
- Automatic immersive landscape timer
- Automatic light and dark themes
- Fully offline operation with no accounts, ads, analytics, or network permission

## Developer setup

Open the project in Android Studio, let Gradle sync, and run the `app` configuration on an Android 8.0/API 26 or newer device or emulator. The Gradle daemon runs on JDK 25 (see `gradle/gradle-daemon-jvm.properties`); Gradle downloads it automatically if it is not installed.

To verify the project from a terminal:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Timing logic uses Android's monotonic clock and should be tested with explicit timestamps rather than real-time waits. When changing the Room database, increment its version, add a migration, and commit the updated schema from `app/schemas`.

### Releases

Pushing a tag such as `v1.2.3` (or `v1.2.3-rc.1` for a pre-release) runs the release workflow, which tests, signs, and publishes the APK to GitHub Releases. The version code is derived from the tag as `major * 1000000 + minor * 1000 + patch`. The workflow needs the `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD` repository secrets.

To sign release builds locally, copy `keystore.properties.example` to `keystore.properties` and fill in your keystore details. Without it, `assembleRelease` still builds an unsigned APK.

## Built with

- Kotlin and Jetpack Compose with Material 3
- Room/SQLite local preset persistence
- Coroutines and StateFlow
- Foreground service for active workouts
- Custom PCM workout cues through Android `AudioTrack`

## Privacy

The app does not request internet access. Presets remain on the device and no usage data is collected.

## Install

Download the signed APK from [GitHub Releases](https://github.com/xichen-de/wod-timer/releases/latest). Android may ask you to allow installation from your browser or file manager.

## License

WOD Timer is available under the [MIT License](LICENSE). The bundled [Manrope](https://github.com/googlefonts/manrope) font is licensed under the [SIL Open Font License 1.1](app/src/main/assets/licenses/Manrope-OFL.txt).
