// Fitxer del projecte arrel: només declara els plugins (sense aplicar-los).
// Les versions concretes estan a gradle/libs.versions.toml (version catalog).
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
}
