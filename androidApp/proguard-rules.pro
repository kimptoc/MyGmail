# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

# Keep Google API client classes
-keep class com.google.api.** { *; }
-keepclassmembers class com.google.api.** { *; }

# Keep Gmail API classes
-keep class com.google.api.services.gmail.** { *; }

# Keep Google Play Services Auth
-keep class com.google.android.gms.** { *; }

# Kotlin serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Kotlin Metadata
-keep class kotlin.Metadata { *; }
