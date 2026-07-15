# Enregistreur de nuit

App Android personnelle : elle écoute pendant que tu dors et te montre le matin ce que tu as dit/fait pendant la nuit.

## Fonctionnement

- **Coucher** : bouton « Je dors » → service de premier plan qui écoute toute la nuit (notification persistante). Avertissement si le téléphone n'est pas branché.
- **Nuit** : enregistrement déclenché par le son. Le seuil suit le bruit de fond (plancher glissant ~5 min + marge réglable), chaque clip inclut ~5 s de pré-déclenchement. Le niveau sonore est agrégé par minute.
- **Matin** : arrêt automatique à l'heure choisie (ou bouton stop). Rapport de nuit : timeline des clips écoutables, favoris, graphe de bruit, stats (événements, durée bruyante, périodes agitées).
- **Rétention** : les clips non-favoris sont effacés après N jours (défaut 7) ; les stats sont conservées.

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
- `data/` — Room (sessions, clips, agrégats de bruit), DataStore (réglages).
- `cleanup/` — worker quotidien de rétention.
- `ui/` — Compose : Home, Rapport de nuit, Réglages.

Spécification complète : [SPEC.md](SPEC.md).
