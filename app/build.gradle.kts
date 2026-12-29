plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Instrumented tests uninstall the app under test when they finish. Give them their own
// application ID, so that an installed List++ and its data can never be removed by a test run.
val isolatedTestApp = providers.gradleProperty("isolatedTestApp").isPresent ||
    gradle.startParameter.taskNames.any { it.contains("AndroidTest", ignoreCase = true) }

/** What the views have to look like. The READMEs show the same files. */
val referenceImages = "src/screenshotTestDefaultDebug/reference"

android {
    buildToolsVersion = "37.0.0"
    // The date picker switches to German itself, so every language has to be installed.
    bundle { language { enableSplit = false } }
    namespace = "de.myxes.listplusplus"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "de.myxes.listplusplus"
        minSdk = 31
        targetSdk = 37
        versionCode = 2
        versionName = "2.0"
        testInstrumentationRunner = "de.myxes.listplusplus.FakeRunner"
    }

    buildTypes {
        debug {
            if (isolatedTestApp) applicationIdSuffix = ".uitest"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    testOptions {
        animationsDisabled = true
        unitTests.all {
            it.useJUnitPlatform()
            // ReadmeGalleryTest reads these.
            it.inputs.files(rootProject.files("README.md", "README.en.md"), fileTree("src/screenshotTest"), fileTree(referenceImages))
                .withPathSensitivity(PathSensitivity.RELATIVE)
                .withPropertyName("readmeGallery")
        }
        // Compares every view with its reference image. Experimental, so the version is only raised on purpose.
        screenshotTests.create("screenshotTest") {
            engineVersion = libs.versions.screenshot.get()
            targetVariants.add("debug")
            dependencies {
                implementation(libs.compose.ui.tooling)
                implementation(libs.screenshot.validation.api)
            }
        }
    }
}

// On a German system the renderer draws the lines of the icons too thin, on an English one they are right.
// With a fixed language the images are the same on every computer.
tasks.withType<Test>().matching { "ScreenshotTest" in it.name }.configureEach {
    systemProperty("user.language", "en")
    systemProperty("user.country", "US")
}

composeCompiler {
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose-stability.conf"))
}

dependencies {
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.core)

    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.koin.compose.viewmodel)

    implementation(libs.coil.compose)
    implementation(libs.zip4j)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.json)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test)
    debugImplementation(libs.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
}
