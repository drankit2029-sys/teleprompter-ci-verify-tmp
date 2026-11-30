# Google Mobile Ads and UMP ship consumer ProGuard rules; these keeps are a
# safety net for reflective SDK entry points.
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.ump.** { *; }
-dontwarn com.google.android.gms.ads.**
-dontwarn com.google.android.ump.**

# Room's consumer rule (-keep class * extends androidx.room.RoomDatabase) keeps
# WorkDatabase_Impl's name but NOT the no-arg constructor that Room instantiates
# reflectively via getDeclaredConstructor().newInstance(). R8 full mode strips
# it, which makes any WorkDatabase creation fail with
# "Failed to create an instance of androidx.work.impl.WorkDatabase".
# WorkManager is only transitive and its auto-init is removed in the manifest;
# this minimal keep rule prevents the same crash if it is ever initialized.
-keepclassmembers class androidx.work.impl.WorkDatabase_Impl {
    public <init>();
}
