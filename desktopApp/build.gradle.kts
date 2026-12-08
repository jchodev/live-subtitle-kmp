import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(project(":shared"))

    implementation(libs.compose.ui)
    implementation(libs.kotlinx.coroutinesSwing)

    implementation(libs.compose.uiToolingPreview)
}

compose.desktop {
    application {
        mainClass = "com.jerry.live_subtitle_kmp.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "LiveSubtitle"
            packageVersion = "1.0.0"
            modules("java.net.http", "jdk.crypto.ec") // HTTP to Ollama and HTTPS to NVIDIA; left out of the bundled Java otherwise

            macOS {
                bundleID = "com.jerry.livesubtitle"
            }
        }
    }
}
