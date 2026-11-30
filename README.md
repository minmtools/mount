# Mount

Understand your money

Mount is a personal finance app by minmtools for keeping track of what comes in, what goes out and how much is left in each account

Your records stay on your device, and you can use the app offline without signing in

## Using Mount

Start with the balance in each account, then use **+** on the Home screen to record income or an expense

Open **Activity** to find or edit a past entry, or **Analytics** to see spending by category and compare income and expenses over time

To move your records to another phone, choose **Settings → Export backup** and save the JSON file somewhere you can access from the new device
On the new phone, choose **Import backup** during setup or in Settings and confirm the restore
The file contains the records you select in plain text

Mount supports English, Spanish, Portuguese, French, German and Italian

## Running the Android app

Open [android/](android/) in Android Studio with SDK Platform 37 installed and JDK 25 selected for Gradle
Use the debug build on a phone or emulator running Android 8.0 or later

To build the APK and run the unit tests from a terminal:

```sh
cd android
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

On Windows, use `gradlew.bat`
The debug APK is written to `app/build/outputs/apk/debug/`

## Inside the project

- The [web interface](android/app/src/main/assets/web/) contains the screens, translations and animations that Mount loads locally through AndroidX WebKit
- The [Android host](android/app/src/main/java/com/minmtools/mount/) handles navigation, local storage and the system document picker
- [MountFiles.kt](android/app/src/main/java/com/minmtools/mount/MountFiles.kt) writes the ledger with Android’s `AtomicFile` and handles version 1 of the JSON backup format
- The [unit tests](android/app/src/test/) cover the ledger and amounts, with additional [tests that run on Android](android/app/src/androidTest/)

Android is available today and an iOS version is planned

## Contributing

When reporting a bug, include the Android version and the steps that reproduce it
Use made-up names and amounts in screenshots or sample backups

## License

You can inspect, build, modify and share Mount for noncommercial purposes under the [PolyForm Noncommercial License 1.0.0](LICENSE.md)

Required Notice: Copyright 2026 minmtools

Departure Mono by Helena Zhang uses the [SIL Open Font License 1.1](android/app/src/main/assets/departure-mono-license.txt)
The Gradle wrapper uses the [Apache License 2.0](third-party/gradle-LICENSE.txt) and includes [third-party notices](third-party/gradle-NOTICE.txt)
