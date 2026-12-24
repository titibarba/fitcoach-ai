#!/usr/bin/env bash
# Crée une clé de signature de publication et le fichier keystore.properties (tous deux ignorés par git).
# Usage : scripts/create-keystore.sh [dossier_de_sortie]
# Conservez la clé et les mots de passe en lieu sûr (gestionnaire de mots de passe + copie hors ligne) :
# sans eux, vous ne pourrez plus publier de mise à jour de l'application.
set -euo pipefail
out="${1:-$(cd "$(dirname "$0")/.." && pwd)}"
store="$out/fitcoach-release.jks"
[ -e "$store" ] && { echo "La clé existe déjà : $store" >&2; exit 1; }
pass="$(head -c 32 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 28)"
keytool -genkeypair -v -keystore "$store" -storetype PKCS12 -alias fitcoach \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -storepass "$pass" -keypass "$pass" -dname "CN=FitCoach AI, C=CA" >/dev/null
umask 077
cat > "$out/keystore.properties" <<PROPS
storeFile=$store
storePassword=$pass
keyAlias=fitcoach
keyPassword=$pass
PROPS
echo "Clé créée : $store"
echo "Configuration : $out/keystore.properties (mot de passe inclus, ne le partagez pas)"
