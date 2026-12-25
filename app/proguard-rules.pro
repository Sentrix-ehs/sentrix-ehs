# Sentinel Safe ProGuard / R8 Keep Rules (Prepared in Phase 2)
# NOTE: Release minification (`isMinifyEnabled`) remains disabled in app/build.gradle.kts
# until release-mode verification is explicitly approved and tested.

# Preserve @Keep annotated Firestore, workspace, multi-company, and audit models
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Preserve Firestore POJO serialization/deserialization classes and annotations
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keep class com.example.data.model.** { *; }
-keep class com.example.data.workspace.** { *; }
-keep class com.example.data.incidents.** { *; }
-keep class com.example.data.dailyops.** { *; }
-keep class com.example.data.certificates.** { *; }
-keep class com.example.data.references.** { *; }
-keep class com.example.data.library.** { *; }
-keep class com.example.data.notifications.** { *; }
-keep class com.example.data.updates.** { *; }
-keep class com.example.data.security.** { *; }

# Preserve Firebase Firestore DocumentId / ServerTimestamp / IgnoreExtraProperties / PropertyName
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId *;
    @com.google.firebase.firestore.ServerTimestamp *;
    @com.google.firebase.firestore.PropertyName *;
    @com.google.firebase.firestore.Exclude *;
}

# Preserve Kotlin metadata for reflective serializers when R8 is later enabled
-keep class kotlin.Metadata { *; }

# Preserve source file & line numbers for crash diagnostics
-keepattributes SourceFile,LineNumberTable
