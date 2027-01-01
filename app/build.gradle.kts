import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.ValueSource
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.api.provider.ValueSourceParameters
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.time.LocalDate
import java.time.ZoneOffset

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    kotlin("plugin.serialization") version "2.4.20"
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.fromTarget("17")
        freeCompilerArgs = listOf("-Xjvm-default=all-compatibility", "-opt-in=kotlin.RequiresOptIn")
    }
}

val keywiDebugStoreFile = providers.environmentVariable("KEYWI_DEBUG_STORE_FILE").orNull
val keywiDebugStorePassword = providers.environmentVariable("KEYWI_DEBUG_STORE_PASSWORD").orNull
val keywiDebugKeyAlias = providers.environmentVariable("KEYWI_DEBUG_KEY_ALIAS").orNull
val keywiDebugKeyPassword = providers.environmentVariable("KEYWI_DEBUG_KEY_PASSWORD").orNull
val keywiCiVersionCode = providers.environmentVariable("KEYWI_VERSION_CODE").orNull?.toIntOrNull()

// A ValueSource evaluated for configuration-cache validation keeps today's UTC date
// fresh even when a developer rebuilds with a cached Gradle configuration.
abstract class KeywiUtcBuildDate : ValueSource<String, ValueSourceParameters.None> {
    override fun obtain(): String = LocalDate.now(ZoneOffset.UTC).toString()
}

val keywiBuildDate = providers.of(KeywiUtcBuildDate::class.java) {}.get()
val keywiSourceCommit =
    runCatching {
        providers.exec {
            workingDir(rootDir)
            commandLine("git", "rev-parse", "HEAD")
            isIgnoreExitValue = true
        }.standardOutput.asText.get().trim()
    }.getOrNull()?.takeIf { it.matches(Regex("[0-9a-f]{40}")) } ?: "unknown"


// PR builds follow their target branch; local and feature-branch builds are development builds.
val keywiCiBranch = providers.environmentVariable("GITHUB_BASE_REF").orNull?.takeIf { it.isNotBlank() }
    ?: providers.environmentVariable("GITHUB_REF_NAME").orNull
val keywiBuildChannel = providers.gradleProperty("keywiBuildChannel")
    .orElse(providers.environmentVariable("KEYWI_BUILD_CHANNEL"))
    .orElse(if (keywiCiBranch == "main") "main" else "dev")
    .get()
require(keywiBuildChannel in setOf("main", "dev")) { "keywiBuildChannel must be main or dev" }

// Derive the exact checkout's user-facing notes without networking. Gradle's
// exec provider is a tracked configuration input, including on cached builds.
val keywiReleaseNotes =
    listOf("python3", "python").firstNotNullOfOrNull { executable ->
        runCatching {
            providers.exec {
                workingDir(rootDir)
                commandLine(
                    executable, "scripts/keywi_release_notes.py",
                    "--channel", keywiBuildChannel, "--commit", keywiSourceCommit,
                )
            }.standardOutput.asText.get().takeIf { it.isNotBlank() }
        }.getOrNull()
    } ?: """
        Keywi is your colorful keyboard playground, built on Thumb-Key's open-source foundation.

        ## What's changed

        Source history is unavailable for this local build. No release changes can be verified.

        [Keywi release history](https://github.com/BirdMachine/Keywi/releases)
    """.trimIndent()

abstract class GenerateKeywiReleaseNotes : DefaultTask() {
    @get:Input
    abstract val markdown: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val directory = outputDirectory.get().asFile
        directory.mkdirs()
        directory.resolve("KEYWI_BUILD_NOTES.md").writeText(markdown.get(), Charsets.UTF_8)
    }
}

androidComponents {
    onVariants { variant ->
        val name = variant.name.replaceFirstChar { it.uppercaseChar() }
        val generateNotes = tasks.register<GenerateKeywiReleaseNotes>("generate${name}KeywiReleaseNotes") {
            markdown.set(keywiReleaseNotes)
            outputDirectory.set(layout.buildDirectory.dir("generated/keywi-notes/${variant.name}"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(generateNotes, GenerateKeywiReleaseNotes::outputDirectory)
    }
}


android {
    compileSdk = 37

    defaultConfig {
        applicationId = "com.birdmachine.keywi"
        resValue("string", "app_name", if (keywiBuildChannel == "main") "Keywi" else "Keywi-dev")
        minSdk = 24
        targetSdk = 37
        versionCode = keywiCiVersionCode ?: 186
        versionName = "5.1.16-keywi.1"
        buildConfigField("String", "KEYWI_BUILD_DATE", "\"$keywiBuildDate\"")
        buildConfigField("String", "KEYWI_SOURCE_COMMIT", "\"$keywiSourceCommit\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        ksp { arg("room.schemaLocation", "$projectDir/schemas") }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    signingConfigs {
        if (
            keywiDebugStoreFile != null &&
            keywiDebugStorePassword != null &&
            keywiDebugKeyAlias != null &&
            keywiDebugKeyPassword != null
        ) {
            create("keywiDebug") {
                storeFile = file(keywiDebugStoreFile)
                storePassword = keywiDebugStorePassword
                keyAlias = keywiDebugKeyAlias
                keyPassword = keywiDebugKeyPassword
                enableV1Signing = true
                enableV2Signing = true
            }
        }

        if (project.hasProperty("RELEASE_STORE_FILE")) {
            create("release") {
                storeFile = file(project.property("RELEASE_STORE_FILE")!!)
                storePassword = project.property("RELEASE_STORE_PASSWORD") as String?
                keyAlias = project.property("RELEASE_KEY_ALIAS") as String?
                keyPassword = project.property("RELEASE_KEY_PASSWORD") as String?
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        release {
            if (project.hasProperty("RELEASE_STORE_FILE")) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = " (DEBUG)"
            if (signingConfigs.names.contains("keywiDebug")) {
                signingConfig = signingConfigs.getByName("keywiDebug")
            }
        }
    }

    lint {
        disable += "MissingTranslation"
        disable += "KtxExtensionAvailable"
        disable += "UseKtx"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    buildFeatures {
        resValues = true
        compose = true
        buildConfig = true
    }
    namespace = "com.dessalines.thumbkey"
}

dependencies {
    implementation("com.google.android.play:app-update:2.1.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.23.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.17")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    implementation("com.github.dessalines:room-db-export-import:0.1.1")

    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.compose.material3:material3-window-size-class")
    implementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.runtime:runtime-livedata:1.12.1")

    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.activity:activity-ktx:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose")
    implementation("androidx.navigation:navigation-compose:2.10.1")
    implementation("androidx.emoji2:emoji2-emojipicker:1.7.0")
    implementation("com.github.jeziellago:compose-markdown:0.7.2")
    implementation("me.zhanghai.compose.preference:library:1.1.1")
    implementation("com.louiscad.splitties:splitties-systemservices:3.0.0")
    implementation("com.louiscad.splitties:splitties-views:3.0.0")

    ksp("androidx.room:room-compiler:2.8.5")
    implementation("androidx.room:room-runtime:2.8.5")
    annotationProcessor("androidx.room:room-compiler:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")

    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("com.charleskorn.kaml:kaml:0.104.0")
    implementation("org.jetbrains.kotlin:kotlin-reflect:2.4.20")
    implementation("io.arrow-kt:arrow-optics:2.2.3")
    ksp("io.arrow-kt:arrow-optics-ksp-plugin:2.2.3")
}

// Keep CI failures actionable when rendering or gesture regressions fail.
tasks.withType<Test>().configureEach {
    testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
}
