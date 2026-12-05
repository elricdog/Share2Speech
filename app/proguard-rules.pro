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

# Vosk carrega libvosk.so amb JNA i accedeix per reflexió a les classes JNI del
# reconeixement de veu. Sense aquestes regles, R8 les podria esborrar o renomear.
-keep class org.vosk.** { *; }
-keep class com.sun.jna.** { *; }
-keep class com.sun.jna.platform.** { *; }

# JNA referencia classes de Java AWT (integració d'escriptori) que no existeixen a
# Android. No s'usen mai: només cal silenciar l'avís de R8.
-dontwarn java.awt.Component
-dontwarn java.awt.GraphicsEnvironment
-dontwarn java.awt.HeadlessException
-dontwarn java.awt.Window
