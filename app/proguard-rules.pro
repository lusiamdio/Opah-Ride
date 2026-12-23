# Keep Firebase Firestore @Keep models & serialization intact under R8
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep <methods>;
    @androidx.annotation.Keep <fields>;
}
-keepclassmembers class com.example.data.** { *; }

# Google Maps SDK / Play Services
-keep class com.google.android.gms.maps.** { *; }
-keep class com.google.maps.android.** { *; }

# Firebase AI Logic / App Check
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }

# Credential Manager & Google Identity
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Strip verbose debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
