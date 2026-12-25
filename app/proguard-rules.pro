-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses
-keepattributes EnclosingMethod
-keepattributes Exceptions

# --- Firebase Crashlytics ---
-keep class com.google.firebase.crashlytics.** { *; }
-dontwarn com.google.firebase.crashlytics.**

# --- Kotlinx Serialization ---
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keepclasseswithmembers class * {
    companion object;
}
-keepclassmembers class **$$serializer {
    *;
}
-keepclasseswithmembers class * {
    @kotlinx.serialization.Serializable <init>(...);
}
-keepclassmembers class * {
    @kotlinx.serialization.Serializable companion object;
}

# --- Enums ---
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public java.lang.String name();
    *;
}

# --- Architecture Components & Koin ViewModels ---
-keep class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
-keep class com.johnan.template.presentation.**ViewModel {
    public <init>(...);
    *;
}
-keep class com.johnan.template.di.** { *; }

# --- Room Database, Entities, DAOs ---
-dontwarn androidx.room.paging.**
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
    *;
}
-keep class **.*_Impl {
    public <init>();
    public <init>(...);
    *;
}
-keep class com.johnan.template.data.local.** { *; }
-keep class com.johnan.template.data.preferences.** { *; }
-keep class com.johnan.template.data.repository.** { *; }
-keep class com.johnan.template.domain.model.** { *; }
-keep class com.johnan.template.domain.repository.** { *; }
-keep class com.johnan.template.core.** { *; }

# --- Coroutines & Service rules ---
-keepclassmembers class com.johnan.template.** extends kotlin.coroutines.jvm.internal.BaseContinuationImpl { *; }
-keep class com.johnan.template.service.** { *; }
