buildscript {
    dependencies {
        classpath("com.android.compose.screenshot:com.android.compose.screenshot.gradle.plugin:0.0.1-alpha16")
        classpath(CashApp.licenseeGradlePlugin)
    }
}

plugins {
    id("com.android.application") apply false
    id("com.android.library") apply false
    id("org.jetbrains.kotlin.plugin.compose") apply false
    id("org.jmailen.kotlinter") apply false
    id("app.cash.licensee") apply false
    id("com.google.gms.google-services") apply false
    id("com.google.firebase.crashlytics") apply false
}

tasks.register("clean") {
    delete(rootProject.layout.buildDirectory)
}

if (hasProperty("buildScan")) {
    extensions.findByName("gradleEnterprise")?.withGroovyBuilder {
        "buildScan" {
            setProperty("termsOfServiceUrl", "https://gradle.com/terms-of-service")
            setProperty("termsOfServiceAgree", "yes")
        }
    }
}
