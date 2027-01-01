# Feature matrix

Date: 1 January 2027.

| Status | Meaning |
|---|---|
| NOT STARTED | Nothing exists |
| IN PROGRESS | Code exists, but it is incomplete or does not build |
| IMPLEMENTED | Complete, not tested |
| TESTED | Tests were run, problems remain |
| VERIFIED | The listed tests ran and passed |
| BLOCKED | Waits for something outside the project |

**No feature is usable yet**, because the app module does not compile. "Engine works" means that the processing code passed
its tests on an Android 14 emulator. The user interface is counted separately.

| Feature | Interface | Engine | What really works | Tests passed | Known limitations |
|---|---|---|---|---|---|
| A. Images to PDF | IN PROGRESS | VERIFIED | Engine works | imagesBecomeUndistortedPages, imageEditsAreApplied, originalJpegDataIsReused | JPG data is reused only for unedited pictures |
| B. Viewer | IN PROGRESS | VERIFIED | Engine works | opensAndRendersDocuments, rendersRegionsConsistently, textPositionsMatchThePage, outlineIsRead | Zoom, scrolling and full screen exist only as untested screens |
| C. Page organizer | IN PROGRESS | VERIFIED | Engine works | reorderDuplicateRotateInsert, reverseKeepsEverything, inheritedAttributesBookmarksAndMetadataSurvive, deletedFormFieldsAreNotLeaked | Digital signatures become invalid |
| D. Pages per sheet (N-up) | IN PROGRESS | VERIFIED | Engine works | nupPresets, nupPlacesPagesWhereThePlanSays, nupMixedAndRotatedPages, nupHeaderFooterAndBackground, flattenedAnnotationsSurviveNup | Form fields become plain content |
| E. Annotations | IN PROGRESS | VERIFIED | Engine works | annotationsLandWhereDrawn | Existing sentences cannot be rewritten |
| F. Merge | IN PROGRESS | VERIFIED | Engine works | mergeDifferentDocuments | — |
| G. Split | IN PROGRESS | VERIFIED | Engine works | splitProducesIndependentFiles | — |
| H. Compress | IN PROGRESS | VERIFIED | Engine works | compressionShrinksPicturesOnly, compressionIsHonestWhenNothingCanBeSaved | Only pictures shrink |
| I. PDF to images | IN PROGRESS | VERIFIED | Engine works | pdfToImages | — |
| J. Scanner | IN PROGRESS | VERIFIED | Page detection works; camera never run | scannerFindsPaper | Camera needs a real device |
| K. English OCR, text extraction | IN PROGRESS | VERIFIED | Engine works | ocrReadsEnglish, searchablePdf | Receipts and poor print are read with errors; no handwriting |
| K. Optional OCR languages from a file | IN PROGRESS | VERIFIED | Engine works | languagePacksAreChecked, invisibleTextWorksInEveryScript | The user must obtain the file |
| K. OCR languages through Google Play | NOT STARTED | NOT STARTED | None | None | Planned |
| L. Watermark, page numbers, header and footer | IN PROGRESS | VERIFIED | Engine works | watermarkNumbersHeaderFooter | Numbering very long documents is slow |
| M. Booklet | IN PROGRESS | VERIFIED | Engine works | bookletOrder | — |
| N. ID cards and photo sheets | IN PROGRESS | VERIFIED | Engine works | cardSheetHasTrueSize | True size needs printing at 100 % |
| O. Protect and remove password | IN PROGRESS | VERIFIED | Engine works | protectAndUnlock, restrictionsAreRespected | Unknown passwords are never guessed |
| P. Document properties | IN PROGRESS | VERIFIED | Engine works | metadataRoundTrip | — |
| Q. File manager | IN PROGRESS | IN PROGRESS | Code written, not built | None | — |
| R. Batch processing | IN PROGRESS | IN PROGRESS | Code written, not built | None | Single jobs are tested in the engine |
| Page sizes A3, A4, A5, Letter, Legal, custom | IN PROGRESS | VERIFIED | Engine works | Domain tests; imagesBecomeUndistortedPages, nupPresets | Custom sizes in millimetres only |
| Projects, autosave, recovery | IN PROGRESS | IN PROGRESS | Code written, not built | None | — |
| Job queue, cancel, continue | IN PROGRESS | IN PROGRESS | Cancelling works in the engine; queue not built | cancellationLeavesNothingBehind, existingFilesAreNeverOverwritten | — |
| Advertisements and consent | IN PROGRESS | IN PROGRESS | Code written, not built | None | Needs AdMob IDs |
| Dark mode, tablets | IN PROGRESS | — | Code written, not built | None | — |
| Accessibility | IN PROGRESS | — | Labels written, not checked | None | TalkBack and large text untested |
