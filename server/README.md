# Serveur intermédiaire de l'assistant FitCoach AI

Ce petit service (Cloudflare Workers) est le **seul endroit où se trouve la clé d'API Anthropic**.
L'application Android ne contient aucun secret : elle envoie la conversation à ce serveur avec un
jeton d'accès que vous choisissez, et le serveur appelle Claude.

## Ce que fait le serveur (et ce qu'il ne fait pas)

- Vérifie le jeton d'accès de l'application (comparaison à temps constant) et limite le débit.
- Valide la conversation : rôles `user` / `assistant` seulement ; l'application ne peut ni changer la
  consigne système, ni le modèle, ni ajouter des outils.
- Appelle `claude-opus-5-5` avec la consigne et les outils définis ici (`src/prompt.ts`, `src/tools.ts`),
  le cache de prompt et le repli automatique en cas de refus de sécurité (`fallbacks: "default"`).
- **Ne stocke rien et ne journalise aucun contenu de conversation** (seulement des codes d'erreur).
- Les données de l'utilisateur restent sur le téléphone : l'assistant les obtient par des outils que
  l'application exécute localement, uniquement pour les catégories autorisées dans ses paramètres.

## Déployer (environ 10 minutes)

Prérequis : un compte Cloudflare (offre gratuite suffisante pour un usage personnel) et une clé d'API
Anthropic créée dans la Console Claude (https://platform.claude.com, section *API keys*), avec un plafond de
dépenses défini dans la Console.

```bash
cd server
npm ci
npx wrangler login                          # ouvre le navigateur pour se connecter à Cloudflare
npx wrangler secret put ANTHROPIC_API_KEY   # collez la clé quand demandé (jamais dans un fichier)
openssl rand -hex 32                        # génère un jeton d'accès pour l'application
npx wrangler secret put APP_ACCESS_TOKENS   # collez ce jeton (plusieurs : séparés par des virgules)
npx wrangler deploy                         # affiche l'adresse https://fitcoach-ai-assistant.<compte>.workers.dev
```

Dans l'application : **Paramètres → Assistant IA**, saisissez l'adresse affichée et le jeton d'accès, puis
choisissez les catégories de données que l'assistant peut consulter.

Vérification : `curl https://<adresse>/health` doit renvoyer `{"ok":true}`.

## Sécurité recommandée

- Définissez un **plafond de dépenses** dans la Console Anthropic.
- Ajoutez une **règle de limitation de débit** Cloudflare sur `/v1/assistant` (la limite intégrée de
  20 requêtes par minute et par jeton est propre à chaque instance du Worker).
- Pour révoquer un téléphone, retirez son jeton de `APP_ACCESS_TOKENS`.

## Développement

```bash
npm test            # tests (client Claude simulé : aucun appel réel, aucun coût)
npm run typecheck   # vérification des types
npx wrangler dev    # serveur local ; secrets locaux dans .dev.vars (ignoré par git)
```
