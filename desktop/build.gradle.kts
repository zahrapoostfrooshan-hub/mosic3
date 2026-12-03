plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
}

group = "ir.musicplayer"
version = "1.0.0"

repositories {
    google()
    mavenCentral()
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("com.googlecode.soundlibs:mp3spi:1.9.5.4")
}

compose.desktop {
    application {
        mainClass = "ir.musicplayer.desktop.MainKt"
        nativeDistributions {
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Exe)
            packageName = "Nova Music"
            packageVersion = "1.0.0"
            description = "Nova Music desktop player"
            vendor = "Nova Music"
            windows {
                menu = true
                shortcut = true
            }
        }
    }
}
