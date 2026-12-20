import java.util.Properties

plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.kotlin)
    alias(libs.plugins.compose)
}

val releaseInfo = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}

android {
    namespace = "ru.sresh.gameofincidents"
    compileSdk = 36
    defaultConfig {
        applicationId = "ru.sresh.gameofincidents"
        minSdk = 26
        targetSdk = 36
        versionCode = releaseInfo.getProperty("versionCode").toInt()
        versionName = releaseInfo.getProperty("versionName")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug" }
        release { vcsInfo.include = false }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/terminal"))
}

val installTerminal by tasks.registering(Exec::class) {
    workingDir = rootProject.file("terminal")
    inputs.files("../terminal/package.json", "../terminal/package-lock.json")
    outputs.dir("../terminal/node_modules")
    commandLine(if (System.getProperty("os.name").startsWith("Windows")) "npm.cmd" else "npm",
        "ci", "--ignore-scripts", "--no-audit", "--no-fund")
}

val bundleTerminal by tasks.registering(Sync::class) {
    dependsOn(installTerminal)
    from("../terminal/node_modules/@xterm/xterm/lib/xterm.js")
    from("../terminal/node_modules/@xterm/xterm/css/xterm.css")
    from("../terminal/node_modules/@xterm/addon-fit/lib/addon-fit.js")
    from("../terminal/node_modules/@xterm/xterm/LICENSE") { rename { "xterm-LICENSE" } }
    from("../terminal/node_modules/@xterm/addon-fit/LICENSE") { rename { "fit-LICENSE" } }
    into(layout.buildDirectory.dir("generated/terminal"))
}
tasks.named("preBuild") { dependsOn(bundleTerminal) }

dependencies {
    implementation(platform(libs.bom))
    implementation(libs.activity)
    implementation(libs.material)
    implementation(libs.viewmodel)
    implementation(libs.lifecycle)
    implementation(libs.coroutines)
    implementation(libs.okhttp)
    implementation(libs.zxing)
    implementation(libs.webkit)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.bom))
    androidTestImplementation(libs.runner)
    androidTestImplementation(libs.uitest)
    debugImplementation(libs.testmanifest)
}
