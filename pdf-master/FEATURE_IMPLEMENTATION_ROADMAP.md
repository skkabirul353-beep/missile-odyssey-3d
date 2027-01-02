# PDF Master: feature implementation roadmap

Date: 2 January 2027. Status: **Phases 1 and 2 built and tested on emulators; Phase 3 waits for approval.**
The tables in section 1 describe the app before Phase 1. What changed since is in [CHANGELOG.md](CHANGELOG.md), the current state of every
feature in [FEATURE_MATRIX.md](FEATURE_MATRIX.md).

Evidence for the current state is in [PDF_MASTER_COMPLETE_FEATURE_AUDIT.md](PDF_MASTER_COMPLETE_FEATURE_AUDIT.md). This plan compares the
app with the “Complete feature expansion and professional upgrade” request and keeps its eight phases.

States used here:

- **Done**: works, and a test on an emulator proves it. Will not be built again.
- **Check**: code is complete, but some or all of it was never operated by a test. Needs tests, not a rebuild.
- **Partly**: something is really missing.
- **New**: does not exist yet.

## 1. Requested upgrades compared with the app

### Existing features to complete (request section 3)

| Area | State | Already there | Work left |
|---|---|---|---|
| A Scanner | Check | Camera, edge detection, perspective, crop, rotation, enhancement, several pages, PDF | Real paper and a real camera. Automatic shutter is missing, but wasn't requested |
| B Annotation | Partly | Pen, text, highlight, underline, strikethrough, eraser, pictures, notes, shapes, undo, redo. Reopening works in the app's own project | Exported drawings are fixed content. To reopen them from the PDF, they must be saved as real PDF annotations |
| C Page management | Check | All seven points | Tests for dragging, duplicate, extract and insert from another PDF |
| D Signature | Check | Draw, save, reuse, place, resize, export into the page | Tests |
| E Properties | Check | All points. Creation and change dates are shown, but not editable, on purpose | A test that compares the shown values |
| F Watermark | Done | Text, opacity, rotation, position, size, pages, preview | Test for the picture watermark |
| G OCR | Partly | English, offline, searchable PDF, text. Language files can be imported | Language packs on demand, sideways pages |
| H Custom page layout | Partly | Own paper size, margins, orientation, scaling, preview, mm or inch | Tests. It arranges pages on sheets; a simple “change page size” for existing pages would be an addition |
| I Viewer | Partly | Search, pages, zoom, thumbnails, bookmarks, copy, full screen | Links (Phase 2), two small search errors |
| J File manager | Check | All eight points | Tests for favorites, sorting and filters |
| K Themes | Check | Eight themes, own themes, light and dark, saving, tablet layouts | Look at it on a real phone and tablet |

### New features (request sections 4 to 6)

| Feature | State | Can it be built with the current libraries? | Honest limit |
|---|---|---|---|
| Fill forms | New | Yes, PDFBox has text fields, checkboxes, radio buttons and lists | Scripts inside forms don't run. Some forms lack fonts for other alphabets |
| XFA forms | New | **No.** No suitable free engine is known | The app will recognize them and say so |
| Print | New | Yes, Android's print service | Printer, copies, color, paper and range are in Android's own print window. Choices depend on the printer |
| Links | New | Yes, PDFium reads them | Shows the address and asks before leaving the app. Unsafe kinds of address are blocked |
| Certificate signature | New | Yes, PDFBox and Bouncy Castle | See below |
| Check signatures | New | Yes, for document integrity and certificate details | Whether the signer is *trusted* needs a list of trusted authorities and often the internet. The app will say “unchanged, signer not verified” |
| Remove blank pages | New | Yes | A suggestion only, the user confirms. Faint scans can be misjudged |
| Extract images | New | Yes | JPEG in original form, others as PNG. A few rare formats (JPEG 2000) may not work |
| Extract attachments | New | Yes | A warning is shown for program files. Nothing is opened automatically |
| Compare PDFs | New | Yes, own work on top of the existing text and page reading | Text and picture comparison. Scans are compared by picture unless OCR is run |
| Word, Excel, PowerPoint to PDF | New | Only in simple form, with an own converter | Text, headings, lists, tables and pictures. Complex layouts, charts and effects will differ |
| PDF to Word, Excel, PowerPoint | New | Only in simple form, with an own converter | A PDF stores positions, not paragraphs or tables. The result is editable text, not a copy of the look |
| Table extraction | New | Simple tables, offline | Tables without lines are guesswork |
| Search in all documents | New | Yes, offline with Room | Scans need OCR first |
| Summary and questions | New | Not with the current parts | See below |
| Redaction | New | Yes, but difficult | Affected pages may have to become pictures so that nothing hidden remains. Not in the eight requested phases, placed in Phase 4 |

**Office libraries.** Apache POI and docx4j are free and allowed in closed apps, but both are made for desktop Java: they bring many
further libraries and use parts of Java that Android doesn't have. Neither draws a PDF page by itself. Word, Excel and PowerPoint files are
packed XML, which Android can read and write itself. Recommendation: a small own converter with clearly stated limits. Professional
converters are paid or work online. Before Phase 6 starts, a short trial with real files decides whether the quality is good enough.

**Certificate signatures.** The certificate password is used once and never saved. The certificate file is read when signing and not
copied into the app. The drawn signature stays a separate tool and is never called a digital signature. Signing must add to the file
without rewriting it, which is a new way of saving for this app.

**Summary and questions.** A good language model is either very large, available only on some newer phones, or online. Phase 7 therefore
builds the offline search and table functions and only prepares an exchangeable interface for the rest. Nothing is shown in the app until
it works. Online AI would need explicit consent, costs money per use and changes the privacy policy, so it is a separate decision.

## 2. Errors to correct first

Found in the audit by reading the code. They are part of Phase 1 because new features would build on them.

1. **High:** a copy made from a password-protected PDF has no password any more, and the app doesn't say so.
2. Long jobs, other than OCR, are stopped by Android after about 10 minutes, start again and may never finish.
3. The result screen shows “Organize Pages” or “Annotate” instead of the name of the tool that was used.
4. A search doesn't find words across a line break, and in rare files the mark is in the wrong place.

## 3. Phases

Size: S small, M medium, L large. Every phase ends with a build, all tests, updated documents and a new APK.

| Phase | Content | Size |
|---|---|---|
| **1 Complete existing features** | 1a: the four errors above and the Bouncy Castle update. 1b: tests for everything marked “Check”, corrections where they fail. 1c: annotations saved as real PDF annotations that can be opened again | L |
| **2 Forms, print, links** | In the order links, print, forms. Built; see [CHANGELOG.md](CHANGELOG.md) | L |
| **3 Certificate signatures** | Saving without rewriting, signing, checking, certificate details | L |
| **4 Clean and extract** | Blank pages, images, attachments, redaction | M to L |
| **5 Compare** | Text, pictures, page order, report as PDF | M |
| **6 Office** | Trial first, then Word, Excel, PowerPoint in both directions, one at a time | L, uncertain quality |
| **7 Smart functions** | Search in all documents, tables, interface for later AI | M |
| **8 Quality and release** | Speed, memory, TalkBack, other Android versions, ads, privacy texts, signed AAB | L |

OCR language packs belong to Phase 1 by the request, but packs through Google Play only work once the app is uploaded there. They move to
Phase 8. Until then a language file can be imported. This plan first said that it already worked, which was wrong: the button failed
every time. It was corrected in Phase 1.

### Real phone

The request says that features are only complete after a test on a real Android device. This environment has only emulators. New features
will therefore be reported as “tested on an emulator” until the owner has tried them with a short checklist. That applies to the scanner,
touch, printing and ads in particular.

## 4. Risks

| Risk | Level | Meaning | Plan |
|---|---|---|---|
| Password lost in edited copies | High | Private files can be shared unprotected | First item of Phase 1 |
| No test on a real phone | High | Camera, touch and speed can fail | Checklist for the owner after each phase |
| PDFBox for Android has had no release since January 2023 | Medium | Errors must be solved here. Forms and signatures depend on it | Keep it behind the app's own layer, test output with PDFium too |
| Bouncy Castle 1.72 is old, 1.87 is current | Medium | It protects passwords and will sign documents | Update in Phase 1, repeat all encryption tests |
| MuPDF and iText | License | AGPL or paid, not possible in a closed app | Not used |
| Office conversion | Technical | Users expect perfect copies | Trial first, state limits in the app |
| Form, signature and attachment files from strangers | Security | Damaged or malicious files | Size limits, no scripts, nothing opened automatically |
| Long work in the background | Store rules | Needs new permissions and a declaration in Google Play | Visible notification, ask only when needed |
| AdMob collects device data | Privacy | Must be declared | Phase 8 |
| Name “PDF Master” not checked | Legal | Others may already use it | Owner checks the store and trademark registers |
| Source code is public and has no license | Business | Anyone can read the unfinished app | Owner decides about a private repository |
| App size | Product | 46 MB release APK now, every addition counts | No new large library without asking |

## 5. Needed from the owner

- Approval of Phase 3.
- A try on a real phone.
- Before release: AdMob IDs and consent form, a public address for the privacy policy, a support contact, a signing key, confirmation of the
  app ID `com.pdfmaster.docs`.
