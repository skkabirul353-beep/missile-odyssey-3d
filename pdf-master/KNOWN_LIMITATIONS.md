# Known limitations

Date: 1 January 2027.

## State of the app

* **The app cannot be built or used yet.** The engine works and is tested. The screens are written but do not compile, and
  nobody has used or tested them.
* There is no APK or AAB, no signing and no store material.
* Tests ran on one Android 14 emulator without Google Play services. No physical phone was used.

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
* Digital signatures become invalid when a document is changed, as with every editor.
* Interactive form fields become plain page content in pages-per-sheet and booklet output.
* Compression shrinks pictures only. Documents without large pictures hardly get smaller, and the app says so.
* Numbering all pages of a very long document is slow: 1000 pages took 211 seconds on the software emulator.

## International use

* The interface exists in English only, and its text is not in string resources yet.
* Custom page sizes are entered in millimetres. Inches are not offered yet, which matters for the US and Canada.
* Accessibility has been designed in but not tested with TalkBack or large text.
