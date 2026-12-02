plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    jvm()
    listOf(iosArm64(), iosSimulatorArm64(), iosX64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

tasks.named<Test>("jvmTest") {
    val assets = rootProject.file("app/src/main/assets")
    inputs.files(fileTree(assets) {
        include("chain-menu.json", "menu-sheets.json", "verified-food-photos.json",
            "menu-sheets/*.jpg", "verified-food-photos/*.jpg", "content.json", "outing-guides.json", "outing-photos/*.jpg")
    }).withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("menu.assets.dir", assets.absolutePath)
}
