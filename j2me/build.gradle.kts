// Java games for phones (J2ME): the parts of J2ME-Loader and FreeJ2ME-Plus they run on. See UPSTREAM.txt.
plugins {
    id("com.android.library")
}

android {
    namespace = "ru.playsoftware.j2meloader"
    compileSdk = 34
    ndkVersion = "26.3.11579264"
    defaultConfig {
        minSdk = 26
        externalNativeBuild { cmake { arguments += "-DANDROID_STL=c++_static" } }
    }
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt") } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { viewBinding = true }
    lint { abortOnError = false }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("org.jetbrains.kotlin:kotlin-stdlib:1.9.24")
    // reading .jar files that other readers give up on, changing calls in the games' programs, and broken .png pictures
    implementation("net.lingala.zip4j:zip4j:2.11.5")
    implementation("org.ow2.asm:asm:9.7")
    implementation("ar.com.hjg:pngj:2.1.0")
}
