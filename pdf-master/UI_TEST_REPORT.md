# UI test report

Tests of the redesign, 1 January 2027. Only runs that really happened are listed. Results from before the redesign are in [TEST_REPORT.md](TEST_REPORT.md).

**No real phone or tablet was used.** Device tests ran on Android 14 emulators without hardware acceleration and without Google Play services.

## Results

| Check | Result |
|---|---|
| Unit tests, `core/domain` | 50 of 50 passed |
| Engine tests on the emulator, `core/engine` | 42 of 42 passed, including crop, grayscale, repair, blank PDF and watermark fonts |
| App tests on the emulator, `AppTest` | 30 of 30 passed, see the note on two of them |
| The same app tests on the development machine | 15 passed, 15 skipped because they need a device |
| Screens in four sizes, `ScreensTest` | 4 of 4 passed |
| Android lint | 0 errors, 29 warnings, 7 hints |
| Debug APK, release APK, release bundle | Built. The release files are unsigned and were not started after the redesign |

Two app tests did not pass at the first try:

* `makesAScanSearchable`: the job had finished, but Android stopped the app because the slow emulator took 15 seconds to draw the next screen. Every new screen takes 7 to 25 seconds there. Passed when repeated.
* `scansWithTheCamera`: the emulator’s camera stopped after the live picture had worked. The app said so and offered to try again. Passed when repeated alone.

## Screens in four sizes

`ScreensTest` opens the real screens on the development machine and checks that they open and that every control has a name and is at least 47.5 dp high and wide (the goal is 48).

| Size | Screens |
|---|---|
| Small phone, 320 × 568 | All 34 tools, Home, Tools, Files, Settings, viewer, results |
| Phone, 411 × 891, text at 150 % | Main screens, results and the most used tools |
| Tablet, 1280 × 800 | All 34 tools, Home, Tools, Files, Settings, viewer, results |
| Foldable, 673 × 841, dark | Main screens, results and the most used tools |

PDFium does not run there, so pages are drawn by another program. PDFium itself is covered by the engine tests.

About 60 pictures were also looked at by eye: phone in light and dark, tablet, small phone, large text and landscape.

## Requirements and how they were checked

| Requirement | Check |
|---|---|
| Home usability, finding tools, search | `homeFindsToolsAndKeepsFavorites`: all 34 tools on Home, search by everyday words, favorites survive a restart |
| Navigation | `toolsForPagesOpen`, `otherToolsOpen`: every tool opens and leads back |
| Preview size | By eye in all sizes |
| Zoom | Code review only. Pinch and double tap were not operated |
| Annotation | `drawsOnAPage`: a pen stroke becomes part of the page. Other tools: engine test `annotationsLandWhereDrawn` |
| Page organizer | `organizesPages`, `singlePurposePageTools`, `unfinishedWorkSurvives` |
| Pages per sheet | `putsSeveralPagesOnOneSheet` and five engine tests |
| Crop | `cropsGraysAndCreatesBlankPages`, `cropsAPicture`: the frame is dragged and the result measured |
| Dark and light, tablet | `ScreensTest` and by eye |
| Large PDFs | `longDocumentsStayUsable`: a file with 1000 pages in pages per sheet, organizer and viewer |
| Accessibility | Names, touch sizes and text at 150 % by test; contrast calculated, see [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) |

## Problems found and fixed

| Problem | Effect |
|---|---|
| Movements that arrived between two screen updates were lost while cropping a page or a picture | The frame stayed behind the finger on a busy phone. Two tests now cover it; both fail with the old code |
| On scanned documents an explanation opened over the signature pad | Signing was blocked until it was closed |
| Captions were cut off at large text sizes and on small phones | “documen”, “Highlig”, “Save to devi…” |
| Forms stretched over the whole tablet; the viewer started far too close; page tiles were tiny | Poor use of tablets |
| The page counter was white on white | Invisible on tablets |
| The automatic paper size in the settings did not follow a changed region | Wrong until the next start |

## Not tested

* Any real device, Android versions other than 14
* TalkBack
* Pinch zoom, moving pages by dragging, a signature drawn by hand
* The camera with real paper
* Ads and the consent form
