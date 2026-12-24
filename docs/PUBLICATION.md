# Signature et publication

## Clé de signature

La clé de publication **n'est jamais dans le dépôt** (`*.jks`, `*.keystore` et `keystore.properties` sont ignorés par git).

Créer une clé (une seule fois) :

```bash
scripts/create-keystore.sh            # crée fitcoach-release.jks et keystore.properties à la racine
```

Conservez la clé **et** son mot de passe en lieu sûr (gestionnaire de mots de passe + copie hors ligne).
Sans eux, il est impossible de publier une mise à jour de l'application déjà installée.

Avec Google Play, activez **Play App Signing** : Google conserve la clé de signature finale et votre clé devient une
clé d'importation, remplaçable en cas de perte.

## Compiler les versions de publication

```bash
./gradlew assembleRelease bundleRelease
```

- APK signé : `app/build/outputs/apk/release/app-release.apk`
- AAB (Google Play) : `app/build/outputs/bundle/release/app-release.aab`

La configuration de signature est lue, par ordre de priorité :
1. variables d'environnement `FITCOACH_KEYSTORE_FILE`, `FITCOACH_KEYSTORE_PASSWORD`, `FITCOACH_KEY_ALIAS`,
   `FITCOACH_KEY_PASSWORD` (pour une CI : stockez la clé encodée en base64 dans un secret) ;
2. fichier `keystore.properties` à la racine.

Sans l'une ou l'autre, la version de publication est produite **non signée** (c'est le cas dans la CI actuelle).

Vérifier une signature :

```bash
$ANDROID_HOME/build-tools/36.0.0/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

## Passer de la version de développement à la version signée

L'APK de développement (`app-debug.apk`) et l'APK signé utilisent le même identifiant d'application mais des clés
différentes : Android refuse de remplacer l'un par l'autre. Pour passer à la version signée :
1. dans l'application, exportez vos données si vous voulez les garder (Réglages → Exporter mes données) ;
2. désinstallez la version de développement ;
3. installez `app-release.apk`.

L'application ne propose pas encore d'importation : les données exportées restent consultables mais ne sont pas
rechargées automatiquement.

## Avant une publication sur Google Play

- [ ] Compléter `docs/CONFIDENTIALITE.md` (responsable, contact) et la publier à une adresse publique.
- [ ] Formulaire « Sécurité des données » : données de santé et de forme physique, collectées sur l'appareil,
      partagées uniquement avec le coach IA si l'utilisateur l'active, chiffrées, suppression possible.
- [ ] Déclaration Health Connect (autorisations `READ_RESTING_HEART_RATE`, `READ_SLEEP`) : justification d'usage
      et lien vers la politique de confidentialité.
- [ ] Captures d'écran : `app/build/screenshots` (générées par les tests).
- [ ] Tester l'APK signé sur au moins un vrai téléphone (voir « Vérifications manuelles » dans `docs/PHASES.md`).
