# Weather App ProGuard Rules
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable

# Retrofit
-keepattributes RuntimeVisibleAnnotations
-keep class retrofit2.** { *; }
-dontwarn retrofit2.**
-keepattributes EnclosingMethod

# Gson
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
-keepclassmembers class * {
    @com.google.gson.annotations.* <fields>;
}

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keepclassmembers,allowobfuscation class * {
    @androidx.room.* <init>(...);
}
-dontwarn androidx.room.**

# WorkManager
-keep class androidx.work.impl.** { *; }
-keep class androidx.work.** { *; }

# DataStore
-keep class androidx.datastore.** { *; }

# Weather domain models
-keep class ru.rufp.weather.domain.model.** { *; }
-keep class ru.rufp.weather.domain.util.** { *; }
-dontwarn ru.rufp.weather.domain.**

# Gson models deserialized via reflection (DataStore cache, update check)
-keep class ru.rufp.weather.data.repository.CachedForecast { *; }
-keep class ru.rufp.weather.data.update.UpdateInfo { *; }
-keep class ru.rufp.weather.data.update.GitHubRelease { *; }
-keep class ru.rufp.weather.data.update.GitHubAsset { *; }
