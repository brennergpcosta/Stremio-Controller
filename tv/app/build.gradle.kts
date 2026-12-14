plugins {
    id("com.android.application")
}

// Versão: a da tag (-PappVersion=1.2.3); sem tag, uma versão de desenvolvimento
val appVersion = providers.gradleProperty("appVersion").getOrElse("0.0.0-dev")
val appCode = appVersion.substringBefore('-').split('.').map { it.toInt() }
    .let { (a, b, c) -> a * 10000 + b * 100 + c }.coerceAtLeast(1)

// Assinatura: sempre a mesma chave (segredos do GitHub), para a atualização instalar por cima.
// Sem ela (cópias do repositório, testes), usa a chave de debug.
val keystore: String? = System.getenv("TV_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }

android {
    namespace = "io.github.brennergpcosta.stremiocontroller.tv"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.brennergpcosta.stremiocontroller.tv"
        minSdk = 24
        targetSdk = 35
        versionCode = appCode
        versionName = appVersion
    }

    signingConfigs {
        if (keystore != null) create("fixed") {
            storeFile = file(keystore)
            storeType = "pkcs12"
            storePassword = System.getenv("TV_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("TV_KEY_ALIAS")
            keyPassword = System.getenv("TV_KEYSTORE_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (keystore != null) "fixed" else "debug")
        }
    }

    buildFeatures { buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // A página do celular é a mesma do programa do PC (fonte única em pc/web)
    sourceSets.getByName("main").assets.srcDir("../../pc/web")
}

dependencies {
    implementation("com.google.zxing:core:3.5.3")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
