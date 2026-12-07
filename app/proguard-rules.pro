# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.alcazar.stream.data.model.** { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.alcazar.stream.** {
    *** Companion;
    *** serializer(...);
}
-keepclasseswithmembers class com.alcazar.stream.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp / Okio platform warnings
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
