# Aggressive R8 Obfuscation & Repackaging
-optimizationpasses 5
-allowaccessmodification
-repackageclasses 'a'
-mergeinterfacesaggressively
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod

# Strip all Android Log calls from Release APK
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
}

# Keep Android entry points & FileProvider
-keep public class * extends android.app.Application
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends androidx.core.content.FileProvider

# OkHttp / Media3 / Kotlin Coroutines safety
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn kotlin.jvm.functions.**
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
