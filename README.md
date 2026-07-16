# Enregistreur de nuit

App Android personnelle : elle écoute pendant que tu dors et te montre le matin ce que tu as dit/fait pendant la nuit.

## Fonctionnement

- **Coucher** : bouton « Je dors » → service de premier plan qui écoute toute la nuit (notification persistante). Avertissement si le téléphone n'est pas branché.
- **Nuit** : enregistrement déclenché par le son. Le seuil suit le bruit de fond (plancher glissant ~5 min + marge réglable), chaque clip inclut ~5 s de pré-déclenchement. Le niveau sonore est agrégé par minute.
- **Matin** : arrêt automatique à l'heure choisie (ou bouton stop). Rapport de nuit : timeline des clips écoutables, favoris, graphe de bruit, stats (événements, durée bruyante, périodes agitées).
- **Catégories (2.0, étendues en 2.1)** : chaque clip est étiqueté ronflement / parole / toux / rire / souffle / mouvement / autre par un modèle audio local (YAMNet TFLite embarqué, aucun réseau). Classification à l'ouverture du rapport ou de l'historique, filet dans le worker de rétention avant purge.
- **Rapport lisible (2.1)** : déclenchement seulement après ~400 ms de son soutenu (les chocs brefs ne créent plus de clip) ; les bruits mineurs (souffle, mouvement) sont repliés sous une ligne dépliable.
- **Historique (2.0)** : tendances sur 7/30 nuits — événements par nuit, minutes bruyantes par type de son.
- **Export (2.0)** : partage d'un clip (share sheet) ou copie dans Téléchargements (API 29+).
- **Rétention** : les clips non-favoris sont effacés après N jours (défaut 7) ; les stats (et catégories) sont conservées.
- **Sauvegarde (2.2)** : export zip (historique complet + audio des favoris) via le sélecteur de fichiers système, restauration sur un nouveau téléphone (remplace tout, atomique). Zéro permission supplémentaire.
- **Langues** : anglais (défaut) et français ; onboarding au premier lancement.

## Confidentialité

100 % local. Aucune permission réseau (`INTERNET` absent du manifest) : rien ne quitte le téléphone.

## Build

```bash
./gradlew assembleDebug   # APK : app/build/outputs/apk/debug/app-debug.apk
./gradlew test            # tests unitaires (détecteur sonore, buffer pre-roll, arrêt auto)
```

Prérequis : JDK 17+, Android SDK (compileSdk 35). `minSdk 26` (Android 8+).

## Publication (Google Play)

```bash
./gradlew bundleRelease   # AAB signé : app/build/outputs/bundle/release/app-release.aab
```

- Signature : clé d'upload dans `~/keystores/nightrecorder-upload.jks`, référencée par
  `keystore.properties` à la racine (gitignoré — **à sauvegarder avec ses mots de passe**).
  Sans ce fichier, le build release n'est pas signé.
- Fiche store, politique de confidentialité, captures et guide pas-à-pas des formulaires
  Play Console : dossier [`store/`](store/), notamment [`store/PLAY_CONSOLE.md`](store/PLAY_CONSOLE.md).
- Mise à jour : incrémenter `versionCode` (+1) et `versionName` dans `app/build.gradle.kts`.

## Architecture

- `audio/` — capture micro (`AudioEngine`), détection (`SoundDetector`), pre-roll (`PreRollBuffer`), encodage AAC (`ClipWriter`), service de session (`NightRecordingService`).
- `classify/` — décodage M4A→PCM (`AudioDecoder`), YAMNet TFLite (`ClipClassifier`), réduction 521 classes→3 (`YamnetMapping`), orchestration (`ClassificationRepository`).
- `data/` — Room (sessions, clips + catégorie, agrégats de bruit), DataStore (réglages), agrégats historiques (`NightSummaries`).
- `export/` — partage et copie vers Downloads (`ClipExporter`).
- `backup/` — sauvegarde/restauration zip (`BackupFormat`, `BackupWriter`, `BackupReader`).
- `cleanup/` — worker quotidien de rétention (classifie avant de purger).
- `ui/` — Compose : Onboarding, Home, Rapport de nuit, Historique, Réglages.

Spécifications : [SPEC.md](SPEC.md) (V1), [docs/SPEC-2.0.md](docs/SPEC-2.0.md) (2.0), [docs/SPEC-2.x.md](docs/SPEC-2.x.md) (2.1/2.2).
