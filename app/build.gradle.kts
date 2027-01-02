import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import java.time.Duration
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Analytics and Crashlytics need the owner's google-services.json. Without it the app uses no-op analytics.
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
    apply(plugin = libs.plugins.firebase.crashlytics.get().pluginId)
}

// Owner values: local.properties first, then an environment variable of the same name. Empty when absent.
val localProperties = Properties().apply {
    val text = providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.orNull
    if (text != null) load(text.reader())
}

fun ownerValue(name: String): String =
    localProperties.getProperty(name)?.trim().orEmpty().ifEmpty { providers.environmentVariable(name).orNull?.trim().orEmpty() }

/** Name in local.properties and BuildConfig, and Google's public sample ID for debug builds. */
val adIds = mapOf(
    "ADMOB_APP_ID" to "ca-app-pub-3940256099942544~3347511713",
    "AD_BANNER" to "ca-app-pub-3940256099942544/9214589741",
    "AD_INTERSTITIAL" to "ca-app-pub-3940256099942544/1033173712",
    "AD_REWARDED" to "ca-app-pub-3940256099942544/5224354917",
    "AD_NATIVE" to "ca-app-pub-3940256099942544/2247696110",
    "AD_APP_OPEN" to "ca-app-pub-3940256099942544/9257395921",
)
val keystoreFile = ownerValue("KEYSTORE_FILE")

android {
    namespace = "com.jodmdia.drumtuner"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.jodmdia.drumtuner"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "PRIVACY_POLICY_URL", "\"${ownerValue("PRIVACY_POLICY_URL")}\"")
    }

    androidResources {
        generateLocaleConfig = true
        localeFilters += listOf("en", "de", "fr", "es", "pt-rBR", "it", "ja")
    }

    signingConfigs {
        if (keystoreFile.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreFile)
                storePassword = ownerValue("KEYSTORE_PASSWORD")
                keyAlias = ownerValue("KEY_ALIAS")
                keyPassword = ownerValue("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            for ((name, sample) in adIds) buildConfigField("String", name, "\"$sample\"")
            manifestPlaceholders["admobAppId"] = adIds.getValue("ADMOB_APP_ID")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
            for (name in adIds.keys) buildConfigField("String", name, "\"${ownerValue(name)}\"")
            manifestPlaceholders["admobAppId"] = ownerValue("ADMOB_APP_ID")
        }
        // The release build with sample ads and the debug key, for :devicetest.
        // -Pprofile keeps the original names, which the profile generator needs.
        // -PversionSuffix=beta.1 marks the test APK that .github/workflows/release.yml publishes.
        create("benchmark") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            versionNameSuffix = providers.gradleProperty("versionSuffix").map { "-$it" }.getOrElse("")
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = !providers.gradleProperty("profile").isPresent
            isShrinkResources = isMinifyEnabled
            for ((name, sample) in adIds) buildConfigField("String", name, "\"$sample\"")
            manifestPlaceholders["admobAppId"] = adIds.getValue("ADMOB_APP_ID")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

// -Pscreenshots=record writes the golden images, -Pscreenshots=verify compares with them.
val screenshots = providers.gradleProperty("screenshots").orElse("off")
tasks.withType<Test>().configureEach {
    maxHeapSize = "3g"
    timeout = Duration.ofMinutes(12)
    testLogging {
        events("passed", "failed")
        exceptionFormat = TestExceptionFormat.FULL
    }
    systemProperty("roborazzi.test.record", screenshots.get() == "record")
    systemProperty("roborazzi.test.verify", screenshots.get() == "verify")
}

/** Runs only with release tasks, so sync and debug builds never depend on the owner's values. */
abstract class CheckReleaseValues : DefaultTask() {
    @get:Input
    abstract val ids: MapProperty<String, String>

    @get:Input
    abstract val samples: ListProperty<String>

    @get:Input
    abstract val keystore: Property<String>

    @get:Input
    abstract val keystoreExists: Property<Boolean>

    @TaskAction
    fun check() {
        val problems = buildList {
            for ((name, value) in ids.get()) {
                val separator = if (name == "ADMOB_APP_ID") "~" else "/"
                when {
                    value.isEmpty() -> add("$name is missing")
                    value in samples.get() || "3940256099942544" in value -> add("$name is still a Google sample ID")
                    !value.matches(Regex("ca-app-pub-\\d{16}$separator\\d{10}")) -> add("$name does not look like ca-app-pub-XXXXXXXXXXXXXXXX${separator}XXXXXXXXXX")
                }
            }
            if (keystore.get().isEmpty()) add("KEYSTORE_FILE is missing") else if (!keystoreExists.get()) add("KEYSTORE_FILE points to a file that does not exist: ${keystore.get()}")
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                problems.joinToString("\n", "The release build needs values that only the owner has:\n", "\n\nAdd them to local.properties. See OPEN_IN_ANDROID_STUDIO.md.") { " - $it" },
            )
        }
    }
}

val checkReleaseValues = tasks.register<CheckReleaseValues>("checkReleaseValues") {
    group = "verification"
    description = "Checks ad IDs and the keystore before a release is built."
    ids = adIds.keys.associateWith { ownerValue(it) }
    samples = adIds.values.toList()
    keystore = keystoreFile
    keystoreExists = keystoreFile.isNotEmpty() && rootProject.file(keystoreFile).exists()
}

tasks.configureEach {
    if (name == "minifyReleaseWithR8" || name == "packageRelease" || name == "packageReleaseBundle") dependsOn(checkReleaseValues)
}

dependencies {
    implementation(project(":core:engine"))
    implementation(project(":core:data"))
    implementation(project(":core:ads"))
    implementation(project(":core:ui"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.viewmodel.compose)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
}
