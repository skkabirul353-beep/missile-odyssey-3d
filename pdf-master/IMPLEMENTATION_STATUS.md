# Implementation status

Date: 2 January 2027.

## Summary

| Part | State |
|---|---|
| Layout logic (`core/domain`) | Done. 54 unit tests passed |
| Engine (`core/engine`) | Done for all 34 tools. 47 tests passed on an Android 14 emulator |
| App (`app`) | Phase 1 of the roadmap done. 67 app tests passed on the emulator; all tools were also checked in several screen sizes |
| Debug APK | Built, 69 MB |
| Release APK and AAB | Built, **unsigned** |
| Real phone | **Not tested.** Until then the app does not count as complete |

Details per feature: `FEATURE_MATRIX.md`. Test details: `UI_TEST_REPORT.md`; before the redesign: `TEST_REPORT.md`.

## Phase 1: existing features completed (2 January 2027)

* A copy of a protected document stays protected. This was the most serious error found by the audit.
* Annotations are saved as real PDF annotations and can be changed again later.
* Long jobs run as a foreground service with a notification.
* Functions that only had code until now are operated by tests. These tests found two functions that did not work at all: “Edit details” in
  Document Properties, and adding a recognition language from a file. Both are corrected.
* Bouncy Castle 1.87. Details: [CHANGELOG.md](CHANGELOG.md).
* Moved to Phase 8: language packs through Google Play, because they need the Play Console.

Phase 2 (forms, printing, links) waits for the owner's approval.

## Colour themes (2 January 2027)

* Nine colour themes with light and dark sides, Theme Studio, own colours; lighter glass in the whole app. See `THEME_ARCHITECTURE.md`.
* No function was removed. Engine and processing did not change.

## Done on 1 January 2027

* New design for the whole app: own logo and icons, Home with all tools, catalogue, files, settings, viewer, annotation editor,
  one screen per tool, result screen, tablet layouts, light and dark.
* 14 more tools have their own entry. Crop, grayscale and repair are new functions; blank PDF got its first screen.
* Tests for the new functions, and screen tests in four sizes without a device.
* No existing function was removed.

## Next steps

1. Try the debug APK on a real phone: camera, pinch zoom, dragging, signature, long jobs, speed. Open an annotated PDF in another PDF app.
2. Check test ads and the consent form on a device with Google Play services.
3. TalkBack; layout on a real tablet.
4. Move visible text to string resources, as a base for translations.
5. Phases 2 to 8 of [FEATURE_IMPLEMENTATION_ROADMAP.md](FEATURE_IMPLEMENTATION_ROADMAP.md), each after approval.
6. Sign the release with the owner's key and use the internal test track.

## Needed from the owner before release

* Confirmation of the application ID `com.pdfmaster.docs`. It can never be changed after the first upload.
* AdMob IDs, a web address for the privacy policy, a support contact and an upload key.
* Ideally a repository of its own.
