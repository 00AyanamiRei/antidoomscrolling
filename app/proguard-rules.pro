# ProGuard / R8 rules for Antidoomscrolling

# Keep Room database, DAOs, and entities
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.antidoomscrolling.**$$serializer { *; }
-keepclassmembers class app.antidoomscrolling.** {
    *** Companion;
}
-keepclasseswithmembers class app.antidoomscrolling.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve line numbers for crash debugging without revealing secrets
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
