# JIM-VR v3.0 R8 / ProGuard Rules (based on proven Loomis-VR rules)

# ---- Shizuku ShellService ----
-keep class com.jimvr.xr.ShellService { <init>(android.content.Context); *; }
-keep class com.jimvr.xr.IShellService { *; }
-keep class com.jimvr.xr.IShellService$Stub { *; }
-keep class com.jimvr.xr.IShellService$Stub$Proxy { *; }
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-keep class dev.rikka.** { *; }

# ---- MediaPipe Hand Landmarker ----
-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**

# ---- Flogger (used by MediaPipe) ----
-keep class com.google.common.flogger.** { *; }
-dontwarn com.google.common.flogger.**

# ---- Protobuf Lite (used by MediaPipe) ----
-keep class com.google.protobuf.** { *; }
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }
-dontwarn com.google.protobuf.**

# ---- ARCore (optional 6DoF room tracking) ----
-keep class com.google.ar.core.** { *; }
-dontwarn com.google.ar.**

# ---- WebView & JS Safety ----
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

-renamesourcefileattribute SourceFile
