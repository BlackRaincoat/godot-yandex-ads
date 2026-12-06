import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

// Single source of truth for versions; also used to generate the editor export plugin.
val pluginName = "GodotYandexAds"
val pluginPackageName = "io.github.godotyandexads"
val pluginVersion = "1.1.0"
val godotVersion = "4.6.3.stable"
val yandexAdsVersion = "8.7.1"

android {
    namespace = pluginPackageName
    compileSdk = 36

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        minSdk = 24
        manifestPlaceholders["godotPluginName"] = pluginName
        manifestPlaceholders["godotPluginPackageName"] = pluginPackageName
        buildConfigField("String", "GODOT_PLUGIN_NAME", "\"$pluginName\"")
        buildConfigField("String", "PLUGIN_VERSION", "\"$pluginVersion\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

base {
    archivesName.set(pluginName)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // Provided by the Godot app at runtime.
    compileOnly("org.godotengine:godot:$godotVersion")
    // Pulled into the game by the export plugin (_get_android_dependencies), not bundled into the AAR.
    compileOnly("com.yandex.android:mobileads:$yandexAdsVersion")
}

// ---- Copy the AARs + editor scripts into the demo project -------------------------------------

val addonDir = "${rootDir}/demo/addons/$pluginName"

val copyDebugAARToDemoAddons by tasks.registering(Copy::class) {
    description = "Copies the debug AAR into the demo project addon folder"
    from("build/outputs/aar")
    include("$pluginName-debug.aar")
    into("$addonDir/bin/debug")
}

val copyReleaseAARToDemoAddons by tasks.registering(Copy::class) {
    description = "Copies the release AAR into the demo project addon folder"
    from("build/outputs/aar")
    include("$pluginName-release.aar")
    into("$addonDir/bin/release")
}

val copyAddonScriptsToDemo by tasks.registering(Copy::class) {
    description = "Copies the GDScript part of the addon into the demo project, filling in versions"
    from("export_scripts_template")
    into(addonDir)
    filter { line ->
        line.replace("@PLUGIN_NAME@", pluginName)
            .replace("@PLUGIN_VERSION@", pluginVersion)
            .replace("@YANDEX_ADS_VERSION@", yandexAdsVersion)
    }
}

val zipAddon by tasks.registering(Zip::class) {
    description = "Packs the ready-to-use addon (scripts + AARs) for releases"
    dependsOn(copyDebugAARToDemoAddons, copyReleaseAARToDemoAddons, copyAddonScriptsToDemo)
    from("${rootDir}/demo/addons") {
        include("$pluginName/**")
        exclude("**/*.uid", "**/*.import")
        into("addons")
    }
    // Asset Library recommends shipping the license and docs inside the addon folder.
    from(rootDir) {
        include("LICENSE", "README.md", "README.ru.md", "CHANGELOG.md")
        into("addons/$pluginName")
    }
    archiveFileName.set("$pluginName-$pluginVersion.zip")
    destinationDirectory.set(layout.buildDirectory.dir("dist"))
}

tasks.named("assemble").configure {
    finalizedBy(copyDebugAARToDemoAddons, copyReleaseAARToDemoAddons, copyAddonScriptsToDemo)
}

tasks.named<Delete>("clean").configure {
    delete(addonDir)
}
