# Keep Retrofit/Gson models in release builds if minification is enabled later.
-keepattributes Signature, InnerClasses, EnclosingMethod
-keep class ru.chitatelsky.dnevnik.data.** { *; }
