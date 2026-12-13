# Kept in both apps' release builds (R8), for the Reverb client.

# pusher-java-client logs through SLF4J when a binding exists. The apps ship
# none, so the class it probes for is missing on purpose.
-dontwarn org.slf4j.impl.StaticLoggerBinder

# It reads the socket's JSON into its own classes with Gson, by field name, so
# renaming their fields would break every live update.
-keep class com.pusher.client.** { *; }
