import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val releaseSigningPropertiesFile = File(
    System.getenv("GOHARSHAD_SIGNING_PROPERTIES")
        ?: File(System.getProperty("user.home"), ".goharshad/signing.properties").path,
)
val releaseSigningProperties = Properties().also { properties ->
    if (releaseSigningPropertiesFile.isFile) {
        releaseSigningPropertiesFile.inputStream().use(properties::load)
    }
}

android {
    namespace = "ir.goharshadedu.school"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "ir.goharshadedu.school"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseSigningPropertiesFile.isFile) {
            create("release") {
                val configuredStoreFile = File(releaseSigningProperties.getProperty("storeFile"))
                storeFile = if (configuredStoreFile.isAbsolute) {
                    configuredStoreFile
                } else {
                    File(releaseSigningPropertiesFile.parentFile, configuredStoreFile.path)
                }
                storePassword = releaseSigningProperties.getProperty("storePassword")
                keyAlias = releaseSigningProperties.getProperty("keyAlias")
                keyPassword = releaseSigningProperties.getProperty("keyPassword")
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}