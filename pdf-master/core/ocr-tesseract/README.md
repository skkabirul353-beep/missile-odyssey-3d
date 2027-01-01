# Tesseract for Android (vendored)

`tesseract4android-4.9.0.aar` is the on-device text recognition engine.

| | |
|---|---|
| Project | https://github.com/adaptech-cz/Tesseract4Android |
| Version | tag 4.9.0, commit 15c534717b1cb58261b58d4e4c1200c7f81f668c |
| Licences | Apache-2.0 (Tesseract, Tesseract4Android), BSD-2-Clause (Leptonica), libpng and libjpeg licences |
| SHA-256 | bf845c12c219444be009d317fdd10adfdcf267516ec56fd5c08d265a0c8ea8e1 |
| Built with | NDK 27.2.12479018, CMake 3.22.1, `assembleStandardRelease` |

Upstream only publishes through JitPack, so the library was built from the official source. Changes to the build files:
only the ABIs arm64-v8a, armeabi-v7a and x86_64 are built, and the JitPack repository line was removed. The source code is
unmodified. Native libraries are aligned to 16 KB pages.

The English model in `core/engine/src/main/assets/tessdata` comes from https://github.com/tesseract-ocr/tessdata_fast
(Apache-2.0). `core/engine/src/main/assets/glyphless.ttf` is `tessdata/pdf.ttf` from https://github.com/tesseract-ocr/tesseract
(Apache-2.0). No other language is bundled. See `PDF_ENGINE_EVALUATION.md` for the reasons.
