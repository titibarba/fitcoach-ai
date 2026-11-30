pluginManagement {
    repositories {
        google()
        // Miroir officiel de Maven Central hébergé par Google (contenu identique),
        // placé avant mavenCentral() pour les environnements où repo.maven.apache.org est limité.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
    resolutionStrategy {
        eachPlugin {
            // Le marqueur du plugin Hilt n'est publié que sur le portail Gradle :
            // on résout directement l'artefact Maven pour ne dépendre que de google()/mavenCentral().
            if (requested.id.id == "com.google.dagger.hilt.android") {
                useModule("com.google.dagger:hilt-android-gradle-plugin:${requested.version}")
            }
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Miroir officiel de Maven Central hébergé par Google (contenu identique),
        // placé avant mavenCentral() pour les environnements où repo.maven.apache.org est limité.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "FitCoachAI"

include(":app")
include(":core:model")
include(":core:designsystem")
include(":core:datastore")
include(":core:database")
include(":core:data")
include(":core:engine")
