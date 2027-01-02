# Changelog

## Unreleased

### New design (1 January 2027)

* New logo, launcher icon and a family of own vector icons. The Material icon library is no longer part of the app.
* Home shows all 34 tools in six groups, with search by everyday words, favorites, recent files and quick actions.
* Bottom navigation with Home, Tools, Files and Settings; a side rail on tablets.
* Files: thumbnails, grid and list, details, and a confirmation before something moves to the trash.
* Viewer: pages use the whole screen, bars step aside while reading, fit to width, page or real size, and a page pane on tablets.
* Annotation editor: full-height page, six tools in reach and all fourteen one tap away; tool rail and settings side by side on tablets.
* Every tool has its own screen with a large preview and tabs for its settings.
* Result screen with a large preview, a before and after comparison, and next steps.
* New tools: crop, grayscale, repair, blank PDF, rotate, delete, extract, duplicate and reorder pages, add blank pages,
  add signature, document properties, custom page layout, OCR.
* New settings: default paper size and unit.
* Watermarks: choice of font, italic.
* Tablets: centered forms, larger page tiles, a sensible first zoom in the viewer.
* Large text and small phones: captions are no longer cut off.
* Fixed: when cropping a PDF page or a picture, the frame could stay behind the finger on a busy phone.
* Fixed: on scanned documents an explanation covered the signature pad.
* Fixed: the automatic paper size in the settings did not follow a changed region.
* New screen tests that run without a device, in four screen sizes.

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
