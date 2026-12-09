# Keep Room, Firebase AI, Services, and local reflection-safe types for R8 shrinking
-keep class com.example.data.local.** { *; }
-keep class com.example.service.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
