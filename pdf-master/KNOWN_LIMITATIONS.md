# Known limitations

Date: 2 January 2027.

## State of the app

* The app was never used on a real phone. All device tests ran on Android 14 emulators without Google Play services.
* The camera was only tried with the emulator's simulated scene, never with paper.
* Dragging pages, drawing a signature and the annotation tools are operated by tests with a simulated finger, never by hand. The result of
  pinch zoom isn't measured. Ads and the consent form have never been seen.
* Editable annotations were checked with PDFBox and PDFium, not by hand in other PDF apps.
* The release files are unsigned. There is no store material.

## Design

* Colours, blur and smoothness were never judged on a real display. Frame rates are not known.
* Blur behind dialogs and sheets depends on the phone. Live blur below the navigation needs Android 12.
* The icon on the home screen of the phone stays blue in every theme.

## Text recognition

* English is the only built-in language. Other languages need an optional pack.
* Shop receipts, tiny, faint, creased or decorative print are read with many errors: about one word in four was wrong or
  missing in the receipt test. Amounts must be checked by hand.
* Handwriting is not supported.
* Tables are read as lines of text, without their columns.
* A page that lies sideways or upside down is not turned automatically.
* Emoji in the invisible text cannot be copied in every PDF reader, and simple tools may return Arabic and Hebrew words
  reversed.
* On-demand language packs through Google Play are planned, not built.

## PDF

* Encrypted documents need their password. Unknown passwords are never guessed.
* Editing means adding on top and rearranging pages. Existing sentences in a PDF cannot be rewritten.
* Annotations can be opened and changed again when they were made here, and most of those from other apps. Filled or dashed shapes,
  comments with replies and text boxes of other apps are shown but can't be changed. They are never removed.
* Editable text boxes are annotations: the search of the app doesn't find their text. Turning off “Can be changed later” makes them
  searchable page text.
* A copy of a protected document gets the same password. Where only the password to open was entered and the owner password is unknown,
  the copy gets a random owner password, so nobody can lift its restrictions later. The original isn't affected.
* A protected document in an unfinished project needs its password again after the app was closed.
* Digital signatures become invalid when a document is changed, as with every editor.
* Interactive form fields become plain page content in pages-per-sheet and booklet output.
* Forms: scripts that calculate or check values don't run, so sums and dates must be checked by hand. Password, file and signature fields
  can't be filled in. In the pages of a mixed form with an XFA part, that part is removed from the copy.
* XFA forms can't be shown or filled in. The app says so.
* Answers that the form's font can't write are drawn with an Android font, so they look slightly different. Another program draws them
  again with its own font when the field is changed there.
* Filling in a form makes an existing digital signature invalid in the copy. The app says so before.
* Printing was tried with Android's print window, never with a printer. Which choices it offers depends on the printer and its print app.
* Links: in files over 40 MB a link leads to the top of the page. Addresses written on a page work only on pages with real text, not scans.
* Compression shrinks pictures only. Documents without large pictures hardly get smaller, and the app says so.
* Cropping hides the cut parts; they stay inside the file. The app says so on the crop screen.
* Grayscale puts a neutral layer over the page. The file does not get smaller, and form fields and the comments that can't be edited keep their colors.
* Repair rebuilds the index of a file from what is still there. Pages whose data is gone stay lost.
* Numbering all pages of a very long document is slow: 1000 pages took 211 to 321 seconds on the software emulator.

## International use

* The interface exists in English only, and its text is not in string resources yet.
* The unit for custom sizes follows the region of the phone until another one is chosen in the settings.
* Accessibility has not been tested with TalkBack. Names, the size of touch targets and text at 150 % are checked by tests on
  the development machine.
