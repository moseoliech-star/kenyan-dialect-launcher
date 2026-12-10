plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.kenya.dialectlauncher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.kenya.dialectlauncher"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    flavorDimensions += "region"
    productFlavors {
        create("lakeWestern") {
            dimension = "region"
            applicationIdSuffix = ".lakewestern"
            resValue("string", "app_name", "Lake & Western Dialect")
        }
        create("mountKenya") {
            dimension = "region"
            applicationIdSuffix = ".mountkenya"
            resValue("string", "app_name", "Mount Kenya Dialect")
        }
        create("riftValley") {
            dimension = "region"
            applicationIdSuffix = ".riftvalley"
            resValue("string", "app_name", "Rift Valley Dialect")
        }
        create("coastTaita") {
            dimension = "region"
            applicationIdSuffix = ".coasttaita"
            resValue("string", "app_name", "Coast & Taita Dialect")
        }
        create("northernHorn") {
            dimension = "region"
            applicationIdSuffix = ".northernhorn"
            resValue("string", "app_name", "Northern Dialect")
        }
        create("heritage") {
            dimension = "region"
            applicationIdSuffix = ".heritage"
            resValue("string", "app_name", "Kenya Heritage Dialect")
        }
    }

    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.2")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("com.android.billingclient:billing-ktx:7.0.0")
}
