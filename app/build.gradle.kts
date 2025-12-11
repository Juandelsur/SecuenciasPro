/*
 * ======================================================================================
 * ARCHIVO DE CONFIGURACIÓN DE GRADLE (Módulo de Aplicación)
 * * Este script define cómo se compila la aplicación, gestiona las dependencias externas
 * y configura las versiones del SDK de Android.
 * Usa Kotlin DSL (.kts) que ofrece mejor autocompletado y seguridad de tipos que Groovy.
 * ======================================================================================
 */

plugins {
    // Plugin oficial para construir aplicaciones Android
    id("com.android.application")

    // Soporte para lenguaje Kotlin en Android
    id("org.jetbrains.kotlin.android")

    // [COMPONENTE CRÍTICO] Plugin del Compilador de Jetpack Compose.
    // Transforma las funciones @Composable en código que el sistema puede renderizar.
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    // Identificador único para la generación de recursos (R.java).
    // Coincide con el paquete declarado en el AndroidManifest.xml.
    namespace = "com.example.secuenciaspro"

    // Versión del SDK usada para COMPILAR el código (Android 14).
    // Nos permite usar las últimas APIs de Bluetooth y permisos disponibles durante el desarrollo.
    compileSdk = 34

    defaultConfig {
        // ID único de la aplicación en la Play Store y en el dispositivo físico.
        applicationId = "com.example.secuenciaspro"

        // Versión mínima de Android soportada (API 24 = Android 7.0 Nougat).
        // Se elige 24 para garantizar estabilidad en el stack de Bluetooth Low Energy (BLE).
        minSdk = 24

        // Versión objetivo (indica que hemos probado la app contra las normas de Android 14).
        targetSdk = 34

        // Versionado interno (código entero) y visible (texto usuario).
        versionCode = 1
        versionName = "1.0"

        // Runner para pruebas instrumentadas (JUnit en dispositivo).
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Habilita soporte para gráficos vectoriales en versiones antiguas.
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // Configuración de variantes de compilación.
    buildTypes {
        release {
            // Minificación desactivada para facilitar la depuración en esta entrega académica.
            // En producción, esto debería ser 'true' para ofuscar el código.
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    // Opciones de compatibilidad Java (Requerido aunque usemos Kotlin).
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    // Configuración de la JVM para Kotlin.
    kotlinOptions {
        jvmTarget = "1.8"
    }

    // [ACTIVACIÓN DE COMPOSE]
    // Habilita las características de construcción para la UI declarativa.
    buildFeatures {
        compose = true
    }
}

dependencies {
    // --- COMPATIBILIDAD DE SISTEMA (SOLUCIÓN DE ERRORES) ---
    // Incluye temas XML (Theme.Material3) requeridos por el AndroidManifest.
    // Sin esta librería, la app crashea al inicio por "Resource not found".
    implementation("com.google.android.material:material:1.12.0")

    // --- LIBRERÍAS NUCLEARES (CORE) ---
    // Extensiones KTX para hacer el código Android más idiomático.
    implementation("androidx.core:core-ktx:1.12.0")
    // Gestión del ciclo de vida (Activity/Fragment) optimizado para corrutinas.
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")

    // --- JETPACK COMPOSE (INTERFAZ DE USUARIO) ---
    // [IMPORTANTE] BOM (Bill of Materials):
    // Gestiona automáticamente las versiones de todas las librerías de Compose
    // para asegurar que sean compatibles entre sí.
    implementation(platform("androidx.compose:compose-bom:2024.04.01"))

    // Puente entre las Activities clásicas y el contenido Composable.
    implementation("androidx.activity:activity-compose:1.9.0")

    // Librerías fundamentales de UI, gráficos y previsualización.
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")

    // Material Design 3: Componentes visuales modernos (Botones, Tarjetas, Colores).
    implementation("androidx.compose.material3:material3")

    // --- TESTING (PRUEBAS UNITARIAS E INSTRUMENTADAS) ---
    // JUnit 4 para lógica pura.
    testImplementation("junit:junit:4.13.2")
    // Librerías para pruebas de UI en el emulador/dispositivo.
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.04.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")

    // --- HERRAMIENTAS DE DEPURACIÓN ---
    // 'ui-tooling' permite la inspección de layouts en tiempo real desde Android Studio.
    debugImplementation("androidx.compose.ui:ui-tooling")
    // Necesario para ejecutar pruebas de UI (inyecta una actividad de prueba).
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}