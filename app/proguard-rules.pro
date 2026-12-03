-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <methods>;
}
-keep,includedescriptorclasses class com.ascend.workout.domain.ai.**$$serializer { *; }
-keepclassmembers class com.ascend.workout.domain.ai.** {
    *** Companion;
}
-keep,includedescriptorclasses class com.ascend.workout.domain.export.**$$serializer { *; }
-keepclassmembers class com.ascend.workout.domain.export.** {
    *** Companion;
}
# WorkManager 2.7.1 consumer rules keep InputMerger subclasses without constructors under R8 full mode
-keep class * extends androidx.work.InputMerger {
    public <init>();
}
