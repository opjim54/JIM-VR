# JIM-VR R8 / ProGuard Rules

-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class com.jimvr.core.** { *; }
-keep class com.jimvr.xr.apps.IJvShellService** { *; }
-keep class com.jimvr.xr.apps.ShizukuVirtualDisplayService { *; }

# Shizuku API
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.server.** { *; }

# MediaPipe & ARCore
-keep class com.google.mediapipe.** { *; }
-keep class com.google.ar.core.** { *; }
-dontwarn com.google.ar.core.**
-dontwarn com.google.mediapipe.**
-dontwarn org.slf4j.**
-dontwarn java.lang.invoke.MethodHandle
