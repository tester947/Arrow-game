# Arrow Escape release rules (R8 full mode).

# Level catalogue + backup JSON use kotlinx.serialization. The library ships its own
# consumer rules; keep our serializable models and their generated serializers explicitly
# so a release build can never fail to load levels.
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault,InnerClasses,Signature
-keep,includedescriptorclasses class com.arrowescape.engine.**$$serializer { *; }
-keepclassmembers class com.arrowescape.engine.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.arrowescape.game.data.**$$serializer { *; }
-keepclassmembers class com.arrowescape.game.data.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.arrowescape.engine.Direction { *; }
-keep class com.arrowescape.engine.Difficulty { *; }

# WorkManager instantiates workers reflectively.
-keep class com.arrowescape.game.notifications.DailyReminderWorker { <init>(...); }

# Strip verbose logging from release builds.
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
