# ProGuard rules for minimal APK size
-dontwarn android.graphics.pdf.**
-dontwarn com.tom_roush.pdfbox.**
-keep class com.tom_roush.pdfbox.** { *; }
-keepclassmembers class * {
    native <methods>;
}
