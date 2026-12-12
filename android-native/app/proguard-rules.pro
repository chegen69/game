# ============================================================================
# Aamoza release R8 configuration
# Goals: strong obfuscation/shrinking with zero runtime breakage for
# Room, Kotlinx Serialization, Jetpack Compose, coroutines, and the Tapsell
# Plus ad SDK. Sensitive debug output is removed from release bytecode.
# ============================================================================

# ---------------------------------------------------------------- attributes
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
# Do NOT keep SourceFile/LineNumberTable: no readable file names or line info
# remain in the release build (harder de-compilation, no internal paths).

# ------------------------------------------------------------ app entry points
-keep class ir.aamoza.wordgame.MainActivity { *; }
-keep class ir.aamoza.wordgame.AamozaApplication { *; }
# BuildConfig fields are read reflectively by tooling; keep the class intact.
-keep class ir.aamoza.wordgame.BuildConfig { *; }

# ------------------------------------------------------ Kotlinx Serialization
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class **$$serializer {
    *** INSTANCE;
}
-keepclasseswithmembers class * {
    @kotlinx.serialization.Serializable <methods>;
}
# Serializable data models of the game (levels/lexicon parsing & player state)
-keepclassmembers class ir.aamoza.wordgame.domain.model.** { *; }
-keepclassmembers class ir.aamoza.wordgame.data.local.** { *; }
-dontwarn kotlinx.serialization.**

# ------------------------------------------------------------------------ Room
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class * { @androidx.room.* <methods>; }
# Generated Room implementations must survive renaming consistently.
-keep class ir.aamoza.wordgame.data.local.**_Impl { *; }
-keep class ir.aamoza.wordgame.data.local.**_Impl$* { *; }
-dontwarn androidx.room.paging.**

# ------------------------------------------------- Jetpack Compose (Kotlin 2.0)
# Compose needs generated $composer/$changed slots and metadata to work.
-keepclassmembers class kotlin.Metadata { *; }
-dontwarn androidx.compose.**
-keepclassmembers class androidx.compose.runtime.** { volatile <fields>; }

# ------------------------------------------------------------------ Coroutines
-dontwarn kotlinx.coroutines.**
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }

# ----------------------------------------------------------- DataStore / prefs
-dontwarn androidx.datastore.**

# ------------------------------------------------------------- Tapsell Plus SDK
# Keep the ad SDK intact: callbacks are dispatched from SDK code and its
# obfuscation would break reward delivery. IDs stay untouched.
-keep class ir.tapsell.** { *; }
-keep interface ir.tapsell.** { *; }
-dontwarn ir.tapsell.**
-dontwarn ir.tapsell.plus.**
-dontwarn com.google.android.gms.**

# ---------------------------------------------------------------- Play services
-dontwarn com.google.android.gms.ads.**

# ------------------------------------------------------------- security hardening
# Strip ALL android.util.Log calls from release bytecode: no tags, no ad network
# error text, no internal state ever reaches Logcat.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
    public static *** println(...);
}

# Remove Kotlin-internal debug traces / println from release.
-assumenosideeffects class kotlin.io.ConsoleKt {
    public static java.lang.String readLine(...);
    public static void print(...);
    public static void println(...);
}
-dontwarn java.lang.invoke.StringConcatFactory

# Allow R8 to widen access and inline aggressively for better obfuscation.
-allowaccessmodification
-repackageclasses ""

# Keep enum valueOf/values used by kotlinx.serialization & navigation switching.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
