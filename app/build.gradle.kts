import com.android.build.api.variant.ResValue
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

/**
 * Постоянная подпись для debug и lab сборок. Ключ может лежать в app/arena-debug.jks
 * (его создаёт CI из секретов), а пароли — в app/debug-signing.properties.
 * Без них используется стандартная debug-подпись, но тогда обновление поверх установленной
 * сборки с другим ключом Android не разрешит.
 */
val debugSigningProps = Properties().apply {
    if (rootProject.file("app/debug-signing.properties").isFile) {
        rootProject.file("app/debug-signing.properties").inputStream().use { load(it) }
    }
}

android {
    namespace = "ai.arena.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "ai.arena.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "1.4.0"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("stable") {
            if (rootProject.file("app/arena-debug.jks").isFile) {
                storeFile = rootProject.file("app/arena-debug.jks")
                storePassword = debugSigningProps.getProperty("storePassword", "android")
                keyAlias = debugSigningProps.getProperty("keyAlias", "arena-debug")
                keyPassword = debugSigningProps.getProperty("keyPassword", "android")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            if (rootProject.file("app/arena-debug.jks").isFile) {
                signingConfig = signingConfigs.getByName("stable")
            }
        }
        /**
         * «Лаборатория»: та же свежая сборка, но с отдельным ID и именем. Ставится рядом
         * со стабильной версией и не пытается её обновить.
         */
        create("lab") {
            initWith(getByName("debug"))
            isDebuggable = true
            applicationIdSuffix = ".lab"
            versionNameSuffix = "-lab"
            // Имя в лаунчере («Arena AI Lab») задаётся через resValue ниже.
            if (rootProject.file("app/arena-debug.jks").isFile) {
                signingConfig = signingConfigs.getByName("stable")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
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
        buildConfig = true
    }

    // Имя приложения в лаунчере: «-lab» у лаборатории. Строка перекрывает @string/app_name.
    androidComponents {
        onVariants(selector().all()) { variant ->
            if (variant.buildType == "lab") {
                variant.resValues.put(
                    variant.makeResValueKey("string", "app_name"),
                    ResValue("Arena AI Lab", null),
                )
            }
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.webkit)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.retrofit)
    implementation(libs.retrofit.serialization)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)

    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
}
