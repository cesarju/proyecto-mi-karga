import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
    jacoco
}

// ---------------------------------------------------------------------------
// Lectura de claves locales (local.properties NO se versiona).
// Si el archivo no existe o la clave esta vacia, se inyecta cadena vacia
// para que el proyecto compile sin secretos.
// ---------------------------------------------------------------------------
val localProperties =
    Properties().apply {
        val archivo = rootProject.file("local.properties")
        if (archivo.exists()) {
            archivo.inputStream().use { load(it) }
        }
    }

fun claveLocal(nombre: String): String = localProperties.getProperty(nombre, "").trim()

val supabaseUrl: String = claveLocal("SUPABASE_URL")
val supabaseAnonKey: String = claveLocal("SUPABASE_ANON_KEY")
val mapsApiKey: String = claveLocal("MAPS_API_KEY")
val firebaseApiKey: String = claveLocal("FIREBASE_API_KEY")
val firebaseProjectId: String = claveLocal("FIREBASE_PROJECT_ID")
val firebaseAppId: String = claveLocal("FIREBASE_APP_ID")
val firebaseSenderId: String = claveLocal("FIREBASE_SENDER_ID")

// El flavor full usa claves de staging en debug/staging y de produccion en release.
// Las claves genericas se mantienen como compatibilidad hacia atras.
fun claveEntorno(
    nombre: String,
    entorno: String,
): String = claveLocal("${nombre}_$entorno").ifBlank { claveLocal(nombre) }

val supabaseUrlStaging: String = claveEntorno("SUPABASE_URL", "STAGING")
val supabaseAnonKeyStaging: String = claveEntorno("SUPABASE_ANON_KEY", "STAGING")
val firebaseApiKeyStaging: String = claveEntorno("FIREBASE_API_KEY", "STAGING")
val supabaseUrlProduccion: String = claveEntorno("SUPABASE_URL", "PRODUCTION")
val supabaseAnonKeyProduccion: String = claveEntorno("SUPABASE_ANON_KEY", "PRODUCTION")
val firebaseApiKeyProduccion: String = claveEntorno("FIREBASE_API_KEY", "PRODUCTION")

android {
    namespace = "bo.umsa.mikarga"
    compileSdk = 36

    defaultConfig {
        applicationId = "bo.umsa.mikarga"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        // Claves inyectadas en BuildConfig (nunca hardcodeadas en el codigo).
        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supabaseAnonKey\"")
        buildConfigField("String", "MAPS_API_KEY", "\"$mapsApiKey\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"$firebaseApiKey\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"$firebaseProjectId\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"$firebaseAppId\"")
        buildConfigField("String", "FIREBASE_SENDER_ID", "\"$firebaseSenderId\"")
        buildConfigField("String", "ENVIRONMENT", "\"development\"")

        // Clave de Google Maps para el manifiesto (placeholder).
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
    }

    flavorDimensions += "entorno"
    productFlavors {
        create("demo") {
            dimension = "entorno"
            versionNameSuffix = "-demo"
        }
        create("full") {
            dimension = "entorno"
            applicationIdSuffix = ".full"
            versionNameSuffix = "-full"
            // Debug y staging del flavor full apuntan al entorno de staging.
            buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrlStaging\"")
            buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supabaseAnonKeyStaging\"")
            buildConfigField("String", "FIREBASE_API_KEY", "\"$firebaseApiKeyStaging\"")
        }
    }

    sourceSets {
        getByName("full") {
            // B1: auth y usuarios son reales; el resto del dominio conserva
            // las implementaciones simuladas del prototipo sin tocar demo.
            java.srcDirs("src/full/java", "src/demo/java/bo/umsa/mikarga/data/fake")
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ""
            buildConfigField("String", "ENVIRONMENT", "\"development\"")
        }
        create("staging") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".staging"
            versionNameSuffix = "-staging"
            buildConfigField("String", "ENVIRONMENT", "\"staging\"")
            matchingFallbacks += listOf("debug")
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            buildConfigField("String", "ENVIRONMENT", "\"production\"")
            // Las compilaciones release usan el entorno de produccion.
            buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrlProduccion\"")
            buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supabaseAnonKeyProduccion\"")
            buildConfigField("String", "FIREBASE_API_KEY", "\"$firebaseApiKeyProduccion\"")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = false
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/LICENSE.md"
            excludes += "/META-INF/LICENSE-notice.md"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// ---------------------------------------------------------------------------
// Hilt + Room con KSP
// ---------------------------------------------------------------------------
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// ---------------------------------------------------------------------------
// Calidad de codigo: ktlint y detekt
// ---------------------------------------------------------------------------
ktlint {
    android.set(true)
    version.set("1.7.1")
    filter {
        exclude("**/generated/**")
        exclude { elemento -> elemento.file.path.contains("${layout.buildDirectory.get()}/") }
    }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.files("detekt.yml"))
    parallel = true
    ignoreFailures = false
}

// ---------------------------------------------------------------------------
// Cobertura: JaCoCo (minimo 80 % en domain y data).
// La verificacion esta configurada pero no rompe el build todavia
// (ignoreFailures = true) porque el esqueleto aun no tiene cobertura real.
// ---------------------------------------------------------------------------
tasks.withType<Test>().configureEach {
    extensions.configure<JacocoTaskExtension> {
        isIncludeNoLocationClasses = true
        excludes = listOf("jdk.internal.*")
    }
}

fun clasesDeDominioYDatos(variante: String) =
    fileTree(layout.buildDirectory.dir("tmp/kotlin-classes/$variante")) {
        include("bo/umsa/mikarga/domain/**")
        include("bo/umsa/mikarga/data/**")
        exclude("**/R.class", "**/R\$*.class", "**/BuildConfig.*")
        exclude("**/*_Hilt*.class", "**/Hilt_*.class", "**/*_Factory.class", "**/*_MembersInjector.class")
        exclude("**/*_Impl*.class", "**/*\$*\$*.class")
    }

val directorioClasesDebug = clasesDeDominioYDatos("demoDebug")
val directorioClasesFull = clasesDeDominioYDatos("fullDebug")

tasks.register<JacocoReport>("jacocoDebugUnitTestReport") {
    group = "verification"
    description = "Genera el reporte de cobertura de las pruebas unitarias de debug."
    dependsOn("testDemoDebugUnitTest")
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
    classDirectories.setFrom(directorioClasesDebug)
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(file(layout.buildDirectory.file("jacoco/testDemoDebugUnitTest.exec")))
}

tasks.register<JacocoReport>("jacocoFullDebugUnitTestReport") {
    group = "verification"
    description = "Genera el reporte de cobertura de las pruebas unitarias del flavor full."
    dependsOn("testFullDebugUnitTest")
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
    classDirectories.setFrom(directorioClasesFull)
    sourceDirectories.setFrom(files("src/main/java", "src/full/java"))
    executionData.setFrom(file(layout.buildDirectory.file("jacoco/testFullDebugUnitTest.exec")))
}

tasks.register<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
    group = "verification"
    description = "Verifica la cobertura minima del 80 % en domain y data."
    dependsOn("testDemoDebugUnitTest")
    // Aun no existe cobertura funcional: la tarea solo se ejecuta si se pide
    // explicitamente con -PenableCoverageVerification, para no romper el build.
    onlyIf { project.hasProperty("enableCoverageVerification") }
    classDirectories.setFrom(directorioClasesDebug)
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(file(layout.buildDirectory.file("jacoco/testDemoDebugUnitTest.exec")))
    violationRules {
        rule {
            limit {
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}

dependencies {
    // AndroidX base
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.maps.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    // Room
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.androidx.security.crypto)

    // WorkManager
    implementation(libs.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // GPS y FCM reales solo en el flavor full (demo conserva el simulador local)
    add("fullImplementation", libs.play.services.location)
    add("fullImplementation", libs.firebase.messaging)

    // Red
    implementation(libs.retrofit)
    implementation(libs.retrofit.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // Utilidades
    implementation(libs.timber)

    // Pruebas
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
}
