# Add project specific ProGuard rules here.

# Ignore missing hidden framework APIs referenced by Dhizuku, Shizuku, and HiddenApiBypass
-dontwarn android.app.**
-dontwarn com.rosan.dhizuku.**
-dontwarn moe.shizuku.**
-dontwarn org.lsposed.hiddenapibypass.**
-dontwarn rikka.**

# Keep Frais JSON serialization models
-keepclassmembers class com.khaled.frais.app.FraisData$** { *; }
-keepclassmembers class com.khaled.frais.app.AppInfo$** { *; }

# Keep Shizuku & Dhizuku API interfaces
-keep class moe.shizuku.** { *; }
-keep class com.rosan.dhizuku.** { *; }
-keep class rikka.** { *; }

# Keep Native JNI methods
-keepclasseswithmembernames class * {
    native <methods>;
}
