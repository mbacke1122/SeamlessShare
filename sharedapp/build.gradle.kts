plugins {
    kotlin("multiplatform")
    alias(libs.plugins.android.library)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
}

@OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)
kotlin {
    // « jvmShared » regroupe le code qui utilise encore des API Java (protocole, crypto, portail,
    // écrans Android) : il est partagé par Android et le desktop, mais pas compilé pour iOS.
    // commonMain ne garde que du Kotlin pur, compilé aussi pour l'iPhone.
    applyDefaultHierarchyTemplate {
        common {
            group("jvmShared") {
                withAndroidTarget()
                withJvm()
            }
        }
    }

    androidTarget {
        publishLibraryVariants("release")
    }
    jvm("desktop") // Cible Windows (et bientôt macOS)

    // iPhone : un framework statique « SharedApp » intégré au projet Xcode (iosApp/).
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "SharedApp"
            isStatic = true
        }
    }

    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                // Vraies icônes à la place des emojis (rendu identique sur tous les systèmes).
                implementation(compose.materialIconsExtended)
                implementation(compose.ui)
                implementation(compose.components.resources)
                implementation(libs.kotlinx.coroutines.core)
            }
        }
        val jvmSharedMain by getting {
            dependencies {
                // Génération des QR codes (bibliothèque Java).
                implementation(libs.zxing.core)
            }
        }
        val androidMain by getting {
            dependencies {
                implementation(libs.androidx.core.ktx)
                implementation("androidx.activity:activity-compose:1.9.0")
                // Lecteur de QR code de Google (fenêtre de scan fournie par les services Play).
                implementation(libs.play.services.code.scanner)
            }
        }
        val desktopMain by getting {
            dependencies {
                implementation("org.jmdns:jmdns:3.5.8")
            }
        }
        val desktopTest by getting {
            dependencies {
                implementation(kotlin("test"))
            }
        }
    }
}

// Polices embarquées (composeResources/font) : classe Res dans un paquet stable.
compose.resources {
    publicResClass = false
    packageOfResClass = "com.aistudio.seamlessshare.resources"
    generateResClass = always
}

android {
    namespace = "com.aistudio.seamlessshare.shared"
    compileSdk = 36
    defaultConfig {
        minSdk = 24
    }
}
