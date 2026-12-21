# Keep entry points that Android / libraries instantiate via reflection.
-keep class com.nabincleaner.app.worker.MaintenanceWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.nabincleaner.app.worker.BootReceiver { *; }

# WorkManager
-keep class * extends androidx.work.ListenableWorker { *; }
-dontwarn androidx.work.**

# Kotlin metadata used by reflection-based libraries
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
