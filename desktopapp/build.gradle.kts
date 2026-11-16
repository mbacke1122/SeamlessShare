plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

dependencies {
    implementation(project(":sharedapp"))
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

tasks.withType<JavaCompile>().configureEach {
    targetCompatibility = "21"
    sourceCompatibility = "21"
}

compose.desktop {
    application {
        mainClass = "com.aistudio.seamlessshare.MainKt"
        nativeDistributions {
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Exe)
            packageName = "Seamless Share"
            packageVersion = "1.0.0"
            // Préférences (thème, taille de fenêtre) et découverte réseau.
            modules("java.prefs", "java.naming")
            windows {
                iconFile.set(project.file("icon.ico"))
                menuGroup = "Seamless Share"
                shortcut = true
            }
        }
    }
}
