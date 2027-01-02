# Screen status

State of 2 January 2027, design with colour themes.

| Column | Meaning |
|---|---|
| Opens in | Sizes in which `ScreensTest` opened the screen and checked names and touch sizes: small phone, text at 150 %, tablet, dark foldable |
| All looks | Opened in every theme, light and dark, by `everyTheme` |
| Seen | Pictures of the new design were looked at by eye |
| Operated | App test on the emulator that uses it, results in [UI_TEST_REPORT.md](UI_TEST_REPORT.md) |

Nothing was tried on a real device yet.

| Screen | Opens in | All looks | Seen | Operated |
|---|---|---|---|---|
| Home | all four | Yes | All 18 looks, tablet, large text | homeFindsToolsAndKeepsFavorites |
| Tools | all four | – | Phone | toolsForPagesOpen, otherToolsOpen |
| Files, with file actions | all four | Yes | Phone, four themes | managesFiles |
| Settings | all four | Yes | Phone, two themes | solidSurfacesAreRemembered |
| Theme Studio | all four | By selection | Phone, small, large text, tablet, landscape | everyThemeIsPreviewedAppliedAndRemembered, customThemeIsMixedAndRemembered |
| Viewer | all four | Yes | Phone, five themes | opensADocumentFromAnotherAppAndSearchesIt |
| Annotate, Sign | all four; Sign: small phone, tablet | Annotate | Phone, tablet | drawsOnAPage |
| Organize Pages and the single page tools | all four; single tools: small phone, tablet | – | Phone, two themes | organizesPages, singlePurposePageTools |
| Merge | small phone, large text, tablet | – | Phone, two themes | mergesPickedDocuments, mergeOffersRecentDocuments |
| Split, Compress, stamps | small phone, tablet; some also the others | Compress | Split, Compress, Watermark: phone | splitsCompressesAndStamps, compressesPictures |
| Pages per sheet, Booklet | small phone, tablet; pages per sheet: all four | – | Phone | putsSeveralPagesOnOneSheet |
| Images to PDF, Scan, ID cards | small phone, tablet | – | Phone | picturesBecomeAPdf, scansWithTheCamera, laysOutIdCards |
| Crop, Grayscale, Blank PDF | small phone, tablet | – | Crop, result of Grayscale: phone | cropsGraysAndCreatesBlankPages, cropsAPicture |
| OCR, Searchable PDF | small phone, tablet | – | Phone | readsEnglishFromAScan, makesAScanSearchable |
| Fill Form | small phone, tablet | – | Phone | fillsAForm, makesAnswersPermanent, explainsFormsItCannotFill |
| Print PDF, before Android's window | small phone, tablet | – | Phone | printsWithTheAndroidWindow, printingRespectsTheAuthor |
| Questions before a link opens | – | – | – | linksAskBeforeTheyLeaveTheApp, unsafeLinksAreRefused |
| Protect, Unlock | small phone, tablet | – | Phone | protectsAndUnlocks |
| Repair, Metadata, Properties, Batch | small phone, tablet | – | Repair, Batch: phone | repairsADamagedFile, editsDocumentProperties, batchWorksOnSeveralFiles |
| Result | all four | – | Phone, before and after view | savesAndSharesTheResult |
| Information, privacy, licenses | – | – | In the first glass design | informationScreensHaveContent |
