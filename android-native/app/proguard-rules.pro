# Preserve Kotlinx Serialization classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class ir.aamoza.wordgame.domain.model.** {
    *;
}
-keepclassmembers class ir.aamoza.wordgame.data.local.** {
    *;
}

# Preserve Room generated DAOs/Database
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**
