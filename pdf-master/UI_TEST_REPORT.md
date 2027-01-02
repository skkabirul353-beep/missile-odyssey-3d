# UI test report

State of 2 January 2027, design with colour themes. Only runs that really happened are listed. Results from before the redesign are in
[TEST_REPORT.md](TEST_REPORT.md).

**No real phone or tablet was used.** Device tests ran on Android 14 emulators without hardware acceleration and without Google Play
services.

## Results

| Check | Result |
|---|---|
| Unit tests, `core/domain` | 50 of 50 passed |
| Contrast and colour tests, `GlassContrastTest` | 5 of 5 passed: 9 themes light and dark, 150 custom mixes light and dark |
| Screens in four sizes and in all looks, `ScreensTest` | 5 of 5 passed |
| App tests on the development machine, `AppTest` | 19 passed, 15 skipped because they need a device |
| App tests on the emulator | 34 of 34 passed, five of them only when repeated, see below |
| Android lint | 0 errors, 31 warnings, 7 hints |
| Engine tests on the emulator, `core/engine` | Not repeated, the engine did not change. 42 of 42 passed on 1 January |
| Debug APK | Built |
| Release APK, release bundle | Built on 2 January. Unsigned, not started on a device |

App tests that needed a second run:

* `scansWithTheCamera`: the camera of the emulator stopped delivering pictures, as on 1 January. Passed when repeated alone.
* `repairsADamagedFile`, `homeFindsToolsAndKeepsFavorites`: Android ended the app because the emulator was too slow, once while it waited
  for the answer to a stopped background job after the test with 1000 pages, once while Google’s consent library started the system’s
  web view for more than ten seconds on the main thread. Three emulators shared four processor cores at that time. How long the web
  view needs at the first start of a real phone has to be measured.
* `cropsGraysAndCreatesBlankPages`, `singlePurposePageTools`: the connection to the emulator was cut by a restart of its debug service.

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
| Zoom | Code review only. Pinch and double tap were not operated |
| Annotation | `drawsOnAPage`: a pen stroke becomes part of the page. Other tools: engine test `annotationsLandWhereDrawn` |
| Page organizer | `organizesPages`, `singlePurposePageTools`, `unfinishedWorkSurvives` |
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
* Pinch zoom, moving pages by dragging, a signature drawn by hand
* The camera with real paper
* Ads and the consent form
