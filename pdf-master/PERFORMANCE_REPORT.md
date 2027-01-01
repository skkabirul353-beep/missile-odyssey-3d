# Performance report

Date: 1 January 2027.

**These times come from a phone emulated in software, without hardware acceleration. They are not those of a real phone.** They show
that large documents work within the memory limit, and how the operations compare. Phone measurements are still missing.

## Document with 1000 pages (engine only)

| Operation | First run | Second run |
|---|---|---|
| Open | 1.2 s | 1.3 s |
| Render page 900 at 1080 pixels | 0.8 s | 1.7 s |
| Reverse all pages | 53 s | 66 s |
| 16 pages per sheet | 82 s | 104 s |
| Split into files of 10 pages | 98 s | 126 s |
| Number all pages | 211 s | 259 s |

The second run shared the computer with another emulator, so it was slower.

Largest memory use: 54 MB Java heap and 18 MB native heap.

## How memory is kept low

* The viewer and the page grids render only visible pages, in the size needed.
* Pictures are decoded in reduced size for previews and one at a time for export.
* One job runs at a time.

## Size

| Package | Size |
|---|---|
| Debug APK, three processor types, not shrunk | 75 MB |
| Release APK, three processor types, shrunk | 46 MB |
| Release bundle (AAB) | 33 MB |

From the bundle, Google Play sends each phone only the code for its own processor, so downloads are smaller than these files.

## Open

* Measurements on a low-end and a current phone
* Scrolling smoothness, start time and battery use
* Faster page numbering for very long documents
