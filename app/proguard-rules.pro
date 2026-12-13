# ShiftXO R8 / ProGuard rules (v1.0.0)
# Keep R8 full optimization enabled while preserving enum names and local data models
# persisted via Jetpack DataStore Preferences.

# Preserve enum constant names used for DataStore serialization and lookup (entries / .name)
-keepclassmembers enum com.sv.shiftxo.domain.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-keepclassmembers enum com.sv.shiftxo.presentation.state.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-keepclassmembers enum com.sv.shiftxo.data.local.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve data models in data.local and domain.model for clean stack traces and DataStore state
-keep class com.sv.shiftxo.data.local.PlayerStats { *; }
-keep class com.sv.shiftxo.data.local.UserPreferences { *; }
-keep class com.sv.shiftxo.domain.model.** { *; }

# Preserve Firebase Realtime Database models and enum names for reflection-based CustomClassMapper
-keep class com.sv.shiftxo.data.remote.** { *; }
-keepclassmembers enum com.sv.shiftxo.data.remote.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
