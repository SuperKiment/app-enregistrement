# SPEC: Enregistreur de nuit (Android)
date: 2026-07-15   status: final

## Goal
Application Android personnelle qui écoute pendant le sommeil de l'utilisateur et lui présente le matin ce qu'il a dit/fait pendant la nuit : timeline d'événements sonores écoutables + statistiques de la nuit. Succès = au réveil, en < 1 minute, l'utilisateur voit et écoute tous les moments bruyants de sa nuit.

## Context
Projet greenfield. Kotlin Android pur (minSdk 26), Jetpack Compose / Material 3. Aucun backend, aucune permission réseau — données 100 % locales (contenu sensible : paroles pendant le sommeil). KMP/iOS et Flutter écartés (V1 Android seul, migration KMP possible plus tard).

## Users & Scenarios
1. **Coucher** : l'utilisateur ouvre l'app, appuie sur « Je dors ». Si le téléphone n'est pas branché, avertissement. Un service de premier plan écoute toute la nuit (notification persistante).
2. **Nuit** : quand le son dépasse le seuil (plancher glissant + marge), un clip audio est sauvegardé, incluant ~5 s de pré-déclenchement, jusqu'au retour au calme. Le niveau sonore est agrégé par minute pour les stats.
3. **Matin** : arrêt automatique à l'heure limite (ou bouton stop). L'utilisateur ouvre le rapport de nuit : timeline horodatée des clips (lecture inline, mise en favori), graphe du bruit, compteurs (événements, durée bruyante, périodes agitées).
4. **Rétention** : les stats sont conservées indéfiniment ; les clips audio non-favoris sont supprimés automatiquement après N jours (défaut 7).

## Functional Requirements
- FR-1 : Démarrage manuel de session (bouton), arrêt manuel ou automatique à une heure limite configurable.
- FR-2 : Enregistrement déclenché par le son : seuil = plancher de bruit glissant (fenêtre ~5 min) + marge (défaut +12 dB) ; fin de clip par hystérésis (~3 s sous le seuil).
- FR-3 : Chaque clip inclut ~5 s de pré-déclenchement (buffer circulaire RAM).
- FR-4 : Clips encodés AAC/M4A dans le stockage privé de l'app, horodatés.
- FR-5 : Agrégats de bruit par minute (dBFS moyen/max) persistés pour le graphe et les stats.
- FR-6 : Rapport de nuit : timeline cliquable, lecteur audio inline, favoris, graphe de bruit, compteurs.
- FR-7 : Suppression automatique quotidienne des clips non-favoris plus vieux que N jours ; stats conservées.
- FR-8 : Avertissement au démarrage de session si téléphone non branché.
- FR-9 : Écran réglages : heure d'arrêt auto, jours de rétention, marge de seuil.

## Non-Functional Requirements
- NFR-1 : Aucune permission INTERNET ; données uniquement locales.
- NFR-2 : Service de premier plan type microphone, fiable 8 h+ (WakeLock partiel, exempt de Doze via foreground service).
- NFR-3 : Stockage maîtrisé : détection sonore (pas d'enregistrement continu) + rétention.

## Edge Cases & Error Handling
- EC-1 : Stockage plein (< ~200 Mo libres) en pleine nuit → la détection et les stats continuent, la sauvegarde audio s'arrête, incident marqué sur la timeline du matin.
- EC-2 : Erreur micro (AudioRecord invalide) → même comportement dégradé qu'EC-1 + incident.
- EC-3 : Bruit de fond qui évolue (ventilateur, pluie) → le plancher glissant s'adapte en continu, pas de recalibration par à-coups.
- EC-4 : Session jamais arrêtée manuellement → arrêt auto à l'heure limite : timer en mémoire du service (exact, WakeLock actif) + alarme inexacte en filet si le process meurt (précision ± quelques minutes dans ce cas). Pas de `SCHEDULE_EXACT_ALARM` (permission restreinte par la policy Play).
- EC-5 : Permission micro refusée → écran Home bloque le démarrage avec explication et lien réglages système.
- EC-6 : Kill du process par le système → service `START_STICKY`, session rouverte ou clôturée proprement au redémarrage.

## Non-Goals
- Transcription speech-to-text (V2).
- Export/partage de clips (V2).
- Vidéo, capteurs de mouvement, sync cloud, iOS.

## Acceptance Criteria
- AC-1 : `./gradlew assembleDebug` et `./gradlew test` passent.
- AC-2 : Tests unitaires SoundDetector : silence → aucun déclenchement ; pic isolé → un clip ; montée lente du bruit de fond → seuil suit, pas de faux positif ; retour au calme 3 s → clip clos.
- AC-3 : Sur appareil : session lancée, son produit → clip présent dans le rapport avec heure correcte et pré-roll audible.
- AC-4 : Favori persiste après redémarrage de l'app ; clip non-favori de plus de N jours supprimé par le worker.
- AC-5 : Aucune permission INTERNET dans le manifest mergé.

## Priorities
must: FR-1..FR-8   should: FR-9   later: transcription, export

## V2 — Publication Google Play (2026-07)
Objectif : publier la V1 fonctionnelle sur le Play Store (production publique). Aucune nouvelle fonctionnalité.
- FR-V2-1 : Divulgation claire (« prominent disclosure ») avant le premier accès micro, persistée, avec refus possible.
- FR-V2-2 : Arrêt auto sans `SCHEDULE_EXACT_ALARM` (voir EC-4 révisé).
- FR-V2-3 : Build release signé (keystore d'upload hors repo, `keystore.properties` gitignoré), minifié R8, AAB.
- FR-V2-4 : Icônes définitives : adaptive icon + couche monochrome, icône de notification dédiée.
- FR-V2-5 : Livrables store dans `store/` : privacy-policy.html (FR/EN), icône 512, feature graphic, screenshots, textes de fiche, guide Play Console (`PLAY_CONSOLE.md`).
- AC-V2-1 : `./gradlew test` et `./gradlew bundleRelease` verts ; APK release signé.
- AC-V2-2 : Manifest release : ni `INTERNET` ni `SCHEDULE_EXACT_ALARM`.
- AC-V2-3 : Smoke test de l'APK release (R8) sur émulateur : disclosure → session → rapport.
- Hors code : test fermé Play de 14 jours avec ≥ 12 testeurs requis avant production (compte perso récent).

## 2.0 — Historique, classification des sons, export, EN (2026-07)
Spécification complète : [docs/SPEC-2.0.md](docs/SPEC-2.0.md).

## 2.1 / 2.2 — Faux positifs, 7 catégories, sauvegarde locale (2026-07)
Spécification complète : [docs/SPEC-2.x.md](docs/SPEC-2.x.md).

## Open Questions
(aucune)
