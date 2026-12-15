import de.fayard.refreshVersions.core.versionFor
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
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "ca.amandeep.nycairportsecuritylinewaits"
        minSdk = 29
        targetSdk = 37
        versionCode = 4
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
        create("phonePreview") {
            dimension = "tier"
            applicationIdSuffix = ".phonepreview"
            signingConfig = signingConfigs.getByName("debug")
        }
        create("slim") {
            dimension = "tier"
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    sourceSets.getByName("phonePreview").res.srcDir("src/slim/res")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_25
        targetCompatibility = JavaVersion.VERSION_25
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.all { it.useJUnitPlatform() }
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

// The private test package has no Firebase registration.
tasks.matching {
    it.name.contains("PhonePreview") &&
        (it.name.endsWith("GoogleServices") || it.name.contains("Crashlytics"))
}.configureEach { enabled = false }

androidComponents {
    onVariants(selector().all()) { variant ->
        if (variant.productFlavors.any { it.second == "slim" || it.second == "phonePreview" }) {
            variant.androidResources.localeFilters.addAll(listOf("en"))
            variant.androidResources.aaptAdditionalParameters.addAll(
                listOf("--preferred-density", "xxxhdpi")
            )
        }
    }
}

kotlin {
    jvmToolchain(25)
    compilerOptions {
        val composeCompilerDir = layout.buildDirectory.dir("compose_compiler").get().asFile.absolutePath
        jvmTarget = JvmTarget.JVM_25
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
    // Keep indirect Android runtime libraries on their tested stable versions.
    constraints {
        implementation("androidx.annotation:annotation:${versionFor("version.androidx.annotation")}")
        implementation("androidx.annotation:annotation-experimental:${versionFor("version.androidx.annotation-experimental")}")
        implementation("androidx.appcompat:appcompat-resources:${versionFor("version.androidx.appcompat")}")
        implementation("androidx.autofill:autofill:${versionFor("version.androidx.autofill")}")
        implementation("androidx.collection:collection-ktx:${versionFor("version.androidx.collection")}")
        implementation("androidx.concurrent:concurrent-futures:${versionFor("version.androidx.concurrent")}")
        implementation("androidx.customview:customview:${versionFor("version.androidx.customview")}")
        implementation("androidx.customview:customview-poolingcontainer:${versionFor("version.androidx.customview-poolingcontainer")}")
        implementation("androidx.fragment:fragment:${versionFor("version.androidx.fragment")}")
        implementation("androidx.graphics:graphics-shapes:${versionFor("version.androidx.graphics-shapes")}")
        implementation("androidx.loader:loader:${versionFor("version.androidx.loader")}")
        implementation("androidx.navigationevent:navigationevent-compose:${versionFor("version.androidx.navigationevent")}")
        implementation("androidx.profileinstaller:profileinstaller:${versionFor("version.androidx.profileinstaller")}")
        implementation("androidx.startup:startup-runtime:${versionFor("version.androidx.startup")}")
        implementation("androidx.tracing:tracing:${versionFor("version.androidx.tracing")}")
        implementation("androidx.vectordrawable:vectordrawable-animated:${versionFor("version.androidx.vectordrawable")}")
        implementation("androidx.versionedparcelable:versionedparcelable:${versionFor("version.androidx.versionedparcelable")}")
        implementation("androidx.viewpager:viewpager:${versionFor("version.androidx.viewpager")}")
        implementation("androidx.window:window:${versionFor("version.androidx.window")}")
        implementation("com.google.android.gms:play-services-basement:${versionFor("version.com.google.android.gms.play-services-basement")}")
        implementation("com.google.android.gms:play-services-tasks:${versionFor("version.com.google.android.gms.play-services-tasks")}")
        implementation("com.google.errorprone:error_prone_annotations:${versionFor("version.com.google.errorprone")}")
        implementation("com.google.firebase:firebase-measurement-connector:${versionFor("version.firebase-measurement-connector")}")
        implementation("org.jetbrains:annotations:${versionFor("version.org.jetbrains.annotations")}")
        implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk7:${versionFor("version.kotlin")}")
        implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8:${versionFor("version.kotlin")}")
        implementation("org.jspecify:jspecify:${versionFor("version.org.jspecify")}")
    }

    implementation(AndroidX.activity.compose)
    implementation(AndroidX.constraintLayout.compose)
    implementation("androidx.compose.material3:material3:_")
    implementation("androidx.compose.material3:material3-window-size-class:_")
    implementation("androidx.compose.material:material:_")
    implementation("androidx.compose.material:material-ripple:_")
    implementation("androidx.compose.animation:animation:_")
    implementation("androidx.compose.foundation:foundation:_")
    implementation("androidx.compose.ui:ui:_")
    implementation(AndroidX.core.ktx)
    implementation(AndroidX.core.splashscreen)
    implementation("androidx.datastore:datastore-preferences:_")
    implementation(AndroidX.lifecycle.runtime.compose)
    implementation(AndroidX.lifecycle.runtime.ktx)
    implementation(AndroidX.lifecycle.viewModelKtx)
    implementation(AndroidX.navigation.compose)
    implementation(KotlinX.collections.immutable)
    implementation(KotlinX.coroutines.android)
    implementation(platform("org.jetbrains.kotlinx:kotlinx-serialization-bom:_"))
    implementation("androidx.compose.material:material-icons-extended:_")

    implementation(Square.moshi.adapters)
    implementation(Square.moshi)
    ksp(Square.moshi.kotlinCodegen)
    implementation(Square.retrofit2.converter.moshi)
    implementation(Square.retrofit2)
    // Update Retrofit's OkHttp dependency to pick up the TLS certificate blocklist fix.
    implementation(Square.OkHttp3.okHttp)
    implementation("com.squareup.okio:okio:_")

    implementation("com.github.ajalt:timberkt:_")
    implementation(JakeWharton.timber)

    if (hasFirebaseConfig) {
        add("fullImplementation", "com.google.firebase:firebase-crashlytics:_")
        add("slimImplementation", "com.google.firebase:firebase-crashlytics:_")
    }

    add("ktlint", "io.nlopez.compose.rules:ktlint:_")

    implementation("androidx.compose.ui:ui-tooling:_")
    debugImplementation("androidx.compose.ui:ui-tooling-preview:_")
    add("screenshotTestImplementation", "androidx.compose.ui:ui-tooling:_")
    add("screenshotTestImplementation", "com.android.tools.screenshot:screenshot-validation-api:_")

    testImplementation(platform("org.junit:junit-bom:_"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

licensee {
    allow("Apache-2.0")
    allowDependency(
        "androidx.datastore",
        "datastore-preferences-external-protobuf",
        versionFor("version.androidx.datastore")
    ) {
        because("DataStore's bundled protobuf dependency declares BSD-3-Clause")
    }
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
