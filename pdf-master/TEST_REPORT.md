# Test report

Date: 1 January 2027, **before the redesign**. The current results are in [UI_TEST_REPORT.md](UI_TEST_REPORT.md).

**No real phone was used.** All device tests ran on an Android 14 (API 34) emulator without Google Play services and without
hardware acceleration. The app is therefore not declared complete.

## Summary

| Test group | Tests | Passed | Failed |
|---|---|---|---|
| Unit tests (`core/domain`) | 48 | 48 | 0 |
| Engine on Android: PDFium, PDFBox, Tesseract (`core/engine`) | 37 | 37 | 0 |
| The app's real screens (`app`, `AppTest`) | 23 | 23 | 0 |
| Android lint | – | No errors | 30 hints of low priority |

22 interface tests passed in one complete run. After that the scanner changed and a camera test was added. Passed again
after that change: all unit and engine tests and the six interface tests that use the changed parts (scansWithTheCamera,
picturesBecomeAPdf, laysOutIdCards, readsEnglishFromAScan, makesAScanSearchable, everyToolOpens). The other 17 were not repeated,
because nothing they use changed. After the last change, to the camera timer, only the unit tests and scansWithTheCamera were
repeated, plus the temporary test that lets the camera stall. Tests that failed earlier are listed under "Problems found and fixed".

## Builds

| Build | Result | File |
|---|---|---|
| Debug APK | Successful, 75 MB | `app/build/outputs/apk/debug/app-debug.apk` |
| Release APK, shrunk by R8 | Successful, 46 MB for three processor types | `app/build/outputs/apk/release/app-release-unsigned.apk` |
| Release bundle (AAB) | Successful, 33 MB | `app/build/outputs/bundle/release/app-release.aab` |

The release files are **unsigned**, because the upload key belongs to the owner. They cannot be installed or uploaded yet.

A copy signed with a throwaway key was installed on the emulator and operated by hand-like input, because shrinking can break code
that works in the debug build: it started, opened a PDF, put 4 pages on a sheet, read a scan with text recognition and protected a
file with a password. All four worked. The final release build was checked once more in the same way: it started, took two photos in
a row with the simulated camera and created a PDF with 2 pages.

## Integration on Android

| Part | Version | Result |
|---|---|---|
| PDFium | pdfiumandroid 2.0.3 | Works: display, text, search positions |
| PDFBox for Android | 2.0.27.0 | Works: merging, page structure, encryption, metadata |
| PDFBox 3 | 3.0.3 | **Cannot run on Android.** 153 of its classes need Java desktop classes. See `PDF_ENGINE_EVALUATION.md` |
| Tesseract 5 with the English model | – | Works: reads a scan through the real screens |

## What the interface tests do

They install the app, operate its real screens and then open the created file to check its content. Only the system's file and
photo pickers are answered by the test.

| Test | Checks |
|---|---|
| opensADocumentFromAnotherAppAndSearchesIt | Opening from another app, search |
| everyToolOpens | All 20 tools open and lead back |
| organizesPages | Select, delete, undo, redo, move; page order of the result |
| putsSeveralPagesOnOneSheet | 12 pages become 2 sheets of 6 |
| mergesPickedDocuments | Two picked files become one with 6 pages |
| splitsCompressesAndStamps | Split, page numbers, watermark, header, booklet |
| scansWithTheCamera | Live camera, shutter, one photo, a PDF with that page. The emulator's camera shows a simulated scene, not paper |
| compressesPictures | The result is really smaller |
| picturesBecomeAPdf | Two pictures become two pages |
| laysOutIdCards | A sheet in the paper size of the region |
| drawsOnAPage | A pen stroke becomes part of the page |
| savesPagesAsPictures | 5 readable pictures |
| readsEnglishFromAScan | The recognized text contains the words of the scan |
| makesAScanSearchable | The result contains the words as invisible text |
| protectsAndUnlocks | No opening without password; wrong password is refused; unlocking works |
| editsDocumentProperties | New title is stored |
| savesAndSharesTheResult | Saved copy is identical, share sheet opens, original unchanged |
| unfinishedWorkSurvives | Edits survive a restart of the screen |
| batchWorksOnSeveralFiles | Two files in one batch |
| aCanceledJobLeavesNothing | No file remains after canceling |
| brokenFilesAreExplained | A broken file shows a message and no crash |
| managesFiles | Rename, trash, restore |
| informationScreensHaveContent | Privacy policy, licenses, languages |

## Problems found and fixed

| Problem | Effect | State |
|---|---|---|
| 9 compile errors, outdated SDK level, removed ads resource | No build | Fixed |
| Section headings and tools shared list keys | **Crash** when scrolling the Tools screen | Fixed |
| Empty folder left after deleting or canceling picture exports | Later exports got names like "report (2)" | Fixed |
| The titles on the Home screen were black on dark blue in dark mode | Unreadable | Fixed |
| The package claimed about 80 languages from libraries | Wrong language list in the store | Fixed: English only |
| The live paper search kept the processor busy and slowed down a photo that was just taken | Scanner very slow on slow devices | Fixed: faster search with the same results on 300 pictures; pauses while a photo is processed |
| If the camera stopped answering, the shutter waited forever | Scanner stuck | Fixed. The first version of a 30-second restart failed its test, because its timer never fired. With the changed timer the message appeared after 30 seconds, and the next photo became page 2 |
| The shutter button had no name for screen readers | Not usable with TalkBack | Fixed |
| `everyToolOpens` tapped a heading with the same name and did not really open the scanner | The scanner counted as tested although it was not | Test corrected, passed |
| Five tests had wrong expectations or timing | Failed although the app was right | Tests corrected, passed |

## Screens checked by eye

The running app drew its own screens into image files (`ScreenPictures`), because the emulator has no usable display: Home, Settings,
Files, Tools, pages per sheet, result, page organizer, editor, compression, watermark, booklet and protection in light mode, and
the first group again in dark mode and in tablet size, there including the organizer and the editor.

## Not tested

* Any real phone or tablet; Android versions other than 14
* The camera with real paper. In the debug build, which is much slower, the emulator's camera can stall after the first photo
* Real or test ads and the consent form
* Pinch zoom, dragging pages and signatures by hand
* TalkBack and large text
* Continuing a job after Android has stopped the app
