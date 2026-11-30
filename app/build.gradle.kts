import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("kotlin-parcelize")
    id("org.jmailen.kotlinter")
    id("com.google.devtools.ksp")
    id("app.cash.licensee")
}

apply(plugin = "com.android.compose.screenshot")

val hasFirebaseConfig = file("google-services.json").isFile
if (hasFirebaseConfig) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

val uploadSigningFile = rootProject.file(".signing/upload.properties")
val uploadSigning = Properties().apply {
    if (uploadSigningFile.isFile) {
        uploadSigningFile.inputStream().use { load(it) }
    }
}
val uploadSigningFields = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
val hasUploadSigning = uploadSigningFields.all { !uploadSigning.getProperty(it).isNullOrBlank() }

android {
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "ca.amandeep.nycairportsecuritylinewaits"
        minSdk = 29
        targetSdk = 37
        versionCode = 3
        versionName = "1.2"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasUploadSigning) {
            create("upload") {
                storeFile = rootProject.file(uploadSigning.getProperty("storeFile"))
                storePassword = uploadSigning.getProperty("storePassword")
                keyAlias = uploadSigning.getProperty("keyAlias")
                keyPassword = uploadSigning.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    flavorDimensions += "tier"
    productFlavors {
        create("full") {
            dimension = "tier"
            if (hasUploadSigning) {
                signingConfig = signingConfigs.getByName("upload")
            }
        }
        create("slim") {
            dimension = "tier"
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    experimentalProperties["android.experimental.enableScreenshotTest"] = true
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    namespace = "ca.amandeep.nycairportsecuritylinewaits"
}

val validateUploadSigning = tasks.register("validateUploadSigning") {
    doLast {
        check(hasUploadSigning) {
            "Configure .signing/upload.properties with storeFile, storePassword, keyAlias, and keyPassword " +
                "before building the Play upload bundle. See README.md."
        }
        check(rootProject.file(uploadSigning.getProperty("storeFile")).isFile) {
            "The upload keystore configured in .signing/upload.properties does not exist."
        }
    }
}

tasks.matching { it.name == "bundleFullRelease" }.configureEach {
    dependsOn(validateUploadSigning)
}

androidComponents {
    onVariants(selector().all()) { variant ->
        if (variant.productFlavors.any { it.second == "slim" }) {
            variant.androidResources.localeFilters.addAll(listOf("en"))
            variant.androidResources.aaptAdditionalParameters.addAll(
                listOf("--preferred-density", "xxxhdpi")
            )
        }
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        val composeCompilerDir = layout.buildDirectory.dir("compose_compiler").get().asFile.absolutePath
        jvmTarget = JvmTarget.JVM_21
        freeCompilerArgs.addAll(
            listOf(
                "-Xopt-in=kotlin.RequiresOptIn",
                "-P",
                "plugin:androidx.compose.compiler.plugins.kotlin:metricsDestination=$composeCompilerDir",
                "-P",
                "plugin:androidx.compose.compiler.plugins.kotlin:reportsDestination=$composeCompilerDir"
            )
        )
    }
}

dependencies {
    implementation(AndroidX.activity.compose)
    implementation(AndroidX.constraintLayout.compose)
    implementation("androidx.compose.material3:material3:_")
    implementation("androidx.compose.material3:material3-window-size-class:_")
    implementation("androidx.compose.material:material:_")
    implementation("androidx.compose.ui:ui:_")
    implementation(AndroidX.core.ktx)
    implementation(AndroidX.core.splashscreen)
    implementation(AndroidX.lifecycle.runtime.compose)
    implementation(AndroidX.lifecycle.runtime.ktx)
    implementation(AndroidX.lifecycle.viewModelKtx)
    implementation(AndroidX.navigation.compose)
    implementation(KotlinX.collections.immutable)
    implementation("androidx.compose.material:material-icons-extended:_")

    implementation(Square.moshi.adapters)
    implementation(Square.moshi)
    ksp(Square.moshi.kotlinCodegen)
    implementation(Square.retrofit2.converter.moshi)
    implementation(Square.retrofit2)
    // Update Retrofit's OkHttp dependency to pick up the TLS certificate blocklist fix.
    implementation(Square.OkHttp3.okHttp)

    implementation("com.github.ajalt:timberkt:_")
    implementation(JakeWharton.timber)

    if (hasFirebaseConfig) {
        implementation("com.google.firebase:firebase-crashlytics:_")
    }

    add("ktlint", "io.nlopez.compose.rules:ktlint:_")

    implementation("androidx.compose.ui:ui-tooling:_")
    debugImplementation("androidx.compose.ui:ui-tooling-preview:_")
    add("screenshotTestImplementation", "androidx.compose.ui:ui-tooling:_")
    add("screenshotTestImplementation", "com.android.tools.screenshot:screenshot-validation-api:_")

    testImplementation("junit:junit:_")
}

licensee {
    allow("Apache-2.0")
    allowUrl("https://developer.android.com/studio/terms.html") {
        because("Android Software Development Kit License Agreement")
    }
}

// Termux-specific: Work around optimizeFullReleaseResources not emitting an .ap_ on some Termux setups.
val fixOptimizeFullReleaseResources = tasks.register("fixOptimizeFullReleaseResources", Exec::class) {
    val enableAapt2OptimizeFix = providers.gradleProperty("enableAapt2OptimizeFix")
        .map(String::toBoolean)
        .orElse(false)
    val shrunkResources = layout.buildDirectory.file(
        "intermediates/shrunk_resources_binary_format/fullRelease/" +
            "convertShrunkResourcesToBinaryFullRelease/shrunk-resources-binary-format-full-release.ap_"
    )
    val optimizedResources = layout.buildDirectory.file(
        "intermediates/optimized_processed_res/fullRelease/" +
            "optimizeFullReleaseResources/resources-full-release-optimize.ap_"
    )
    val aapt2Executable = providers.gradleProperty("android.aapt2FromMavenOverride")
        .orElse(providers.environmentVariable("AAPT2"))
        .orElse("aapt2")

    inputs.file(shrunkResources)
    outputs.file(optimizedResources)
    dependsOn("convertShrunkResourcesToBinaryFullRelease")
    mustRunAfter("optimizeFullReleaseResources")
    enabled = enableAapt2OptimizeFix.get()

    doFirst {
        val shrunkFile = shrunkResources.get().asFile
        if (!shrunkFile.exists()) {
            throw org.gradle.api.tasks.StopExecutionException(
                "Shrunk resources not found; skipping Termux aapt2 optimize fix."
            )
        }
        optimizedResources.get().asFile.parentFile.mkdirs()
    }

    commandLine(
        aapt2Executable.get(),
        "optimize",
        "-o",
        optimizedResources.get().asFile.absolutePath,
        shrunkResources.get().asFile.absolutePath
    )
}

tasks.matching { it.name == "packageFullRelease" }.configureEach {
    dependsOn(fixOptimizeFullReleaseResources)
}

tasks.withType<Test>().configureEach {
    android.sourceSets["main"].res.srcDir("src/test/res")
    if (name.contains("ScreenshotTest")) {
        setScanForTestClasses(true)
        doFirst {
            setScanForTestClasses(true)
        }
    }
}
