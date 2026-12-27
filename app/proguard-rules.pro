# Strip verbose/debug/info/warning logs in Release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}

# Keep JavaScript bridge for embedded offline Tasbih WebView
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class ir.familyrose.app.ui.TasbihJsBridge { *; }

# Keep remote API & all kotlinx.serialization models + generated serializers
-keepattributes *Annotation*, InnerClasses, Signature
-keep class ir.familyrose.app.data.remote.** { *; }
-keep class ir.familyrose.app.studio.model.** { *; }
-keep class ir.familyrose.app.launcher.model.** { *; }
-keep class ir.familyrose.app.util.ReligiousDueItem { *; }
-keep class ir.familyrose.app.ui.SavedAmbientPlaylist { *; }

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class ir.familyrose.app.**$$serializer { *; }
-keepclassmembers class ir.familyrose.app.** {
    *** Companion;
}
-keepclasseswithmembers class ir.familyrose.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Room database schema & entities
-keep class ir.familyrose.app.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Keep Glance widget ActionCallbacks & receivers
-keep class * extends androidx.glance.appwidget.action.ActionCallback { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class ir.familyrose.app.studio.engine.FamilyRoseWallpaperService { *; }

# Keep enum helpers
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Suppress harmless optional OkHttp/Conscrypt/BouncyCastle warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
