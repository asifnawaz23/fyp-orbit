# Firestore maps documents by reflection only if model classes are used with toObject().
# FYP Orbit builds models manually in UserFactory, so no keep rules are needed for them yet.
-keepattributes Signature,*Annotation*

# Strip verbose logging from release builds so no debugging details leak.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
