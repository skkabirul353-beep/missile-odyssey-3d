# Implementation status

Date: 1 January 2027.

## Summary

| Part | State |
|---|---|
| Layout logic (`core/domain`) | Done. All 45 unit tests passed |
| Engine (`core/engine`) | Done for all planned tools. All 37 tests passed on an Android 14 emulator |
| App (`app`) | Written, **does not compile**, paused |
| International direction and English OCR research | Done |
| APK, AAB, signing | Not built |

## App module

About 7000 lines of screens cover every tool. The first compilation stopped with errors at five places:

* `ui/components/Components.kt:257` and `:272`, `ui/images/Scanner.kt:245`: wrong argument form
* `ui/job/Job.kt:239`: arguments need names
* `ui/tools/Layout.kt:98`: `maxHeight` needs its receiver

More errors can appear once these are fixed. Missing as well: the privacy policy and license texts inside the app.

## Next steps, after the go-ahead

1. Make the app compile; move visible text to string resources.
2. Add inches for custom page sizes, next to millimetres.
3. Optional OCR languages through Google Play asset packs.
4. Interface, integration and accessibility tests; screenshots on phone and tablet, light and dark.
5. Release build, signing, and the remaining documents: test report, performance report, security and privacy report,
   license audit, build and release guide.

## Needed from the owner before release

* Confirmation of the application ID `com.pdfmaster.docs`. It can never be changed after the first upload.
* AdMob IDs, the address of the privacy policy, a support contact and an upload key.
* Ideally a repository of its own, and a test on a real phone.
