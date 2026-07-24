# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile
# ==========================================
# 📦 GSON (модели данных)
# ==========================================
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.gad57.anihub.data.remote.parser.** { *; }
-keep class com.gad57.anihub.data.local.entity.** { *; }
-keep class com.google.gson.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# ==========================================
# 🗄️ ROOM
# ==========================================
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# ==========================================
# 🔥 FIREBASE
# ==========================================
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.firebase.**

# ==========================================
# 🌐 OKHTTP
# ==========================================
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }

# ==========================================
# 🖼️ COIL
# ==========================================
-dontwarn coil.**
-keep class coil.** { *; }

# ==========================================
# 🎬 MEDIA3 / EXOPLAYER
# ==========================================
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# ==========================================
# 🔐 CREDENTIAL MANAGER
# ==========================================
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# ==========================================
# 📊 COMPOSE
# ==========================================
-dontwarn androidx.compose.**

# ==========================================
# 🏗️ KOTLIN COROUTINES
# ==========================================
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}