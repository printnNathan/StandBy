# Keep Android components declared in AndroidManifest.xml
-keep class com.standby.clock.MainActivity { *; }
-keep class com.standby.clock.StandByActivity { *; }
-keep class com.standby.clock.engine.StandByMonitorService { *; }
-keep class com.standby.clock.engine.StandByDreamService { *; }
-keep class com.standby.clock.engine.StandByNotificationListenerService { *; }
-keep class com.standby.clock.engine.StandByBootReceiver { *; }

# Keep enums serialized by name in Jetpack DataStore Preferences
-keepclassmembers enum com.standby.clock.data.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
