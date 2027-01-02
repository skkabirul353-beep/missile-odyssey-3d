# Feature matrix

Date: 2 January 2027.

| Status | Meaning |
|---|---|
| NOT STARTED | Nothing exists |
| IN PROGRESS | Code exists, but it is incomplete |
| IMPLEMENTED | Complete, not tested |
| TESTED | Tests were run, problems remain |
| VERIFIED | The listed tests ran and passed |
| BLOCKED | Waits for something outside the project |

The app builds, installs and runs on an Android 14 emulator. **No feature was used on a real phone yet**, so "VERIFIED" always means
"on the emulator". The interface column counts tests that operate the real screens (`AppTest`, `FeatureTest`, `SafetyTest`).
Results: [UI_TEST_REPORT.md](UI_TEST_REPORT.md).

| Feature | Interface | Engine | What really works | Tests passed | Known limitations |
|---|---|---|---|---|---|
| A. Images to PDF | VERIFIED | VERIFIED | Pick, crop, arrange, create | picturesBecomeAPdf, cropsAPicture, editsAPicture, eachPictureBecomesItsOwnPdf, picturePagesFollowTheSettings; engine: imagesBecomeUndistortedPages, imageEditsAreApplied, originalJpegDataIsReused | JPG data is reused only for unedited pictures |
| B. Viewer | VERIFIED | VERIFIED | Open, read, search, go to page, contents, thumbnails, zoom, full screen, copy text | opensADocumentFromAnotherAppAndSearchesIt, longDocumentsStayUsable, readsWithAllViewerControls, selectsAndCopiesText, opensWithAnotherApp; engine: searchPositionsMatchTheMarks, opensAndRendersDocuments, rendersRegionsConsistently, textPositionsMatchThePage, outlineIsRead | The result of pinching and double tapping is not measured; needs a check by hand. Links can't be tapped yet (Phase 2) |
| C. Page organizer; rotate, delete, extract, duplicate, reorder, insert from another PDF, replace, add blank pages | VERIFIED | VERIFIED | Select, delete, rotate, undo, drag, insert, replace, create | organizesPages, singlePurposePageTools, unfinishedWorkSurvives, extractsPages, duplicatesInsertsAndReplacesPages, movesAPageWithTheFinger; engine: reorderDuplicateRotateInsert, reverseKeepsEverything, inheritedAttributesBookmarksAndMetadataSurvive, deletedFormFieldsAreNotLeaked | Digital signatures become invalid |
| D. Pages per sheet (N-up) | VERIFIED | VERIFIED | Works | putsSeveralPagesOnOneSheet, laysOutAnOwnGrid; engine: nupPresets, nupPlacesPagesWhereThePlanSays, nupMixedAndRotatedPages, nupHeaderFooterAndBackground, flattenedAnnotationsSurviveNup | Form fields become plain content |
| E. Annotations | VERIFIED | VERIFIED | Pen, markers, shapes, text, notes, pictures, eraser; saved as PDF annotations and changed again later | drawsOnAPage, everyAnnotationToolWorksAndCanBeChangedLater; engine: annotationsLandWhereDrawn, savedAnnotationsCanBeOpenedAgain, annotationsOfOtherAppsAreHandledWithCare | Pictures are always fixed. Existing sentences cannot be rewritten. Not yet opened in another PDF app by hand |
| E. Drawn signature | VERIFIED | VERIFIED | Draw, keep, insert, move, delete the kept one | signsAndKeepsTheSignature; engine: annotationsLandWhereDrawn | A picture of a signature, not a certificate signature. Drawn by a simulated finger only |
| F. Merge | VERIFIED | VERIFIED | Works | mergesPickedDocuments; engine: mergeDifferentDocuments | — |
| G. Split | VERIFIED | VERIFIED | Works | splitsCompressesAndStamps, splitsInEveryWay; engine: splitProducesIndependentFiles | — |
| H. Compress | VERIFIED | VERIFIED | Works | compressesPictures, compressesWithOwnValues; engine: compressionShrinksPicturesOnly, compressionIsHonestWhenNothingCanBeSaved | Only pictures shrink |
| I. PDF to images | VERIFIED | VERIFIED | Works | savesPagesAsPictures, pagesBecomeOneZip, picturesOfAProtectedDocumentComeWithAWarning; engine: pdfToImages | — |
| J. Scanner | TESTED | VERIFIED | Page detection works; photos from a simulated camera became a PDF; never used with real paper | scansWithTheCamera; engine: scannerFindsPaper | Camera needs a real device |
| K. English OCR, text extraction | VERIFIED | VERIFIED | Works | readsEnglishFromAScan, makesAScanSearchable, readsTextFromAPhoto; engine: ocrReadsEnglish, searchablePdf | Receipts and poor print are read with errors; no handwriting |
| K. Optional OCR languages from a file | VERIFIED | VERIFIED | Add and remove a file | addsALanguageFile; engine: languagePacksAreChecked, invisibleTextWorksInEveryScript | The user must obtain the file. The test adds the English model under another name; reading with a really different language was not tried |
| K. OCR languages through Google Play | NOT STARTED | NOT STARTED | None | None | Planned for Phase 8 |
| L. Watermark, page numbers, header and footer | VERIFIED | VERIFIED | Works | splitsCompressesAndStamps, stampsAPicture; engine: watermarkNumbersHeaderFooter, watermarkUsesTheChosenFont | Numbering very long documents is slow |
| M. Booklet | VERIFIED | VERIFIED | Works | splitsCompressesAndStamps; engine: bookletOrder | — |
| N. ID cards and photo sheets | VERIFIED | VERIFIED | Works | laysOutIdCards; engine: cardSheetHasTrueSize | True size needs printing at 100 % |
| O. Protect and remove password | VERIFIED | VERIFIED | Works, also with a wrong password. Every new PDF from a protected one stays protected | protectsAndUnlocks, restrictionsAreWritten, anEditedCopyKeepsItsPassword, joinedFilesAreProtectedLikeTheirParts, aForgottenPasswordNeverGivesAnOpenCopy, unfinishedWorkOnAProtectedDocumentStaysLocked; engine: protectAndUnlock, restrictionsAreRespected, copiesKeepTheProtection | Unknown passwords are never guessed |
| P. Document properties | VERIFIED | VERIFIED | Works | editsDocumentProperties, showsAndClearsProperties; engine: metadataRoundTrip | — |
| Q. File manager | VERIFIED | — | Import, recent files, rename, trash, restore, favorites, sorting, filters, search, save a copy, share | managesFiles, sortsFiltersAndFindsFiles, emptiesTheTrash, receivesSharedFiles, resultsCarryTheNameOfTheirTool, savesAndSharesTheResult, opensADocumentFromAnotherAppAndSearchesIt, brokenFilesAreExplained | — |
| R. Batch processing | VERIFIED | VERIFIED | Works | batchWorksOnSeveralFiles, batchRunsEveryOperation, eachPictureBecomesItsOwnPdf | — |
| S. Crop pages | VERIFIED | VERIFIED | Works | cropsGraysAndCreatesBlankPages, trimsWhiteMargins; engine: cropShowsTheChosenPart | The cut parts stay inside the file; the app says so |
| T. Grayscale | VERIFIED | VERIFIED | Works | cropsGraysAndCreatesBlankPages; engine: grayscaleRemovesColourAndKeepsText, grayscaleIncludesEditableMarks | Form fields and comments that can't be edited keep their colors |
| U. Repair | VERIFIED | VERIFIED | Rebuilds the index of a damaged file | repairsADamagedFile; engine: repairRebuildsDamagedFiles | Lost pages stay lost |
| W. Links in the viewer | VERIFIED | VERIFIED | Pages with a way back, websites, email, phone, addresses written on the page; asks before leaving the app; refuses scripts, programs and other files | linksAskBeforeTheyLeaveTheApp, linksInsideTheDocumentLeadThereAndBack, unsafeLinksAreRefused; engine: linksAreFoundWhereTheyAreSeen, linksAreExplainedWithoutFollowingThem; LinksTest | The other app was answered by the test. In files over 40 MB a link leads to the top of the page, not to the exact place |
| X. Print | TESTED | VERIFIED | Android's print window with its printers and choices; fit to paper or true size | printsWithTheAndroidWindow, laysPagesOutForThePrinter, printingRespectsTheAuthor; engine: printSheetsHaveTheChosenPaper | Never used with a real printer. Copies, color and quality depend on the printer |
| Y. Fill forms | VERIFIED | VERIFIED | Text, check boxes, radio buttons, dropdowns, lists; stays a form or becomes permanent | fillsAForm, makesAnswersPermanent, explainsFormsItCannotFill; engine: formIsDescribed, formIsFilledAndStaysAForm, valuesCanBeTakenBack, everyAlphabetIsDrawn, flattenedFormIsPageContent, formsThatLeaveDrawingToTheProgram, rulesOfTheFormAreKept, formsMayBeFilledWithoutOtherRights | Scripts in forms don't run. Password, file and signature fields can't be filled in. Results were not opened in other PDF apps |
| Y. XFA forms | VERIFIED | VERIFIED | Recognized and explained; the ordinary fields of a mixed form work | explainsFormsItCannotFill; engine: xfaIsRecognised | Can't be filled in: no suitable free engine |
| V. Blank PDF | VERIFIED | VERIFIED | Works | cropsGraysAndCreatesBlankPages; engine: createsBlankDocuments | — |
| Page sizes A3, A4, A5, Letter, Legal, custom | VERIFIED | VERIFIED | Works; Letter and inches by region | RegionTest and other domain tests; putsSeveralPagesOnOneSheet, nupPresets | — |
| Projects, autosave, recovery | VERIFIED | — | Works after a restart of the screen | unfinishedWorkSurvives | Tested with the page organizer and with a protected document |
| Job queue, cancel, continue | VERIFIED | VERIFIED | Jobs run and report; canceling leaves no file behind; long work runs as a foreground service with a notification | aCanceledJobLeavesNothing, longWorkIsAnnouncedAndCanBeStopped, workContinuesAfterTheAppWasEnded, all tool tests; engine: cancellationLeavesNothingBehind, existingFilesAreNeverOverwritten | The end of the app is imitated: the job is left marked as running and then found again. A kill by a real phone was not tried |
| Advertisements and consent | IMPLEMENTED | — | Starts without errors when no ad can load | None | Never seen with a real or test ad: the emulator has no Google Play services. Needs AdMob IDs |
| Color themes, Theme Studio | VERIFIED | — | Nine themes, light and dark, preview, Apply, own colors | everyThemeIsPreviewedAppliedAndRemembered, customThemeIsMixedAndRemembered, solidSurfacesAreRemembered | Blur behind dialogs not seen on a phone |
| Dark mode, tablets, foldables, small phones | VERIFIED | — | All tools on a small phone and a tablet; main screens on a foldable in dark | ScreensTest | No real tablet or foldable |
| Accessibility | TESTED | — | Every control has a name and is at least 48 dp; text at 150 %; calculated contrast | ScreensTest | TalkBack untested |
