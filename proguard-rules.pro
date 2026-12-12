# Tesseract4Android uses JNI; keep its classes and native method bindings.
-keep class com.googlecode.tesseract.android.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}

# ML Kit ships its own consumer rules; these only silence optional-class warnings.
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# Keep line numbers for readable crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
