// Control test without root: the same PanVK release, packaged as an ordinary FCL-style driver plugin.
plugins { id("com.android.application") }

val keystore = System.getenv("VULITH_KEYSTORE")

android {
    namespace = "dev.vulith.plugin.panvk"
    compileSdk = 35
    defaultConfig {
        applicationId = "dev.vulith.plugin.panvk"
        minSdk = 31
        targetSdk = 35
        versionCode = 11
        versionName = "r11"
    }
    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = System.getenv("VULITH_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("VULITH_KEY_ALIAS")
                keyPassword = System.getenv("VULITH_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release { signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug") }
    }
    packaging {
        jniLibs {
            useLegacyPackaging = true
            keepDebugSymbols += "**/*.so"  // ship the upstream binary byte for byte
        }
    }
}
