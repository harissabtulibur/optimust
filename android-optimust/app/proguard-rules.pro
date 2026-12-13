# Optimust ProGuard / R8 Rules
-keep class com.harissabtulibur.optimust.shizuku.** { *; }
-keep interface com.harissabtulibur.optimust.shizuku.** { *; }
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-keep class org.lsposed.hiddenapibypass.** { *; }
-dontwarn android.app.IActivityManager
-dontwarn android.app.IActivityManager$Stub
-dontwarn android.os.ServiceManager
-dontwarn android.os.SystemProperties
