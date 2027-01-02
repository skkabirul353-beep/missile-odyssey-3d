# UI test report

State of 2 January 2027, after Phase 1. Only runs that really happened are listed. Results from before the redesign are in
[TEST_REPORT.md](TEST_REPORT.md).

**No real phone or tablet was used.** Device tests ran on Android 14 emulators without hardware acceleration and without Google Play
services.

## Results after Phase 1

| Check | Result |
|---|---|
| Unit tests, `core/domain` | 54 of 54 passed |
| Engine tests on the emulator, `EngineTest` | 47 of 47 passed in one run |
| App tests on the emulator, `AppTest` | 34 of 34 passed in one run |
| App tests on the emulator, `SafetyTest`: passwords, protected projects, long work | 7 of 7 passed in one run |
| App tests on the emulator, `FeatureTest`: functions that had no test before | 26 of 26 passed, three of them only after a correction, see below |
| Contrast and colour tests, `GlassContrastTest` | 5 of 5 passed |
| Screens in four sizes, `ScreensTest` | 5 passed, 1 skipped, which only makes pictures |
| All app tests on the development machine | 80 tests: 50 passed, 30 skipped because they need a device |
| Android lint | 0 errors, 29 warnings, 7 hints |
| Debug APK, release APK, release bundle | Built. The release files are unsigned and were not started on a device |

`FeatureTest` ran once completely, and 23 of 26 tests passed. Of the other three:

| Test | Cause | Afterwards |
|---|---|---|
| addsALanguageFile | **Error in the app**: the temporary file had a name that Android refuses. Adding a language never worked. Then the test looked for “French”, while the app writes “French (fra)”, and it stumbled over a file left from a canceled run. That also showed that a language could be removed while it was being added; the button now waits | App and test corrected, passed |
| everyAnnotationToolWorksAndCanBeChangedLater | Error in the test: the page moves when the bar for a tool appears, so the eraser touched an empty place | Test corrected, passed |
| sortsFiltersAndFindsFiles | Error in the test: two files in one line were read in the wrong order | Test corrected, passed |

The 23 tests were not repeated on the emulator after these corrections, apart from showsAndClearsProperties and
signsAndKeepsTheSignature. The last change, the button that waits, came after the runs on the development machine; only addsALanguageFile,
lint and the builds were repeated after it.

An earlier run of `scansWithTheCamera` failed because the camera of the emulator delivered no picture. The app said so correctly. The test
now presses the shutter again after this message, up to five times.

Errors of the app that the new tests found: adding a language file, “Edit details” in Document Properties without effect, and
Grayscale leaving editable annotations in colour. All three are corrected.

What the tests imitate: the end of the app in workContinuesAfterTheAppWasEnded (the job is left marked as running), and the French
language file (the English model under that name).

## Results before Phase 1

Design with colour themes, morning of 2 January 2027: 50 unit tests, 42 engine tests and 34 app tests passed, five of the app tests only when
repeated, because the emulator was too slow or its camera stopped.

## Themes

| Required check | How |
|---|---|
| Selection of every theme, live preview, Apply | `everyThemeIsPreviewedAppliedAndRemembered`: chooses all nine on the real screen. The preview must not change the app before Apply. Also run with animations on, so that the fade between themes was part of it |
| Still there after a restart | The same test closes the app screen and opens it again. Separately, the whole app was stopped by Android and started new: Aurora Violet and Dark were still there |
| Light, dark, system | Light and dark chosen in Theme Studio and in the settings. “System default” was only checked with the phone in light and, by picture, in dark |
| Custom theme | `customThemeIsMixedAndRemembered`: four colours, one mixed by hue, gradient, transparency, Apply, reopen, Start over |
| Navigation, viewer, annotation editor, tool, files, settings in every theme | `everyTheme`: 18 looks × 6 screens open while the app runs, with names and touch sizes checked |
| Readability | `GlassContrastTest`, see [ACCESSIBILITY_THEME_REPORT.md](ACCESSIBILITY_THEME_REPORT.md) |
| Dialogs, sheets, menus | By eye in a light and a dark theme |
| Tablet, small phone, large text, landscape | `ScreensTest` and by eye |
| Simple devices | Code path only. See [GLASS_PERFORMANCE_REPORT.md](GLASS_PERFORMANCE_REPORT.md) |

Live blur was seen in pictures made with Android’s own renderer. The blur behind dialogs and sheets needs a phone and was not seen yet.

## Screens in four sizes

`ScreensTest` opens the real screens on the development machine and checks that they open and that every control has a name and is at least 47.5 dp high and wide (the goal is 48).

| Size | Screens |
|---|---|
| Small phone, 320 × 568 | All 34 tools, Home, Tools, Files, Settings, viewer, results |
| Phone, 411 × 891, text at 150 % | Main screens, results and the most used tools |
| Tablet, 1280 × 800 | All 34 tools, Home, Tools, Files, Settings, viewer, results |
| Foldable, 673 × 841, dark | Main screens, results and the most used tools |

PDFium does not run there, so pages are drawn by another program. PDFium itself is covered by the engine tests.

About 60 pictures of the themes were also looked at by eye: all 18 looks of Home, and the other screens in a mix of themes and sizes.

## Requirements and how they were checked

| Requirement | Check |
|---|---|
| Home usability, finding tools, search | `homeFindsToolsAndKeepsFavorites`: all 34 tools on Home, search by everyday words, favorites survive a restart |
| Navigation | `toolsForPagesOpen`, `otherToolsOpen`: every tool opens and leads back |
| Preview size | By eye in all sizes |
| Viewer | `readsWithAllViewerControls`: contents, thumbnails, go to page, page by page, fit, full screen, share. Double tap and pinch are operated, but the size afterwards is not measured. `selectsAndCopiesText` |
| Annotation | `everyAnnotationToolWorksAndCanBeChangedLater`: all tools, saved, opened again and changed. `drawsOnAPage`, `signsAndKeepsTheSignature` |
| Page organizer | `organizesPages`, `singlePurposePageTools`, `unfinishedWorkSurvives`, `duplicatesInsertsAndReplacesPages`, `movesAPageWithTheFinger` |
| Pages per sheet | `putsSeveralPagesOnOneSheet` and five engine tests |
| Crop | `cropsGraysAndCreatesBlankPages`, `cropsAPicture`: the frame is dragged and the result measured |
| Dark and light, tablet | `ScreensTest` and by eye |
| Large PDFs | `longDocumentsStayUsable`: a file with 1000 pages in pages per sheet, organizer and viewer |
| Accessibility | Names, touch sizes and text at 150 % by test; contrast calculated, see [ACCESSIBILITY_THEME_REPORT.md](ACCESSIBILITY_THEME_REPORT.md) |

## Problems found and fixed

With the themes:

| Problem | Effect |
|---|---|
| Text in the middle of a light was below 7 : 1 in every dark theme | Lights now become calmer until text is clear |
| Two groups of tools had almost the same colour in Cosmic Indigo | Colours keep a distance |
| The choices for Custom opened below the screen | They scroll into view |
| Captions in the preview were cut off on small phones and with large text | The preview shows fewer parts there |
| The page behind sheets shone through where the phone cannot blur | Sheets are denser there |

Before:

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
* Pinch zoom, dragging and drawing with a real finger
* Annotated files in other PDF apps
* Android stopping a long job by itself
* The camera with real paper
* Ads and the consent form
