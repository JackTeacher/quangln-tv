# Keep QUANGLN TV serializable models & player classes for R8
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# kotlinx.serialization
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclasseswithmembers class <1>$serializer {
    static <1>$serializer INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.quangln.tv.core.data.** { *; }
-keep class com.quangln.tv.core.vod.** { *; }

# ViewModels (prevent R8 constructor/class stripping or obfuscation)
-keep class com.quangln.tv.ui.shared.QuanglnViewModel { *; }
-keep public class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
-keep public class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}

# Media3 ExoPlayer + Media3 Effect (PreviewingSingleInputVideoGraph.Factory loaded reflectively)
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# YouTube Player & WebView bridge
-keep class com.pierfrancescosoffritti.androidyoutubeplayer.** { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# OkHttp / Okio / ZXing
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class com.google.zxing.** { *; }

# ONNX Runtime & ML Kit (Zero-API-Key On-Device Vietsub AI)
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-keep class com.quangln.tv.core.vietsub.** { *; }
-keep class com.quangln.tv.core.player.LiveTvVietsubConfig** { *; }
-keep class com.quangln.tv.core.player.LiveAsrEngine** { *; }
-keep class com.quangln.tv.core.player.LiveVietsubMode** { *; }
-keep class com.quangln.tv.core.player.LiveSourceLanguage** { *; }
-keep class com.quangln.tv.core.network.CloudSyncStateConfig** { *; }

# Festive UI libraries (Lottie, Konfetti, Haze)
-dontwarn com.airbnb.lottie.**
-dontwarn nl.dionsegijn.konfetti.**
-dontwarn dev.chrisbanes.haze.**
