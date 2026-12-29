import com.android.build.gradle.tasks.PackageAndroidArtifact

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "uk.akane.omni"
    compileSdk = 37

    // English only: the libraries' translations add megabytes.
    androidResources {
        localeFilters += "en"
    }

    buildFeatures {
        buildConfig = true
        compose = true
        dataBinding = true // generates the BR classes LibreTorrent's layouts need
    }

    defaultConfig {
        applicationId = "app.arsenal"
        minSdk = 26
        targetSdk = 36
        // The release workflow passes its run number; a build on this PC stays at 5.
        val build = (findProperty("buildNumber") as String?)?.toInt()
        versionCode = build?.let { 100 + it } ?: 5
        versionName = build?.let { "2.$it" } ?: "1.4"
        buildConfigField(
            "String",
            "UPDATE_URL",
            "\"${findProperty("updateUrl") ?: "https://api.github.com/repos/Divyanshu411/Arsenal/releases/latest"}\"",
        )

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // The scanner's native libraries are large, so only the phone's own kind is shipped.
            // Add -PemulatorAbi=x86_64 to try a release build on an emulator.
            ndk.abiFilters += listOfNotNull("arm64-v8a", findProperty("emulatorAbi") as String?)
            isMinifyEnabled = true
            isShrinkResources = true
            // Personal use: sign with the debug key so the release build installs.
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            ndk.abiFilters += listOf("arm64-v8a", "x86_64")
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Compressed in the APK: a smaller download for a larger install.
    packaging.jniLibs.useLegacyPackaging = true

    // https://gitlab.com/IzzyOnDroid/repo/-/issues/491
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    // https://stackoverflow.com/a/77745844
    tasks.withType<PackageAndroidArtifact> {
        doFirst { appMetadata.asFile.orNull?.writeText("") }
    }

    lint {
        lintConfig = file("lint.xml")
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
        freeCompilerArgs.addAll(
            "-Xno-param-assertions",
            "-Xno-call-assertions",
            "-Xno-receiver-assertions",
        )
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.preference.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.reorderable)
    implementation("androidx.work:work-runtime-ktx:2.11.2")
    implementation(project(":design"))
    implementation(project(":scanner"))
    implementation(project(":torrent"))
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

}