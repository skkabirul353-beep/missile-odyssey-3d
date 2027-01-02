# Changelog

## Unreleased

### Phase 2: links, printing and forms (2 January 2027)

* Links in the viewer work. Links to pages jump there, with a way back. Websites, email addresses and phone numbers show where they lead
  and ask first. Addresses that are only written on the page work too. Links that would start scripts, programs or other files are
  refused, with the reason.
* New tool “Print PDF”, also in the viewer and in the menu of a file. Android's own print window offers printers, copies, pages, paper,
  orientation, color and a preview. Pages are laid out on the paper chosen there and stay sharp, fitted or in true size.
* New tool “Fill Form”: text fields, check boxes, radio buttons, dropdowns and lists. Tap a field on the page or in the list; the page
  shows the real result. The form stays fillable, or its answers become a permanent part of the page.
* Answers in other alphabets are drawn with the fonts of the device when the form's own font lacks the letters.
* XFA forms are recognized and explained. They can't be filled in.
* Fields that come without a picture of their value also appear in pages-per-sheet and booklet output.
* After a jump the page counter names the chosen page, also when it is a short last page. Before, it could name the one above.

### Phase 1: existing features completed (2 January 2027)

* **Fixed: a copy of a password-protected PDF lost its password without a word.** Every new PDF now keeps the password and the
  restrictions, also through unfinished projects. Pictures and text files can't be protected; the app says so before saving.
* Long jobs finish after the app was left, with a notification that can stop them. Before, Android ended them after about 10 minutes
  and they started over.
* Highlights, lines, shapes, text and notes are saved as real PDF annotations. Open the file again and change them, also most of those
  made in other apps. A switch makes them a fixed part of the page. Pictures and signatures are always fixed.
* Grayscale includes these annotations.
* Search finds words across a line break and marks the right place on pages with empty characters.
* Results carry the name of the tool that was used, such as “Rotate Pages” instead of “Organize Pages”.
* Fixed: “Edit details” in Document Properties did nothing.
* Fixed: adding a text recognition language from a file failed every time and could close the app.
* Bouncy Castle, the encryption library, updated from 1.72 to 1.87.
* Privacy policy: notifications, foreground service and protected projects added.
* New tests for the functions that only had code until now.

### Color themes and lighter glass (2 January 2027)

* Nine color themes, each light and dark: Classic Blue, Aurora Violet, Ocean Blue, Sunset Rose, Emerald Dream, Arctic Ice,
  Cosmic Indigo, Graphite Luxe and Custom.
* Theme Studio in the settings: live preview, Apply, and own colors, gradient and glass transparency.
* Light and dark are chosen separately from the color theme.
* Glass is clearer and lighter, with finer edges and softer shadows, over richer gradients.
* Chosen options are tinted glass instead of solid blue.
* Dialogs and sheets blur the page behind them where the phone offers it.
* A new theme fades in. The app no longer starts in a wrong theme for a moment.
* New tests: contrast of every theme and of 150 custom mixes, Theme Studio, main screens in all 18 looks.

### Glass design (2 January 2027)

* New look: translucent surfaces with lit edges over a soft backdrop, in light and dark.
* Navigation floats; on Android 12 and newer it frosts the list below it.
* Home: larger greeting, one big “Open PDF” with the most used actions beside it, and the last document on tablets.
* Viewer and annotation editor: floating bars and panels.
* Tool icons stand on vivid tiles in the colour of their group.
* Merge offers recent documents; one tap adds them.
* New setting “Reduce transparency”. Battery saver and simple devices get a lighter version by themselves.
* Sliding marks in tabs and navigation, and a success animation.
* Fixed: the page counter covered the lower edge of one-page previews.
* New tests: contrast of all glass surfaces, the new setting, recent documents in merge.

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
