# ProGuard / R8 Rules for «سَدْف» (Sadaf) Release Builds

# Preserve source file & line numbers for readable Play Console crash traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep classes & members annotated with @androidx.annotation.Keep (Firestore models)
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Keep Firestore serialization attributes & models in com.example.service
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations
-keep class com.example.service.** { *; }

# Firebase Firestore & Auth reflection safety
-keepclassmembers class * {
    @com.google.firebase.firestore.* <fields>;
    @com.google.firebase.firestore.* <methods>;
}

# Jetpack Credential Manager & Google Identity Services
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Google Play Billing Library
-keep class com.android.billingclient.** { *; }

# Keep BroadcastReceivers, Services, Activities, and AppWidgets declared in AndroidManifest.xml
-keep class com.example.widget.SadafPrayerWidgetProvider { *; }
-keep class com.example.service.PrayerReminderReceiver { *; }
-keep class com.example.service.PrayerAlarmReceiver { *; }
-keep class com.example.service.AthanStopReceiver { *; }
-keep class com.example.service.QuranMediaNotificationService { *; }
-keep class com.example.service.AthanPlaybackService { *; }
-keep class com.example.ui.AthanAlertActivity { *; }

# Firebase AI Logic, App Check (reCAPTCHA), Ktor, and Kotlinx Serialization
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-keep class kotlinx.serialization.** { *; }
-keep class io.ktor.** { *; }

# Suppress harmless optional platform warnings from OkHttp / Coroutines / Ktor
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn io.ktor.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**
