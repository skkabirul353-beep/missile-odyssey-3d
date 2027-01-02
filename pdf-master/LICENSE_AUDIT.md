# License audit

Date: 1 January 2027. This is a technical review, not legal advice.

## Result

Every library and asset inside the app allows free, commercial and closed-source distribution. There is no GPL, LGPL or AGPL
code and no paid SDK. All license texts ship with the app under Settings, Open-source licenses.

| Component | License | Duty |
|---|---|---|
| PDFium (through PdfiumAndroidKt 2.0.3) | BSD 3-Clause, Apache 2.0 | Keep notices |
| FreeType, ICU, Little CMS, OpenJPEG, libjpeg-turbo, libpng, zlib, AGG (inside PDFium) | Permissive | Keep notices |
| PDFBox for Android 2.0.27.0 | Apache 2.0 | Keep license and NOTICE |
| Bouncy Castle 1.87 | MIT style | Keep notice |
| Tesseract 5 (Tesseract4Android), English model `tessdata_fast` | Apache 2.0 | Keep license |
| Leptonica | BSD 2-Clause | Keep notice |
| AndroidX, Compose, CameraX, Room, WorkManager | Apache 2.0 | Keep license |
| Kotlin, Coroutines, Serialization | Apache 2.0 | Keep license |
| Dagger, Hilt, Guava, Okio, Reorderable | Apache 2.0 | Keep license |
| Manrope, Liberation Sans | SIL Open Font License 1.1 | Keep license; the fonts are not sold on their own |
| Google Mobile Ads SDK with its helper libraries (Play services, measurement, `com.google.android.play:hsdp`), UMP | Google's terms (proprietary) | Follow the AdMob policies |

The glyphless font for searchable PDFs is `pdf.ttf` of the Tesseract project (Apache 2.0, covered by its license text in the app). An
earlier version of this page called it original work, which was wrong. The app icon and the signature tools are original work.

Only for tests, not part of the app: Robolectric 4.18.1 (MIT), JUnit 4 (EPL 1.0), AndroidX Test (Apache 2.0). The screen tests on the
development machine draw pages with the command line tools of Poppler; nothing of it is in the project or the app.

## Rejected

| Component | Reason |
|---|---|
| MuPDF, iText | AGPL or paid license |
| PSPDFKit/Nutrient, Apryse, Foxit | Paid, closed SDKs |
| PDFBox 3 | License is fine, but it needs Java desktop classes that Android does not have |

## Trade names

"PDF" is a generic term. Whether the name "PDF Master" is free to use in the store was **not** checked; other apps may have
similar names. The owner should search Google Play and the trademark registers before publishing.

## When something changes

Update `app/src/main/assets/licenses/index.txt` and this table with every new dependency.
List the current ones with `./gradlew :app:dependencies --configuration releaseRuntimeClasspath`.
