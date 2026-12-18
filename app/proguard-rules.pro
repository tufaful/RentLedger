# Preserve readable line numbers for crash stack traces while hiding source filenames.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Kotlin metadata and serialization annotations used by Navigation Compose & BackupManager.
-keepattributes *Annotation*,InnerClasses,Signature,EnclosingMethod,RuntimeVisibleAnnotations

# Keep kotlinx.serialization generated serializers and Companion.serializer() accessors.
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.core.backup.BackupEnvelope { *; }
-keep,includedescriptorclasses class com.example.core.backup.BackupEnvelope$$serializer { *; }
-keep,includedescriptorclasses class com.example.core.backup.BackupManifest { *; }
-keep,includedescriptorclasses class com.example.core.backup.BackupManifest$$serializer { *; }
-keep,includedescriptorclasses class com.example.feature.navigation.** { *; }

# Keep WorkManager CoroutineWorker class & constructor.
-keep class com.example.core.notifications.ReminderWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep Room database implementations.
-keep class * extends androidx.room.RoomDatabase { *; }
