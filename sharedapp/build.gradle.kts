plugins {
    kotlin("multiplatform")
    alias(libs.plugins.android.library)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    androidTarget {
        publishLibraryVariants("release")
    }
    jvm("desktop") // Cible Windows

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
