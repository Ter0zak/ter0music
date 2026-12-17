# Kotlinx Serialization
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class app.winters.octo.**$$serializer { *; }
-keepclassmembers class app.winters.octo.** {
    *** Companion;
}
-keepclasseswithmembers class app.winters.octo.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}

# Room entities, DAOs & databases
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keepclassmembers class * {
    @androidx.room.TypeConverter <methods>;
}

# Hilt / Dagger
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keepclassmembers class * {
    @javax.inject.Inject <init>(...);
    @dagger.assisted.AssistedInject <init>(...);
}

# OkHttp / Retrofit
-dontwarn okhttp3.**
-dontwarn okio.**
-keepattributes Signature,Exceptions

# Media3 / ExoPlayer & Android Auto
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
-keep class app.winters.octo.playback.OctoPlaybackService { *; }
-keep class app.winters.octo.playback.CarLibrary { *; }
-keep class app.winters.octo.playback.CarItems { *; }

# Keep source/line numbers for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
