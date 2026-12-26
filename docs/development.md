# Development

Open the project in Android Studio, let Gradle sync, and run the `app` configuration on an Android 8.0/API 26 or newer device or emulator. The Gradle daemon runs on JDK 25 (see `gradle/gradle-daemon-jvm.properties`); Gradle downloads it automatically if it is not installed.

To verify the project from a terminal:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Timing logic uses Android's monotonic clock and should be tested with explicit timestamps rather than real-time waits. When changing the Room database, increment its version, add a migration, and commit the updated schema from `app/schemas`.

## Releases

Pushing a tag such as `v1.2.3` (or `v1.2.3-rc.1` for a pre-release) runs the release workflow, which tests, signs, and publishes the APK to GitHub Releases. The version code is derived from the tag as `major * 1000000 + minor * 1000 + patch`. The workflow needs the `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD` repository secrets.

To sign release builds locally, copy `keystore.properties.example` to `keystore.properties` and fill in your keystore details. Without it, `assembleRelease` still builds an unsigned APK.

## Built with

- Kotlin and Jetpack Compose with Material 3
- Room/SQLite local preset persistence
- Coroutines and StateFlow
- Foreground service for active workouts
- Custom PCM workout cues through Android `AudioTrack`
