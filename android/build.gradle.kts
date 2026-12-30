plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// The project lives in a synced folder (OneDrive). Build output goes to a local
// one, so thousands of temporary files are never uploaded or locked mid-build.
val localBuild: String? = System.getenv("CUBE_BUILD_DIR")
if (localBuild != null) allprojects {
    layout.buildDirectory.set(file("$localBuild/${if (path == ":") "root" else name}"))
}
