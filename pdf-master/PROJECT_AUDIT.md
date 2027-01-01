# Project audit

Date: 1 January 2027

## What existed

The repository contained one file, `index.html`: the public privacy-policy page of another product (the game
*Missile Odyssey 3D*), served through GitHub Pages. There was no Android project, source code, Gradle build, test,
manifest or asset for PDF Master.

| Item | Finding |
|---|---|
| Folder structure, source code, screens | None |
| Gradle, dependencies, manifest, permissions | None |
| PDF engine, ad integration | None |
| Broken functionality | None to repair |
| Duplicated code | None |
| Security | The page contains no secrets |
| `index.html` | Live page that another product depends on. **Left untouched** |

## Consequences

* PDF Master is built from scratch in `pdf-master/`, so nothing of the existing page can break.
* The repository is public and named after another product. Moving `pdf-master/` to its own repository is recommended
  before release. No secrets are stored here, so this is about clarity, not about a leak.

## Largest risks found while planning

1. **Licensing.** The best-known PDF toolkits (iText, MuPDF) are AGPL and unsuitable for a free closed-source app.
   See `PDF_ENGINE_EVALUATION.md`.
2. **Bengali text.** It needs real text shaping, which pure PDF writers do not offer, and Google's ML Kit does not
   recognise it. Both decided the engine choices.
3. **Large documents.** Everything renders lazily, jobs run one at a time and memory use is bounded.
4. **Page-size rules.** Google Play requires native libraries aligned to 16 KB pages. All bundled ones were checked.
