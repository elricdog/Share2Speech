# Regles R8/ProGuard del mòdul :app
# ---------------------------------------------------------------
# AGP 8 + R8 ja conserven automàticament tot el que es declara al
# AndroidManifest.xml (activitats, serveis, recepcions), per tant no
# cal cap regla específica per a MainActivity.

# Conservem els números de línia als stacktraces de producció per poder
# depurar fallades del motor TextToSpeech reportades pels usuaris.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# El callback d'inicialització de TextToSpeech s'implementa com a lambda/
# object intern; R8 el manté perquè la crida ve del framework (JNI/binding).
-keep class android.speech.tts.** { *; }
-if class com.share2speech.tts.TextToSpeechManager
-keepclassmembers class com.share2speech.tts.TextToSpeechManager {
    public *;
}
