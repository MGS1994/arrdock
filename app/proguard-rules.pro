# Keep kotlinx.serialization DTOs and serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class io.github.arrdock.data.**$$serializer { *; }
-keepclassmembers class io.github.arrdock.data.** {
    *** Companion;
}
-keepclasseswithmembers class io.github.arrdock.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class io.github.arrdock.core.update.**$$serializer { *; }

# Compile-only Error Prone annotations referenced by Tink (via security-crypto)
-dontwarn com.google.errorprone.annotations.**
