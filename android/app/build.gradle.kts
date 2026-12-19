plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
val releaseStore=System.getenv("NOVA_ANDROID_KEYSTORE")
val releasePassword=System.getenv("NOVA_ANDROID_SIGNING_PASSWORD")
android {
    namespace = "io.nova.controller"
    compileSdk = 35
    defaultConfig {
        applicationId = providers.gradleProperty("novaApplicationId").getOrElse("io.nova.controller")
        minSdk = 26; targetSdk = 35; versionCode = 9; versionName = "0.3.0-beta.7"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        val updateUrl=providers.gradleProperty("novaUpdateManifestUrl").getOrElse("https://nova-vknaidu-07s-projects.vercel.app/downloads/latest.json")
        require(updateUrl.isEmpty() || (updateUrl.startsWith("https://") && updateUrl.none {it=='\"' || it=='\\' || it.isWhitespace()})) {"Update manifest must be an HTTPS URL"}
        buildConfigField("String","UPDATE_MANIFEST_URL","\"$updateUrl\"")
    }
    signingConfigs {
        if(!releaseStore.isNullOrBlank() && !releasePassword.isNullOrBlank())create("publicRelease") {
            storeFile=file(releaseStore);storePassword=releasePassword;keyAlias="nova-release";keyPassword=releasePassword
        }
    }
    buildTypes {
        getByName("release") {
            isDebuggable=false
            isMinifyEnabled=false
            if(signingConfigs.findByName("publicRelease")!=null)signingConfig=signingConfigs.getByName("publicRelease")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    sourceSets.getByName("test").resources.srcDir("../../contracts")
    sourceSets.getByName("test").resources.srcDir("../../presets")
}
val verifyReleaseSigning=tasks.register("verifyPublicReleaseSigning") {
    doLast {check(!releaseStore.isNullOrBlank() && !releasePassword.isNullOrBlank()) {"Use scripts/build-public-apk.ps1 to build a signed distributable APK."}}
}
tasks.matching {it.name=="preReleaseBuild"}.configureEach {dependsOn(verifyReleaseSigning)}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {systemProperty("novaRepoRoot",rootProject.projectDir.parentFile.absolutePath)}
