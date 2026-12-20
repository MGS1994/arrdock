# Keep kotlinx.serialization DTOs and serializers across data AND core packages
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class io.github.arrdock.**$$serializer { *; }
-keepclassmembers class io.github.arrdock.core.model.** {
    *** Companion;
}
-keepclassmembers class io.github.arrdock.core.security.** {
    *** Companion;
}
-keepclassmembers class io.github.arrdock.core.update.** {
    *** Companion;
}
-keepclassmembers class io.github.arrdock.data.** {
    *** Companion;
}
-keepclasseswithmembers class io.github.arrdock.core.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class io.github.arrdock.core.security.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class io.github.arrdock.core.update.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class io.github.arrdock.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Compile-only Error Prone annotations referenced by Tink (via security-crypto)
-dontwarn com.google.errorprone.annotations.**
