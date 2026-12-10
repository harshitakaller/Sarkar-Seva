-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep,includedescriptorclasses class com.sarkarseva.app.domain.model.** { *; }
-keep,includedescriptorclasses class com.sarkarseva.app.data.remote.dto.** { *; }
