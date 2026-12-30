# BATVIO Release R8 / ProGuard Rules

# Preserve readable stack traces for offline crash diagnostics without exposing local source filenames.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,AnnotationDefault

# AndroidX @Keep annotations
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Firebase Firestore & Auth reflection models
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.Exclude <fields>;
}
-keep class com.example.membership.MembershipUser { *; }
-keep class com.example.membership.MembershipPlan { *; }
-keep class com.example.membership.PaymentSettings { *; }
-keep class com.example.membership.PaymentRequest { *; }
-keep class com.example.membership.MembershipHistoryEntry { *; }
-keep class com.example.membership.AdminLogEntry { *; }
-keep class com.example.membership.MembershipStatus { *; }
-keep class com.example.membership.PaymentMethod { *; }
-keep class com.example.membership.PaymentRequestStatus { *; }
-keep class com.example.membership.SubscriptionRecord { *; }
-keep class com.example.membership.SubscriptionSource { *; }
-keep class com.example.membership.PaymentProviderType { *; }
-keep class com.example.membership.UsageEventEntry { *; }
-keep class com.example.membership.AccountActivityEntry { *; }
-keep class com.example.membership.AppNotificationEntry { *; }
-keep class com.example.membership.AdminRoleEntry { *; }
-keep class com.example.membership.AdminAuditLogEntry { *; }
-keep class com.example.membership.AppSettingsConfig { *; }

# Keep Credential Manager & Google Identity providers
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Keep Room database & entities (backup/serialization safety)
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep class com.example.data.db.** { *; }
-keep class com.example.business.db.** { *; }

# Keep WorkManager Workers
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep OkHttp / Conscrypt optional warnings clean
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# Keep BATVIO AI Assistant, Diagnostics, Firebase AI Logic, and App Check under R8 minification
-keep class com.example.assistant.** { *; }
-keep class com.example.diagnostics.** { *; }
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-dontwarn com.google.firebase.appcheck.debug.**

