# Keep rules are added when the release build needs them.

# kotlinx.serialization: keep generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class com.askpico.pico.data.remote.** {
    <fields>;
}
-keepclasseswithmembers class com.askpico.pico.data.remote.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# ML Kit translate
-dontwarn com.google.mlkit.**
-keep class com.google.mlkit.** { *; }

# Play Billing
-keep class com.android.billingclient.** { *; }

# ZXing core (QR generation)
-keep class com.google.zxing.** { *; }
