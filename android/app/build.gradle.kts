import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.elakse.cube"
    compileSdk = 36

    defaultConfig {
        // Permanent: changing it makes Android treat the app as a different one.
        applicationId = "com.elakse.cube"
        minSdk = 33
        targetSdk = 36
        versionCode = 8
        versionName = "1.6.1"
        // Where the cloud is (cloud/README.md). Empty, the app shows no trace of accounts: gradlew -PqboCloud=https://...
        buildConfigField("String", "CLOUD", "\"${providers.gradleProperty("qboCloud").getOrElse("")}\"")
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Personal install, signed with this computer's debug key.
            signingConfig = signingConfigs.getByName("debug")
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
    androidResources { noCompress += listOf("bin", "webp") }
    lint { checkReleaseBuilds = false }
}

// The pictures of the ranks belong to the web app, which renders them. Each build takes the ones that are there.
abstract class RankPictures @Inject constructor(private val files: FileSystemOperations) : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.NAME_ONLY) abstract val pictures: ConfigurableFileCollection
    @get:OutputDirectory abstract val output: DirectoryProperty
    @TaskAction fun copy() { files.sync { from(pictures) { into("ranks") }; into(output) } }
}
val rankPictures = tasks.register<RankPictures>("rankPictures") { pictures.from(rootProject.fileTree("../CT/assets/ranks") { include("*.webp") }) }
androidComponents { onVariants { it.sources.assets?.addGeneratedSourceDirectory(rankPictures, RankPictures::output) } }

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":core"))
    implementation(project(":haptics"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.video)
    implementation(libs.camera.view)
    implementation(libs.media3.transformer)
    implementation(libs.media3.effect)
    implementation(libs.media3.common)
}
