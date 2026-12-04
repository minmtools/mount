# Mount

Understand your money

Mount is a personal finance app by [minmtools](https://minm.tools) for tracking income, expenses and account balances

Your records stay on your device, and no account or internet connection is required

## Features

- Income and expense tracking across accounts
- Transaction history and spending analytics
- Local JSON backups and restore
- English, Spanish, Portuguese, French, German and Italian

This repository contains the ad-free Android app

An iOS version is planned

## Build

Open [android/](android/) in Android Studio with SDK Platform 37 and JDK 25 for Gradle

Mount supports Android 8.0 and later

```sh
cd android
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

On Windows, use `gradlew.bat`

The APK is saved to `app/build/outputs/apk/debug/`

The [interface](android/app/src/main/assets/web/) runs locally in a WebView

The [Android code](android/app/src/main/java/com/minmtools/mount/) handles storage and system integration

## Contributing

Bug reports and improvements are welcome

Include your Android version and steps to reproduce the issue

Use sample data when sharing screenshots or backups, as exported JSON files are not encrypted

## License

Mount is source-available under the [PolyForm Noncommercial License 1.0.0](LICENSE.md)

You can use, study, build, modify and share it for noncommercial purposes under the license terms

Commercial use requires separate permission from minmtools

Required Notice: Copyright 2026 minmtools

Departure Mono by Helena Zhang is licensed under the [SIL Open Font License 1.1](android/app/src/main/assets/departure-mono-license.txt)

The Gradle wrapper is licensed under the [Apache License 2.0](third-party/gradle-LICENSE.txt) with [third-party notices](third-party/gradle-NOTICE.txt)
