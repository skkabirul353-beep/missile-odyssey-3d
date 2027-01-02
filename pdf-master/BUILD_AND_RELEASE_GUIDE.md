# Build and release guide

## Requirements

* JDK 17 or newer
* Android SDK with platform 37.1 and build tools; set `ANDROID_HOME` or write `sdk.dir=...` into `local.properties`
* About 8 GB of free memory for a release build

Gradle is downloaded by the wrapper. Run all commands in the folder `pdf-master`.

## Debug build

```bash
./gradlew :app:assembleDebug
```

Result: `app/build/outputs/apk/debug/app-debug.apk`. It contains Google's sample ads and runs on ARM phones and x86-64 emulators.

To install it on a phone connected by USB with debugging enabled:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Tests

Unit tests, no device needed:

```bash
./gradlew :core:domain:test
```

Screen tests, no device needed. They need Poppler (`pdftoppm`, `pdfinfo`, `pdftotext`) on the computer:

```bash
./gradlew :app:testDebugUnitTest
```

They open the screens in four sizes, check every control, and run those device tests that don't need text recognition, a camera or
Android's own PDF writer. Pictures of single screens, saved in `app/build/screens`:

```bash
./gradlew :app:testDebugUnitTest --tests "*pictures" -Pset=dark -Ponly=HOME,NUP/Style
```

Engine and interface tests need an emulator or a phone. The interface tests **delete all documents inside the app**, so do not
run them on a phone where you use PDF Master.

```bash
./gradlew :core:engine:connectedDebugAndroidTest
```

```bash
./gradlew :app:connectedDebugAndroidTest
```

## Signing

Create an upload key once. Keep the file and its passwords outside the repository and make a backup.

```bash
keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

Create `pdf-master/keystore.properties`. Git ignores it. Environment variables with the same names work as well.

```
PDFMASTER_STORE_FILE=/path/to/upload.jks
PDFMASTER_STORE_PASSWORD=...
PDFMASTER_KEY_ALIAS=upload
PDFMASTER_KEY_PASSWORD=...
PDFMASTER_ADMOB_APP_ID=ca-app-pub-...~...
PDFMASTER_AD_BANNER=ca-app-pub-.../...
PDFMASTER_AD_INTERSTITIAL=ca-app-pub-.../...
```

Without ad IDs the release shows no ads. Without a key it is unsigned and cannot be installed.

## Release build

```bash
./gradlew :app:bundleRelease
```

Result: `app/build/outputs/bundle/release/app-release.aab`, for Google Play.

```bash
./gradlew :app:assembleRelease
```

Result: `app/build/outputs/apk/release/`.

## Before publishing

1. Confirm the application ID `com.pdfmaster.docs`. It can never change after the first upload.
2. Raise `versionCode` in `app/build.gradle.kts` for every upload.
3. Publish the privacy policy on a web page and enter its address in Play Console.
4. Create the consent messages in AdMob under Privacy and messaging.
5. Fill in the Data safety form. AdMob's data must be declared; see `SECURITY_AND_PRIVACY_REPORT.md`.
6. Declare the foreground service type “data sync” under App content. Purpose: a PDF job that the user started finishes after the app was
   left. Google may ask for a short video of it.
7. Test the release build on real phones, at least one with Android 8 or 9 and one with the newest version.
8. Upload to the internal test track first.
