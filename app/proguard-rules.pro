# LiteMark Release ProGuard / R8 Rules

# Keep enum entries used by name serialization in TemplateRepository
-keepclassmembers enum com.litemark.app.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep model data classes cleanly
-keep class com.litemark.app.model.** { *; }

# Keep ExifInterface & DataStore internals
-keep class androidx.exifinterface.media.** { *; }
-dontwarn androidx.datastore.**

# Strip verbose & debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
