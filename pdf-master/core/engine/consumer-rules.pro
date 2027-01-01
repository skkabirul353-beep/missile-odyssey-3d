# PDFBox creates security handlers, filters and annotation types reflectively.
-keep class com.tom_roush.pdfbox.pdmodel.encryption.** { *; }
-keep class com.tom_roush.pdfbox.filter.** { *; }
-dontwarn com.gemalto.jp2.**
# Tesseract and Pdfium call back into Java from native code.
-keep class com.googlecode.tesseract.android.** { *; }
-keep class com.googlecode.leptonica.android.** { *; }
-keep class io.legere.pdfiumandroid.** { *; }
