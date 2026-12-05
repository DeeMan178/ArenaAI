plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val signingStoreFilePath = System.getenv("ARENAAI_SIGNING_KEYSTORE_PATH")
val signingStorePassword = System.getenv("ARENAAI_SIGNING_STORE_PASSWORD")
val signingKeyAlias = System.getenv("ARENAAI_SIGNING_KEY_ALIAS")
val signingKeyPassword = System.getenv("ARENAAI_SIGNING_KEY_PASSWORD")
val signingEnvironment = listOf(
    signingStoreFilePath,
    signingStorePassword,
    signingKeyAlias,
    signingKeyPassword,
)
val stableSigningEnabled = signingEnvironment.all { !it.isNullOrBlank() }
require(stableSigningEnabled || signingEnvironment.all { it.isNullOrBlank() }) {
    "Set all ARENAAI_SIGNING_* environment variables, or leave all of them unset."
}
val appVersionCode = providers.gradleProperty("appVersionCode").orElse("5").get().toInt()

android {
    namespace = "ai.arena.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "ai.arena.app"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = "1.3.1"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (stableSigningEnabled) {
            create("github") {
                storeFile = file(requireNotNull(signingStoreFilePath))
                storeType = "JKS"
                storePassword = requireNotNull(signingStorePassword)
                keyAlias = requireNotNull(signingKeyAlias)
                keyPassword = requireNotNull(signingKeyPassword)
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            if (stableSigningEnabled) signingConfig = signingConfigs.getByName("github")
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
