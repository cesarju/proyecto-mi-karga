// Build script raiz de MiKarga.
// Los plugins se declaran aqui y se aplican en cada modulo.
//
// Los plugins de Google Services y Crashlytics se ponen en el classpath pero NO
// se aplican de forma global: el flavor full los aplica solo si existe
// app/google-services.json. Sin ese archivo Firebase se inicializa manualmente
// desde BuildConfig, de modo que el repositorio no necesita secretos.
buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath(libs.google.services.plugin)
        classpath(libs.firebase.crashlytics.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
}
