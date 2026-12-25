import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.room)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.play.publisher)
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

android {
    namespace = "com.johnan.template"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.johnan.template"
        minSdk = 33
        targetSdk = 36
        versionCode = providers.environmentVariable("VERSION_CODE").orNull?.toIntOrNull() ?: 1
        versionName = providers.environmentVariable("VERSION_NAME").orNull ?: "1.0-dev"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        // "debug" uses AGP's built-in config (android/androiddebugkey/android at the default location).
        // Do not override storeFile: AGP 9 only auto-generates the debug keystore for the built-in config,
        // so an explicit path fails validateSigningDebug on clean CI runners.

        create("release") {
            val keystorePath = System.getenv("KEYSTORE_PATH")
            val keystoreFile =
                if (keystorePath != null) {
                    file(keystorePath)
                } else {
                    file("${System.getProperty("user.home")}/.android/debug.keystore")
                }

            if (keystoreFile.exists()) {
                storeFile = keystoreFile
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "android"
                keyAlias = System.getenv("KEY_ALIAS") ?: "androiddebugkey"
                keyPassword = System.getenv("KEY_PASSWORD") ?: "android"
            } else {
                logger.warn("Release signing keystore not found at: ${keystoreFile.absolutePath}")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-DEBUG"
            resValue("string", "app_name", "AndroidAppTemplate (Debug)")
            buildConfigField("boolean", "IS_DEBUG_BUILD", "true")
            signingConfig = signingConfigs.getByName("debug")
        }

        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            resValue("string", "app_name", "AndroidAppTemplate")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            buildConfigField("boolean", "IS_DEBUG_BUILD", "false")

            val releaseConfig = signingConfigs.getByName("release")
            if (releaseConfig.storeFile?.exists() == true) {
                signingConfig = releaseConfig
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/LICENSE.md"
            excludes += "/META-INF/LICENSE-notice.md"
            excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
            excludes += "/META-INF/versions/25/**"
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    sourceSets {
        getByName("test").assets.directories.add("$projectDir/schemas")
    }
}

dependencies {
    implementation(project(":core"))

    // Core Android
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.bundles.lifecycle)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Koin
    implementation(libs.bundles.koin)

    // Coroutines & Serialization
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    // Room
    implementation(libs.bundles.room)
    ksp(libs.androidx.room.compiler)

    // DataStore
    implementation(libs.androidx.datastore.preferences)

    // Play In-App Updates
    implementation(libs.play.app.update)

    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)

    // Testing
    testImplementation(libs.bundles.unit.test)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.robolectric.nativeruntime)

    // Roborazzi screenshot testing
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

tasks.withType<Test> {
    project.findProperty("generateScreenshots")?.let {
        val flag = it.toString()
        systemProperty("generateScreenshots", flag)
        if (flag.equals("true", ignoreCase = true)) {
            systemProperty("roborazzi.test.record", "true")
        }
    }
    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStandardStreams = true
    }
}

play {
    val envPath = System.getenv("PLAY_SERVICE_ACCOUNT_JSON")
    val localServiceAccount =
        rootProject.projectDir
            .listFiles { f ->
                f.isFile &&
                    f.extension == "json" &&
                    (
                        f.name.startsWith("johantestproject") ||
                            f.name.contains("service-account") ||
                            f.name == "play-service-account.json"
                    )
            }?.firstOrNull()

    val keyFile =
        when {
            !envPath.isNullOrEmpty() -> file(envPath)
            localServiceAccount != null && localServiceAccount.exists() -> localServiceAccount
            else -> rootProject.file("play-service-account.json")
        }
    serviceAccountCredentials.set(keyFile)
    defaultToAppBundles.set(true)
}
