import com.android.build.api.artifact.SingleArtifact
import java.util.Properties

// Pachisi Ludo, the phone app. Fully offline: see specs/constraints.md before adding anything here.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// ---- Versioning (never hardcoded) ----------------------------------------------------------------
// -PversionName / -PversionCode come from the release workflow (from the tag). A build from source
// without them is version 0.0.0.
val appVersionName: String = providers.gradleProperty("versionName").orNull ?: "0.0.0"
val appVersionCode: Int = providers.gradleProperty("versionCode").orNull?.toIntOrNull() ?: 1

// A DEV build (every debug build, and a release build with -PksVariant=dev) is another app, com.ks.ludo.dev:
// it installs next to the released one and has its own saved game.
val devVariant: Boolean = providers.gradleProperty("ksVariant").orNull == "dev"

// ---- Signing: from SIGNING_* (CI) or an untracked keystore.properties (local) ----------------------
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use(::load)
}

// Blank counts as missing: GitHub Actions passes an unset secret as an empty string.
fun signingValue(env: String, key: String): String? =
    providers.environmentVariable(env).orNull?.takeIf { it.isNotBlank() }
        ?: keystoreProperties.getProperty(key)?.takeIf { it.isNotBlank() }

android {
    namespace = "com.ks.ludo"
    compileSdk = libs.versions.androidCompileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.ks.ludo"
        minSdk = libs.versions.androidMinSdk.get().toInt()
        targetSdk = libs.versions.androidTargetSdk.get().toInt()
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }

    val storeFilePath = signingValue("SIGNING_STORE_FILE", "storeFile")
    if (storeFilePath != null) {
        signingConfigs.create("release") {
            storeFile = file(storeFilePath)
            storePassword = signingValue("SIGNING_STORE_PASSWORD", "storePassword")
            keyAlias = signingValue("SIGNING_KEY_ALIAS", "keyAlias")
            keyPassword = signingValue("SIGNING_KEY_PASSWORD", "keyPassword")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".dev"
            manifestPlaceholders["appLabel"] = "Pachisi Ludo DEV"
            buildConfigField("boolean", "DEV", "true")
        }
        release {
            // DEV builds show the demo games in Settings; R8 drops them from the released app.
            buildConfigField("boolean", "DEV", devVariant.toString())
            if (devVariant) {
                applicationIdSuffix = ".dev"
                manifestPlaceholders["appLabel"] = "Pachisi Ludo DEV"
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }
    // The DEV icon: the same drawing on a striped ground.
    sourceSets.getByName("debug").res.directories.add("src/dev/res")
    if (devVariant) sourceSets.getByName("release").res.directories.add("src/dev/res")

    // English and Hindi only: drops the other languages AppCompat and Material bring.
    androidResources { localeFilters += listOf("en", "hi") }

    // Interface text: generated from src/main/lang by ks-utility's lang.mjs (below).
    sourceSets.getByName("main").res.directories.add("build/generated/lang/res")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += listOf("META-INF/AL2.0", "META-INF/LGPL2.1")
    }

    lint {
        warningsAsErrors = true
        // New versions of libraries and SDKs come out between two builds of the same code.
        disable += listOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.ks.utility)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)

    testImplementation(libs.junit)

    androidTestImplementation(libs.ks.utility.selftest)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

// ---- Language files (ks-utility) ---------------------------------------------------------------------
// The English and Hindi text lives in src/main/lang; the tool turns it (with the shared catalogue)
// into string resources under build/.
val langTool = rootProject.file("ks-utility/typescript/tools/lang.mjs")
val langDir = file("src/main/lang")
val checkLanguageFiles by tasks.registering(Exec::class) {
    group = "verification"
    description = "Checks the English and Hindi language files."
    commandLine("node", langTool, "check", langDir)
}
val languageResources by tasks.registering(Exec::class) {
    description = "Turns the language files into Android string resources."
    val out = layout.buildDirectory.dir("generated/lang/res")
    inputs.dir(langDir)
    inputs.dir(rootProject.file("ks-utility/lang"))
    outputs.dir(out)
    commandLine("node", langTool, "android", langDir, "--out", out.get().asFile)
}
tasks.named("check") { dependsOn(checkLanguageFiles) }
tasks.named("preBuild") { dependsOn(languageResources) }

// ---- No network, ever ------------------------------------------------------------------------------
// Fails the build when the merged manifest of any variant asks for a permission that is not the app's
// own, so no library can add one unnoticed (specs/constraints.md).
abstract class CheckNoInternet : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val asked = Regex("<uses-permission[^>]*android:name=\"([^\"]+)\"").findAll(manifest.get().asFile.readText())
            .map { it.groupValues[1] }
            // AndroidX's own signature permission for receivers that are not exported; it opens nothing.
            .filterNot { it.startsWith("com.ks.ludo") && it.endsWith(".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION") }
            .toList()
        if (asked.isNotEmpty()) {
            throw GradleException("Pachisi Ludo needs no permission, but the merged manifest asks for: ${asked.joinToString()}")
        }
        report.get().asFile.writeText("No permission.\n")
    }
}

androidComponents {
    onVariants { variant ->
        val name = variant.name.replaceFirstChar { it.uppercase() }
        val task = tasks.register<CheckNoInternet>("checkNoInternet$name") {
            group = "verification"
            description = "Fails if the ${variant.name} merged manifest asks for any permission."
            manifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            report.set(layout.buildDirectory.file("reports/no-internet/${variant.name}.txt"))
        }
        tasks.matching { it.name == "assemble$name" || it.name == "bundle$name" || it.name == "check" }
            .configureEach { dependsOn(task) }
    }
}
