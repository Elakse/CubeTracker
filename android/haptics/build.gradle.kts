// Tacto's engine: one motor, phrases with priorities, and a fallback for every kind of vibrator. Plain Java, no dependencies.
// Copied from Uaverse (dbf-app/tactoCore); this copy belongs to this app. Its sound half is never started here.
plugins { alias(libs.plugins.android.library) }

android {
    namespace = "studio.tacto.haptics"
    compileSdk = 36
    defaultConfig { minSdk = 33 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
