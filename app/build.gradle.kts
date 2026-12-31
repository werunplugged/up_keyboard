import com.android.build.api.variant.ApplicationVariant

plugins {
    id("com.android.application")
    kotlin("plugin.serialization") version "2.4.0"
    kotlin("plugin.compose") version "2.4.0"
}

// The multilingual voice model (~264 MB) is excluded from the APK by default to keep the APK small.
// Without it, voice input works for English only (see WhisperModelLoader.hasMultilingualModel).
// Build with -PincludeMultilingualVoice=true to include it.
val includeMultilingualVoice = (project.findProperty("includeMultilingualVoice") as String?)?.toBoolean() ?: false

android {
    compileSdk = 36

    defaultConfig {
        applicationId = "com.unplugged.keyboard"
        minSdk = 26
        targetSdk = 35 // HeliBoard 4.2 uses 37, raise it separately after testing the Android 16/17 behavior changes
        versionCode = 17001 // only for local builds, Jenkins sets the epoch time
        versionName = "17.1.0"
        ndk {
            abiFilters.clear()
            abiFilters.add("arm64-v8a")
        }
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = false
            isDebuggable = false
            isJniDebuggable = false
        }
        create("nouserlib") { // same as release, but does not allow the user to provide a library
            isMinifyEnabled = true
            isShrinkResources = false
            isDebuggable = false
            isJniDebuggable = false
        }
        debug {
            // "normal" debug has minify for smaller APK to fit the GitHub 25 MB limit when zipped
            // and for better performance in case users want to install a debug APK
            isMinifyEnabled = false
            isJniDebuggable = false
            applicationIdSuffix = ".debug"
        }
        create("runTests") { // build variant for running tests on CI that skips tests known to fail
            isMinifyEnabled = false
            isJniDebuggable = false
        }
        create("debugNoMinify") { // for faster builds in IDE
            isDebuggable = true
            isMinifyEnabled = false
            isJniDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".debug"
            isDefault = true
        }

        androidComponents.onVariants { variant: ApplicationVariant ->
            if (variant.buildType == "debug") {
                // got a little too big for GitHub after some dependency upgrades, so we remove the largest dictionary
                variant.androidResources.ignoreAssetsPatterns = listOf("main_ro.dict")
                variant.proguardFiles = emptyList()
                //noinspection ProguardAndroidTxtUsage we intentionally use the "normal" file here
                variant.proguardFiles.add(project.layout.buildDirectory.file(project.buildFile.parent + "/dontoptimize.pro"))
                variant.proguardFiles.add(project.layout.buildDirectory.file(project.buildFile.parent + "/proguard-rules.pro"))
            }
            if (!includeMultilingualVoice) {
                variant.androidResources.ignoreAssetsPatterns.add("voice-input-multilingual-244.bin.tflite")
            }
            variant.outputs.forEach { output ->
                if (output is com.android.build.api.variant.impl.VariantOutputImpl) {
                    output.outputFileName = "UP-Keyboard_${defaultConfig.versionName}-${variant.buildType}.apk"
                }
            }
        }
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
        compose = true
    }

    externalNativeBuild {
        ndkBuild {
            path = File("src/main/jni/Android.mk")
        }
    }
    testBuildType = "runTests" // AGP 9 only creates unit test tasks for this build type
    ndkVersion = "28.0.13004108"

    packaging {
        jniLibs {
            // shrinks APK by 3 MB, zipped size unchanged
            useLegacyPackaging = true
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // see https://github.com/HeliBorg/HeliBoard/issues/477
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    namespace = "helium314.keyboard.latin"
    lint {
        abortOnError = true
    }
}

// The voice models are Git LFS files. Without git-lfs a checkout has only small text pointers instead,
// and the app would build fine but voice input would not work. Release builds download the missing models
// (Jenkins checks out without LFS files) and stop if that fails.
fun registerVoiceModelCheck(name: String, failIfMissing: Boolean) = tasks.register(name) {
    val voiceDir = layout.projectDirectory.dir("src/main/assets/voice").asFile
    val repoDir = rootDir
    val models = listOfNotNull(
        "voice-input-english-39.bin.tflite",
        if (includeMultilingualVoice) "voice-input-multilingual-244.bin.tflite" else null
    ).map { voiceDir.resolve(it) }
    doLast {
        models.forEach {
            if (failIfMissing && it.length() < 1_000_000) {
                try {
                    val process = ProcessBuilder("git", "lfs", "pull", "--include=${it.relativeTo(repoDir).invariantSeparatorsPath}")
                        .directory(repoDir).redirectErrorStream(true).start()
                    val output = process.inputStream.bufferedReader().readText().trim()
                    logger.lifecycle("git lfs pull for ${it.name}: exit code ${process.waitFor()} $output")
                } catch (e: java.io.IOException) {
                    logger.warn("Could not run git lfs: ${e.message}")
                }
            }
            if (it.length() < 1_000_000) {
                val message = "${it.name} is missing or only a Git LFS pointer. Install git-lfs and run: git lfs install && git lfs pull"
                if (failIfMissing) throw GradleException(message)
                logger.warn("WARNING: voice input will not work in this build. $message")
            }
        }
    }
}
val checkVoiceModel = registerVoiceModelCheck("checkVoiceModel", true)
val warnVoiceModel = registerVoiceModelCheck("warnVoiceModel", false)
tasks.matching { it.name == "mergeReleaseAssets" || it.name == "mergeNouserlibAssets" }
    .configureEach { dependsOn(checkVoiceModel) }
tasks.matching { it.name == "mergeDebugAssets" || it.name == "mergeDebugNoMinifyAssets" }
    .configureEach { dependsOn(warnVoiceModel) }

dependencies {
    // androidx
    implementation("androidx.core:core-ktx:1.17.0") // 1.18.0 requires minSdk 23
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.autofill:autofill:1.3.0")
    implementation("androidx.viewpager2:viewpager2:1.1.0")

    // kotlin
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")

    // compose
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation(platform("androidx.compose:compose-bom:2025.11.01")) // newer requires minSdk 23
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    "debugNoMinifyImplementation"("androidx.compose.ui:ui-tooling")
    implementation("androidx.navigation:navigation-compose:2.9.8")
    implementation("sh.calvin.reorderable:reorderable:3.1.0") // for easier re-ordering
    implementation("com.github.skydoves:colorpicker-compose:1.1.3") // for user-defined colors, newer requires minSdk 23

    // voice activity detection
    implementation("com.github.gkonovalov.android-vad:webrtc:2.0.9")

    // test
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit")
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("androidx.test:runner:1.7.0")
    testImplementation("androidx.test:core:1.7.0")
}

