# Architecture

Native Android, Kotlin, Jetpack Compose and Material 3. Minimum Android 8.0 (API 26), target API 36.

## Modules

```
app                  Screens, view models, database, settings, job queue, ads          (Android, Hilt)
core/engine          PDF, image and OCR work                                           (Android library)
core/domain          Layout mathematics, page ranges, naming, job descriptions         (plain Kotlin, no Android)
core/ocr-tesseract   Vendored Tesseract library
```

`app` knows the engine only through the interface `DocumentProcessor` in `core/domain`. Domain code has no Android
dependency, so imposition, scaling and page-range rules are tested in milliseconds.

## How a tool runs

```
Screen → ViewModel → JobSpec (serializable) → JobQueue → Room → JobWorker (WorkManager)
                                                                     ↓
                            files/library ← atomic move ← EngineProcessor
```

* A `JobSpec` describes the complete job, so the queue survives leaving the screen and the end of the process.
* Jobs run one after another, which keeps memory use predictable.
* Results are written to a temporary file, checked by reopening, and only then moved. Sources are never written to.
* Progress is counted from finished pages. Cancelling removes partial output.
* OCR stores every finished page, so a continued job does not start over.
* Passwords stay in memory. After the process ends, a job that needs one asks again.
* Results made from protected documents are encrypted again before they reach the library. Several sources: the password of the first
  protected one, and only what all of them allow. If that is impossible, the job fails and no open copy is left.
* A job that runs longer than 5 seconds becomes foreground work with a notification, which Android doesn't stop after 10 minutes.
  A stop after a long run without a saved intermediate state counts as an attempt, so nothing repeats without end.
* Projects keep protected documents in their protected form and ask for the password after a restart.

## Annotations

`AnnotationOps.kt` translates between the editor's elements and standard PDF annotations: Highlight, Underline, StrikeOut, Ink, Square,
Circle, Line, FreeText and Text. Each gets its own drawn appearance, so other viewers show it the same way.

* Opening a file reads the annotations that an element can describe completely. The editor shows a temporary copy without them below
  the editable elements. Others (filled shapes, replies, dashed lines, texts of other apps) stay in the file untouched.
* Saving compares with a fresh reading of the source: unchanged annotations are not written again, changed ones keep their author and
  remark, and missing ones are deleted.
* Signatures and pictures are always drawn into the page. A switch does the same for everything else.

## Links

Pdfium finds links and written addresses on the visible pages. For links that aren't addresses, `LinkReader.kt` reads the exact place and
kind of action with PDFBox, once for each document. `SafeLinks` in `core/domain` decides which addresses may leave the app; everything
else becomes a `LinkTarget.Blocked` with its reason. Only `LinkDialog` starts another app.

## Forms

`FormOps.kt` reads AcroForm fields into plain `FormField` descriptions and writes values back. `FormRules` holds the rules both the screen
and the engine apply. PDFBox draws a value when the form's own font has the letters; otherwise Android's text system does, embedded as
vectors. The screen shows the file that the engine really writes, not a drawing of its own. Flattening uses the same `Flattener` as annotations.

## Printing

`PagesAdapter` in `Printing.kt` answers Android's print window. Each time the paper changes, the engine lays the pages out on sheets of that
size (`PrintPlanner`, `SheetOps.print`) as vectors. Everything about the printer stays in Android's window.

## Storage

| What | Where |
|---|---|
| Documents, projects, job history | Room (`DocumentEntity`, `ProjectEntity`, `JobEntity`) |
| Preferences | DataStore |
| Results | App-private `files/library`; copies to other places go through the system file picker |
| Optional OCR languages | App-private storage |

No storage permission is used. Permissions: camera (scanner only), notifications and foreground service (long jobs) and network (advertisements only). Android backup is off.

## Engines

| Task | Engine |
|---|---|
| Show pages, search, select and extract text | Pdfium |
| Pages, structure, encryption, metadata | PDFBox for Android |
| New text and drawings in any script | Android's text and graphics system, embedded as vectors |
| OCR | Tesseract 5 |

Reasons and measurements are in `PDF_ENGINE_EVALUATION.md`.

## OCR architecture

```
page or photo → render at 250 dpi → even out the light → Tesseract (English) → words with positions
                                                                       ↓                     ↓
                                                                  plain text      invisible text layer in the PDF
```

| Part | Decision |
|---|---|
| In the app | The engine and the small English model (`tessdata_fast`), nothing else |
| `ImagePipeline.evenOut` | Removes shadows before recognition. Photographed pages are close to unreadable without it |
| `TextLayer` | Uses Tesseract's 576-byte glyphless font with a Unicode map, so one file covers every script. Right-to-left words are stored in the order PDF readers expect |
| `OcrLanguages` | English plus optional packs. A pack is accepted only after the engine has loaded it |
| Pages that already contain text | Read directly. OCR is skipped |

**Optional languages.** Today a user can add a Tesseract `.traineddata` file (engine done and tested; the screen exists). Planned: a list of languages delivered by Google Play as on-demand asset packs. Google Play
hosts and updates them, so the app needs no server of its own. Nothing of this is in the app yet.

**Exchangeable engine.** Only `TesseractOcr` touches the library. Everything else uses `OcrPage` and `OcrWord`, so a second
engine could be added without touching screens, jobs or the text layer.

## International use

* Visible text is US English. It is still written inside the Kotlin code; moving it to string resources is required
  before the app can be translated, and is planned with the screens.
* Page sizes are data (`PaperSize`), custom sizes are entered in millimetres.
* File names keep every script and are shortened by bytes, never in the middle of a character.
* Page ranges accept the digits of all scripts.
