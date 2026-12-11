plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "dev.cm.monitor"
    compileSdk = 36
    defaultConfig {
        applicationId = "dev.cm.monitor"
        minSdk = 26
        targetSdk = 35
        versionCode = 156
        versionName = "0.1.156"
        // Сборка владельца: раздел обновлений и отчёты об ошибках включены.
        buildConfigField("boolean", "TESTER_BUILD", "false")
        // Отпечаток релизного сертификата (SHA-256). Это публичная информация:
        // по нему приложение проверяет подпись скачанного обновления и отказывается
        // ставить APK, подписанный другим ключом. Меняется только вместе с ключом.
        buildConfigField("String", "RELEASE_CERT_SHA256",
            "\"D8780E69D9F70EC5FFA5FBF11D6437CB5B612BDBCD5751CF10933212618FD2CD\"")
    }
    // Stable signing is opt-in; the keystore is never committed or uploaded.
    // GitHub Actions provisions CM_SIGNING_STORE_FILE from its encrypted secrets.
    val signingStore = System.getenv("CM_SIGNING_STORE_FILE")
    val signingStorePassword = System.getenv("CM_SIGNING_STORE_PASSWORD")
    val signingKeyPassword = System.getenv("CM_SIGNING_KEY_PASSWORD")
    val configured = listOf(signingStore, signingStorePassword, signingKeyPassword).count { !it.isNullOrBlank() }
    require(configured == 0 || configured == 3) { "Incomplete CM signing configuration" }
    if (configured == 3) {
        signingConfigs {
            create("cmStable") {
                storeFile = file(signingStore!!)
                storePassword = signingStorePassword!!
                // Наш постоянный ключ — PKCS12 с одним псевдонимом `cm`.
                storeType = "PKCS12"
                keyAlias = "cm"
                keyPassword = signingKeyPassword!!
            }
        }
        buildTypes {
            getByName("debug") {
                signingConfig = signingConfigs.getByName("cmStable")
            }
        }
    }
    // Opt-in parallel debug install for disposable UI tests. Normal APK ID is unchanged.
    if (System.getenv("CM_UI_SANDBOX") == "1") {
        buildTypes.getByName("debug").applicationIdSuffix = ".sandbox"
    }
    // Сборка для тестеров (`assemblePilot`): свой идентификатор, поэтому её данные
    // никогда не смешаются с установкой владельца, и в ней выключен канал
    // владельца — проверка обновлений и отчёты об ошибках в его репозиторий.
    // Имя типа не может начинаться с «test»: так требует AGP.
    buildTypes {
        create("pilot") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".pilot"
            versionNameSuffix = "-pilot"
            matchingFallbacks += listOf("debug")
            buildConfigField("boolean", "TESTER_BUILD", "true")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    // Сборка для тестеров переиспользует заглушку из release: тестовых панелей
    // и мок-данных в APK для тестера быть не должно.
    sourceSets {
        getByName("pilot") { java.srcDir("src/release/java") }
    }
    packaging {
        resources {
            pickFirsts += setOf("META-INF/LICENSE.md", "META-INF/NOTICE.md")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.03.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.core:core:1.17.0")
    implementation("com.hierynomus:sshj:0.41.2")
    implementation("org.bouncycastle:bcprov-jdk18on:1.86")
    implementation("org.bouncycastle:bcutil-jdk18on:1.86")
    implementation("org.bouncycastle:bcpkix-jdk18on:1.86")
    testImplementation("junit:junit:4.13.2")
    // Настоящий org.json для JVM-тестов: в android.jar это заглушка без реализации.
    testImplementation("org.json:json:20240303")
}

