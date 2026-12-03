import org.cyclonedx.gradle.CyclonedxDirectTask
import org.cyclonedx.model.Component

plugins {
 alias(libs.plugins.android)
 alias(libs.plugins.kotlin)
 alias(libs.plugins.compose)
 alias(libs.plugins.cyclonedx)
}

val auroraVersionName = "0.1.0-" + (System.getenv("GITHUB_SHA")?.take(8) ?: "local")
val signingNames = listOf("ANDROID_KEYSTORE_B64", "ANDROID_KEYSTORE_PASSWORD", "ANDROID_KEY_ALIAS", "ANDROID_KEY_PASSWORD", "ANDROID_RELEASE_CERT_SHA256")
val signingValues = signingNames.associateWith { System.getenv(it).orEmpty() }
val privateSigning = signingValues.values.all { it.isNotBlank() }
require(privateSigning || signingValues.values.all { it.isBlank() }) { "Incomplete release signing configuration" }
android {
 namespace = "dev.aurora.connect"
 compileSdk = 35
 defaultConfig {
  applicationId = "dev.aurora.connect"
  minSdk = 29
  targetSdk = 35
  versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toInt()?.let { 1000000 + it } ?: 1)
  versionName = auroraVersionName
  val devCertificate = rootProject.file("android/dev-cert.sha256").readText().trim()
  buildConfigField("String", "DEV_CERT_SHA256", "\"$devCertificate\"")
  buildConfigField("String", "RELEASE_CERT_SHA256", "\"${signingValues["ANDROID_RELEASE_CERT_SHA256"].orEmpty()}\"")
  buildConfigField("String", "UPDATE_CHANNEL", "\"dev\"")
 }
 signingConfigs {
  create("dev") {
   storeFile = rootProject.file("build/aurora-dev.jks")
   storePassword = "aurora-dev-public"
   keyAlias = "aurora-dev"
   keyPassword = "aurora-dev-public"
  }
  if (privateSigning) {
   create("privateRelease") {
    storeFile = rootProject.file("build/aurora-release.jks")
    storePassword = signingValues.getValue("ANDROID_KEYSTORE_PASSWORD")
    keyAlias = signingValues.getValue("ANDROID_KEY_ALIAS")
    keyPassword = signingValues.getValue("ANDROID_KEY_PASSWORD")
   }
  }
 }
 buildTypes {
  getByName("release") {
   signingConfig = signingConfigs.getByName(if (privateSigning) "privateRelease" else "dev")
   buildConfigField("String", "UPDATE_CHANNEL", if (privateSigning) "\"release\"" else "\"dev\"")
  }
  getByName("debug") { signingConfig = signingConfigs.getByName("dev") }
 }
 buildFeatures { compose = true; buildConfig = true }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
dependencies {
 implementation("com.journeyapps:zxing-android-embedded:4.3.0")
 implementation(platform(libs.compose.bom))
 implementation(libs.material3)
 implementation(libs.activity)
 implementation(libs.wireguard)
 implementation(libs.work.runtime)
 testImplementation(libs.junit)
 testImplementation("org.json:json:20250107")
}

tasks.named<CyclonedxDirectTask>("cyclonedxDirectBom") {
 includeConfigs = listOf("releaseRuntimeClasspath")
 failOnUnresolvedDependencies = true
 projectType = Component.Type.APPLICATION
 componentName = "Aurora Connect"
 componentVersion = auroraVersionName
}