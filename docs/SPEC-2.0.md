# SPEC: Enregistreur de nuit 2.0
date: 2026-07-16   status: final

## Goal
Version 2.0 publique de l'app : comprendre ses nuits dans la durée (historique multi-nuits croisé avec la nature des sons — ronflement / parole / autre), sortir un clip de l'app (partage, Downloads), et ouvrir l'app à un public non francophone (EN + onboarding). Succès = en ouvrant l'Historique, l'utilisateur voit en < 30 s l'évolution de ses nuits sur le mois, catégorie de son comprise.

## Context
V1 fonctionnelle publiée en 1.0 sur Play (tag v1.0) : détection sonore, clips M4A, rapport de nuit, rétention (clips non-favoris purgés après N jours, stats conservées). Kotlin pur, Compose/M3, Room, DataStore, WorkManager, Media3. **Garantie inchangée et absolue : aucune permission INTERNET** — tout modèle ML est embarqué dans l'app. Compte Play : mises à jour = incrément versionCode, pas de nouveau test fermé requis.

## Users & Scenarios
1. **Historique** : depuis Home, l'utilisateur ouvre l'écran Historique : liste des nuits + graphes semaine/mois (événements, durée bruyante) + courbes par catégorie (ex. minutes de ronflement/nuit). Une nuit cliquée ouvre son rapport existant.
2. **Rapport enrichi** : à l'ouverture du rapport, les clips non encore classifiés le sont (badges avec état de chargement le temps du calcul). Chaque clip porte un badge ronflement/parole/autre ; la timeline est filtrable par catégorie.
3. **Export** : sur un clip du rapport : bouton partager (share sheet) ou « enregistrer dans Downloads ». Le fichier exporté est lisible hors de l'app.
4. **Nouvel utilisateur** : premier lancement → onboarding 2-3 écrans (comment ça marche, promesse 100 % local, conseils téléphone branché) ; la disclosure micro formelle reste le dialogue existant au premier « Je dors » (exigence policy, non remplacée). App en EN si langue système non française.

## Functional Requirements
- FR-1 : Écran Historique : liste des nuits (date, résumé) + graphes agrégés semaine/mois depuis les stats Room existantes ; navigation vers le rapport d'une nuit.
- FR-2 : Historique croisé : courbes/compteurs par catégorie de son (min. ronflement par nuit, etc.) quand les catégories existent.
- FR-3 : Classification on-device de chaque clip en 3 classes {ronflement, parole, autre} via modèle audio léger embarqué dans l'APK (YAMNet TFLite, ~4-5 Mo). Score sous seuil de confiance → « autre ».
- FR-4 : Déclencheurs de classification : (a) ouverture du rapport d'une nuit non classifiée ; (b) ouverture de l'Historique → classification des nuits non classifiées dont l'audio existe encore ; (c) **filet** : le worker de rétention classifie tout clip juste avant de le purger ; (d) migration one-shot au premier lancement 2.0 : classifie les clips encore présents.
- FR-5 : Catégorie persistée en Room sur le clip (survit à la purge de l'audio, comme les stats).
- FR-6 : Badges de catégorie sur la timeline du rapport + filtre par catégorie.
- FR-7 : Export clip : share sheet via FileProvider + copie dans Downloads via MediaStore (aucune permission stockage), nom horodaté, collision → suffixe.
- FR-8 : Traduction EN complète : `values/` = EN (défaut international), `values-fr/` = FR ; notifications et disclosure comprises.
- FR-9 : Onboarding premier lancement (2-3 pages, skippable, flag DataStore) ; ne remplace pas la disclosure micro.
- FR-10 : Fiche store mise à jour : listing EN + FR, nouvelles captures montrant Historique et badges ; `versionCode 2`, `versionName "2.0"`.

## Non-Functional Requirements
- NFR-1 : Aucune permission INTERNET (inchangé, vérifié sur le manifest release). Modèle embarqué, pas de téléchargement.
- NFR-2 : Classification hors session nocturne uniquement (jamais pendant l'enregistrement) ; batch d'une nuit ≲ 30 s sur appareil milieu de gamme.
- NFR-3 : Taille app après ajout du modèle ≲ +10 Mo.

## Edge Cases & Error Handling
- EC-1 : Clip purgé avant toute ouverture → catégorie déjà persistée par le filet du worker (FR-4c) ; jamais de trou post-2.0.
- EC-2 : Clips pré-2.0 déjà purgés → « non classifié » ; l'Historique tolère les nuits partiellement/non classifiées (affiche les volumes globaux, courbes catégorie absentes).
- EC-3 : Confiance modèle faible ou audio illisible/corrompu → catégorie « autre » (jamais de crash, jamais de blocage du rapport).
- EC-4 : Rapport ouvert pendant la classification → badges en état de chargement, remplis au fil de l'eau ; échec silencieux → « autre ».
- EC-5 : Export vers Downloads échoue (stockage plein) → snackbar d'erreur, rien de partiel.
- EC-6 : Historique vide (première nuit pas encore faite) → état vide explicite avec invitation à lancer une session.
- EC-7 : Langue système ni FR ni EN → EN.

## Non-Goals
- Transcription speech-to-text (reste V3+).
- Export zip d'une nuit complète.
- Permission INTERNET / téléchargement de modèle / cloud.
- Wear OS, widgets, monétisation.

## Acceptance Criteria
- AC-1 : `./gradlew test` vert, avec nouveaux tests : agrégats Historique (semaine/mois), mapping label→3 classes + seuil de confiance, nommage/collision export.
- AC-2 : Manifest release : toujours ni `INTERNET` ni `SCHEDULE_EXACT_ALARM` (`aapt2 dump permissions`).
- AC-3 : Émulateur, données démo seedées (seeder debug existant, étendu multi-nuits) : Historique affiche liste + graphes + courbes par catégorie ; rapport affiche badges après classification à l'ouverture.
- AC-4 : Export : clip partagé via share sheet et copie présente dans Downloads, lisibles hors app.
- AC-5 : Langue système EN → toute l'UI en anglais (Home, rapport, réglages, notification, disclosure).
- AC-6 : Worker de rétention : clip non-favori expiré ET non classifié → catégorie persistée en base puis audio supprimé (test unitaire ou instrumenté).
- AC-7 : `bundleRelease` vert, `versionCode 2 / versionName "2.0"`, taille AAB ≤ +10 Mo vs 1.0.

## Priorities
must : FR-1, FR-7, FR-8, FR-9, FR-10 (historique global, export, EN, onboarding, release)
should : FR-2..FR-6 (classification + croisé — glisse en 2.1 si le chantier dérape ; l'Historique global sort quand même)
later : transcription, zip, widgets

## Open Questions
(aucune)
