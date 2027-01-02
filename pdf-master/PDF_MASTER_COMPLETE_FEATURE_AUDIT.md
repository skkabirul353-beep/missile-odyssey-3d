# PDF Master: complete feature audit

Date: 2 January 2027. Audited state: commit `0b0dd91`, version 1.0.0 (version code 1), app ID `com.pdfmaster.docs`.

This is an inventory only. No app code, screen, test or setting was changed for it. Every statement comes from the source code or from
a run listed in [section 13](#13-testing-and-build-status), not from the older documents of this project.

**This page is a snapshot from before Phase 1.** Known bugs 1 to 5 and 7 have been corrected since. Two findings were wrong,
and tests in Phase 1 showed it:

* Section 5 says that no button is without effect, but “Edit details” in Document Properties did nothing.
* “More languages from a file” has status 2, expected to work. In fact it failed every time, because of a wrong name for a temporary file.

Both are corrected. Phase 2 then added links in the viewer, printing and filling in forms, which this page still lists as missing.
The current state is in [FEATURE_MATRIX.md](FEATURE_MATRIX.md).

## How to read the statuses

| Status | Used here when |
|---|---|
| 1 FULLY IMPLEMENTED AND VERIFIED | The code is complete, and an automated test ran the main function **on an Android 14 emulator** during this audit and checked the result |
| 2 IMPLEMENTED BUT NOT FULLY TESTED | The code is complete and connected, but its button, gesture or output was not checked by a test in the app, or it needs real hardware |
| 3 PARTIALLY IMPLEMENTED | An important part is missing |
| 4 UI ONLY | A screen or button without working code behind it |
| 5 BACKEND ONLY | Working code without a screen |
| 6 BROKEN | It was tried and fails |
| 7 NOT IMPLEMENTED | No code exists |

> **Important:** the developer has never run this app on a real phone or tablet, and no result of the owner's own phone test is known.
> If “verified” must mean “checked on a real device”, then **no feature has status 1** and all 52 of them move to status 2.

Test marks: **[A]** operates the real app on the emulator, **[E]** runs the PDF engine on the emulator, **[H]** runs on the
development machine.

## 1. Executive summary

PDF Master is a native Android app in Kotlin and Jetpack Compose. It works offline, needs no account and has 34 tools. The project
has about 17,600 lines of app code in 69 Kotlin files and about 2,600 lines of tests.

| Status | Number |
|---|---|
| 1 FULLY IMPLEMENTED AND VERIFIED | 52 |
| 2 IMPLEMENTED BUT NOT FULLY TESTED | 61 |
| 3 PARTIALLY IMPLEMENTED | 4 |
| 4 UI ONLY | 0 |
| 5 BACKEND ONLY | 0 |
| 6 BROKEN | 0 |
| 7 NOT IMPLEMENTED | 19 |
| **All** | **136** |

**What is good**

* All 34 tools lead to a working screen with real processing. No dead button, dummy output or fake progress was found in the code.
* Every PDF that a tool writes is opened again by a second engine before the app reports success, and originals are never overwritten.
* The engines are free for commercial use: PDFium, PDFBox and Tesseract. There is no GPL or AGPL code.
* Documents are processed on the device. The app uses the internet for ads and consent only.

**What matters most before a release**

1. **No test on a real phone.** Camera, pinch zoom, dragging, drawing with a finger, glass effects and speed are unknown there.
2. **A protected PDF loses its password when it is edited**, and the app doesn't say so ([known bug 1](#15-known-bugs)).
3. **Long jobs can be stopped by Android** after about 10 minutes. Only OCR continues where it stopped.
4. **Ads were never seen.** AdMob IDs, a consent form, a public privacy policy and a signing key are missing.
5. Existing text in a PDF can't be changed, form fields can't be filled in, and there is no printing.

## 2. Complete implemented feature list

File names are links to the exact path. The full list of files is in [section 16](#16-source-code-references).

### A. PDF viewing

| Feature | Status | Kotlin files and functions | Engine and real method | Known limitations | Tested by |
|---|---|---|---|---|---|
| **PDF viewer (open from the app, the system picker or another app)** | 1 Verified | [Viewer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/viewer/Viewer.kt) `ViewerScreen`, `ViewerViewModel.open`; [Shell.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/shell/Shell.kt) `ShellViewModel.receive`; [DocumentRepository.kt](app/src/main/kotlin/com/pdfmaster/docs/data/DocumentRepository.kt) `importPdf` | PDFium. The file is opened through a content link, encrypted files are decrypted into the private cache | Accepts content links only, no `file://` paths | [A] opensADocumentFromAnotherAppAndSearchesIt, brokenFilesAreExplained |
| **Page rendering** | 1 Verified | [PdfRenderSession.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PdfRenderSession.kt) `render`, `renderPage`; [Render.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/Render.kt) `PdfSessions`, `PageTiles` | PDFium native rendering; sharp tiles are added while zoomed in; cached page pictures | 3 pages open at a time by design | [E] opensAndRendersDocuments, rendersRegionsConsistently, largeDocuments |
| **Go to page** | 1 Verified | [Viewer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/viewer/Viewer.kt) `Viewport.goTo`, page dialog | Scrolls to the exact page position | — | [A] longDocumentsStayUsable (page 900 of 1000) |
| **Zoom: pinch, double tap, fit width, fit page, actual size** | 2 Not fully tested | [Viewer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/viewer/Viewer.kt) `Viewport`, `PageArea`, `Fit` | Own gesture handling in Compose | No zoom slider. Fingers on glass were never tried | None |
| **Vertical scrolling and page-by-page reading** | 2 Not fully tested | [Viewer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/viewer/Viewer.kt) `Viewport(horizontal)` | Own layout of all pages, with fling and snap | Direction is kept for the open screen only | Vertical scrolling only, through go to page |
| **Page thumbnails** | 2 Not fully tested | [Viewer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/viewer/Viewer.kt) `Thumbnails`, `SidePane` | PDFium pictures; a sheet on phones, a side pane on tablets | — | None |
| **Contents (bookmarks)** | 2 Not fully tested | [Viewer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/viewer/Viewer.kt) `Contents`; [PdfRenderSession.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PdfRenderSession.kt) `outline` | PDFium outline, up to 2000 entries and 8 levels | Read only, bookmarks can't be edited | [E] outlineIsRead; the list itself not operated |
| **Text search in the document** | 1 Verified | [Viewer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/viewer/Viewer.kt) `ViewerViewModel.find`, `step`, `FindBar` | PDFium text per page, results appear while searching | Plain text only, upper/lower case ignored. A phrase across a line break is not found. Scans need OCR first. Stops at about 5000 hits | [A] opensADocumentFromAnotherAppAndSearchesIt |
| **Text selection and copy** | 2 Not fully tested | [Viewer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/viewer/Viewer.kt) `Selection`, `Handle`; [PdfRenderSession.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PdfRenderSession.kt) `PageText` | Long press selects a word, two handles extend it, copy respects the author's permission | Within one page only | [E] textPositionsMatchThePage; gesture and clipboard not tested |
| **Full screen** | 2 Not fully tested | [Viewer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/viewer/Viewer.kt) `FullscreenEffect` | Hides system bars | — | None |
| **Share and properties from the viewer** | 2 Not fully tested | [Viewer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/viewer/Viewer.kt); [Shell.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/shell/Shell.kt) `share` | System share sheet with a temporary read permission | — | Sharing is tested from the result screen, not from here |
| **Tapping links inside a PDF** | 7 Not implemented | — | — | Links stay in the file but don't react in the viewer | — |
| **Night / inverted page mode** | 7 Not implemented | — | — | Dark theme changes the app, pages stay white | — |
| **Printing** | 7 Not implemented | — | No `PrintManager` in the source | Share or open the file in another app to print | — |
| **Remembering the last page of each document** | 7 Not implemented | [Viewer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/viewer/Viewer.kt) `keep` | The page survives rotation and process restart of the open screen, but is not stored with the document | Opening the file again starts at page 1 | — |

### B. Creation and conversion

| Feature | Status | Kotlin files and functions | Engine and real method | Known limitations | Tested by |
|---|---|---|---|---|---|
| **Image to PDF, one or many images** | 1 Verified | [Images.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/images/Images.kt) `ImagesScreen`, `ImagesViewModel`; [SheetOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/SheetOps.kt) `ImagePdfWriter`, `ImageEmbedder` | PDFBox writes pages; untouched JPEG data is reused without loss; location data is removed | — | [A] picturesBecomeAPdf; [E] imagesBecomeUndistortedPages, originalJpegDataIsReused |
| **Options: paper, orientation, margins, scaling, alignment, background, quality, resolution** | 2 Not fully tested | [Images.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/images/Images.kt); [Layout.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/Layout.kt) `Scaling` | PDFBox | Size shown before is an estimate | [E] covers fit, rotation and quality; controls not operated |
| **Crop an image before conversion** | 1 Verified | [ImageEditor.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/images/ImageEditor.kt) `CropArea` | Android bitmaps at full resolution during export | — | [A] cropsAPicture |
| **Rotate, straighten with 4 corners, colors of an image** | 2 Not fully tested | [ImageEditor.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/images/ImageEditor.kt); [ImagePipeline.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/ImagePipeline.kt) `render`, `colorMatrix` | Perspective matrix and color matrix; grayscale, black & white, document filter | — | [E] imageEditsAreApplied; controls not operated |
| **PDF to images** | 1 Verified | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `ToImagesScreen`; [EngineProcessor.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/EngineProcessor.kt) `pdfToImages` | PDFium at 50–600 dpi as PNG, JPG or JPEG | Resolution is reduced, with a message, when memory is short | [A] savesPagesAsPictures; [E] pdfToImages |
| **All page images in one ZIP** | 2 Not fully tested | [EngineProcessor.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/EngineProcessor.kt) | Java ZIP | — | [E] pdfToImages; switch not operated |
| **Blank PDF** | 1 Verified | [PageTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/PageTools.kt) `BlankScreen`; [PageOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PageOps.kt) `Assembler` | PDFBox, 1–500 pages | — | [A] cropsGraysAndCreatesBlankPages; [E] createsBlankDocuments |
| **Custom page sizes** | 2 Not fully tested | [Layout.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/Layout.kt) `PaperPicker`; [Region.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/Region.kt) | A3, A4, A5, Letter, Legal and own sizes, in mm or inches | — | [H] RegionTest; own size not typed in a test |
| **ID card layout, passport and business cards** | 1 Verified | [Images.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/images/Images.kt) `CardsScreen`; [Layout.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/Layout.kt) `CardPlanner`; [SheetOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/SheetOps.kt) `cards` | PDFBox in true size, cut lines or crop marks, 1–12 cards and free grid | True size needs printing at 100 % | [A] laysOutIdCards; [E] cardSheetHasTrueSize; [H] CardPlannerTest |
| **Each picture to its own PDF** | 2 Not fully tested | [MultiDoc.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/MultiDoc.kt) `BatchOp.PICTURES` | Same engine as Image to PDF | — | None |
| **Word, Excel, PowerPoint, HTML or text file to PDF** | 7 Not implemented | — | — | — | — |
| **PDF to Word, Excel or PowerPoint** | 7 Not implemented | — | — | Only plain text and images can be exported | — |

### C. PDF editing

| Feature | Status | Kotlin files and functions | Engine and real method | Known limitations | Tested by |
|---|---|---|---|---|---|
| **Annotation editor: open, draw, save as a new PDF** | 1 Verified | [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt) `AnnotateScreen`, `AnnotateViewModel`; [StampOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/StampOps.kt) `annotate` | Elements are kept as a project and drawn into the page on export | Export is flat: see “editable annotations” below | [A] drawsOnAPage |
| **Undo, redo and autosave in the annotation editor** | 2 Not fully tested | [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt); [History.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/History.kt); [Projects.kt](app/src/main/kotlin/com/pdfmaster/docs/data/Projects.kt) | List of states, project file with a backup copy | — | [H] OverlayTest; in the app only tested for Organize |
| **Pen (freehand)** | 1 Verified | [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt) `EditCanvas`; [OverlayRenderer.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/OverlayRenderer.kt) `inkPath` | Android PdfDocument makes vector drawings, PDFBox places them | — | [A] drawsOnAPage; [E] annotationsLandWhereDrawn |
| **Add text** | 2 Not fully tested | [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt) `TextStyleControls`; [OverlayRenderer.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/OverlayRenderer.kt) `layout` | Real, searchable vector text; 5 font styles, bold, italic, alignment, size, color | System fonts only | [E] annotationsLandWhereDrawn; editor control not operated |
| **Highlighter** | 2 Not fully tested | [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt) `markRects` | Follows text lines, free area on scans | — | [E] annotationsLandWhereDrawn; gesture not operated |
| **Underline** | 2 Not fully tested | [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt) `markRects`; [OverlayRenderer.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/OverlayRenderer.kt) | Same as highlighter | — | Gesture and output not checked separately |
| **Strikethrough** | 2 Not fully tested | [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt) `markRects`; [OverlayRenderer.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/OverlayRenderer.kt) | Same as highlighter | — | Gesture and output not checked separately |
| **Eraser** | 2 Not fully tested | [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt) | Removes a whole added element | Doesn't erase parts of a line and never touches the original page | None |
| **Handwritten signature, saved signatures** | 2 Not fully tested | [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt) `SignatureDialog`; [Projects.kt](app/src/main/kotlin/com/pdfmaster/docs/data/Projects.kt) `SignatureStore` | Drawn on a pad, stored in private storage only when the user wants it | A picture of a signature, not a digital certificate | [A] only opens the pad; [E] placing is checked |
| **Add images** | 2 Not fully tested | [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt); [StampOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/StampOps.kt) `annotate` | PDFBox image placement | — | [E] picture placing; picker not operated |
| **Shapes: rectangle, circle, arrow, line** | 2 Not fully tested | [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt) `Pen`; [OverlayRenderer.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/OverlayRenderer.kt) | Vector drawing | No polygon | [E] rectangle; controls not operated |
| **Notes** | 2 Not fully tested | [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt); [StampOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/StampOps.kt) `annotate` | Real PDF comment (`PDAnnotationText`) | — | [E] annotationsLandWhereDrawn; controls not operated |
| **Move, resize, rotate, duplicate and delete elements** | 2 Not fully tested | [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt) `handles`, `resizeAnchored` | Own gesture handling | — | [H] OverlayTest checks the geometry only |
| **Editable annotations in other PDF apps** | 3 Partial | [StampOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/StampOps.kt) `annotate` | Notes are real PDF comments. Pen, marks, shapes, text and signatures become part of the page | After export they can't be changed or removed, here or in other apps. The app's own project stays editable | [E] annotationsLandWhereDrawn |
| **Changing existing text in a PDF** | 7 Not implemented | — | — | New text can be added on top only | — |
| **Filling in form fields** | 3 Partial | [StampOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/StampOps.kt); [PageOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PageOps.kt) `Flattener` | Fields are shown and survive editing. Text can be placed on top of them | No real field input; pages per sheet, booklet and split turn fields into fixed content | [E] deletedFormFieldsAreNotLeaked, flattenedAnnotationsSurviveNup |
| **Removing confidential content (redaction)** | 7 Not implemented | — | — | A black rectangle or a crop only hides content, the text stays in the file | — |
| **Digital signature with a certificate** | 7 Not implemented | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `PropertiesScreen` | Only tells whether one is present, “not checked” | Editing makes an existing one invalid | — |

### D. Page management

| Feature | Status | Kotlin files and functions | Engine and real method | Known limitations | Tested by |
|---|---|---|---|---|---|
| **Organize pages (select, undo, redo, autosave)** | 1 Verified | [Organizer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Organizer.kt) `OrganizerScreen`, `OrganizerViewModel`; [PageOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PageOps.kt) `Assembler` | PDFBox page tree; pages stay as they are, nothing becomes a picture | At least one page must remain | [A] organizesPages, unfinishedWorkSurvives; [E] reorderDuplicateRotateInsert |
| **Merge PDFs** | 1 Verified | [MultiDoc.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/MultiDoc.kt) `MergeScreen`; [PageOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PageOps.kt) `Assembler` | PDFBox `PDFMergerUtility` plus own page tree; order and pages per file can be chosen | — | [A] mergesPickedDocuments, mergeOffersRecentDocuments; [E] mergeDifferentDocuments |
| **Split PDF** | 1 Verified | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `SplitScreen`, `splitGroups`; [PageOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PageOps.kt) `Splitter` | PDFBox; independent files | Form fields become fixed content, internal links are dropped | [A] splitsCompressesAndStamps (every page); [E] splitProducesIndependentFiles |
| **Split by ranges, every N pages, equal parts** | 2 Not fully tested | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `SplitFields`, `toggleCut`; [PageRanges.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/PageRanges.kt) | Same engine | — | [H] PageRangesTest; controls not operated |
| **Rotate pages** | 1 Verified | [Organizer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Organizer.kt) (Rotate mode) | Page rotation entry, no quality loss | Steps of 90° | [A] singlePurposePageTools |
| **Delete pages** | 1 Verified | [Organizer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Organizer.kt) (Delete mode) | PDFBox; removed pages are really gone from the file | — | [A] singlePurposePageTools, organizesPages; [E] deletedFormFieldsAreNotLeaked |
| **Duplicate pages** | 2 Not fully tested | [Organizer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Organizer.kt) (Duplicate mode) | PDFBox | — | [E] reorderDuplicateRotateInsert; [A] opens the tool only |
| **Extract pages** | 2 Not fully tested | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `ExtractScreen`; [PageOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PageOps.kt) `Splitter` | PDFBox; one file or one per page | — | [E] splitProducesIndependentFiles; [A] opens the tool only |
| **Reorder: move to position, reverse** | 1 Verified | [Organizer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Organizer.kt) `moveTo`, `reverse` | PDFBox | — | [A] organizesPages, unfinishedWorkSurvives; [E] reverseKeepsEverything |
| **Reorder by dragging** | 2 Not fully tested | [Organizer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Organizer.kt) `PageTile`; [MultiDoc.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/MultiDoc.kt) | Library Reorderable 3.1.0 | Screen readers use “Move up/down” or “Move to” | None |
| **Insert blank pages** | 1 Verified | [Organizer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Organizer.kt) (Add Blank mode) | PDFBox | — | [A] singlePurposePageTools |
| **Insert pages from another PDF, replace a page** | 2 Not fully tested | [Organizer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Organizer.kt) `beginInsert`, `AddingDialogs` | PDFBox | — | [E] reorderDuplicateRotateInsert; dialogs not operated |
| **Page range input such as “1-3, 7, 10-”** | 2 Not fully tested | [PageRanges.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/PageRanges.kt); [Layout.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/Layout.kt) `PageRangeField`, `rangeTab` | Own parser with clear error messages | — | [H] PageRangesTest; typing in a tool not tested |
| **Pages per sheet (1, 2, 4, 6, 8, 9, 12, 16)** | 1 Verified | [SheetTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SheetTools.kt) `NupScreen`; [Layout.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/Layout.kt) `NupPlanner`; [SheetOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/SheetOps.kt) `nup` | PDFBox form XObjects, stays vector; preview uses the same plan | Form fields and comments become fixed content | [A] putsSeveralPagesOnOneSheet; [E] nupPresets, nupPlacesPagesWhereThePlanSays, nupMixedAndRotatedPages; [H] NupPlannerTest |
| **Custom page layout (grid, margins, order, borders, header)** | 2 Not fully tested | [SheetTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SheetTools.kt) `NupScreen` with `Tool.LAYOUT` | Same engine, own start values | Screen allows 8 × 8, the engine 12 × 12 | [E] nupHeaderFooterAndBackground; [H] NupPlannerTest; [A] opens the tool only |
| **Booklet** | 1 Verified | [SheetTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SheetTools.kt) `BookletScreen`; [Layout.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/Layout.kt) `BookletPlanner`; [SheetOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/SheetOps.kt) `booklet` | Order for folding and stapling, left or right binding, fold line | No compensation for thick booklets. Never printed on paper | [A] splitsCompressesAndStamps; [E] bookletOrder; [H] BookletPlannerTest |
| **Batch processing of several files** | 1 Verified | [MultiDoc.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/MultiDoc.kt) `BatchScreen`; [Jobs.kt](app/src/main/kotlin/com/pdfmaster/docs/work/Jobs.kt) `JobQueue` | One job per file, one after another | — | [A] batchWorksOnSeveralFiles (page numbers) |
| **Batch: compress, to pictures, extract, watermark, grayscale** | 2 Not fully tested | [MultiDoc.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/MultiDoc.kt) `BatchOp` | Same engines as the single tools | — | Not run as a batch |

### E. Optimization

| Feature | Status | Kotlin files and functions | Engine and real method | Known limitations | Tested by |
|---|---|---|---|---|---|
| **Compress PDF** | 1 Verified | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `CompressScreen`; [CompressOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/CompressOps.kt) `Compressor` | PDFBox finds images, Android encodes them again as JPEG at lower resolution. Says so when nothing can be saved | Only images shrink. JPEG 2000, JBIG2, fax and masked images are left alone | [A] compressesPictures; [E] compressionShrinksPicturesOnly, compressionIsHonestWhenNothingCanBeSaved |
| **Levels: Low 200 dpi, Medium 150, High 96, Custom** | 2 Not fully tested | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `CompressFields`; [Jobs.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/Jobs.kt) `CompressionSettings` | Same engine | — | [E] all three levels; only Medium in the app, Custom never |
| **Size estimate before compressing** | 2 Not fully tested | [CompressOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/CompressOps.kt) `estimate` | Really encodes up to 4 sample images | The test accepts 70 to 140 % of the real size | [E] compressionShrinksPicturesOnly |
| **Comparison of original and result** | 2 Not fully tested | [Job.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/job/Job.kt) `ComparePages`, `SizeGauge` | Renders both files | — | [A] size text only |
| **Grayscale PDF** | 1 Verified | [PageTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/PageTools.kt) `GrayscaleScreen`; [PageLookOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PageLookOps.kt) `grayscale` | A neutral color layer above each page; text stays text | The file doesn't get smaller, colors stay below the layer, comments and form fields stay colored | [A] cropsGraysAndCreatesBlankPages; [E] grayscaleRemovesColourAndKeepsText |
| **Other optimization (font subsetting, web view, removing unused data)** | 7 Not implemented | — | — | — | — |

### F. PDF enhancement

| Feature | Status | Kotlin files and functions | Engine and real method | Known limitations | Tested by |
|---|---|---|---|---|---|
| **Text watermark** | 1 Verified | [StampTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/StampTools.kt) `WatermarkScreen`; [StampOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/StampOps.kt) `StampFactory.watermark`, `Stamper` | Vector text; 9 positions, rotation, opacity, font, behind or in front | Easy to remove for a PDF expert, like every overlay | [A] splitsCompressesAndStamps; [E] watermarkNumbersHeaderFooter, watermarkUsesTheChosenFont |
| **Image watermark** | 2 Not fully tested | [StampTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/StampTools.kt) `watermarkParts` | One shared image for all pages | — | [E] watermarkNumbersHeaderFooter; picker not operated |
| **Page numbers** | 1 Verified | [StampTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/StampTools.kt) `NumbersScreen`; [StampOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/StampOps.kt) `pageNumber` | Vector text; start number, text before and after, position, pages | Slow on very long files | [A] batchWorksOnSeveralFiles, savesAndSharesTheResult; [E] watermarkNumbersHeaderFooter |
| **Header and footer** | 1 Verified | [StampTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/StampTools.kt) `HeaderFooterScreen`; [StampOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/StampOps.kt) `headerFooter` | Vector text with page, total and date | — | [A] splitsCompressesAndStamps; [E] watermarkNumbersHeaderFooter |
| **Metadata editor** | 1 Verified | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `MetadataScreen`; [SecurityOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/SecurityOps.kt) `metadata` | PDFBox; title, author, subject, keywords, creator, producer; old XMP data is removed | — | [A] editsDocumentProperties; [E] metadataRoundTrip |
| **Document properties** | 2 Not fully tested | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `PropertiesScreen`; [SecurityOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/SecurityOps.kt) `DocumentInspector` | PDFBox | — | [A] opens the screen; values not compared |
| **Crop pages** | 1 Verified | [PageTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/PageTools.kt) `CropScreen`; [PageLookOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PageLookOps.kt) `crop` | Sets the crop box | Cut parts stay in the file; the app warns about it | [A] cropsGraysAndCreatesBlankPages; [E] cropShowsTheChosenPart |
| **Trim white margins automatically** | 2 Not fully tested | [PageTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/PageTools.kt) `contentFrame` | Looks for the first non-white pixels | Dark or colored scan edges count as content | None |
| **Repair PDF** | 1 Verified | [PageTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/PageTools.kt) `RepairScreen`; [PageLookOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PageLookOps.kt) `repair` | PDFBox rebuilds the index, PDFium checks it | Lost pages stay lost | [A] repairsADamagedFile; [E] repairRebuildsDamagedFiles |

### G. Security

| Feature | Status | Kotlin files and functions | Engine and real method | Known limitations | Tested by |
|---|---|---|---|---|---|
| **Protect PDF with a password** | 1 Verified | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `ProtectScreen`; [SecurityOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/SecurityOps.kt) `protect` | PDFBox and Bouncy Castle, AES 256-bit; checked by opening the file again | — | [A] protectsAndUnlocks; [E] protectAndUnlock |
| **Opening protected PDFs** | 1 Verified | [Gate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/Gate.kt) `DocGate`; [DocumentRepository.kt](app/src/main/kotlin/com/pdfmaster/docs/data/DocumentRepository.kt) `prepare` | Password stays in memory; a decrypted copy lies in the private cache until the next start | Unknown passwords are never guessed | [A] protectsAndUnlocks, also with a wrong password |
| **Remove a known password** | 1 Verified | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `UnlockScreen`; [SecurityOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/SecurityOps.kt) `unlock` | Needs full access, else asks for the owner password | — | [A] protectsAndUnlocks; [E] protectAndUnlock |
| **Permissions: print, copy, change, comment** | 2 Not fully tested | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `ProtectScreen`; [Jobs.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/Jobs.kt) `PermissionSettings` | PDF permission flags with a separate owner password | Other apps follow them voluntarily; the app says so | [E] protectAndUnlock, restrictionsAreRespected; switches not operated |
| **Keeping the protection when a protected PDF is edited** | 3 Partial | [DocumentRepository.kt](app/src/main/kotlin/com/pdfmaster/docs/data/DocumentRepository.kt) `prepare`; [EngineProcessor.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/EngineProcessor.kt) | Protected files can be edited after the password was entered, but the new file is **not encrypted** | **The app doesn't tell the user.** See known bug 1 | Found by reading the code |
| **Checking digital signatures** | 7 Not implemented | — | — | Shows only “Present, not checked” | — |

### H. Scanning and OCR

| Feature | Status | Kotlin files and functions | Engine and real method | Known limitations | Tested by |
|---|---|---|---|---|---|
| **Document scanner with the camera** | 2 Not fully tested | [Scanner.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/images/Scanner.kt) `ScannerCamera`, `CameraView`; [Images.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/images/Images.kt) | CameraX: live paper outline, light, several pages, manual shutter | Never used with real paper | [A] scansWithTheCamera (simulated camera, one page) |
| **Edge detection** | 2 Not fully tested | [EdgeDetector.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/EdgeDetector.kt); [ImagePipeline.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/ImagePipeline.kt) `detectDocument` | Own line detection, no outside library | Weak contrast or cluttered tables may fail, then 4 corners are set by hand | [E] scannerFindsPaper; [H] EdgeDetectorTest; synthetic pictures |
| **Perspective correction** | 2 Not fully tested | [ImagePipeline.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/ImagePipeline.kt) `render`; [Geometry.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/Geometry.kt) | Android matrix with 4 points | Curled pages are not flattened | [E] imageEditsAreApplied; [H] EdgeDetectorTest |
| **Scan filters (document, grayscale, black & white)** | 2 Not fully tested | [ImagePipeline.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/ImagePipeline.kt); [ImageEditor.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/images/ImageEditor.kt) | Own filters for even light and black & white | No shadow or finger removal beyond evening out light | [E] imageEditsAreApplied |
| **Automatic shutter** | 7 Not implemented | — | — | The photo is taken by tapping | — |
| **OCR in English** | 1 Verified | [Ocr.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/Ocr.kt) `TesseractOcr`, `TextOps` | Tesseract 5 LSTM at 250 dpi, fully offline | Receipts: about 1 word in 4 wrong. No handwriting | [A] readsEnglishFromAScan; [E] ocrReadsEnglish |
| **Searchable PDF** | 1 Verified | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `SearchableScreen`; [Ocr.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/Ocr.kt) `searchable`; [TextLayer.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/TextLayer.kt) | Invisible text above the scan, the look doesn't change | Several minutes for long files | [A] makesAScanSearchable; [E] searchablePdf, invisibleTextWorksInEveryScript |
| **Text extraction from a PDF** | 1 Verified | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `TextScreen`; [Ocr.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/Ocr.kt) `extract` | Real text first, OCR only for pages without text | Tables become plain lines | [A] readsEnglishFromAScan; [E] searchablePdf |
| **Text from photos** | 2 Not fully tested | [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt) `TextScreen`; [Ocr.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/Ocr.kt) `images` | Tesseract | — | [E] ocrReadsEnglish; not run in the app |
| **More languages from a file** | 2 Not fully tested | [Settings.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/settings/Settings.kt) `LanguagesScreen`; [Ocr.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/Ocr.kt) `OcrLanguages.add` | A `.traineddata` file is checked by loading it | The user must find and download the file | [E] languagePacksAreChecked; file choice not operated |
| **Language download inside the app** | 7 Not implemented | — | — | Planned as Google Play packs, not built | — |
| **Turning sideways pages before OCR** | 7 Not implemented | — | — | Such pages give wrong text | — |
| **Handwriting recognition** | 7 Not implemented | — | — | — | — |

### I. File management

| Feature | Status | Kotlin files and functions | Engine and real method | Known limitations | Tested by |
|---|---|---|---|---|---|
| **Recent files** | 1 Verified | [Files.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/files/Files.kt) `FilesScreen`, `select`; [Home.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/home/Home.kt); [Database.kt](app/src/main/kotlin/com/pdfmaster/docs/data/Database.kt) `observeRecent` | Room database | — | [A] tool tests pick their file from the list of recent documents inside the tool |
| **All files known to the app** | 1 Verified | [Files.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/files/Files.kt) `FileTab.ALL` | Room | Doesn't list all PDFs of the phone, because the app asks for no storage permission | [A] managesFiles, longDocumentsStayUsable |
| **Created / Imported tabs** | 2 Not fully tested | [Files.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/files/Files.kt) `select` | Room | — | Tabs not operated |
| **Favorite files** | 2 Not fully tested | [Files.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/files/Files.kt); [FileActions.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/files/FileActions.kt) | Room | — | None (favorite tools are tested) |
| **File search** | 2 Not fully tested | [Files.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/files/Files.kt) `select`; [Home.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/home/Home.kt) | By name | Doesn't search inside documents | None |
| **Sorting, type filter, grid and list** | 2 Not fully tested | [Files.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/files/Files.kt) `FileSort`, `FileKind` | 5 orders, 4 types | — | None |
| **Rename** | 1 Verified | [FileActions.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/files/FileActions.kt); [DocumentRepository.kt](app/src/main/kotlin/com/pdfmaster/docs/data/DocumentRepository.kt) `rename` | Files made here are really renamed; files from elsewhere only in the list | — | [A] managesFiles |
| **Trash and restore** | 1 Verified | [FileActions.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/files/FileActions.kt); [DocumentRepository.kt](app/src/main/kotlin/com/pdfmaster/docs/data/DocumentRepository.kt) | Kept for 30 days | An original outside the app is never deleted | [A] managesFiles |
| **Delete for good, empty the trash** | 2 Not fully tested | [FileActions.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/files/FileActions.kt); [Files.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/files/Files.kt) | Deletes the app's own files | — | [A] only the function below it, in savesPagesAsPictures |
| **Save to device, one file** | 1 Verified | [Shell.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/shell/Shell.kt) `saveTo`; [DocumentRepository.kt](app/src/main/kotlin/com/pdfmaster/docs/data/DocumentRepository.kt) `export` | System file dialog, length is checked | — | [A] savesAndSharesTheResult |
| **Save several files to a folder** | 2 Not fully tested | [DocumentRepository.kt](app/src/main/kotlin/com/pdfmaster/docs/data/DocumentRepository.kt) `exportAll` | System folder dialog | — | None |
| **Share** | 1 Verified | [Shell.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/shell/Shell.kt) `share` | FileProvider, temporary read permission | Up to 100 files at once | [A] savesAndSharesTheResult (share sheet simulated) |
| **Open with another app** | 2 Not fully tested | [Shell.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/shell/Shell.kt) `openExternally` | Same as share | — | None |
| **Receiving shared PDFs and images** | 2 Not fully tested | [Shell.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/shell/Shell.kt) `receive`; [Inbox.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/Inbox.kt); [AndroidManifest.xml](app/src/main/AndroidManifest.xml) | Android intents | Several PDFs at once can't be received, several images can | Opening a PDF is tested, sharing is not |
| **Unfinished projects** | 1 Verified | [Projects.kt](app/src/main/kotlin/com/pdfmaster/docs/data/Projects.kt) `ProjectStore`; [Home.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/home/Home.kt) `Unfinished` | Autosave as JSON with a backup copy | — | [A] unfinishedWorkSurvives |
| **History screen** | 7 Not implemented | — | — | Recent, Created and Projects cover part of it; finished jobs are forgotten after 7 days | — |
| **Selecting several files, folders** | 7 Not implemented | — | — | Merge and Batch choose several files on their own | — |

### J. User experience

| Feature | Status | Kotlin files and functions | Engine and real method | Known limitations | Tested by |
|---|---|---|---|---|---|
| **Home** | 1 Verified | [Home.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/home/Home.kt) `HomeScreen` | Compose | — | [A] homeFindsToolsAndKeepsFavorites; [H] ScreensTest |
| **Tools list, tool search, favorite tools** | 1 Verified | [Home.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/home/Home.kt) `ToolsScreen`; [Tool.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/Tool.kt) `search` | 34 tools in 6 groups | — | [A] homeFindsToolsAndKeepsFavorites, toolsForPagesOpen, otherToolsOpen |
| **Settings** | 1 Verified | [Settings.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/settings/Settings.kt) `SettingsScreen`; [Settings.kt](app/src/main/kotlin/com/pdfmaster/docs/data/Settings.kt) `SettingsStore` | DataStore | Paper and unit choice not operated in a test | [A] informationScreensHaveContent, solidSurfacesAreRemembered |
| **Light, dark and system mode** | 1 Verified | [Theme.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/theme/Theme.kt) `PdfMasterTheme`; [Look.kt](app/src/main/kotlin/com/pdfmaster/docs/data/Look.kt) | Compose colors | — | [A] everyThemeIsPreviewedAppliedAndRemembered; [H] GlassContrastTest |
| **Theme Studio: 8 themes and a custom one** | 1 Verified | [ThemeStudio.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/settings/ThemeStudio.kt); [Palette.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/theme/Palette.kt); [Tone.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/theme/Tone.kt) | Colors are calculated so that text stays readable | The app icon stays blue | [A] everyThemeIsPreviewedAppliedAndRemembered, customThemeIsMixedAndRemembered |
| **Liquid glass design** | 2 Not fully tested | [Glass.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/theme/Glass.kt); [Transition.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/theme/Transition.kt) | Own drawing. Live blur needs Android 12 and no battery saver, otherwise simple glass | Look and smoothness on a real display unknown | [H] GlassContrastTest checks contrast only |
| **Solid surfaces (Reduce transparency)** | 1 Verified | [Settings.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/settings/Settings.kt); [Glass.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/theme/Glass.kt) `GlassLevel.SOLID` | Glass is switched off | — | [A] solidSurfacesAreRemembered |
| **Phone, tablet and foldable layouts** | 2 Not fully tested | [Shell.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/shell/Shell.kt) `SideRail`, `BottomNavigationBar`; [Workspace.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/components/Workspace.kt) | Bottom bar on phones, side rail from tablet width | No real tablet or foldable | [H] ScreensTest: 320 dp phone, large text, tablet, foldable |
| **Navigation** | 1 Verified | [Nav.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/Nav.kt); [Shell.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/shell/Shell.kt) `Screens` | Typed Navigation Compose, 11 destinations | — | [A] toolsForPagesOpen, otherToolsOpen |
| **Animations** | 2 Not fully tested | [Transition.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/theme/Transition.kt); [Shell.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/shell/Shell.kt); [Job.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/job/Job.kt) | Compose | Switched off in the emulator tests | None |
| **Progress, cancel** | 1 Verified | [Job.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/job/Job.kt) `JobScreen`; [Jobs.kt](app/src/main/kotlin/com/pdfmaster/docs/work/Jobs.kt) | Real counts from the engine, saved in Room | — | [A] aCanceledJobLeavesNothing; [E] cancellationLeavesNothingBehind |
| **Retry, continue after the app was killed** | 2 Not fully tested | [Jobs.kt](app/src/main/kotlin/com/pdfmaster/docs/work/Jobs.kt) `retry`, `recover` | Queue is stored in Room | A protect job must be started again, because passwords are never stored | None |
| **Long jobs in the background** | 3 Partial | [Jobs.kt](app/src/main/kotlin/com/pdfmaster/docs/work/Jobs.kt) `JobWorker` | Normal WorkManager job, no foreground service and no notification | Android ends such jobs after about 10 minutes. OCR continues where it was, every other job starts over | None |
| **Accessibility** | 2 Not fully tested | [Components.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/components/Components.kt); [Workspace.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/components/Workspace.kt) | Names for all controls, 48 dp targets, text at 150 % | TalkBack never used | [H] ScreensTest |
| **Interface languages other than English** | 7 Not implemented | — | Texts are written in the Kotlin files, not in string resources | Translation needs preparation work | — |

### K. Monetization and privacy

| Feature | Status | Kotlin files and functions | Engine and real method | Known limitations | Tested by |
|---|---|---|---|---|---|
| **AdMob integration** | 2 Not fully tested | [Ads.kt](app/src/main/kotlin/com/pdfmaster/docs/ads/Ads.kt) `Ads`; `app/build.gradle.kts` | Google Mobile Ads 25.4.0. Debug uses Google's test IDs, a release without IDs shows no ads | No ad was ever seen: the emulator has no Google Play services | None |
| **Banner** | 2 Not fully tested | [Ads.kt](app/src/main/kotlin/com/pdfmaster/docs/ads/Ads.kt) `BannerAd`; [Home.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/home/Home.kt) | Adaptive banner with the label “Advertisement” | Only on Home | None |
| **Interstitial** | 2 Not fully tested | [Ads.kt](app/src/main/kotlin/com/pdfmaster/docs/ads/Ads.kt) `afterResult`, `prepare` | Only after “Done” on a result, from the 4th finished job, at least 5 minutes apart | — | None |
| **Rewarded ads** | 7 Not implemented | — | No such code | Not needed: every tool is free | — |
| **Consent (UMP) and privacy choices** | 2 Not fully tested | [Ads.kt](app/src/main/kotlin/com/pdfmaster/docs/ads/Ads.kt) `start`, `showPrivacyOptions`; [Settings.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/settings/Settings.kt) | Google UMP 4.0.0, asked before the first ad request | Needs a form in the AdMob account | None |
| **Privacy information in the app** | 1 Verified | [Settings.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/settings/Settings.kt) `PrivacyScreen`; `app/src/main/assets/privacy_policy.txt` | Text inside the app | No public web address yet, which Google Play demands | [A] informationScreensHaveContent |
| **Open-source licenses** | 1 Verified | [Settings.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/settings/Settings.kt) `LicencesScreen`; `app/src/main/assets/licenses/` | Text inside the app | — | [A] informationScreensHaveContent |

## 3. Fully working features

These 52 features have status 1 by the definition above: tested on an emulator, not on a phone.

The app tests of this audit ended with 33 of 34 passed. The one that failed, scansWithTheCamera, belongs to the scanner, which has
status 2, so the list is not affected. See [section 13](#13-testing-and-build-status).

* **PDF viewing:** PDF viewer (open from the app, the system picker or another app); Page rendering; Go to page; Text search in the document.
* **Creation and conversion:** Image to PDF, one or many images; Crop an image before conversion; PDF to images; Blank PDF; ID card layout, passport and business cards.
* **PDF editing:** Annotation editor: open, draw, save as a new PDF; Pen (freehand).
* **Page management:** Organize pages (select, undo, redo, autosave); Merge PDFs; Split PDF; Rotate pages; Delete pages; Reorder: move to position, reverse; Insert blank pages; Pages per sheet (1, 2, 4, 6, 8, 9, 12, 16); Booklet; Batch processing of several files.
* **Optimization:** Compress PDF; Grayscale PDF.
* **PDF enhancement:** Text watermark; Page numbers; Header and footer; Metadata editor; Crop pages; Repair PDF.
* **Security:** Protect PDF with a password; Opening protected PDFs; Remove a known password.
* **Scanning and OCR:** OCR in English; Searchable PDF; Text extraction from a PDF.
* **File management:** Recent files; All files known to the app; Rename; Trash and restore; Save to device, one file; Share; Unfinished projects.
* **User experience:** Home; Tools list, tool search, favorite tools; Settings; Light, dark and system mode; Theme Studio: 8 themes and a custom one; Solid surfaces (Reduce transparency); Navigation; Progress, cancel.
* **Monetization and privacy:** Privacy information in the app; Open-source licenses.

## 4. Partially working features

### Status 3, an important part is missing

| Feature | What works | What is missing |
|---|---|---|
| **Editable annotations in other PDF apps** | Notes are real PDF comments. Pen, marks, shapes, text and signatures become part of the page | After export they can't be changed or removed, here or in other apps. The app's own project stays editable |
| **Filling in form fields** | Fields are shown and survive editing. Text can be placed on top of them | No real field input; pages per sheet, booklet and split turn fields into fixed content |
| **Keeping the protection when a protected PDF is edited** | Protected files can be edited after the password was entered, but the new file is **not encrypted** | **The app doesn't tell the user.** See known bug 1 |
| **Long jobs in the background** | Normal WorkManager job, no foreground service and no notification | Android ends such jobs after about 10 minutes. OCR continues where it was, every other job starts over |

### Status 2, complete code that is not fully tested

These 61 features are expected to work, but nobody has checked them completely.

* **PDF viewing:** Zoom: pinch, double tap, fit width, fit page, actual size; Vertical scrolling and page-by-page reading; Page thumbnails; Contents (bookmarks); Text selection and copy; Full screen; Share and properties from the viewer.
* **Creation and conversion:** Options: paper, orientation, margins, scaling, alignment, background, quality, resolution; Rotate, straighten with 4 corners, colors of an image; All page images in one ZIP; Custom page sizes; Each picture to its own PDF.
* **PDF editing:** Undo, redo and autosave in the annotation editor; Add text; Highlighter; Underline; Strikethrough; Eraser; Handwritten signature, saved signatures; Add images; Shapes: rectangle, circle, arrow, line; Notes; Move, resize, rotate, duplicate and delete elements.
* **Page management:** Split by ranges, every N pages, equal parts; Duplicate pages; Extract pages; Reorder by dragging; Insert pages from another PDF, replace a page; Page range input such as “1-3, 7, 10-”; Custom page layout (grid, margins, order, borders, header); Batch: compress, to pictures, extract, watermark, grayscale.
* **Optimization:** Levels: Low 200 dpi, Medium 150, High 96, Custom; Size estimate before compressing; Comparison of original and result.
* **PDF enhancement:** Image watermark; Document properties; Trim white margins automatically.
* **Security:** Permissions: print, copy, change, comment.
* **Scanning and OCR:** Document scanner with the camera; Edge detection; Perspective correction; Scan filters (document, grayscale, black & white); Text from photos; More languages from a file.
* **File management:** Created / Imported tabs; Favorite files; File search; Sorting, type filter, grid and list; Delete for good, empty the trash; Save several files to a folder; Open with another app; Receiving shared PDFs and images.
* **User experience:** Liquid glass design; Phone, tablet and foldable layouts; Animations; Retry, continue after the app was killed; Accessibility.
* **Monetization and privacy:** AdMob integration; Banner; Interstitial; Consent (UMP) and privacy choices.

## 5. UI-only features

**None.** Each of the 34 tools ends in a job of `EngineProcessor` or, for Document Properties, in a real read of the file. No empty click
handler, no “coming soon” text and no TODO mark exists in the app code.

**Backend only:** none. One limit of the engine is wider than its screen: a page grid of 12 × 12, while the screen offers 8 × 8.

## 6. Broken features

**None found by a test.** Defects found by reading the code are listed in [section 15](#15-known-bugs). Features that were never
operated could still be broken on a real phone.

## 7. Not implemented features

* **PDF viewing:** Tapping links inside a PDF; Night / inverted page mode; Printing; Remembering the last page of each document.
* **Creation and conversion:** Word, Excel, PowerPoint, HTML or text file to PDF; PDF to Word, Excel or PowerPoint.
* **PDF editing:** Changing existing text in a PDF; Removing confidential content (redaction); Digital signature with a certificate.
* **Optimization:** Other optimization (font subsetting, web view, removing unused data).
* **Security:** Checking digital signatures.
* **Scanning and OCR:** Automatic shutter; Language download inside the app; Turning sideways pages before OCR; Handwriting recognition.
* **File management:** History screen; Selecting several files, folders.
* **User experience:** Interface languages other than English.
* **Monetization and privacy:** Rewarded ads.

## 8. PDF engine and library inventory

### Engines

| Engine | Version | Purpose | Android | License | Where used | Integrated | Limitations |
|---|---|---|---|---|---|---|---|
| PDFium through PdfiumAndroidKt (`io.legere:pdfiumandroid`) | 2.0.3 | Showing pages, text positions, bookmarks, PDF to images, checking every result | Native, 3 processor types | BSD 3-Clause and Apache 2.0 | [PdfRenderSession.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PdfRenderSession.kt), [EngineProcessor.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/EngineProcessor.kt) | Yes | Used for reading only |
| PDFBox for Android (`com.tom-roush:pdfbox-android`) | 2.0.27.0 | Creating, merging, splitting, stamping, compressing, encrypting, metadata, repair | Java, Android port | Apache 2.0 | [PageOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PageOps.kt), [SheetOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/SheetOps.kt), [StampOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/StampOps.kt), [CompressOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/CompressOps.kt), [SecurityOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/SecurityOps.kt), [PageLookOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PageLookOps.kt), [TextLayer.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/TextLayer.kt) | Yes | Slow on very long files. The Android port follows PDFBox 2, not 3 |
| Bouncy Castle (`bcprov`, `bcpkix`, `bcutil` jdk15to18) | 1.72 | AES encryption for PDFBox | Java | MIT style | Through PDFBox | Yes | Lint warns about a trust class in it that the app doesn't use |
| Tesseract through Tesseract4Android | 4.9.0 | OCR | Native, built from source, stored in the project | Apache 2.0 | [Ocr.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/Ocr.kt) | Yes | Weak on receipts, no handwriting |
| Leptonica (inside Tesseract4Android) | with 4.9.0 | Image work for OCR | Native | BSD 2-Clause | Through Tesseract | Yes | – |
| Android `PdfDocument` and `Canvas` | System | Turns text, drawings and stamps into vector PDF parts | Android 8 and later | Part of Android | [OverlayRenderer.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/OverlayRenderer.kt) | Yes | Uses the fonts of the phone |
| Own edge detection | – | Finding paper in a photo | Kotlin | Own code | [EdgeDetector.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/EdgeDetector.kt), [ImagePipeline.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/ImagePipeline.kt) | Yes | Needs contrast between paper and table |

### OCR models and language packs

| Model | Size | License | State |
|---|---|---|---|
| English, `tessdata_fast` | 4.1 MB | Apache 2.0 | Inside the app: `core/engine/src/main/assets/tessdata/eng.traineddata` |
| Any other Tesseract language | 1 to 15 MB each, roughly | Apache 2.0 when it comes from the Tesseract project | The user picks a file in Settings; nothing is delivered with the app |
| ML Kit, PaddleOCR | – | – | Compared in `PDF_ENGINE_EVALUATION.md`, **not** in the app |
| Hindi, Bengali and others | – | – | **Not** included |

### Other libraries in the app

| Library | Version | Purpose | License |
|---|---|---|---|
| Jetpack Compose (BOM), Material 3 | 2026.12.00 | Screens | Apache 2.0 |
| Activity, Lifecycle, Core, Splash screen | 1.13.1, 2.11.1, 1.19.1, 1.2.0 | Android basics | Apache 2.0 |
| Navigation Compose | 2.9.8 | Navigation | Apache 2.0 |
| Room | 2.8.5 | Database: documents, projects, jobs | Apache 2.0 |
| DataStore Preferences | 1.2.1 | Settings | Apache 2.0 |
| WorkManager | 2.11.2 | Background jobs | Apache 2.0 |
| CameraX | 1.6.1 | Scanner | Apache 2.0 |
| ExifInterface | 1.4.2 | Rotation of photos | Apache 2.0 |
| Hilt, AndroidX Hilt | 2.61, 1.4.0 | Connecting the parts | Apache 2.0 |
| Kotlin, Coroutines, Serialization | 2.4.21, 1.11.0, 1.11.0 | Language and storage format | Apache 2.0 |
| Reorderable | 3.1.0 | Dragging pages and files | Apache 2.0 |
| Google Mobile Ads | 25.4.0 | Ads | Google's terms, closed source |
| User Messaging Platform | 4.0.0 | Consent | Google's terms, closed source |
| Manrope, Liberation Sans | – | Fonts | SIL Open Font License 1.1 |

Tests use JUnit 4.13.2, Robolectric 4.18.1, Espresso Intents 3.7.0 and the AndroidX test runner 1.7.0. They are not part of the app.
Build: Android Gradle Plugin 9.5.3, Gradle 9.9.4, KSP 2.3.16. License texts are in the app under Settings. This is a technical
check, not legal advice.

## 9. OCR and scanning capabilities

| Question | Answer |
|---|---|
| Engine | Tesseract 5 (LSTM), on the device, no internet |
| Built-in language | English only |
| More languages | By choosing a `.traineddata` file by hand. No download inside the app |
| Input | Scanned PDFs, photos, camera scans |
| Output | Searchable PDF with invisible text, or a text file |
| Resolution | 250 dpi, less when memory is short |
| Clean printed pages | Read correctly in the tests |
| Shop receipts | About 1 word in 4 wrong or missing in an earlier measurement with 60 receipts (not repeated for this audit) |
| Handwriting, tables, sideways pages | Not supported, plain lines only, not turned |
| Interrupted OCR | Continues at the next page; written for this, not tested by killing the app |
| Camera | Live outline, light, many pages, manual shutter; tested with a simulated camera only |
| Paper detection | Own code, tested with synthetic pictures; 4 corners can be moved by hand |
| Filters | Document, grayscale, black & white, brightness, contrast, saturation |

## 10. UI/UX audit

All screens use the same theme, so light, dark, the nine themes, glass and solid surfaces apply to each of them. “Checked” means that
ScreensTest opened the screen on a small phone, with large text and as a tablet on the development machine, and looked for controls
without a name or smaller than 48 dp. Nobody judged the look on a real display in this audit.

| Screen | Actions | Confirmed by a test in the app | Not operated by a test | Problems and missing parts |
|---|---|---|---|---|
| Home ([Home.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/home/Home.kt)) | Tool search, Open PDF, quick actions, unfinished project, favorites, recent files, 34 tools in groups, banner | Search, all tools reachable, favorites, continue project | Folding groups, menu of a recent file | – |
| Tools ([Home.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/home/Home.kt)) | Search, filter by group, favorites | Search, favorites, opening all tools | Group filter | – |
| Files ([Files.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/files/Files.kt)) | 7 tabs, search, sort, type, grid or list, file menu, open from device | Rename, trash, restore, open | Search, sort, filter, grid, favorites, delete for good | No selection of several files, no folders |
| Viewer ([Viewer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/viewer/Viewer.kt)) | Read, zoom, search, select, copy, thumbnails, contents, go to page, full screen, share, tools | Open, search, go to page | Zoom gestures, page mode, selection, copy, full screen | No links, night mode, printing or remembered page |
| Annotate, Add Signature ([Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt)) | 14 tools, style, undo, redo, page strip, save | Pen, save | All other tools, signature pad, moving and resizing | Result screen is titled “Annotate” also for signatures |
| Organize, Rotate, Delete, Duplicate, Reorder, Add Blank ([Organizer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Organizer.kt)) | Select, rotate, delete, move, duplicate, insert, replace, reverse, undo, redo | Delete, move to, undo, redo, reverse, rotate, insert blank | Dragging, duplicate, replace, insert from PDF | Result screen is titled “Organize Pages” for all of them |
| Merge ([MultiDoc.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/MultiDoc.kt)) | Add, sort, choose pages, preview, password | Add, recent files, merge | Dragging, page choice, password | – |
| Batch ([MultiDoc.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/MultiDoc.kt)) | 7 operations on many files | Page numbers | The other 6 | – |
| Split, Extract ([SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt)) | 4 methods, tap to cut, names | Split into single pages | Ranges, tapping, Extract | – |
| Compress ([SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt)) | 3 levels, custom, estimate | Medium level | Low, High, Custom | – |
| PDF to Images ([SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt)) | Format, dpi, quality, pages, ZIP | Standard settings | The options | – |
| Searchable PDF, Extract Text, OCR Text ([SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt)) | Language, pages, photos | PDF input | Photo input | No preview of the recognized text before saving |
| Protect, Remove Password ([SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt)) | Passwords, permissions | Both, with a wrong password too | Permission switches | – |
| Properties, Metadata ([SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt)) | Read, edit, clear | Changing the title | Clear all | – |
| Crop, Grayscale, Blank, Repair ([PageTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/PageTools.kt)) | Frame, margins, trim, preview | One run of each | Trim, margins sliders, page scopes | – |
| Watermark, Page Numbers, Header & Footer ([StampTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/StampTools.kt)) | Text, style, position, pages | One run of each | Styles, image watermark, page choice | – |
| Pages per Sheet, Custom Layout, Booklet ([SheetTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SheetTools.kt)) | Grid, paper, spacing, order, border, text | 6 and 16 per sheet, booklet | Most options | – |
| Image to PDF, ID Cards ([Images.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/images/Images.kt)) | Choose, sort, edit, layout | One run of each, crop | Most options, dragging | – |
| Image editor ([ImageEditor.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/images/ImageEditor.kt)) | Crop, straighten, colors, size, rotate | Crop | The rest | – |
| Camera ([Scanner.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/images/Scanner.kt)) | Photo, light, several pages, add photos | One photo, simulated | Light, second page, permission refused | No automatic shutter |
| Result ([Job.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/job/Job.kt)) | Progress, cancel, retry, save, share, rename, compare, continue with | Progress, cancel, save, share, done | Retry, rename, compare | – |
| Settings, Languages, Privacy, Licenses ([Settings.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/settings/Settings.kt)) | Theme, paper, unit, languages, texts | Theme, solid surfaces, texts | Paper, unit, adding a language | – |
| Theme Studio ([ThemeStudio.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/settings/ThemeStudio.kt)) | 9 themes, own colors, preview, Apply | All themes, custom colors, restart | – | – |

**Navigation:** 11 typed destinations in [Nav.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/Nav.kt). No dead end was found in the tests. **Phone and tablet:** bottom bar on phones, side
rail on wide screens, tool settings beside the preview on tablets; a real tablet or foldable was never used. **Liquid glass:** blur
of moving content needs Android 12; older phones, battery saver and little memory get simple glass automatically. **Language:**
English only.

## 11. File management audit

* **Storage:** results lie in the app's private folder. They are gone when the app is removed, unless the user saved a copy.
  Android backup is switched off.
* **Permissions:** internet, network state and camera. No storage permission, so the app can't list all PDFs of the phone.
* **Opening:** system file picker, photo picker, “open with” for PDFs, sharing a PDF or images to the app.
* **Files from elsewhere:** the app keeps a read permission or a private copy. It never renames, changes or deletes the original.
* **Overwriting:** never happens; a second file gets the name “name (2)”.
* **Trash:** 30 days. **Projects:** saved automatically. **Finished jobs:** forgotten after 7 days, their files stay.
* **Passwords:** kept in memory. A decrypted working copy lies in the private cache until the next start at the latest.
* **Missing:** folders, selecting several files, searching inside files, cloud services (left out on purpose).

## 12. Monetization audit

| Item | State |
|---|---|
| SDK | Google Mobile Ads 25.4.0 and UMP 4.0.0, in [Ads.kt](app/src/main/kotlin/com/pdfmaster/docs/ads/Ads.kt) |
| Banner | Code exists: inside the Home list, after the Manage tools, labelled “Advertisement” |
| Interstitial | Code exists: only after closing a finished result, from the 4th job on, at least 5 minutes apart |
| Rewarded, app-open and native ads | No code |
| Ads while editing, processing or reading | None |
| Consent | Asked before the first ad request; can be changed in Settings where the law requires it |
| IDs | Debug: Google's public test IDs. Release: empty, so **no ads and no income** until the owner enters IDs |
| App ID in the manifest | Google's test ID, also in a release without IDs |
| Purchases, subscriptions, locked tools | None |
| Analytics | No analytics library was added. The ads SDK brings its own small measurement parts |
| Tested | **Never with a visible ad** |
| Needed from the owner | AdMob account and IDs, consent form, public privacy policy address, data safety form in Google Play |

## 13. Testing and build status

### Runs made for this audit, 2 January 2027

All build and test steps were forced to run again; nothing came from the build cache.

| Check | Result |
|---|---|
| Compile all modules and tests | Successful, 174 of 174 steps executed in 4 min 50 s. Some warnings about deprecated functions |
| Debug APK | Built, 68 MB, three processor types |
| Lint (Android's code check) | 0 errors, 31 warnings, 7 hints. 3 warnings concern a trust class inside Bouncy Castle that the app doesn't use |
| Unit tests, `core/domain` [H] | 50 of 50 passed |
| Color and contrast tests [H] | 5 of 5 passed |
| Screen tests, ScreensTest [H] | 5 passed, 1 skipped (it only takes pictures on request) |
| App tests on the development machine [H] | 19 passed, 15 skipped because they need an Android device |
| **Engine tests on the emulator** [E] | 42 of 42 passed, each on the first attempt (Android 14, 2 emulators). The group with the 1000-page file took 637 s |
| **App tests on the emulator** [A] | 33 of 34 passed. **scansWithTheCamera failed**: no photo arrived from the simulated camera within 400 s. Earlier runs needed a second attempt for it too |
| Runtime problems | No crash and no “not responding” report of PDF Master in the emulators' logs. Android's own services hung several times while the slow emulators started |

### Not run again, or never run

| Check | State |
|---|---|
| Release APK (46 MB) and AAB (33 MB) | Built earlier on the same day from the same code. Unsigned, never started on a device |
| Real phone, tablet or foldable | **Never** |
| Other Android versions than 14 | **Never** |
| Ads and consent | **Never**, the emulator has no Google Play services |
| TalkBack | **Never** |
| Killing the app during a job | Not tested |

The emulator works in software and is very slow. Its times say nothing about a phone.

## 14. Technical limitations

* **Background work:** one job at a time, no foreground service, no notification when a long job is done.
* **Speed:** numbering 1000 pages took 211 to 321 seconds in earlier runs on the software emulator. No phone times exist.
* **Memory:** large images and pages are reduced when memory is short; the app says so for PDF to Images.
* **Editing adds on top:** existing text can't be rewritten, and exported drawings can't be edited again.
* **Hidden is not removed:** crop, grayscale and covering shapes leave the original content in the file.
* **Forms:** fields stay when pages are organized, but become fixed content in Pages per Sheet, Booklet and Split.
* **Signed documents:** a digital signature becomes invalid with any change.
* **Database:** first version, so an update has never been tried. Every later change of the tables needs a migration.
* **Translation:** texts are inside the code; they must move to string resources first.
* **Devices:** Android 8 (API 26) and later, target API 36. Only Android 14 was tested.
* **Emulator:** no Google Play services, a simulated camera and no graphics hardware.

## 15. Known bugs

Nothing was fixed in this audit. Numbers 1 to 5 were found by reading the code and were not reproduced on a device.

| No. | Severity | Problem | Where |
|---|---|---|---|
| 1 | **High** | After the password was entered, every tool works on a decrypted copy and saves the result **without a password**. Neither the tool nor the result screen says so. A user may share a file that they believe is still protected | [DocumentRepository.kt](app/src/main/kotlin/com/pdfmaster/docs/data/DocumentRepository.kt) `prepare`, [EngineProcessor.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/EngineProcessor.kt), [Job.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/job/Job.kt) |
| 2 | Medium | A job other than OCR that needs more than about 10 minutes is stopped by Android and starts again from the beginning. Such a stop isn't counted as an attempt, so the job could repeat without end | [Jobs.kt](app/src/main/kotlin/com/pdfmaster/docs/work/Jobs.kt) `runOne`, [Database.kt](app/src/main/kotlin/com/pdfmaster/docs/data/Database.kt) `requeueStopped` |
| 3 | Low | Result screen and file details name the tool “Organize Pages” or “Annotate” when Rotate, Delete, Duplicate, Reorder, Add Blank or Add Signature was used | [Organizer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Organizer.kt), [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt) |
| 4 | Low | Search works on text without empty characters, highlighting on text with a space in their place. On pages with such characters the highlight could sit beside the word | [PdfRenderSession.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PdfRenderSession.kt) `plainText`, `text` |
| 5 | Low | Search doesn't find a phrase that continues on the next line | [Viewer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/viewer/Viewer.kt) `find` |
| 6 | Unclear | The app stopped responding twice in earlier emulator runs: once while Google's consent software started, once after the test with 1000 pages. Unknown on phones | [Ads.kt](app/src/main/kotlin/com/pdfmaster/docs/ads/Ads.kt), [Jobs.kt](app/src/main/kotlin/com/pdfmaster/docs/work/Jobs.kt) |
| 7 | Document | `LICENSE_AUDIT.md` calls the invisible OCR font original work. It is Tesseract's `pdf.ttf` under Apache 2.0. The use is allowed, the sentence is wrong | `LICENSE_AUDIT.md` |

## 16. Source code references

| Module | Path | Content |
|---|---|---|
| App | `app/src/main/kotlin/com/pdfmaster/docs/` | Screens, database, settings, jobs, ads |
| Domain | `core/domain/src/main/kotlin/com/pdfmaster/core/domain/` | Rules without Android: layouts, ranges, jobs, undo, edge detection |
| Engine | `core/engine/src/main/kotlin/com/pdfmaster/core/engine/` | All PDF, image and OCR work |
| OCR library | `core/ocr-tesseract/` | Tesseract4Android as a file |

| Area | Files |
|---|---|
| Start, navigation | [MainActivity.kt](app/src/main/kotlin/com/pdfmaster/docs/MainActivity.kt), [PdfMasterApp.kt](app/src/main/kotlin/com/pdfmaster/docs/PdfMasterApp.kt), [Nav.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/Nav.kt), [Shell.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/shell/Shell.kt), [Inbox.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/Inbox.kt), [AppModule.kt](app/src/main/kotlin/com/pdfmaster/docs/di/AppModule.kt) |
| Home, files, result | [Home.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/home/Home.kt), [Files.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/files/Files.kt), [FileActions.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/files/FileActions.kt), [Job.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/job/Job.kt) |
| Viewer and editors | [Viewer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/viewer/Viewer.kt), [Render.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/Render.kt), [Annotate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Annotate.kt), [Organizer.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/editor/Organizer.kt) |
| Tools | [Tool.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/Tool.kt), [ToolViewModel.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/ToolViewModel.kt), [Gate.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/Gate.kt), [Layout.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/Layout.kt), [SimpleTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SimpleTools.kt), [PageTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/PageTools.kt), [SheetTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/SheetTools.kt), [StampTools.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/StampTools.kt), [MultiDoc.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/tools/MultiDoc.kt) |
| Images and scanner | [Images.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/images/Images.kt), [ImageEditor.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/images/ImageEditor.kt), [Scanner.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/images/Scanner.kt) |
| Settings and theme | [Settings.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/settings/Settings.kt), [ThemeStudio.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/settings/ThemeStudio.kt), [Theme.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/theme/Theme.kt), [Palette.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/theme/Palette.kt), [Tone.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/theme/Tone.kt), [Glass.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/theme/Glass.kt), [Transition.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/theme/Transition.kt), [Look.kt](app/src/main/kotlin/com/pdfmaster/docs/data/Look.kt) |
| Components | [Components.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/components/Components.kt), [Cards.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/components/Cards.kt), [Workspace.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/components/Workspace.kt), [Icons.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/icons/Icons.kt), [Errors.kt](app/src/main/kotlin/com/pdfmaster/docs/ui/Errors.kt) |
| Data, jobs, ads | [Database.kt](app/src/main/kotlin/com/pdfmaster/docs/data/Database.kt), [DocumentRepository.kt](app/src/main/kotlin/com/pdfmaster/docs/data/DocumentRepository.kt), [Projects.kt](app/src/main/kotlin/com/pdfmaster/docs/data/Projects.kt), [Storage.kt](app/src/main/kotlin/com/pdfmaster/docs/data/Storage.kt), [Settings.kt](app/src/main/kotlin/com/pdfmaster/docs/data/Settings.kt), [Jobs.kt](app/src/main/kotlin/com/pdfmaster/docs/work/Jobs.kt), [Ads.kt](app/src/main/kotlin/com/pdfmaster/docs/ads/Ads.kt) |
| Engine | [EngineProcessor.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/EngineProcessor.kt), [PdfRenderSession.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PdfRenderSession.kt), [PageOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PageOps.kt), [SheetOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/SheetOps.kt), [StampOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/StampOps.kt), [OverlayRenderer.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/OverlayRenderer.kt), [CompressOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/CompressOps.kt), [PageLookOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/PageLookOps.kt), [SecurityOps.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/SecurityOps.kt), [Ocr.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/Ocr.kt), [TextLayer.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/TextLayer.kt), [ImagePipeline.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/ImagePipeline.kt), [Support.kt](core/engine/src/main/kotlin/com/pdfmaster/core/engine/Support.kt) |
| Domain | [Jobs.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/Jobs.kt), [Layout.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/Layout.kt), [Geometry.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/Geometry.kt), [Overlay.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/Overlay.kt), [Pages.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/Pages.kt), [PageRanges.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/PageRanges.kt), [History.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/History.kt), [FileNames.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/FileNames.kt), [Region.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/Region.kt), [EdgeDetector.kt](core/domain/src/main/kotlin/com/pdfmaster/core/domain/EdgeDetector.kt) |
| Tests | [AppTest.kt](app/src/androidTest/kotlin/com/pdfmaster/docs/AppTest.kt), [EngineTest.kt](core/engine/src/androidTest/kotlin/com/pdfmaster/core/engine/EngineTest.kt), [ScreensTest.kt](app/src/test/kotlin/com/pdfmaster/docs/screens/ScreensTest.kt), [GlassContrastTest.kt](app/src/test/kotlin/com/pdfmaster/docs/ui/theme/GlassContrastTest.kt), [CoreLogicTest.kt](core/domain/src/test/kotlin/com/pdfmaster/core/domain/CoreLogicTest.kt), [LayoutTest.kt](core/domain/src/test/kotlin/com/pdfmaster/core/domain/LayoutTest.kt), [RegionTest.kt](core/domain/src/test/kotlin/com/pdfmaster/core/domain/RegionTest.kt) |
| Manifest and build | [AndroidManifest.xml](app/src/main/AndroidManifest.xml), [app/build.gradle.kts](app/build.gradle.kts), [libs.versions.toml](gradle/libs.versions.toml) |

## 17. Final feature status summary

| Category | 1 Verified | 2 Not fully tested | 3 Partial | 4 UI only | 5 Backend only | 6 Broken | 7 Not implemented | All |
|---|---|---|---|---|---|---|---|---|
| A. PDF viewing | 4 | 7 | – | – | – | – | 4 | 15 |
| B. Creation and conversion | 5 | 5 | – | – | – | – | 2 | 12 |
| C. PDF editing | 2 | 11 | 2 | – | – | – | 3 | 18 |
| D. Page management | 10 | 8 | – | – | – | – | – | 18 |
| E. Optimization | 2 | 3 | – | – | – | – | 1 | 6 |
| F. PDF enhancement | 6 | 3 | – | – | – | – | – | 9 |
| G. Security | 3 | 1 | 1 | – | – | – | 1 | 6 |
| H. Scanning and OCR | 3 | 6 | – | – | – | – | 4 | 13 |
| I. File management | 7 | 8 | – | – | – | – | 2 | 17 |
| J. User experience | 8 | 5 | 1 | – | – | – | 1 | 15 |
| K. Monetization and privacy | 2 | 4 | – | – | – | – | 1 | 7 |
| **All** | **52** | **61** | **4** | **0** | **0** | **0** | **19** | **136** |

136 entries were checked, 113 of them have complete code. Large features are split into several entries, so these numbers
describe this list and are not a percentage of a finished product.

**Not verified in this audit:** anything on a real phone or tablet, ads and consent, the camera with real paper, zoom and dragging with
fingers, drawing tools other than the pen, adding a language file through the screen, continuing a job after the app was killed,
TalkBack, printing on paper, and the release APK and AAB, which are unsigned and were never started.
