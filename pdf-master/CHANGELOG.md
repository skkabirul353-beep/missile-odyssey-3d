# Changelog

## Unreleased

### App builds and runs (1 January 2027)

* The app compiles; debug APK, release APK and release bundle are built.
* Fixed: crash when scrolling the Tools screen.
* Fixed: an empty folder stayed behind after deleting or canceling picture exports.
* Added: privacy policy and license texts inside the app.
* Added: US Letter and inches by region.
* Fixed: the scanner was slow on slow devices.
* Fixed: the scanner waited forever when the camera stopped answering. It now shows a message after 30 seconds and restarts it.
* Added: 23 tests that operate the real screens.
* The package claims English only, instead of the languages of its libraries.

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
* App screens for all tools.
