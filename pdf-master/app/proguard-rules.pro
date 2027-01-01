-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
# Technical logs are not needed in releases and could one day contain something private.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
