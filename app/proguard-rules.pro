# Keep DTOs used with kotlinx.serialization (reflection-free, but keeps generic signatures).
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepclassmembers class ai.arena.app.** {
    @kotlinx.serialization.SerialName <fields>;
}

# OkHttp / Retrofit
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}

# WorkManager workers are instantiated reflectively
-keep class ai.arena.app.data.scheduler.ScheduledTaskWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
