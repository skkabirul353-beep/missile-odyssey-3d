# Changelog

## Unreleased

### Changed: international product direction (1 January 2027)

* English is the primary OCR language and the only one inside the app. Other languages are optional packs.
* Removed the Bengali and Hindi models, three script-specific fonts, the matching search keywords, test documents and
  evaluation scripts.
* The invisible text of searchable PDFs uses one 576-byte font that covers every script.
* Pages are evened out before recognition, so photos with shadows can be read.
* Visible text uses US English spelling and international terms.
* General Unicode support stays. Tests now cover Latin with accents, Greek, Cyrillic, Arabic, Hebrew, Devanagari, Japanese and emoji.

### Fixed

* Importing a broken language file could delete a working pack with the same code.

### Added

* PDF engine, layout logic, OCR and their tests.
* App screens, written but not compiling yet and paused.
