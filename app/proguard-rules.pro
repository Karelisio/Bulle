# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.karelisio.bulle.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# Release : journaux de debug retirés par R8 (Log.d / Log.v n'ont aucun effet de bord).
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
