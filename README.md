# FitCoach AI

[![Android CI](https://github.com/titibarba/fitcoach-ai/actions/workflows/android.yml/badge.svg)](https://github.com/titibarba/fitcoach-ai/actions/workflows/android.yml)

Application Android native de coaching sportif personnalisé (Kotlin, Jetpack Compose, Material 3).

**État : phase 6 terminée** — profil, bibliothèque de 153 exercices, moteur de programmation, calendrier, rappels, suivi de séance en direct, historique et statistiques. Voir [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)
pour l'architecture et la feuille de route, et [`docs/PHASES.md`](docs/PHASES.md) pour le suivi des phases.

## Prérequis

- JDK 17 ou plus récent (testé avec JDK 21)
- Android SDK : plateforme 35, build-tools 35 (Android Studio Ladybug ou plus récent)
- Appareil Android 8.0 (API 26) ou plus récent

## Compiler

```bash
./gradlew assembleDebug          # APK installable : app/build/outputs/apk/debug/app-debug.apk
./gradlew test                   # tests unitaires et tests d'interface (Robolectric, sans émulateur)
./gradlew lint                   # analyse statique
./gradlew bundleRelease          # AAB : app/build/outputs/bundle/release/app-release.aab (non signé)
```

Si Maven Central est inaccessible pour Robolectric dans votre environnement :
`./gradlew test -ProbolectricRepoUrl=https://maven-central.storage-download.googleapis.com/maven2`

Le test `ScreenCaptureTest` génère des captures réelles des écrans dans `app/build/screenshots/`.

## Catalogue d'exercices

Le contenu est décrit dans `tools/exercise_catalog/*.py` (format compact commenté). Après modification :
```bash
python3 tools/exercise_catalog/generate.py   # valide et régénère core/data/src/main/assets/exercise_catalog.json
```
Incrémentez `CATALOG_VERSION` dans `generate.py` pour que l'application mette à jour sa base.

## Intégration continue

Chaque envoi sur GitHub déclenche `.github/workflows/android.yml` : tests, lint, APK de debug, build release
et AAB. L'APK de debug est téléchargeable dans l'onglet **Actions** (artefact `fitcoach-ai-debug-apk`).

## Installer sur un téléphone

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
ou copiez l'APK sur le téléphone et autorisez « Installer des applications inconnues ».

La signature de la version release (keystore, `keystore.properties`) sera configurée en phase 10.
