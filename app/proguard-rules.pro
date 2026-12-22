# Add project specific ProGuard rules here.
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# App Entities, DTOs, and Backup Models
-keep class com.example.data.local.entity.** { *; }
-keep class com.example.data.qris.** { *; }
-keep class com.example.data.sync.** { *; }
-keep class com.example.util.BackupPayload { *; }
-keep class com.example.util.BackupMetadata { *; }
-keep class com.example.util.AppSettingsBackup { *; }
-keep class com.example.util.RestoreResult { *; }
-keep class com.example.printer.EscPosHelper$ReceiptData { *; }
-keep class com.example.printer.EscPosHelper$SettlementReceiptData { *; }

# Room Database
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Retrofit / OkHttp / Moshi
-dontwarn retrofit2.**
-keepattributes Signature
-keepattributes Exceptions
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
    @com.squareup.moshi.Json <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**

# Coroutines
-dontwarn kotlinx.coroutines.**

# ZXing QR Code
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

