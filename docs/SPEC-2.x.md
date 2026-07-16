# SPEC: Enregistreur de nuit 2.1 & 2.2
date: 2026-07-16   status: final

## Goal
2.1 « nuits lisibles » : moins de faux déclenchements à la capture, 7 catégories de sons, clips insignifiants repliés dans le rapport. 2.2 « données durables » : sauvegarde/restauration locale (zip) pour changer de téléphone sans rien perdre. Succès = le matin, le rapport ne montre que l'essentiel ; un nouveau téléphone récupère historique + favoris en 2 gestes.

## Context
2.0 en prod locale (tag v2.0, versionCode 2) : YAMNet TFLite embarqué (3 classes), historique 7/30 nuits, export clip, EN/FR, onboarding. Garantie absolue inchangée : **aucune permission INTERNET**. Détection actuelle : seuil = plancher glissant + marge (réglage existant) ; tout dépassement déclenche un clip → chocs brefs et respiration passent. Retour terrain : rapport noyé de clips « autre » sans intérêt. Catégorie = colonne TEXT sur clips (pas de migration Room nécessaire pour de nouvelles valeurs d'enum).

## Users & Scenarios
1. **Nuit propre (2.1)** : nuit normale avec draps/chocs/respiration → au matin, timeline montre ronflement/parole/toux/rire ; une ligne « N clips repliés » regroupe souffle/mouvement/très courts, dépliable d'un tap.
2. **Reclassement (2.1)** : premier lancement 2.1 → clips « autre » dont l'audio existe encore repassent dans le modèle avec les 7 classes.
3. **Changement de téléphone (2.2)** : Réglages → « Sauvegarder » → choisit l'emplacement du zip (SAF). Nouveau téléphone : installer l'app → Réglages → « Restaurer » → choisit le zip → confirmation « remplace tout » → historique complet + favoris écoutables.

## Functional Requirements — 2.1 (versionCode 3, versionName "2.1")
- FR-1 **Gate de capture** : déclenchement exige un son soutenu au-dessus du seuil pendant une durée minimale (défaut ~400 ms, constante testée unitairement) avec hystérésis ; le pre-roll conserve le début. Chocs brefs < durée → aucun clip. Réglage marge existant conservé tel quel.
- FR-2 **7 catégories** : ronflement, parole, toux/éternuement, rire, souffle/respiration, mouvement/frottement, autre. `YamnetMapping` étendu (AudioSet : Cough/Sneeze ; Laughter ; Breathing/Gasp/Wheeze ; Rustle/Thump…). Seuil de confiance inchangé, sous seuil → autre.
- FR-3 **Reclassement rétroactif** : au premier lancement 2.1 (flag DataStore one-shot), clips `category='other'` ou NULL avec audio présent → re-classifiés. Audio purgé → catégorie 2.0 conservée.
- FR-4 **Repli rapport** : clips catégorie souffle ou mouvement, OU durée < ~2 s, repliés sous une ligne « N clips repliés » dépliable. Favoris et incidents jamais repliés. Filtre par catégorie étendu aux 7 classes (rangée de chips scrollable).
- FR-5 **Historique lisible** : le graphe empilé regroupe {ronflement, parole, toux, rire} en couleurs distinctes + un segment « autre » agrégé (souffle+mouvement+autre+non classifié). Légende adaptée.
- FR-6 **i18n** : toutes nouvelles chaînes EN (défaut) + FR.

## Functional Requirements — 2.2 (versionCode 4, versionName "2.2")
- FR-7 **Export backup** : Réglages → « Sauvegarder les données » → `ACTION_CREATE_DOCUMENT` (zip). Contenu : export base (JSON : sessions, clips avec catégories/favoris, agrégats bruit, réglages) + fichiers audio des favoris + `manifest.json` (versions app/schéma, date). Écriture en streaming (jamais tout en RAM). Taille estimée affichée avant export.
- FR-8 **Import backup** : « Restaurer » → `ACTION_OPEN_DOCUMENT` → dialogue de confirmation explicite « remplace toutes les données actuelles » → import atomique : staging puis swap ; échec/zip corrompu → base locale intacte + message d'erreur. Manifest d'une version plus récente que l'app → refus clair.
- FR-9 **Chemins réécrits** : audio des favoris restauré dans `files/clips/`, `filePath` mis à jour ; clips non-favoris restaurés sans audio (comme après purge).
- FR-10 **Zéro permission nouvelle** : SAF uniquement, pas d'INTERNET, pas de permission stockage.

## Non-Functional Requirements
- NFR-1 : aucune permission INTERNET (manifest release vérifié à chaque release).
- NFR-2 : gate de capture = logique pure dans `SoundDetector` (ou équivalent), testée unitairement sans device.
- NFR-3 : classification toujours hors session active ; reclassement 2.1 en arrière-plan, n'allonge pas le démarrage perceptiblement.
- NFR-4 : backup streaming, pas de limite dure de taille ; restauration atomique.

## Edge Cases & Error Handling
- EC-1 : respiration continue au-dessus du seuil → la capture ne peut pas la filtrer sans risquer la parole faible → clip créé, catégorie « souffle », replié au rapport. C'est le filet.
- EC-2 : son légitime très court (cri bref) sous la durée minimale → perdu. Accepté (compromis choisi : « rater un peu, rapport propre »).
- EC-3 : reclassement — audio déjà purgé → catégorie existante conservée telle quelle, jamais NULL-ifiée.
- EC-4 : export — stockage plein / SAF échoue → message d'erreur, fichier partiel supprimé (rien d'orphelin).
- EC-5 : import — zip corrompu, incomplet ou schéma futur → refus AVANT toute écriture ; base intacte.
- EC-6 : restauration pendant qu'une session est active → bloquée (message « arrête la session d'abord »).
- EC-7 : nuits pré-2.1 dans l'historique regroupé → « autre » agrégé absorbe l'ancien « autre », aucune casse visuelle.

## Non-Goals
- Transcription (reste V3+), score de nuit (rejeté), réveil intelligent / widgets / Wear OS (plus tard).
- Cloud, auto-backup Android, fusion de bases à la restauration (remplacement intégral uniquement).
- Nouveau réglage de sensibilité exposé (la durée minimale est une constante ; la marge existante suffit côté réglages).

## Acceptance Criteria
- AC-1 (2.1) : `./gradlew test` vert avec nouveaux tests : gate durée soutenue + hystérésis (pics brefs ignorés, son soutenu déclenche, pre-roll intact) ; mapping 7 classes + seuil ; regroupement historique ; règle de repli (souffle/mouvement/<2 s, favoris exclus).
- AC-2 (2.1) : émulateur seedé : rapport affiche ligne « N clips repliés » dépliable, chips 7 catégories, historique regroupé lisible.
- AC-3 (2.1) : clip `other` avec audio → reclassé au premier lancement (vérifiable via sqlite `run-as`).
- AC-4 (2.2) : cycle complet sur émulateur : backup → wipe data (ou uninstall/reinstall) → restore → historique identique, favoris écoutables, non-favoris sans audio.
- AC-5 (2.2) : zip tronqué → restauration refusée, base intacte.
- AC-6 (chaque release) : `aapt2 dump permissions` sans INTERNET ni SCHEDULE_EXACT_ALARM ; `bundleRelease` vert ; versionCode 3 puis 4 ; store/ mis à jour (notes de version FR/EN, addendum PLAY_CONSOLE.md ; Data Safety inchangé).

## Priorities
must (2.1) : FR-1..FR-6   must (2.2) : FR-7..FR-10
later : transcription, réveil, widgets

## Open Questions
(aucune)
