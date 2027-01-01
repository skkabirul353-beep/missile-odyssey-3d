# Implementation status

Date: 1 January 2027.

## Summary

| Part | State |
|---|---|
| Layout logic (`core/domain`) | Done. 48 unit tests passed |
| Engine (`core/engine`) | Done for all planned tools. 37 tests passed on an Android 14 emulator |
| App (`app`) | Compiles, installs and runs. 23 tests of the real screens passed on the same emulator |
| Debug APK | Built, 75 MB |
| Release APK and AAB | Built, **unsigned** |
| Real phone | **Not tested.** Until then the app does not count as complete |

Details per feature: `FEATURE_MATRIX.md`. Test details: `TEST_REPORT.md`.

## Done in this step

* Fixed all compile errors and the SDK and manifest mismatches. No feature was removed.
* Fixed a crash on the Tools screen and a folder left behind by picture exports.
* Made the scanner faster. It also restarts a camera that stops answering; a test of that is still running. The scanner was tried with the emulator's simulated camera.
* Added the privacy policy and all license texts to the app.
* Added US Letter and inches for regions that use them.
* Checked PDFium, PDFBox for Android and Tesseract inside the installed app. PDFBox 3 cannot run on Android.
* Wrote the remaining documents.

## Next steps

1. Try the debug APK on a real phone: camera, pinch zoom, dragging, signature, speed.
2. Check test ads and the consent form on a device with Google Play services.
3. Accessibility with TalkBack and large text; layout on a real tablet.
4. Move visible text to string resources, as a base for translations.
5. Optional OCR languages through Google Play asset packs.
6. Sign the release with the owner's key and use the internal test track.

## Needed from the owner before release

* Confirmation of the application ID `com.pdfmaster.docs`. It can never be changed after the first upload.
* AdMob IDs, a web address for the privacy policy, a support contact and an upload key.
* Ideally a repository of its own.
