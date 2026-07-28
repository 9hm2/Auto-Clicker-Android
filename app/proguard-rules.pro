# kotlinx.serialization: keep generated serializers for our models
-keepclassmembers class hu.horvath.autoclicker.** {
    *** Companion;
}
-keepclasseswithmembers class hu.horvath.autoclicker.** {
    kotlinx.serialization.KSerializer serializer(...);
}
