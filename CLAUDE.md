# Bulle — notes pour Claude Code

Appli Android (Kotlin, Jetpack Compose, minSdk 31, targetSdk 36), téléphone cible Honor Magic7 Pro sous MagicOS.
Commentaires, chaînes et commits en français. Version dans `VERSION` (X.Y.Z), historique dans `CHANGELOG.md`.

## Build et release
- Vérification : `./gradlew assembleRelease lint testDebugUnitTest` (le SDK local se déclare dans `local.properties`, ignoré par git).
- `.github/workflows/build.yml` ne fait qu'appeler `Karelisio/ci-android/.github/workflows/android.yml@main` (logique commune aux applis, à modifier là-bas). Ne pas renommer le fichier : `github.run_number` = versionCode.
- PR : tests, lint et APK signé en parallèle, puis check requis `android / valide` ; si tout est vert, artefact `apk-<git rev-parse HEAD^{tree}>` (14 jours). Doc seule (README, `docs/`, `.claude/`) : pas de build, check vert. CHANGELOG.md compte comme du code.
- main : release publiée si le tag `vVERSION` est absent (incrémenter `VERSION` + CHANGELOG avant la fusion) ; l'APK de la PR au même tree est repris sans Gradle, sinon build complet. Signature injectée par le workflow (`android.injected.signing.*`), vérifiée identique à la dernière release.
- Cache Gradle de main régénéré par le job « cache gradle » (lundi et jeudi, ou fichiers Gradle modifiés).

## Volet — réglages rapides (`modules/volet/qs`)
- Une tuile implémente `QsTile` ; le toucher passe par `ToggleChooser` (ACTION > DIRECT > SHIZUKU > GRANT > PANEL > SETTINGS), exécuté par `QsToggler`.
- Inscrire une tuile dans `QsTileRegistry.all` ; `defaultOrder` seulement si elle doit apparaître d'emblée (sinon l'utilisateur l'ajoute depuis `TileEditor`).
- `isSupported` faux = tuile masquée dans l'éditeur (matériel ou appli absents).
- Commandes shell privilégiées via `ShizukuShell.run` (null = échec → repli). Réglages non publics illisibles directement (targetSdk 36) : relire via `settings get` Shizuku.
- État affiché = état observé (diffusions, `settingsState`, `keyState`), jamais supposé.
- Tuiles façon MagicOS : `MagicOsTiles.kt`. Lanceurs d'applis : `LaunchTile`. Tuiles à clé MagicOS inconnue : `DetectableTile`/`KeyTile` (clé = `TileKeys.get(context, id) ?: defaultKey`), retrouvée par l'assistant de détection (`modules/volet/settings/KeyDetection*.kt`, différence de `settings list` via `SettingsDiff`).
- Échec d'une action de tuile : `QsToggler` appelle `onFail` (vibration `Reject`).
- Minuteur de Bulle : `modules/focus` (`ActionType.TIMER`) ; `modules/countdown` est un compte à rebours d'événements.

## Délégation
- Collecte : délègue le texte des pages web et les recherches simples à haiku-collecte, les extraits de code et les recherches croisées à sonnet-recherche ; Explore seulement pour situer vite un fichier. En parallèle quand les tâches sont indépendantes. Pour un détail ponctuel, fais-le toi-même.
- Réfléchir, résumer, interpréter, comparer, décider ou écrire du code : tu le gardes, sur Opus (en mode orchestrateur, l'écriture va à des sous-agents Opus que tu relis, avec la collecte déjà faite dans leur brief).
- Ce qu'ils renvoient est un matériau brut, jamais la réponse finale : vérifie toi-même les chiffres importants.
- En cas de doute, tu gardes la tâche.
- Les agents de `.claude/agents/` ne sont chargés qu'au démarrage d'une session : créés en cours de route, passer par `general-purpose` avec leur modèle et leur consigne.
