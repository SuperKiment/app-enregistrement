# Guide Play Console — Enregistreur de nuit

Parcours complet, dans l'ordre, avec les réponses exactes à copier. Compte développeur **personnel récent** (créé après nov. 2023) : le passage en production exige d'abord un **test fermé avec au moins 12 testeurs pendant 14 jours** (voir étape 8).

---

## 0. Prérequis (à faire une fois)

- [ ] Compte développeur Google Play actif (frais uniques de 25 $, vérification d'identité incluse).
- [ ] `store/privacy-policy.html` hébergé sur ton site → noter l'URL publique.
- [ ] **Sauvegarder le keystore** : `~/keystores/nightrecorder-upload.jks` + `keystore.properties` (racine du projet, contient les mots de passe). Copie-les dans un gestionnaire de mots de passe ou un stockage chiffré. Perdre la clé d'upload se répare (reset via Google), mais c'est long.
- [ ] AAB construit : `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`.

## 1. Créer l'application

Play Console → **Créer une application** :
- Nom : `Enregistreur de nuit`
- Langue par défaut : `Français (France)`
- Type : **Application** · Tarif : **Gratuite**
- Cocher les déclarations (règles du développeur, lois d'exportation US).

## 2. Fiche du Play Store

**Croissance → Fiche du Play Store → Fiche principale** — textes dans `store/listing-fr.md`. Assets :
- Icône : `store/icon-512.png` (512×512 PNG)
- Image de présentation : `store/feature-graphic-1024x500.png` (1024×500)
- Captures téléphone : `store/screenshots/` (min. 2, fournis 4)

## 3. Questionnaires « Contenu de l'application »

**Surveiller et gérer → Contenu de l'application**. Réponses :

### Politique de confidentialité
- URL : *(ton URL vers privacy-policy.html)*

### Accès à l'application
- « Toutes les fonctionnalités sont disponibles sans conditions d'accès particulières » (pas de login).

### Annonces
- « Non, l'application ne contient pas d'annonces ».

### Classification du contenu (questionnaire IARC)
- Catégorie : **Utilitaire, productivité, communication ou autre**
- Violence / sexualité / langage / substances / jeux d'argent : **Non** partout
- Interaction utilisateurs en ligne : **Non** · Partage de position : **Non** · Achats numériques : **Non**
- Résultat attendu : PEGI 3 / Tous publics.

### Public cible et contenu
- Tranche d'âge : **18 ans et plus** uniquement.
- « L'application attire-t-elle les enfants ? » : **Non**.

### Sécurité des données (Data Safety) — le formulaire clé
- « Votre application collecte-t-elle ou partage-t-elle l'un des types de données utilisateur requis ? » : **Non**.
  - Justification (si demandée / à retenir) : les enregistrements audio sont traités et stockés **uniquement sur l'appareil**, jamais transmis. La définition Google de « collecte » = données envoyées hors de l'appareil ; le traitement 100 % on-device avec stockage local est explicitement exclu. L'application n'a pas la permission `INTERNET`.
- Le badge affichera « Aucune donnée collectée ou partagée ». Ne rien déclarer d'autre.

### Applis gouvernementales / actualités / santé
- Non partout. (Ce n'est pas une application médicale : elle n'établit aucun diagnostic.)

## 4. Déclarations de permissions sensibles

Lors de l'upload de l'AAB (ou dans Contenu de l'application → « Autorisations sensibles ») :

### Service de premier plan MICROPHONE (targetSdk ≥ 34, obligatoire)
- Type déclaré : `microphone`
- Justification (à copier) :

> L'unique fonctionnalité de l'application est d'enregistrer l'utilisateur pendant son sommeil, à sa demande explicite. L'utilisateur démarre manuellement une « session de nuit » (bouton « Je dors ») après une divulgation en application et l'octroi de la permission micro. Le service de premier plan capte le micro toute la nuit, écran éteint, avec une notification persistante comportant un bouton d'arrêt. L'enregistrement n'a lieu que lorsqu'un son dépasse le bruit de fond. Les clips sont stockés uniquement sur l'appareil (aucune permission INTERNET) et supprimés automatiquement. Sans service de premier plan de type microphone, la fonctionnalité principale (enregistrer pendant que l'utilisateur dort, application en arrière-plan) est impossible.

- **Vidéo de démonstration exigée** : courte vidéo (écran filmé ou screen-record, ~30-60 s, non répertoriée sur YouTube) montrant : ouverture de l'app → dialog de divulgation → permission micro → « Je dors » → notification persistante visible → arrêt → rapport de nuit avec un clip lu. À tourner sur ton téléphone ; mettre le lien YouTube dans le champ prévu.

### RECORD_AUDIO
- Pas de déclaration séparée dans Play Console, mais la review vérifie la « prominent disclosure » : c'est le dialog « Enregistrement pendant le sommeil » au premier « Je dors » (déjà dans l'app) + la mention dans la fiche store. Rien à faire de plus.

## 5. Pays et tarification

- **Production → Pays/régions** : au minimum la France ; « tous les pays » est acceptable (app FR-only pour l'instant).
- Gratuite, sans achats intégrés.

## 6. Premier upload — piste de test interne (optionnel mais conseillé)

**Test → Test interne** : créer une release, uploader `app-release.aab`.
- Accepter **Play App Signing** (Google détient la clé de signature de l'app ; notre keystore n'est que la clé d'upload — c'est le réglage recommandé).
- Notes de version : `Première version.`
- Ajouter ton e-mail comme testeur → lien d'installation immédiat, pour valider l'app signée par Play sur ton téléphone.

## 7. Test fermé (obligatoire avant production)

**Test → Test fermé → créer une piste** :
- Uploader la même release (ou la promouvoir depuis le test interne).
- Créer une liste d'e-mails avec **≥ 12 testeurs** (proches, collègues…). Chacun doit **accepter l'invitation ET installer l'app**.
- Exigence Google : **12 testeurs restés inscrits en continu pendant les 14 derniers jours** avant de pouvoir demander la production.
- Pendant les 14 jours : demander aux testeurs de lancer l'app au moins une fois ; toi, faire de vraies nuits pour vérifier le comportement réel (batterie, OEM kill, précision de l'arrêt auto).

## 8. Demande d'accès production

Après 14 jours : **Tableau de bord → Demander l'accès à la production**. Formulaire (questions sur le test) — réponses honnêtes :
- Testeurs recrutés dans l'entourage ; retours collectés directement.
- Améliorations apportées suite au test (en citer une ou deux réelles).
- L'app est prête car testée sur des nuits complètes en conditions réelles.

Puis **Production → créer une release** → promouvoir l'AAB → envoyer en review. Review d'une app micro/sommeil : compter de quelques jours à ~2 semaines.

## 9. Après publication

- Chaque mise à jour : incrémenter `versionCode` (+1) et `versionName` dans `app/build.gradle.kts`, `./gradlew bundleRelease`, uploader.
- Surveiller **Android vitals** (crashes, ANR) dans Play Console.
- Deadline API : les mises à jour devront cibler l'API exigée par Google chaque année (le 31 août 2026, cible requise = API 36 pour les updates ; prévoir le bump `targetSdk`).

---

## Mise à jour 2.0 (2026-07)

La 2.0 (`versionCode 2`) ajoute : écran Historique, détection ronflement/parole/autre **on-device** (modèle TFLite embarqué dans l'APK), export de clips, app bilingue EN/FR, onboarding. À faire dans la console :

1. **Release** : uploader le nouvel AAB sur la piste en cours (test fermé ou production selon l'avancement). Notes de version FR/EN :
   - FR : `Historique multi-nuits, détection ronflement/parole sur l'appareil, export de clips, application disponible en anglais.`
   - EN : `Multi-night history, on-device snoring/speech detection, clip export, app now available in English.`
2. **Fiche store** : ajouter la langue **en-US** (textes : `listing-en.md`), mettre à jour la description FR (`listing-fr.md`), remplacer les captures (`screenshots/01…06`, mêmes fichiers pour FR et EN).
3. **Déclarations inchangées** : aucune nouvelle permission ; la classification est locale → **Data Safety reste « aucune donnée collectée »** (la justification on-device couvre aussi le modèle embarqué). La déclaration foreground service microphone reste valable telle quelle.
4. Rien d'autre à re-remplir : questionnaires de contenu, IARC et policy ne changent pas.

---

## Mise à jour 2.1 (2026-07)

La 2.1 (`versionCode 3`) : moins de faux déclenchements (durée minimale de son soutenu avant enregistrement), 7 catégories de sons (toux, rire, souffle, mouvement en plus), bruits mineurs repliés dans le rapport. À faire dans la console :

1. **Release** : uploader le nouvel AAB. Notes de version :
   - FR : `Moins de faux déclenchements, 7 types de sons détectés (toux, rire…), les bruits mineurs sont repliés dans le rapport.`
   - EN : `Fewer false triggers, 7 sound types detected (cough, laughter…), minor noises are now collapsed in the report.`
2. **Fiche store** : descriptions FR/EN mises à jour (`listing-fr.md` / `listing-en.md`), captures 02-rapport et 03-historique remplacées (`screenshots/`).
3. **Déclarations inchangées** : aucune nouvelle permission, classification toujours locale → rien à re-remplir.

---

## Mise à jour 2.2 (2026-07)

La 2.2 (`versionCode 4`) : sauvegarde/restauration locale (zip choisi via le sélecteur de fichiers système ; historique complet + audio des favoris). À faire dans la console :

1. **Release** : uploader le nouvel AAB. Notes de version :
   - FR : `Sauvegarde et restauration locales : emporte ton historique et tes clips favoris sur un nouveau téléphone.`
   - EN : `Local backup and restore: bring your history and favorite clips to a new phone.`
2. **Déclarations inchangées** : aucune nouvelle permission (sélecteur de fichiers système = zéro permission), aucun réseau → **Data Safety reste « aucune donnée collectée »** ; l'export est déclenché manuellement par l'utilisateur vers un emplacement qu'il choisit.
3. Fiche store : bullet sauvegarde ajouté aux descriptions (`listing-fr.md` / `listing-en.md`), capture 05-reglages remplacée.

---

## Checklist actions humaines (rien de bloquant côté code)

- [ ] Héberger `privacy-policy.html`, noter l'URL
- [ ] Sauvegarder keystore + mots de passe
- [ ] Tourner la vidéo démo (étape 4) et l'uploader en non-répertorié
- [ ] Recruter ≥ 12 testeurs (e-mails Google)
- [ ] 14 jours de test fermé
- [ ] Remplir les formulaires ci-dessus dans l'ordre
