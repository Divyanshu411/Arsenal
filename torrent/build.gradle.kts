// LibreTorrent 4.1.1 (GPL-3.0, github.com/proninyaroslav/libretorrent at 0dffe56), as a library inside Arsenal.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.navigation.safeargs)
}

android {
    namespace = "org.proninyaroslav.libretorrent"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
        buildConfigField("boolean", "SESSION_LOGGING", "false")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
        dataBinding = true
        buildConfig = true
        resValues = true
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation("androidx.fragment:fragment:1.8.9")
    implementation("androidx.lifecycle:lifecycle-livedata-core:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.0")
    implementation("androidx.paging:paging-runtime:3.5.0")
    implementation("androidx.paging:paging-rxjava3:3.5.0")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.recyclerview:recyclerview-selection:1.2.0")
    implementation("androidx.room:room-rxjava3:2.8.4")
    implementation("androidx.room:room-runtime:2.8.4")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.2.0")
    implementation("androidx.work:work-runtime:2.11.2")
    implementation("androidx.viewpager2:viewpager2:1.1.0")
    implementation("androidx.preference:preference:1.2.1")
    implementation("androidx.documentfile:documentfile:1.1.0")
    implementation("androidx.navigation:navigation-fragment:2.9.8")
    implementation("androidx.navigation:navigation-ui:2.9.8")
    implementation("com.google.guava:guava:33.6.0-jre")
    implementation("io.reactivex.rxjava3:rxjava:3.1.12")
    implementation("io.reactivex.rxjava3:rxandroid:3.0.2")
    implementation("org.libtorrent4j:libtorrent4j:2.1.0-38")
    implementation("org.libtorrent4j:libtorrent4j-android-arm64:2.1.0-38")
    implementation("org.libtorrent4j:libtorrent4j-android-x86_64:2.1.0-38")
    implementation("com.github.cachapa:ExpandableLayout:2.9.2")
    implementation("com.github.skydoves:colorpickerview:2.4.0")
    implementation("com.github.anthonynsimon:jurl:v0.4.2")
    implementation("commons-io:commons-io:2.5")
    implementation("org.apache.commons:commons-text:1.15.0")
    implementation("com.google.code.gson:gson:2.14.0")
    implementation("net.java.dev.jna:jna:5.19.1@aar")
    implementation("com.squareup.moshi:moshi:1.15.2")
    implementation("com.squareup.moshi:moshi-adapters:1.15.2")
    annotationProcessor("androidx.room:room-compiler:2.8.4")
}
