# ==========================================================
# MiKarga - Reglas de ProGuard/R8
# ==========================================================

# Mantener modelos serializados con kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keepclassmembers class **$$serializer {
    *** descriptor;
}

# Retrofit
-keepattributes Signature, Exceptions
-keep,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**

# Room
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# Hilt / Dagger
-keep class dagger.hilt.** { *; }
-dontwarn dagger.hilt.**

# Compose (R8 no debe quitar composables invocados por reflexion desde el runtime)
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

# WorkManager (workers creados por-reflexion desde Hilt)
-keep class * extends androidx.work.ListenableWorker { *; }
-keep class * implements androidx.work.WorkerFactory { *; }

# Firebase Analytics / Crashlytics / Messaging
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**

# Google Maps Compose
-keep class com.google.maps.android.compose.** { *; }
-dontwarn com.google.maps.android.compose.**

# kotlinx.coroutines / serialization
-dontwarn kotlinx.coroutines.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
