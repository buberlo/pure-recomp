plugins {
    id("com.android.application")
}

val pureRoot: String = rootProject.projectDir.parentFile.absolutePath
val buildVariant = providers.gradleProperty("PURE_ANDROID_BUILD_TYPE").orElse("RelWithDebInfo")

android {
    namespace = "com.purerecomp.wipeout"
    compileSdk = 35
    ndkVersion = "27.2.12479018"

    defaultConfig {
        applicationId = "com.purerecomp.wipeout"
        minSdk = 29
        targetSdk = 31
        versionCode = providers.gradleProperty("PURE_VERSION_CODE").map { it.toInt() }.orElse(1).get()
        versionName = providers.gradleProperty("PURE_VERSION_NAME").orElse("0.3.0").get()
        ndk {
            abiFilters += "arm64-v8a"
        }
        externalNativeBuild {
            cmake {
                arguments(
                    "-DPURE_ROOT=$pureRoot",
                    "-DPORTABLEKIT_ANDROID_APP=ON",
                    "-DPORTABLEKIT_RELEASE=ON",
                    "-DPURE_MODELS=OFF",
                    "-DANDROID_STL=c++_shared",
                    "-DANDROID_PLATFORM=android-29",
                    "-DCMAKE_BUILD_TYPE=${buildVariant.get()}",
                    "-DPSPRECOMP_GENERATED_JOBS=2",
                )
                val glslang = providers.environmentVariable("PORTABLEKIT_GLSLANG").orNull
                    ?: providers.environmentVariable("VULKAN_SDK").map { "$it/bin/glslangValidator" }.orNull
                if (glslang != null) {
                    arguments("-DPORTABLEKIT_GLSLANG=$glslang")
                }
                val sdl3Root = providers.environmentVariable("SDL3_ROOT").orNull
                if (sdl3Root != null) {
                    arguments("-DSDL3_ROOT=$sdl3Root")
                }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isDebuggable = false
        }
        debug {
            isDebuggable = true
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

val sdl3Root = providers.environmentVariable("SDL3_ROOT").orElse("")

android.sourceSets.named("main") {
    java.srcDirs("src/main/java")
    if (sdl3Root.isPresent()) {
        java.srcDir(sdl3Root.map { "$it/android-project/app/src/main/java" })
    }
    assets.srcDir("src/main/assets")
}

dependencies {}