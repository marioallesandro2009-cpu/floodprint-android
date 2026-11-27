# FloodPrint: Android app

Android app for FloodPrint, an early warning system for blocked drains. It shows a live map, both water
heights against the limit, an estimate of the time left before the water reaches the limit, alerts with a
notification, flood news, education, and an admin area (login, full CRUD, site location by phone GPS).

Built by **Team Bulu Rebus** (SMK Strada Jakarta and SMA Tarsisius 1) for the IIT Challenge 2026.
The first version started in [orvin-prog/claude-floodprint-web](https://github.com/orvin-prog/claude-floodprint-web).

Companion repository: web and USB bridge in `floodprint-web`. The two share one Firestore database,
described in [CONTRACT.md](CONTRACT.md).

Kotlin, Jetpack Compose, Firebase (Firestore and Auth), osmdroid (OpenStreetMap), Coil.

## Build

1. Create a Firebase project and follow `SETUP.md` in the web repository.
2. Copy `firebase.properties.example` to `firebase.properties` and fill it in with the same Web app config.
3. Build:

```bash
./gradlew assembleDebug
```

Use the JDK bundled with Android Studio (`JAVA_HOME`). The APK is in `app/build/outputs/apk/debug/`.

To install on a phone: enable **USB debugging**, connect it, then `adb install -r app-debug.apk`.

## Notes

- Notifications appear while the app process is alive. Notifications with the app fully closed need an FCM sender, which is not built yet.
- The app shows "Belum ada data" until a device has sent a reading.
