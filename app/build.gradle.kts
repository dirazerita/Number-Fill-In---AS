import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.firebase.crashlytics) apply false
}

// Statistics and crash reports only exist in builds that have a google-services.json.
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
    apply(plugin = libs.plugins.firebase.crashlytics.get().pluginId)
}

// ---- Owner's values: from local.properties or from environment variables of the same name. ----

val localProperties: Provider<Properties> = providers
    .fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText
    .map { text -> Properties().apply { load(text.reader()) } }
    .orElse(Properties())

fun ownerValue(name: String): String =
    localProperties.get().getProperty(name)?.trim()?.ifEmpty { null }
        ?: providers.environmentVariable(name).orNull?.trim()?.ifEmpty { null }
        ?: ""

val samplePublisher = "ca-app-pub-3940256099942544"
val adIds = listOf(
    "ADMOB_APP_ID" to "$samplePublisher~3347511713",
    "ADMOB_BANNER_ID" to "$samplePublisher/9214589741",
    "ADMOB_INTERSTITIAL_ID" to "$samplePublisher/1033173712",
    "ADMOB_REWARDED_ID" to "$samplePublisher/5224354917",
    "ADMOB_NATIVE_ID" to "$samplePublisher/2247696110",
    "ADMOB_APP_OPEN_ID" to "$samplePublisher/9257395921",
)
val signingNames = listOf("RELEASE_STORE_FILE", "RELEASE_STORE_PASSWORD", "RELEASE_KEY_ALIAS", "RELEASE_KEY_PASSWORD")
val policyName = "PRIVACY_POLICY_URL"

android {
    namespace = "com.jodmdia.numberfillin"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.jodmdia.numberfillin"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", policyName, "\"${ownerValue(policyName)}\"")
    }

    signingConfigs {
        create("release") {
            val store = ownerValue("RELEASE_STORE_FILE")
            if (store.isNotEmpty()) {
                storeFile = rootProject.file(store)
                storePassword = ownerValue("RELEASE_STORE_PASSWORD")
                keyAlias = ownerValue("RELEASE_KEY_ALIAS")
                keyPassword = ownerValue("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            adIds.forEach { (name, sample) -> buildConfigField("String", name, "\"$sample\"") }
            manifestPlaceholders["admobAppId"] = adIds.first().second
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            adIds.forEach { (name, _) -> buildConfigField("String", name, "\"${ownerValue(name)}\"") }
            manifestPlaceholders["admobAppId"] = ownerValue("ADMOB_APP_ID")
            if (ownerValue("RELEASE_STORE_FILE").isNotEmpty()) signingConfig = signingConfigs.getByName("release")
        }
        // Like a release, but readable and with Google's sample ads. Used by :device to record the baseline profile.
        // The test APK on GitHub Releases is this build too, so its version says what it is.
        create("benchmark") {
            versionNameSuffix = "-test.1"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            adIds.forEach { (name, sample) -> buildConfigField("String", name, "\"$sample\"") }
            manifestPlaceholders["admobAppId"] = adIds.first().second
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        generateLocaleConfig = true
    }

    testOptions.unitTests.isIncludeAndroidResources = true

    lint {
        warningsAsErrors = false
        abortOnError = true
        checkDependencies = true
        error += listOf("MissingTranslation", "ExtraTranslation", "HardcodedText", "StringFormatMatches", "StringFormatInvalid")
    }
}

// ---- Release builds stop early, with a clear message, when something of the owner's is missing. ----

abstract class CheckReleaseValues : DefaultTask() {
    @get:Input
    abstract val adValues: MapProperty<String, String>

    @get:Input
    abstract val missingNames: ListProperty<String>

    @get:Input
    abstract val sample: Property<String>

    @TaskAction
    fun check() {
        val problems = missingNames.get().map { "$it is missing" } +
            adValues.get().filterValues { it.startsWith(sample.get()) }.keys.map { "$it is still a Google sample ID" }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "A release build needs your own values in local.properties or in environment variables:\n" +
                    problems.joinToString("\n") { "  - $it" } + "\nSee OPEN_IN_ANDROID_STUDIO.md. Debug builds do not need them.",
            )
        }
    }
}

val checkReleaseValues = tasks.register<CheckReleaseValues>("checkReleaseValues") {
    description = "Fails when release ad IDs, signing values or the privacy policy address are missing"
    val ads = adIds.associate { (name, _) -> name to ownerValue(name) }
    adValues.set(ads)
    missingNames.set((ads.keys + signingNames + policyName).filter { ownerValue(it).isEmpty() })
    sample.set(samplePublisher)
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val name = variant.name.replaceFirstChar { it.uppercase() }
        afterEvaluate { tasks.named("pre${name}Build") { dependsOn(checkReleaseValues) } }
    }
}

dependencies {
    implementation(project(":core:engine"))
    implementation(project(":core:data"))
    implementation(project(":core:ads"))
    implementation(project(":core:ui"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.viewmodel)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.compose.tooling.preview)
    debugImplementation(libs.compose.tooling)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    implementation(libs.play.review)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.room.runtime)
    debugImplementation(libs.compose.test.manifest)
}

// -Pscreenshots=record writes the reference pictures, -Pscreenshots=verify compares with them.
// Without it the screenshot tests still lay out every screen and check it for clipped text.
tasks.withType<Test>().configureEach {
    maxHeapSize = "3g"
    val mode = providers.gradleProperty("screenshots").orNull
    if (mode != null) {
        inputs.property("screenshots", mode)
        systemProperty("roborazzi.test.$mode", "true")
        outputs.upToDateWhen { false }
    }
    inputs.dir(layout.projectDirectory.dir("src/main/res")).withPropertyName("resources").withPathSensitivity(PathSensitivity.RELATIVE)
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStandardStreams = true
    }
}
