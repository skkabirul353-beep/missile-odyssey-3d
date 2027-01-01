# Project audit

Date: 1 January 2027. Revised the same day for the international product direction.

## What existed

The repository contained one file, `index.html`: the public privacy-policy page of another product (the game
*Missile Odyssey 3D*), served through GitHub Pages. There was no Android project, source code, Gradle build, test,
manifest or asset for PDF Master.

| Item | Finding |
|---|---|
| Folder structure, source code, screens | None |
| Gradle, dependencies, manifest, permissions | None |
| PDF engine, ad integration | None |
| Broken functionality, duplicated code | None to repair |
| Security | The page contains no secrets |
| `index.html` | Live page that another product depends on. **Left untouched** |

## Product direction

PDF Master is an international PDF utility for users worldwide, especially in the USA, UK, Canada, Australia and Europe.

| Topic | Requirement |
|---|---|
| Interface language | English with US spelling |
| Page sizes | A3, A4, A5, Letter, Legal and custom sizes from 20 to 2000 mm |
| Text recognition (OCR) | English is the primary language and the only one inside the app. Others are optional packs |
| Text in PDFs | Unicode in every script, for viewing, searching, copying, annotating and stamping |
| Accessibility | TalkBack labels, 48 dp touch targets, text scaling, contrast and right-to-left layout are release criteria |

Requirements for one particular regional language were removed on 1 January 2027. See `CHANGELOG.md`.

Priorities: editing and organizing; merge and split; compression; images to PDF; PDF to images; pages per sheet and
booklets; annotations; scanning; English OCR and text extraction; passwords; compatibility with documents from anywhere.

## Consequences

* PDF Master is built from scratch in `pdf-master/`, so nothing of the existing page can break.
* The repository is public and named after another product. Moving `pdf-master/` to its own repository is recommended
  before release. No secrets are stored here, so this is about clarity, not about a leak.

## Largest risks

1. **Licensing.** The best-known PDF toolkits (iText, MuPDF) are AGPL and unsuitable for a free closed-source app.
   See `PDF_ENGINE_EVALUATION.md`.
2. **OCR quality outside clean documents.** English office pages are read almost without errors. Crumpled, tiny or
   decorative print, such as shop receipts, is not. See `KNOWN_LIMITATIONS.md`.
3. **Unicode text.** Many scripts need real text shaping, which pure PDF writers do not offer. New text is therefore
   drawn by Android's own text system.
4. **Large documents.** Pages render lazily, jobs run one at a time and memory use is bounded.
5. **Page-size rules.** Google Play requires 64-bit native libraries aligned to 16 KB pages. All bundled ones were
   checked and comply.

## Roadmap

| Step | State |
|---|---|
| 1. Engine, layout logic and engine tests | Done, see `IMPLEMENTATION_STATUS.md` |
| 2. International direction, English OCR research, documents | Done with this revision |
| 3. Finish the app screens | Done; the app builds and runs |
| 4. Interface, integration and accessibility tests | Interface tests done on an emulator; accessibility and real phones open |
| 5. Release build, signing, remaining documents | Release build and documents done; signing needs the owner's key |
