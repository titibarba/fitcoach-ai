plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

subprojects {
    tasks.withType<Test>().configureEach {
        maxHeapSize = "2g"
        // Détail complet des échecs dans la sortie (utile pour diagnostiquer l'intégration continue).
        testLogging {
            events("failed")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            showStandardStreams = false
        }
        // Facultatif : dépôt Maven alternatif pour les images Android de Robolectric
        // (ex. -ProbolectricRepoUrl=https://maven-central.storage-download.googleapis.com/maven2).
        providers.gradleProperty("robolectricRepoUrl").orNull?.let {
            systemProperty("robolectric.dependency.repo.url", it)
        }
    }
}
