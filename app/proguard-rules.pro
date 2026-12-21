# Keep Firebase Firestore data models, constructors, and serialization annotations
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.example.data.model.** { *; }
-keepclassmembers class com.example.data.model.** { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName *;
    @com.google.firebase.firestore.DocumentId *;
    @com.google.firebase.firestore.ServerTimestamp *;
}
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * { *; }

# Keep Google Play Services Auth / Jetpack Credential Manager entry points
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class com.google.firebase.auth.** { *; }
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.remoteconfig.** { *; }

# Keep Google Mobile Ads (AdMob) SDK classes for release R8 builds
-keep class com.google.android.gms.ads.** { *; }
-keep public class com.google.android.gms.ads.internal.ClientApi { *; }

# Keep Jitsi Meet SDK, WebRTC, and React Native JNI / reflection bridge classes
-keep class org.jitsi.** { *; }
-keep class org.webrtc.** { *; }
-keep class com.facebook.react.** { *; }
-keep class com.facebook.hermes.** { *; }
-keep class com.facebook.jni.** { *; }
-keep class com.facebook.soloader.** { *; }
-keep class com.facebook.fresco.** { *; }
-keep class com.facebook.drawee.** { *; }
-keep class com.facebook.imagepipeline.** { *; }
-keep class com.facebook.yoga.** { *; }
-keep class com.facebook.proguard.annotations.** { *; }
-keep @com.facebook.proguard.annotations.DoNotStrip class * { *; }
-keepclassmembers class * {
    @com.facebook.proguard.annotations.DoNotStrip *;
    @com.facebook.react.bridge.ReactMethod *;
    @com.facebook.react.uimanager.annotations.ReactProp *;
    @com.facebook.react.uimanager.annotations.ReactPropGroup *;
}
-keep class com.oney.WebRTCModule.** { *; }
-keep class com.reactnativecommunity.** { *; }
-keep class com.swmansion.** { *; }
-keep class com.oblador.** { *; }
-keep class com.horcrux.** { *; }
-keep class com.BV.LinearGradient.** { *; }
-keep class com.zmxv.RNSound.** { *; }
-keep class com.rnimmersive.** { *; }
-keep class com.corbt.keepawake.** { *; }
-keep class com.learnium.RNDeviceInfo.** { *; }

-dontwarn org.jitsi.**
-dontwarn org.webrtc.**
-dontwarn com.facebook.**
-dontwarn com.oney.WebRTCModule.**
-dontwarn com.reactnativecommunity.**
-dontwarn com.swmansion.**
-dontwarn javax.annotation.**
-dontwarn java.lang.invoke.**
-dontwarn kotlin.reflect.**
-dontwarn okhttp3.**
-dontwarn okio.**

# Keep Google Play Billing Library classes for release R8 builds
-keep class com.android.billingclient.** { *; }
-dontwarn com.android.billingclient.**

