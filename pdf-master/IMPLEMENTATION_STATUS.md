# Implementation status

Date: 2 January 2027.

## Summary

| Part | State |
|---|---|
| Layout logic (`core/domain`) | Done. 50 unit tests passed |
| Engine (`core/engine`) | Done for all 34 tools. 42 tests passed on an Android 14 emulator |
| App (`app`) | Redesigned, with colour themes. 34 app tests passed on the emulator; all tools were also checked in several screen sizes |
| Debug APK | Built, 69 MB |
| Release APK and AAB | Built, **unsigned** |
| Real phone | **Not tested.** Until then the app does not count as complete |

Details per feature: `FEATURE_MATRIX.md`. Test details: `UI_TEST_REPORT.md`; before the redesign: `TEST_REPORT.md`.

## Done on 2 January 2027

* Nine colour themes with light and dark sides, Theme Studio, own colours; lighter glass in the whole app. See `THEME_ARCHITECTURE.md`.
* No function was removed. Engine and processing did not change.

## Done on 1 January 2027

* New design for the whole app: own logo and icons, Home with all tools, catalogue, files, settings, viewer, annotation editor,
  one screen per tool, result screen, tablet layouts, light and dark.
* 14 more tools have their own entry. Crop, grayscale and repair are new functions; blank PDF got its first screen.
* Tests for the new functions, and screen tests in four sizes without a device.
* No existing function was removed.

## Next steps

1. Try the debug APK on a real phone: camera, pinch zoom, dragging, signature, speed.
2. Check test ads and the consent form on a device with Google Play services.
3. TalkBack; layout on a real tablet.
4. Move visible text to string resources, as a base for translations.
5. Optional OCR languages through Google Play asset packs.
6. Sign the release with the owner's key and use the internal test track.

## Needed from the owner before release

* Confirmation of the application ID `com.pdfmaster.docs`. It can never be changed after the first upload.
* AdMob IDs, a web address for the privacy policy, a support contact and an upload key.
* Ideally a repository of its own.
