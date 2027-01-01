// Wraps the Tesseract4Android AAR built from the official 4.9.0 source tag. See README.md in this folder.
configurations.maybeCreate("default")
artifacts.add("default", file("tesseract4android-4.9.0.aar"))
