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

/**
 * Secreto de firma: primero variable de entorno, luego local.properties.
 * Nunca se guarda un valor por defecto para password/alias.
 */
fun secretoFirma(nombre: String): String = System.getenv(nombre)?.trim().takeUnless { it.isNullOrEmpty() } ?: claveLocal(nombre)

/**
 * Ruta del keystore. Acepta KEYSTORE_PATH y KEYSTORE_FILE (el primero no vacio
 * gana) para ser compatible con el workflow de release, y por ultimo
 * local.properties. Si no hay nada, se usa signing/mikarga-release.jks.
 */
fun rutaKeystore(): String =
    listOf(
        System.getenv("KEYSTORE_PATH").orEmpty(),
        System.getenv("KEYSTORE_FILE").orEmpty(),
        claveLocal("KEYSTORE_PATH"),
        claveLocal("KEYSTORE_FILE"),
    ).firstOrNull { it.isNotBlank() }?.trim() ?: "signing/mikarga-release.jks"

val archivoKeystore = rootProject.file(rutaKeystore())
val passwordKeystore = secretoFirma("KEYSTORE_PASSWORD")
val aliasClave = secretoFirma("KEY_ALIAS")
val passwordClave = secretoFirma("KEY_PASSWORD")
// Sin keystore o sin credenciales el build sigue funcionando y produce un APK sin firmar.
val hayFirma = archivoKeystore.exists() && passwordKeystore.isNotBlank() && aliasClave.isNotBlank() && passwordClave.isNotBlank()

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

// Solo se aplican los plugins de Google cuando el archivo de configuracion
// esta presente. En local (sin google-services.json) Firebase se inicia desde
// BuildConfig y el build no depende de secretos versionados.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

// Los SDK de Firebase solo se incluyen en el flavor full. El flavor demo usa el
// paquete sin sufijo, que no existe en google-services.json, asi que no lo procesa.
tasks.configureEach {
    if (name.startsWith("process") && name.contains("Demo") && name.endsWith("GoogleServices")) {
        enabled = false
    }
}

android {
    namespace = "bo.umsa.mikarga"
    compileSdk = 36

    if (hayFirma) {
        signingConfigs {
            create("release") {
                storeFile = archivoKeystore
                storePassword = passwordKeystore
                keyAlias = aliasClave
                keyPassword = passwordClave
            }
        }
    }

    defaultConfig {
        applicationId = "bo.umsa.mikarga"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        // Hilt necesita una Application de pruebas para las pruebas instrumentadas.
        testInstrumentationRunner = "bo.umsa.mikarga.MiKargaTestRunner"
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
        getByName("testFull") {
            // Las pruebas del dominio compartido se ejecutan tambien en full:
            // los fakes del prototipo ya forman parte del classpath de full.
            java.srcDirs("src/testFull/java", "src/testDemo/java")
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
            // R8 + eliminacion de recursos en produccion.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hayFirma) {
                signingConfig = signingConfigs.getByName("release")
            }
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
// Cobertura: JaCoCo obligatorio (minimo 80 % en domain y data) para demo y full.
//
// Exclusiones explicitas: no son logica de negocio y deprimirian el porcentaje.
//  - **/fake/**         : dobles de prueba del prototipo (compilados tambien en full)
//  - **/model/**, **/dto/**, **/*Entity* : poses de datos sin comportamiento
//  - **/*Dao*           : interfaces Room sin codigo propio
//  - BuildConfig/R/Hilt/Room generados y clases sinteticas de Kotlin
// NO se excluyen casos de uso, reglas, repositorios, servicios, sincronizacion,
// autenticacion ni mappers.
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
        exclude("**/fake/**")
        exclude("**/model/**")
        exclude("**/dto/**")
        exclude("**/*Entity.class", "**/*Entity\$*.class")
        exclude("**/*Dao.class", "**/*Dao\$*.class")
        exclude("**/R.class", "**/R\$*.class", "**/BuildConfig.*")
        exclude("**/*_Hilt*.class", "**/Hilt_*.class", "**/*_Factory.class", "**/*_MembersInjector.class")
        exclude("**/*_Impl*.class", "**/*\$*\$*.class")
        // Envoltorios generados por Kotlin para argumentos por defecto de interfaces.
        exclude("**/*\$DefaultImpls.class")
    }

val directorioClasesDebug = clasesDeDominioYDatos("demoDebug")
val directorioClasesFull = clasesDeDominioYDatos("fullDebug")
val fuentesDemo = files("src/main/java", "src/demo/java")
val fuentesFull = files("src/main/java", "src/full/java", "src/demo/java/bo/umsa/mikarga/data/fake")
val limiteCobertura = "0.80".toBigDecimal()

tasks.register<JacocoReport>("jacocoDebugUnitTestReport") {
    group = "verification"
    description = "Genera el reporte de cobertura de las pruebas unitarias de demoDebug."
    dependsOn("testDemoDebugUnitTest")
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
    classDirectories.setFrom(directorioClasesDebug)
    sourceDirectories.setFrom(fuentesDemo)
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
    sourceDirectories.setFrom(fuentesFull)
    executionData.setFrom(file(layout.buildDirectory.file("jacoco/testFullDebugUnitTest.exec")))
}

tasks.register<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
    group = "verification"
    description = "Verifica la cobertura minima del 80 % en domain y data (demoDebug)."
    dependsOn("testDemoDebugUnitTest")
    classDirectories.setFrom(directorioClasesDebug)
    sourceDirectories.setFrom(fuentesDemo)
    executionData.setFrom(file(layout.buildDirectory.file("jacoco/testDemoDebugUnitTest.exec")))
    violationRules {
        rule {
            limit {
                minimum = limiteCobertura
            }
        }
    }
}

tasks.register<JacocoCoverageVerification>("jacocoFullDebugUnitTestCoverageVerification") {
    group = "verification"
    description = "Verifica la cobertura minima del 80 % en domain y data (fullDebug)."
    dependsOn("testFullDebugUnitTest")
    classDirectories.setFrom(directorioClasesFull)
    sourceDirectories.setFrom(fuentesFull)
    executionData.setFrom(file(layout.buildDirectory.file("jacoco/testFullDebugUnitTest.exec")))
    violationRules {
        rule {
            limit {
                minimum = limiteCobertura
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
    debugImplementation(libs.androidx.compose.ui.test.manifest)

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

    // GPS, FCM, Analytics y Crashlytics reales solo en el flavor full.
    // Analytics/Crashlytics se inicializan manualmente desde BuildConfig cuando
    // no hay google-services.json (ver InicializadorServiciosImpl).
    add("fullImplementation", libs.play.services.location)
    add("fullImplementation", libs.firebase.messaging)
    add("fullImplementation", platform(libs.firebase.bom))
    add("fullImplementation", libs.firebase.analytics)
    add("fullImplementation", libs.firebase.crashlytics)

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
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
}
