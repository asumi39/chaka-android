-keep class mobile.** { *; }
-keep class go.** { *; }
-keep class xyz.asumi.chaka.protocol.** { *; }
-keepattributes *Annotation*
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
