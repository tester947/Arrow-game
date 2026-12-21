plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

/**
 * Reads build configuration from (in order): Gradle property (-PNAME=value or
 * gradle.properties), environment variable (GitHub Variables/Secrets are
 * exported as env vars by the workflows), then the given default.
 * Nothing environment-specific is hard-coded in Kotlin sources.
 */
fun projectConfig(name: String, default: String = ""): String =
    providers.gradleProperty(name)
        .orElse(providers.environmentVariable(name))
        .orElse(default)
        .get()
        .trim()
        .ifEmpty { default }

// Google's official sample AdMob IDs. Safe for development; never earn revenue.
val testAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
val testBannerId = "ca-app-pub-3940256099942544/9214589741"
val testInterstitialId = "ca-app-pub-3940256099942544/1033173712"
val testRewardedId = "ca-app-pub-3940256099942544/5224354917"

val enableAds = projectConfig("ENABLE_ADS", "true").toBoolean()
val enableTestAds = projectConfig("ENABLE_TEST_ADS", "true").toBoolean()

fun adId(name: String, testValue: String): String =
    if (enableTestAds) testValue else projectConfig(name)

val admobAppId = adId("ADMOB_APP_ID", testAdmobAppId)
val bannerId = adId("ADMOB_BANNER_ID", testBannerId)
val interstitialId = adId("ADMOB_INTERSTITIAL_ID", testInterstitialId)
val rewardedId = adId("ADMOB_REWARDED_ID", testRewardedId)

// Signing (release only). Supplied by the release workflow from GitHub Secrets.
val signingStorePath = projectConfig("KEYSTORE_PATH")
val signingStorePassword = projectConfig("KEYSTORE_PASSWORD")
val signingKeyAlias = projectConfig("KEY_ALIAS")
val signingKeyPassword = projectConfig("KEY_PASSWORD")
val requireSigning = projectConfig("REQUIRE_SIGNING", "false").toBoolean()
val hasSigning = listOf(signingStorePath, signingStorePassword, signingKeyAlias, signingKeyPassword).all { it.isNotBlank() }

if (requireSigning) {
    val missing = mapOf(
        "KEYSTORE_PATH" to signingStorePath,
        "KEYSTORE_PASSWORD" to signingStorePassword,
        "KEY_ALIAS" to signingKeyAlias,
        "KEY_PASSWORD" to signingKeyPassword,
    ).filterValues { it.isBlank() }.keys
    require(missing.isEmpty()) {
        "Production signing requested (REQUIRE_SIGNING=true) but missing: ${missing.joinToString()}. " +
            "Refusing to fall back to a debug keystore."
    }
    require(file(signingStorePath).exists()) { "Keystore not found at KEYSTORE_PATH=$signingStorePath" }
    if (enableAds) {
        require(!enableTestAds) { "Production release must set ENABLE_TEST_ADS=false." }
        val missingAds = mapOf(
            "ADMOB_APP_ID" to admobAppId,
            "ADMOB_BANNER_ID" to bannerId,
            "ADMOB_INTERSTITIAL_ID" to interstitialId,
            "ADMOB_REWARDED_ID" to rewardedId,
        ).filterValues { it.isBlank() || it.contains("3940256099942544") }.keys
        require(missingAds.isEmpty()) {
            "Production release needs real AdMob IDs in GitHub Variables: ${missingAds.joinToString()}"
        }
    }
}

android {
    namespace = "com.arrowescape.game"
    compileSdk = projectConfig("COMPILE_SDK", "36").toInt()

    defaultConfig {
        applicationId = projectConfig("APPLICATION_ID", "com.arrowescape.game")
        minSdk = projectConfig("MIN_SDK", "24").toInt()
        targetSdk = projectConfig("TARGET_SDK", "36").toInt()
        versionCode = projectConfig("APP_VERSION_CODE", "1").toInt()
        versionName = projectConfig("APP_VERSION_NAME", "1.0.0")

        testInstrumentationRunner = "com.arrowescape.game.ArrowEscapeTestRunner"

        resValue("string", "app_name", projectConfig("APP_NAME", "Arrow Escape"))
        manifestPlaceholders["ADMOB_APP_ID"] = admobAppId

        buildConfigField("boolean", "ENABLE_ADS", enableAds.toString())
        buildConfigField("boolean", "ENABLE_TEST_ADS", enableTestAds.toString())
        buildConfigField("boolean", "ENABLE_ANALYTICS", projectConfig("ENABLE_ANALYTICS", "false"))
        buildConfigField("String", "ADMOB_BANNER_ID", "\"$bannerId\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$interstitialId\"")
        buildConfigField("String", "ADMOB_REWARDED_ID", "\"$rewardedId\"")
        buildConfigField("int", "LEVEL_COUNT", projectConfig("LEVEL_COUNT", "1000"))
        buildConfigField("int", "GENERATOR_VERSION", projectConfig("GENERATOR_VERSION", "1"))
        buildConfigField(
            "String",
            "PRIVACY_POLICY_URL",
            "\"${projectConfig("PRIVACY_POLICY_URL", "")}\"",
        )
    }

    signingConfigs {
        if (hasSigning) {
            create("release") {
                storeFile = file(signingStorePath)
                storePassword = signingStorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasSigning) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        // java.time on API 24-25
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }


    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                test.maxHeapSize = "3g"
                if (providers.gradleProperty("screenshots").isPresent) {
                    test.systemProperty("screenshots.dir", rootProject.file("docs/screenshots").absolutePath)
                    test.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                }
            }
        }
        animationsDisabled = true
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        warningsAsErrors = false
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":core:engine"))
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.play.services.ads)
    implementation(libs.ump)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.work.testing)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)

    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
