import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

/**
 * Signature de publication, jamais dans le dépôt. Source, par ordre de priorité :
 * 1. variables d'environnement FITCOACH_KEYSTORE_FILE, FITCOACH_KEYSTORE_PASSWORD, FITCOACH_KEY_ALIAS, FITCOACH_KEY_PASSWORD (CI) ;
 * 2. fichier keystore.properties à la racine (storeFile, storePassword, keyAlias, keyPassword ; ignoré par git).
 * Sans l'un ou l'autre, la release est produite non signée.
 */
val releaseSigning: Map<String, String>? = run {
    val env = System.getenv()
    if (!env["FITCOACH_KEYSTORE_FILE"].isNullOrBlank()) {
        mapOf(
            "storeFile" to env.getValue("FITCOACH_KEYSTORE_FILE"),
            "storePassword" to env["FITCOACH_KEYSTORE_PASSWORD"].orEmpty(),
            "keyAlias" to env["FITCOACH_KEY_ALIAS"].orEmpty(),
            "keyPassword" to env["FITCOACH_KEY_PASSWORD"].orEmpty(),
        )
    } else {
        val f = rootProject.file("keystore.properties")
        if (!f.exists()) null else Properties().apply { f.inputStream().use(::load) }
            .let { p -> listOf("storeFile", "storePassword", "keyAlias", "keyPassword").associateWith { p.getProperty(it).orEmpty() } }
    }
}

android {
    namespace = "com.fitcoach.ai"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.fitcoach.ai"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        releaseSigning?.let { cfg ->
            create("release") {
                storeFile = rootProject.file(cfg.getValue("storeFile"))
                storePassword = cfg.getValue("storePassword")
                keyAlias = cfg.getValue("keyAlias")
                keyPassword = cfg.getValue("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:datastore"))
    implementation(project(":core:data"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material3.navigation.suite)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.hilt.android)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.navigation.compose)
    ksp(libs.hilt.compiler)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.hilt.android.testing)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.okhttp.mockwebserver)
    kspTest(libs.hilt.compiler)
}

// Les tests JVM (Robolectric) s'exécutent sur la variante debug, qui embarque
// le manifeste de test Compose. La release est validée par la compilation R8 et lint.
androidComponents {
    beforeVariants(selector().withBuildType("release")) {
        (it as com.android.build.api.variant.HasHostTestsBuilder).hostTests
            .getValue(com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE).enable = false
    }
}
