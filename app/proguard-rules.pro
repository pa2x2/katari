-dontobfuscate

# Injekt reads the injected type from the generic superclass of its type tokens
-keepattributes Signature
-keep,allowshrinking class * extends uy.kohesive.injekt.api.FullTypeReference

# Voyager keys screens by class name, and a ViewModel created without an explicit key is stored under its class name.
# Merging two of these classes gives two screens or ViewModels the same key, so R8 may remove them but not merge them.
-keep,allowshrinking class * implements cafe.adriel.voyager.core.screen.Screen
-keep,allowshrinking class * extends androidx.lifecycle.ViewModel

# Keep common dependencies used in extensions
-keep,allowoptimization class androidx.core.content.ContextCompat { public protected *; }
-keep,allowoptimization class androidx.preference.** { public protected *; }
-keep,allowoptimization class kotlin.** { public protected *; }
-keep,allowoptimization class kotlinx.coroutines.** { public protected *; }
-keep,allowoptimization class kotlinx.serialization.** { public protected *; }
-keep,allowoptimization class kotlin.time.** { public protected *; }
-keep,allowoptimization class okhttp3.** { public protected *; }
-keep,allowoptimization class okio.** { public protected *; }
-keep,allowoptimization class org.jsoup.** { public protected *; }
-keep,allowoptimization class rx.** { public protected *; }
-keep,allowoptimization class app.cash.quickjs.** { public protected *; }
-keep,allowoptimization class uy.kohesive.injekt.** { public protected *; }
-keep,allowoptimization class com.squareup.zstd.** { public protected *; }
-keep,allowoptimization class tachiyomi.decoder.ImageDecoder { public protected *; }
-keep,allowoptimization class tachiyomi.decoder.ImageDecoder$Companion { public protected *; }

# Preserve the extension runtime ABI from extensions-lib. External extension APKs link
# against these exact classes and Kotlin synthetic default-arg bridges, so R8 must not
# rewrite signatures or method finality on this surface.
-keep class eu.kanade.tachiyomi.source.** { *; }
-keep class eu.kanade.tachiyomi.source.entry.** { *; }
-keep class app.katari.book.api.** { *; }
-keep class eu.kanade.tachiyomi.util.JsoupExtensionsKt { *; }
-keep class eu.kanade.tachiyomi.util.RxExtensionKt { *; }

# AndroidX Window reflectively checks optional platform extension and sidecar APIs.
-dontwarn androidx.window.extensions.**
-dontwarn androidx.window.sidecar.**

# Only kotlinx-datetime's TimeZone.toString() uses it, and Android has no such class: never print a TimeZone.
-dontwarn java.time.zone.ZoneRulesProvider

-keepclassmembers class * implements java.io.Serializable {
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

##---------------Begin: proguard configuration for RxJava 1.x  ----------
-dontwarn sun.misc.**

-keepclassmembers class rx.internal.util.unsafe.*ArrayQueue*Field* {
   long producerIndex;
   long consumerIndex;
}

-keepclassmembers class rx.internal.util.unsafe.BaseLinkedQueueProducerNodeRef {
    rx.internal.util.atomic.LinkedQueueNode producerNode;
}

-keepclassmembers class rx.internal.util.unsafe.BaseLinkedQueueConsumerNodeRef {
    rx.internal.util.atomic.LinkedQueueNode consumerNode;
}

-dontnote rx.internal.util.PlatformDependent
##---------------End: proguard configuration for RxJava 1.x  ----------

##---------------Begin: proguard configuration for okhttp  ----------
-keepclasseswithmembers class okhttp3.MultipartBody$Builder { *; }
##---------------End: proguard configuration for okhttp  ----------

##---------------Begin: proguard configuration for kotlinx.serialization  ----------
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.** # core serialization annotations

# kotlinx-serialization-json specific. Add this if you have java.lang.NoClassDefFoundError kotlinx.serialization.json.JsonObjectSerializer
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class eu.kanade.**$$serializer { *; }
-keepclassmembers class eu.kanade.** {
    *** Companion;
}
-keepclasseswithmembers class eu.kanade.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep class kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.** {
    <methods>;
}
##---------------End: proguard configuration for kotlinx.serialization  ----------

# XmlUtil
-keep public enum nl.adaptivity.xmlutil.EventType { *; }

# KotlinX Datetime
-keep,allowoptimization class kotlinx.datetime.** { public protected *; }

# Methods called by Shizuku only
-keepclassmembers class app.katari.android.shizuku.ShellInterface {
    public <init>();
    public void destroy();
}
