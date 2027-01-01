# PDF and OCR engine evaluation

Date: 1 January 2027.

## PDF engines

| Engine | Licence | Good at | Decision |
|---|---|---|---|
| **Pdfium** (`pdfiumandroid` 2.0.3) | Apache-2.0, BSD-3-Clause | Fast and faithful page display, text positions, search | **Used** for viewing and text |
| **PDFBox for Android** 2.0.27.0 | Apache-2.0 | Page structure, merging, encryption, metadata, bookmarks | **Used** for changing documents |
| Android `PdfRenderer` | Platform | Display only; text access only on recent versions | Not needed beside Pdfium |
| Android `PdfDocument` and Skia | Platform | Drawing text of every script as vectors | **Used** for new text and drawings |
| iText | AGPL or paid | Complete toolkit | Rejected: licence conflicts with a free closed-source app |
| MuPDF | AGPL or paid | Fast, complete | Rejected for the same reason |

Pdfium adds about 2.6 MB to an arm64 download. Its 64-bit libraries are aligned to 16 KB pages.

### PDFBox 3 does not run on Android

Checked on 1 January 2027 with the official `pdfbox-3.0.3.jar`. Of its 757 classes, 153 refer to `java.awt` or `javax.imageio`,
which Android does not have. Core classes such as `PDPageContentStream`, `PDRectangle` and `Matrix` are among them. The newest
Android port on Maven Central is `com.tom-roush:pdfbox-android` 2.0.27.0 from January 2023. It is based on PDFBox 2.

PDF Master therefore uses the Android port for writing and PDFium for display. Both pass their tests on Android 14. The port is no
longer updated often, which is a risk: all calls to it stay inside `core/engine`, so it can be replaced later.

## OCR engines for English

### Result

**Tesseract 5 with the small English model, plus a light correction before recognition, is the recommended engine.** It was
at least as accurate as ML Kit on office pages, works completely offline, sends nothing, has the smallest download, and is
the only candidate with a large set of free language packs. Its weakness is shop receipts: ML Kit reads them somewhat better
and PaddleOCR clearly better, PaddleOCR at a much higher price in size, memory and time.

### Comparison

| | Tesseract 5, fast English | Google ML Kit 16.0.1, bundled | PaddleOCR PP-OCRv6 small on ONNX Runtime |
|---|---|---|---|
| Clean pages, 300 dpi | 0.995 | 0.988 | 0.997 |
| Clean pages, 150 dpi | 0.992 | 0.980 | 0.989 |
| Photo with shadow, blur, noise | 0.994 with the correction, 0.18 without | 0.979 | 0.983 |
| Noisy black-and-white fax | 0.957 | 0.907 | 0.992 |
| Real shop receipts | 0.740 | 0.795 | 0.885 |
| Pages measured per row | 16, receipts 60 | 2, receipts 8 | 3, receipts 40 |
| Time per page on the same computer | 0.3 to 0.8 s | not available there | 2.6 to 5.5 s |
| Peak memory on that computer | 170 to 350 MB | not available there | 800 MB |
| Download size, arm64 | 3.2 MB engine + 2.0 MB model = **5.2 MB** | 4.4 MB engine + 1.1 MB model = **5.5 MB** | 13.7 MB engine + about 31 MB models = **about 45 MB** |
| Works offline | Yes | Yes, with the bundled model | Yes |
| Android | API 21 and newer, no Google services | Brings Google Play services libraries into the app | API 24 and newer |
| Licence | Apache-2.0, BSD-2-Clause (Leptonica) | Proprietary Google terms | Apache-2.0, MIT (ONNX Runtime) |
| Sends data | Nothing | Usage and performance metrics with an installation identifier. Not the documents | Nothing |
| More languages | More than 100 free models, 1 to 6 MB each for those checked | 5 scripts, about 4 MB each per the vendor | Separate models |

Accuracy is an F1 score over words: 1.000 means that every word is right and nothing is missing. Word order is ignored.

ML Kit and Tesseract were also compared on exactly the same pages, because the samples above differ in size:

| Same pages | Number | Tesseract with the correction | ML Kit |
|---|---|---|---|
| Clean 300 dpi | 2 | 0.991 | 0.988 |
| Clean 150 dpi | 2 | 0.994 | 0.980 |
| Photo | 2 | 0.996 | 0.979 |
| Fax | 2 | 0.947 | 0.907 |
| Receipts | 8 | 0.724 | 0.795 |

Two office pages per kind show a tendency, not a proof. On the Android emulator, which has no hardware acceleration, both
needed 9 to 40 seconds per page and at most 170 MB of memory. Tesseract used one processor core and ML Kit more than two.
These times say nothing about real phones.

### English models of Tesseract

| Model | Size | Clean 300 dpi | Fax | Receipts | Time per clean page |
|---|---|---|---|---|---|
| **fast** | 4.1 MB | 0.995 | 0.954 | 0.721 | 1.1 s |
| standard | 23.5 MB | 0.997 | 0.973 | 0.710 | 1.5 s |
| best | 15.4 MB | 0.997 | 0.975 | 0.710 | 2.9 s |

Eight pages per column, three models running at the same time, so the times are comparable only with each other. The larger
models bring two to three more correct words in a thousand on clean pages, and do not help on receipts. They are not worth
four to six times the size.

### Correction before recognition

Tesseract chooses one brightness limit for the whole page. A shadow across a photo then hides most of the text.
`ImagePipeline.evenOut` divides every pixel by the brightness of the paper around it.

| | Without | With |
|---|---|---|
| Photographed pages | 0.181 | **0.994** |
| Clean 300 dpi | 0.995 | 0.995 |
| Receipts | 0.743 | 0.740 |

### Resolution

| Print size | 150 dpi | 200 dpi | **250 dpi** | 300 dpi | 400 dpi |
|---|---|---|---|---|---|
| 6 pt | 0.950 | 0.991 | **0.994** | 0.995 | 0.995 |
| 8 pt | 0.992 | 0.994 | **0.997** | 0.996 | 0.997 |
| 11 pt | 0.996 | 0.995 | **0.995** | 0.997 | 0.996 |

250 dpi reads small print as well as 300 dpi and is 9 to 16 % faster.

### Recommended setup

1. **In the app:** Tesseract 5, the fast English model, the correction above, 250 dpi.
2. **Optional languages:** the free `tessdata_fast` models as Google Play on-demand asset packs, plus the import of a model
   file, which already works in the engine. The app needs no own server. Hindi is one of these packs, not a special case.
3. **Invisible text of searchable PDFs:** one glyphless font of 576 bytes for all scripts. Latin, Greek, Cyrillic, Arabic,
   Hebrew, Devanagari and Japanese were read back correctly by Pdfium, pypdf and Poppler. Emoji failed in Poppler.
4. **Not now:** ML Kit, because its metrics have to be declared in the Data safety form and it ties recognition to proprietary
   terms. PaddleOCR, because it would add about 45 MB.
5. **Worth a later look:** PaddleOCR as an optional "receipts" pack, if receipts turn out to matter to users.

### How it was measured

* 64 generated Letter pages in six free fonts, 9 to 12 pt, one and two columns, with amounts, dates, addresses and symbols.
  Photos and faxes were simulated, so real photos can give lower results.
* 60 real scanned receipts from the public ICDAR-2019 SROIE set. The scans are not part of this repository.
* `tools/ocr_benchmark.py` repeats the Tesseract and PaddleOCR part.
* No physical phone was available. Speed on phones is **not measured**.

Sources: [Tesseract models](https://github.com/tesseract-ocr/tessdata_fast),
[ML Kit terms](https://developers.google.com/ml-kit/terms),
[ML Kit data disclosure](https://developers.google.com/ml-kit/android-data-disclosure),
[ML Kit sizes](https://developers.google.com/ml-kit/vision/text-recognition/v2/android),
[RapidOCR](https://github.com/RapidAI/RapidOCR), [ONNX Runtime](https://github.com/microsoft/onnxruntime).
