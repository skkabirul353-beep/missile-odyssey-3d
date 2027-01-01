# Feature matrix

Date: 1 January 2027.

| Status | Meaning |
|---|---|
| NOT STARTED | Nothing exists |
| IN PROGRESS | Code exists, but it is incomplete |
| IMPLEMENTED | Complete, not tested |
| TESTED | Tests were run, problems remain |
| VERIFIED | The listed tests ran and passed |
| BLOCKED | Waits for something outside the project |

The app builds, installs and runs on an Android 14 emulator. **No feature was used on a real phone yet**, so "VERIFIED" always means
"on the emulator". The interface column counts tests that operate the real screens (`AppTest`).

| Feature | Interface | Engine | What really works | Tests passed | Known limitations |
|---|---|---|---|---|---|
| A. Images to PDF | VERIFIED | VERIFIED | Pick, arrange, create | picturesBecomeAPdf; engine: imagesBecomeUndistortedPages, imageEditsAreApplied, originalJpegDataIsReused | JPG data is reused only for unedited pictures. Crop and filter screens not operated by a test |
| B. Viewer | VERIFIED | VERIFIED | Open, read, search | opensADocumentFromAnotherAppAndSearchesIt; engine: opensAndRendersDocuments, rendersRegionsConsistently, textPositionsMatchThePage, outlineIsRead | Pinch zoom and full screen need a check by hand |
| C. Page organizer | VERIFIED | VERIFIED | Select, delete, undo, move, create | organizesPages, unfinishedWorkSurvives; engine: reorderDuplicateRotateInsert, reverseKeepsEverything, inheritedAttributesBookmarksAndMetadataSurvive, deletedFormFieldsAreNotLeaked | Digital signatures become invalid. Dragging needs a check by hand |
| D. Pages per sheet (N-up) | VERIFIED | VERIFIED | Works | putsSeveralPagesOnOneSheet; engine: nupPresets, nupPlacesPagesWhereThePlanSays, nupMixedAndRotatedPages, nupHeaderFooterAndBackground, flattenedAnnotationsSurviveNup | Form fields become plain content |
| E. Annotations | TESTED | VERIFIED | Engine works; the editor opens | everyToolOpens (opens only); engine: annotationsLandWhereDrawn | Drawing by finger not operated by a test. Existing sentences cannot be rewritten |
| F. Merge | VERIFIED | VERIFIED | Works | mergesPickedDocuments; engine: mergeDifferentDocuments | — |
| G. Split | VERIFIED | VERIFIED | Works | splitsCompressesAndStamps; engine: splitProducesIndependentFiles | — |
| H. Compress | VERIFIED | VERIFIED | Works | compressesPictures; engine: compressionShrinksPicturesOnly, compressionIsHonestWhenNothingCanBeSaved | Only pictures shrink |
| I. PDF to images | VERIFIED | VERIFIED | Works | savesPagesAsPictures; engine: pdfToImages | — |
| J. Scanner | TESTED | VERIFIED | Page detection works; one photo with a simulated camera became a PDF; never used with real paper | scansWithTheCamera; engine: scannerFindsPaper | Camera needs a real device |
| K. English OCR, text extraction | VERIFIED | VERIFIED | Works | readsEnglishFromAScan, makesAScanSearchable; engine: ocrReadsEnglish, searchablePdf | Receipts and poor print are read with errors; no handwriting |
| K. Optional OCR languages from a file | IMPLEMENTED | VERIFIED | Engine works | informationScreensHaveContent (list only); engine: languagePacksAreChecked, invisibleTextWorksInEveryScript | The user must obtain the file |
| K. OCR languages through Google Play | NOT STARTED | NOT STARTED | None | None | Planned |
| L. Watermark, page numbers, header and footer | VERIFIED | VERIFIED | Works | splitsCompressesAndStamps; engine: watermarkNumbersHeaderFooter | Numbering very long documents is slow |
| M. Booklet | VERIFIED | VERIFIED | Works | splitsCompressesAndStamps; engine: bookletOrder | — |
| N. ID cards and photo sheets | TESTED | VERIFIED | Engine works; the screen opens | everyToolOpens (opens only); engine: cardSheetHasTrueSize | True size needs printing at 100 % |
| O. Protect and remove password | VERIFIED | VERIFIED | Works, also with a wrong password | protectsAndUnlocks; engine: protectAndUnlock, restrictionsAreRespected | Unknown passwords are never guessed |
| P. Document properties | VERIFIED | VERIFIED | Works | editsDocumentProperties; engine: metadataRoundTrip | — |
| Q. File manager | VERIFIED | — | Import, recent files, save a copy, share | savesAndSharesTheResult, opensADocumentFromAnotherAppAndSearchesIt, brokenFilesAreExplained | Rename, trash and favorites not operated by a test |
| R. Batch processing | VERIFIED | VERIFIED | Works | batchWorksOnSeveralFiles | Tested with page numbers; the other batch tools share the same queue |
| Page sizes A3, A4, A5, Letter, Legal, custom | VERIFIED | VERIFIED | Works; Letter and inches by region | RegionTest and other domain tests; putsSeveralPagesOnOneSheet, nupPresets | — |
| Projects, autosave, recovery | VERIFIED | — | Works after a restart of the screen | unfinishedWorkSurvives | Tested with the page organizer |
| Job queue, cancel, continue | TESTED | VERIFIED | Jobs run and report; cancel works in the engine | All tool tests; cancellationLeavesNothingBehind, existingFilesAreNeverOverwritten | Cancel button and continuing after a process kill not operated by a test |
| Advertisements and consent | IMPLEMENTED | — | Starts without errors when no ad can load | None | Never seen with a real or test ad: the emulator has no Google Play services. Needs AdMob IDs |
| Dark mode, tablets | TESTED | — | Main screens checked by eye in pictures, in dark mode and in tablet size | None automatic | Not every screen was checked; no real tablet |
| Accessibility | IMPLEMENTED | — | Buttons have names and roles; the tests find them that way | None | TalkBack and large text untested |
