# Project ProGuard / R8 rules for Gemini Lite
-keepattributes Signature, *Annotation*, SourceFile, LineNumberTable
-keep class androidx.room.** { *; }
-keep class com.example.data.local.** { *; }
-keep class com.google.firebase.ai.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
