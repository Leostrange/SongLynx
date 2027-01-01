import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Постоянный ключ подписи: ~/workspace/songpress-android/signing/.
// Раньше каждый билд подписывался debug-ключом из эфемерного HOME
// сборщика, сертификаты всех версий различались, и обновление поверх
// не ставилось («Приложение не установлено»). Ключ и пароль лежат
// только локально в signing/, в APK и на gofile не попадают.
val signingProps = Properties().apply {
    val f = rootDir.resolve("../signing/keystore.properties")
    if (f.isFile) f.inputStream().use { load(it) }
}

val hasSigning = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    .all { !signingProps.getProperty(it).isNullOrBlank() }
val vulkanHpp = providers.gradleProperty("vulkanHppInclude").orNull
val spirvHeaders = providers.gradleProperty("spirvHeadersDir").orNull
val glslc = providers.gradleProperty("vulkanGlslc").orNull
val enableVulkan = providers.gradleProperty("songlynxVulkan").orNull == "true"
// Default to packaged ARM64 libraries; native source rebuild is explicit.
val rebuildNative = providers.gradleProperty("songlynxNativeSource").orNull == "true"
require(!enableVulkan || listOf(vulkanHpp, spirvHeaders, glslc).all { it != null }) {
    "Vulkan requires vulkanHppInclude, spirvHeadersDir and vulkanGlslc"
}

android {
    namespace = "app.songpress.android"
    compileSdk = 35
    buildToolsVersion = "35.0.0"
    ndkVersion = "27.2.12479018"

    defaultConfig {
        applicationId = "app.songlynx.android"
        minSdk = 29
        targetSdk = 35
        versionCode = 39
        versionName = "0.4.3"

        // Движок ACE-Step собирается только под arm64-v8a.
        ndk {
            abiFilters += "arm64-v8a"
        }
        if (rebuildNative) externalNativeBuild {
            cmake {
                cppFlags += "-std=c++17"
                arguments += "-DANDROID_STL=c++_shared"
                arguments += "-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON"
                // Native engine must be optimized even in debug APK:
                // without this AGP Debug left ggml at -O0 (hours per track).
                arguments += "-DCMAKE_BUILD_TYPE=Release"
                arguments += "-DSONGPRESS_VULKAN=${if (enableVulkan) "ON" else "OFF"}"
                if (enableVulkan) {
                    arguments += "-DSONGPRESS_VULKAN_HPP_INCLUDE=$vulkanHpp"
                    arguments += "-DSPIRV-Headers_DIR=$spirvHeaders"
                    arguments += "-DVulkan_GLSLC_EXECUTABLE=$glslc"
                }
            }
        }
    }

    signingConfigs {
        if (hasSigning) create("songpress") {
            storeFile = rootDir.resolve("../signing/${signingProps.getProperty("storeFile")}")
            storePassword = signingProps.getProperty("storePassword")
            keyAlias = signingProps.getProperty("keyAlias")
            keyPassword = signingProps.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            if (hasSigning) signingConfig = signingConfigs.getByName("songpress")
            else applicationIdSuffix = ".debug"
        }
        release {
            if (hasSigning) signingConfig = signingConfigs.getByName("songpress")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    if (rebuildNative) externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    sourceSets.getByName("main").jniLibs.srcDir(
        rootDir.resolve(if (rebuildNative) "../engine-magenta" else "../prebuilt-release-libs")
    )
    packaging {
        jniLibs.pickFirsts += "**/libandroidx.graphics.path.so"
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
