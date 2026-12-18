# MyCar — carnet d'entretien de véhicules (application Android)

Application Android qui embarque la page du carnet (`app/src/main/assets/www/index.html`) dans une WebView.
Aucune donnée n'est envoyée sur internet. L'application déclare **trois permissions** : deux pour les rappels (afficher des
notifications sur Android 13 et plus, reprogrammer la vérification quotidienne après un redémarrage du téléphone) et **internet**,
utilisé seulement avec un contrat d'électricité Tempo (voir « Contrat Tempo » ci-dessous).

## Contrat Tempo : couleurs et prix lus sur internet

Avec un contrat Tempo (Paramètres > Recharge électrique à la maison), l'utilisateur n'a rien à saisir :
- heures creuses fixes de 22 h à 6 h, jour Tempo de 6 h à 6 h ;
- **couleur du jour et du lendemain** : lue d'abord auprès d'EDF (service utilisé par la page Tempo de particulier.edf.fr),
  sinon auprès de RTE via Jour Tempo (`jourtempo.fr/api/v1/tempo.json`, historique depuis 2014 dans `tempo-historique.csv`),
  sinon auprès de Selectra (`selectra.info/energie/api/tempo`). Toutes les 30 minutes au plus tant qu'une couleur manque, et pour la date
  d'une recharge dont la couleur n'est pas connue ;
- **prix** : grille officielle du tarif réglementé (CRE), relue chaque semaine dans `jourtempo.fr/api/v1/trve-historique.csv`.
  Chaque recharge prend la grille en vigueur à sa date ; une copie des grilles depuis février 2021 est intégrée à la page pour le hors ligne ;
- les couleurs et grilles relues sont enregistrées avec les données sans compter comme une modification du carnet ;
- désactivable (« Couleur du jour et du lendemain par internet »), et prix saisis à la main possibles (« Prix officiels automatiques » décoché).

Côté Android, seule la classe `OnlineFetch` ouvre une connexion : requêtes GET en HTTPS vers ces trois hôtes et ces chemins uniquement,
sans suivre les redirections, réponse limitée à 2 Mo. La page elle-même ne charge rien depuis internet (`MainActivity` refuse toute
requête http/https qui ne vise pas les fichiers de l'application). Konsist vérifie ces deux points.

Version actuelle : **1.3** (`versionCode` 4), visible dans le menu « Plus » > « À propos ».
L'application est livrée **vide** : chaque utilisateur ajoute ses propres véhicules, et ses données restent sur son téléphone.

## Compiler et installer (Android Studio)

1. **Ouvrir** le dossier `MyCar` (File > Open). Android Studio télécharge Gradle 8.9 et les bibliothèques, attendez la fin de « Sync ».
   Prérequis : Android Studio Ladybug (2024.2) ou plus récent ; le JDK 17 fourni avec Android Studio suffit.
2. **Sur ton téléphone** : Paramètres > À propos > appuyer 7 fois sur « Numéro de build », puis activer « Débogage USB » dans Options pour les développeurs. Brancher le téléphone en USB et accepter l'autorisation.
3. Cliquer sur **Run ▶** : l'app s'installe et se lance.
4. **Pour obtenir un fichier APK** à copier ou envoyer : *Build > Build Bundle(s) / APK(s) > Build APK(s)*, puis « locate ».
   Le fichier est `app/build/outputs/apk/debug/app-debug.apk`. Pour l'installer à la main, autoriser « Installer des applications inconnues » pour l'application qui ouvre le fichier.

## Premier lancement

Au premier démarrage, un écran d'accueil propose d'**ajouter un véhicule** (assistant constructeur → modèle → génération → année → motorisation)
ou de **restaurer une sauvegarde** (.zip ou .json). La page ne contient aucune donnée de véhicule (une règle Konsist le vérifie).
Ensuite, **tout est enregistré automatiquement** dans le stockage privé de l'app, une demi-seconde après chaque modification (entretien, plein, suppression, réglage…) et encore une fois quand on quitte l'appli : un discret « ✓ Enregistré » s'affiche en haut de l'écran. Il n'y a donc plus de bouton « Enregistrer » dans l'appli ; il n'apparaît que dans la version navigateur (fichier HTML ouvert sur un PC), où le navigateur exige un clic pour réécrire le fichier.

Dans le stockage privé de l'application :
- `mycar_data.json` : les données ;
- `mycar_data.json.bak` : la version précédente ;
- `backups/mycar_AAAA-MM-JJ.json` : un instantané par jour, 14 jours conservés ;
- `backups/avant-maj_AAAA-MM-JJ_vX-vY.json` : une copie faite au premier lancement de chaque nouvelle version, 5 conservées ;
- `app_version.txt` : la dernière version lancée (sert à repérer une mise à jour) ;
- un fichier illisible est mis de côté sous `mycar_data.corrupt-….json`, jamais supprimé ;
- `factures/` : les photos et PDF de factures, un fichier chacun (la page ne garde que leur nom, ce qui allège `mycar_data.json`) ;
- `reminders_plan.json` et `reminders_state.json` : le plan des rappels calculé par la page et les rappels déjà notifiés ;
- `autosave.json` : le dossier choisi pour la sauvegarde automatique.

Une facture n'est jamais supprimée tant qu'une donnée (actuelle, précédente ou copie de sécurité) y fait encore référence.
Les données d'une version précédente (photos intégrées au fichier) sont converties toutes seules au premier lancement.

## Thèmes de couleur

- Cinq thèmes, chacun en mode sombre et en mode clair : **Néon** (noir profond, bleu électrique, rouge néon — thème par défaut, en sombre),
  **Aubergine et or**, **Marron et lavande**, **Jaune et violet** et **Classique** (le bleu ardoise des premières versions).
- Choix dans « Plus » > « Paramètres » > « Apparence » ; le bouton soleil / lune de l'en-tête bascule entre sombre et clair.
  Le choix est enregistré avec les données (réglages `theme` et `mode`) et ne compte pas comme une modification du carnet.
- Toutes les couleurs de la page sont des variables CSS (`--c-slate-*`, `--c-blue-*`, `--c-red-*`…, feuille `<style id="mycar-themes">`) :
  un thème ne fait que redéfinir ces variables. Le rouge reste réservé aux opérations dépassées dans chaque thème.
- Les barres du téléphone (heure en haut, navigation en bas) prennent la couleur de l'en-tête et du bas de l'appli (pont `setSystemBars`,
  logique pure `BarColors`), et l'appli s'en souvient au démarrage suivant.

## Affichage sur téléphone

- Sous 1024 px de large (téléphones, petites tablettes) : **barre de navigation en bas** (Historique, À venir avec le nombre d'échéances dépassées, Carburant, Stats)
  et **bouton d'action** au-dessus (« Nouvel entretien », ou « Nouveau plein » dans Carburant). Les deux s'effacent quand le clavier est ouvert sur un champ de la page.
  Au-delà de 1024 px, les onglets restent en haut de la page.
- Le kilométrage se met à jour depuis la carte **Kilométrage compteur** (bouton « Mettre à jour le kilométrage »).
- Les tableaux (historique, pleins, dépenses par année) deviennent des cartes sous 768 px : rien ne glisse horizontalement.
- Le test `webtests/layout.test.js` vérifie chaque onglet et chaque fenêtre de 320 à 1024 px, avec des textes volontairement très longs.
- Une fenêtre ouverte depuis une autre (lexique depuis une recharge, confirmation de suppression depuis un entretien…) passe toujours au-dessus ;
  le bouton retour d'Android ferme la fenêtre du dessus, puis revient à l'onglet Historique, puis quitte. La page revient à l'endroit où elle était après une fenêtre.
- Les messages s'affichent au-dessus du bouton d'action et ne prennent pas le toucher.
- Taille de police d'Android : la WebView agrandit le texte (jusqu'à 200 %) ; cartes, tableaux et boutons des fenêtres passent à la ligne au lieu de sortir de l'écran.

## Ajout d'un véhicule

- **Date de 1re mise en circulation** (facultative, case B de la carte grise) : le premier contrôle technique est calculé
  (dans les 6 mois avant les 4 ans du véhicule) tant qu'aucun CT n'est saisi, et la **garantie constructeur** (durée en mois, limite en km)
  devient une garantie suivie comme les autres (rappel 30 jours avant la fin).
- **Historique** : « je saisirai plus tard », « tout l'entretien a été fait à l'achat » (date + km d'achat : toutes les échéances partent de là,
  sauf le CT), ou « derniers entretiens connus » (une ligne par opération, chacune facultative ; les lignes de même date et même km
  forment un seul entretien). Ces entretiens de départ ont un coût de 0 € et la mention `startup`.

## Coûts et prix

- **Prix dans le formulaire d'entretien** : chaque case cochée (opération, « Restauration / réparation », « Changement de moteur ») affiche son champ « Prix ».
  Dès qu'un prix est saisi, le montant total se calcule tout seul (somme des prix + « Autres frais » éventuels) ; sans aucun prix, on saisit simplement le montant global de la facture.
  Chaque prix compte dans sa catégorie des statistiques et dans le prix de l'opération (lignes `costLines` de l'entretien).
- **Changement de moteur** : kilométrage du moteur installé, nom, garantie en mois (0 = aucune, sinon ajoutée aux Garanties avec son rappel),
  suivi du kilométrage du moteur à côté du compteur (comme `profile.swap`, relié à l'entretien), et question « tout ce qui touche au moteur a-t-il été refait ? » :
  oui = toutes les opérations du moteur sont cochées et repartent de ce jour ; non = on coche ce qui a été fait. Supprimer l'entretien retire le suivi et la garantie.
- **Prix affiché sur une échéance**, dans cet ordre : la fourchette saisie dans la périodicité (« Votre fourchette ») ;
  sinon les montants réellement payés pour cette opération (lignes détaillées, ou facture ne portant que sur elle : « D'après vos factures (n) ») ;
  sinon une estimation ajustée au gabarit du modèle (citadine × 0,75, compacte × 0,85, familiale ou SUV × 1, monospace × 1,05, utilitaire × 1,1).
  Vider les deux champs de prix de la périodicité rend le calcul automatique.

## Frais à venir (option des Paramètres)

- **Case « Frais à venir »** dans les Paramètres : décochée par défaut, valable pour toute l'application, avec l'horizon du budget (6, 12 ou 24 mois, 12 par défaut).
  Cochée, une carte apparaît en haut de l'écran « À venir » : la mensualité à mettre de côté (« ≈ 35 € par mois »), le total qu'elle couvre, un graphique des dépenses mois par mois et un bouton « Voir le détail ».
  Décochée, la carte, la fenêtre de détail et les boutons « Renseigner le prix » disparaissent ; les prix saisis restent enregistrés et reviennent si on recoche.
- **Montants** : ceux des cartes d'échéance (votre fourchette, sinon vos factures, sinon l'estimation du gabarit), au milieu de la fourchette. Aucun nouveau prix n'est inventé.
  Une opération sans prix n'est jamais comptée à 0 € : elle est signalée (carte, détail, et carte de l'opération) avec un bouton « Renseigner le prix » qui ouvre la périodicité. Les opérations sans dernière intervention enregistrée n'ont pas d'échéance : elles sont signalées « suivi non démarré » et non comptées.
- **Dates** : l'échéance en durée, ou celle en kilomètres convertie en date selon votre rythme de roulage (celui du kilométrage estimé) si elle arrive avant. Une échéance dépassée est comptée « dès maintenant ». L'horizon s'arrête à la fin d'un mois entier (12 mois depuis décembre 2026 : jusqu'à fin novembre 2027), pour que chaque barre du graphique soit un vrai mois. « Simuler un futur trajet » ne modifie pas le budget. Les freins suivis par leur usure ne sont pas comptés une seconde fois via « Disques et plaquettes ». Les cycles suivants sont comptés tant qu'ils tombent dans l'horizon (une vidange annuelle compte deux fois sur 24 mois). L'usure des freins compte à son seuil d'alerte.
- **Mensualité** = total du budget ÷ nombre de mois, arrondie à l'euro supérieur : les à-coups sont lissés sur la période. Le panneau « Budget » de l'onglet Stats (dépenses passées) n'est pas modifié ; le réglage s'appelle `budget` dans les données.
- Tests : `webtests/budget.test.js`.

## Sauvegarde automatique

« Plus » > « Paramètres » > « Sauvegarde automatique » > **Choisir le dossier** (par exemple Documents/MyCar).
Une fois par jour où les données changent, l'application y écrit `MyCar_sauvegarde_AAAA-MM-JJ.zip` (données + factures) et garde les 10 plus récents.
Le rappel « pensez à sauvegarder » ne s'affiche plus tant qu'elle fonctionne. Selon les téléphones, Google Drive n'est pas proposé dans ce choix de dossier :
choisir un dossier du téléphone, puis le synchroniser si besoin avec l'application Drive. « Sauvegarder maintenant » et « Arrêter » sont au même endroit.

## Kilométrage estimé du jour

Entre deux relevés, l'app fait avancer le compteur selon la moyenne des 12 derniers mois de relevés (entretiens, pleins, freins, compteur).
L'estimation est affichée « ≈ … km, estimé » et sert aux pourcentages, aux alertes et à l'usure des freins.
Un vrai relevé reprend toujours la main : s'il est plus bas que l'estimation, les pourcentages liés aux km baissent, ceux liés à la date ne changent pas.
Il faut au moins 30 jours d'historique pour estimer. Réglage : « Plus » > « Paramètres » > « Kilométrage du jour ».

## Notifications

La page calcule un plan de rappels à chaque enregistrement : entretiens proches ou dépassés (même seuil que la bannière), usure des freins à 80 %,
fin de garantie (30 jours avant) et relevé du compteur (aucun relevé depuis 30 jours). Android réveille l'app chaque jour vers 9 h
(`ReminderReceiver`) ; seuls les rappels nouveaux sont affichés, et un rappel non traité revient au bout de 7 jours (30 jours pour le relevé du compteur).
Après l'ajout du premier véhicule (ou au premier lancement de la version 1.1 pour un carnet existant), Android 13 et plus demande l'autorisation une fois. Tout se règle dans « Plus » > « Paramètres » > « Notifications »
(case principale et une case par type de rappel).

## Fichiers exportés

Menu « Plus » : sauvegarde complète, export CSV, calendrier (.ics) et copie HTML ouvrent le sélecteur « Enregistrer sous » d'Android. On peut choisir Téléchargements, Documents ou Google Drive.
La **sauvegarde complète** est un `.zip` daté (`mycar_sauvegarde.json` + dossier `factures/`) ; elle n'est notée comme faite qu'une fois le fichier réellement écrit
(choix annulé = rien n'est noté). « Restaurer une sauvegarde » accepte ce `.zip` comme les anciens `.json`. Dans un navigateur, la sauvegarde reste un `.json`.
**Active la sauvegarde automatique ou fais régulièrement une sauvegarde complète** : désinstaller l'application efface ses données.
Le dossier PDF et « Imprimer / Exporter PDF » passent par le menu d'impression d'Android (« Enregistrer au format PDF »).
Les photos de factures utilisent l'appareil photo ou la galerie ; les PDF s'ouvrent dans l'application PDF du téléphone.

## Mises à jour sans perte de données

Les données ne sont jamais dans la page ni dans l'APK : elles vivent dans le stockage privé de l'application, qu'une mise à jour installée
**par-dessus** l'ancienne version conserve. Protections en place :
- **copie avant mise à jour** : au premier lancement d'une nouvelle version, `DataStore.protectBeforeUpdate` copie les données avant que la page ne les relise ;
- **restauration** : « Plus » > « À propos » > « Copies de sécurité » liste les copies quotidiennes et avant mise à jour, avec un bouton « Restaurer »
  (les données remplacées restent récupérables : elles deviennent la version précédente) ;
- **format versionné** : la page enregistre `schemaVersion` (constante `DATA_SCHEMA_VERSION`). Des données d'une version plus récente
  (retour à une ancienne version, import d'une sauvegarde plus récente) sont affichées avec un bandeau mais **jamais réenregistrées** ;
- **changement de téléphone** : la sauvegarde Google inclut `mycar_data.json` (sans les factures, pour rester sous la limite de 25 Mo par application) ;
  le transfert d'appareil inclut aussi le dossier `factures/` (règles `res/xml/backup_rules.xml` et `data_extraction_rules.xml`, vérifiées par Konsist).
  Pour tout retrouver à coup sûr, le plus simple reste la sauvegarde complète (.zip) ou automatique.

À chaque nouvelle version :
1. Augmenter `versionCode` (+1) et `versionName` dans `app/build.gradle.kts`. Android refuse d'installer une version plus ancienne.
2. Ne jamais changer `applicationId` (`fr.mycar.app`) : ce serait une autre application, sans les données.
3. Signer avec **la même clé** (voir plus bas).
4. Si la structure des données change : augmenter `DATA_SCHEMA_VERSION` dans la page et ajouter l'étape correspondante dans `DATA_MIGRATIONS`
   (format n → n + 1). Ne jamais supprimer ni renommer un champ sans le reprendre dans une migration.
5. Tester en installant la nouvelle version par-dessus l'ancienne, avec des données réelles, puis vérifier « À propos » (copie avant mise à jour présente).

## Important : toujours signer avec la même clé

Android refuse d'installer une mise à jour signée avec une autre clé que l'ancienne version ; il faut alors désinstaller, ce qui **efface les données**.
Dès que l'application est partagée, il faut une clé à soi, gardée précieusement :
- créer une clé : *Build > Generate Signed App Bundle / APK > Create new…*, puis créer à la racine du projet un fichier `keystore.properties` :

```
storeFile=mycar.jks
storePassword=…
keyAlias=…
keyPassword=…
```

Le build l'utilise automatiquement. Le fichier est ignoré par Git : ne le publie jamais.
**Sauvegarde le fichier `.jks` et ses mots de passe hors de l'ordinateur** (clé USB, coffre de mots de passe) : sans eux, plus aucune mise à jour
ne pourra s'installer par-dessus chez les utilisateurs.
Ne partage pas les APK construits par GitHub Actions sans clé configurée : chaque machine de CI signe avec une clé de debug différente.

## Partager l'application

1. Avec `keystore.properties` en place, construire l'APK de release : *Build > Build Bundle(s) / APK(s) > Build APK(s)* en variante `release`,
   ou bouton **Release** de la fenêtre MyCar CI. Fichier : `app/build/outputs/apk/release/app-release.apk`.
   GitHub Actions construit aussi cette release à chaque push (artefact « MyCar-apk-release », signé seulement si les secrets de clé sont configurés).
2. Envoyer ce fichier. Chez l'utilisateur : autoriser « Installer des applications inconnues » pour l'application qui l'ouvre.
3. Pour une mise à jour, renvoyer le nouvel APK : il s'installe par-dessus, les données restent.

Pour partager le **code source**, ne pas inclure `local.properties` (chemin de ton SDK, avec ton nom d'utilisateur Windows),
`keystore.properties`, le fichier `.jks`, ni les dossiers `.idea/`, `.gradle/` et `build/`.

## CI : la fenêtre « MyCar CI » (double-clic)

Double-clique sur **`MyCar-CI.cmd`** (à la racine du projet) : une fenêtre s'ouvre.
Elle trouve toute seule le JDK d'Android Studio et lance Gradle étape par étape, avec un voyant par étape et le journal en direct.

| Étape | Outil | Commande Gradle |
|---|---|---|
| 1. Compilation (Kotlin) | Kotlin | `:app:compileDebugKotlin` |
| 2. Style | ktlint | `ktlintCheck` (ou `ktlintFormat` + `ktlintCheck`) |
| 3. Qualité | Detekt | `detekt` |
| 4. Android Lint | Lint | `:app:lintDebug` |
| 5. Tests unitaires | JUnit | `:app:testDebugUnitTest` |
| 6. Couverture | Kover (seuil 80 %) | `:app:koverVerify` |
| 7. Build complet | APK debug | `:app:assembleDebug` |
| 8. Architecture | Konsist | `:konsist:test` |
| 9. Tests de la page | Node.js + jsdom, mise en page avec Chrome ou Edge | `webTests` (Node.js 22.22 / 24.15 ou plus récent ; s'il manque, une copie portable de Node.js 24 est téléchargée une fois depuis nodejs.org, vérifiée par SHA-256) |
| 10. Release | R8 + signature | `:app:assembleRelease` (case décochée par défaut) |

- **Arrêter au premier échec** : mode CI stricte. Sinon toutes les étapes tournent et le bilan liste celles qui ont échoué.
- **Corriger le style automatiquement** : lance `ktlintFormat` avant le contrôle (coché par défaut en local, jamais sur GitHub).
- **Release** : lance les étapes cochées puis l'étape 10. Sans `keystore.properties`, l'APK n'est pas signé et la fenêtre te prévient.
- **Ouvrir le dossier des rapports** : ouvre `app\build\reports` (Lint, Detekt, tests, Kover…).
- Tes choix (étapes cochées, dossier) sont mémorisés dans `%APPDATA%\MyCarCI\settings.json`.
- Si la fenêtre ne s'ouvre pas : clic droit sur `tools\MyCarCI.ps1` > Exécuter avec PowerShell pour voir l'erreur.

Ce que contrôlent les tests :
- `DataStore` (enregistrement atomique, copie précédente, instantanés quotidiens, fichier abîmé, infos « À propos », factures encore utilisées), `FileNames`, `ReminderPlanner` (choix des rappels du jour, délais de répétition, heure de vérification), `AttachmentStore` (noms de fichiers sûrs, nettoyage), `BackupZip` (écriture et lecture des .zip, anciens .json, noms dangereux ignorés), `AutoBackupPolicy` (une fois par jour, 10 gardées), `BarColors` (couleurs des barres du téléphone) et `OnlineFetch` (adresses Tempo permises, en-têtes d'EDF, erreurs, taille limitée, avec une connexion simulée) : tests JUnit sur PC, couverture mesurée par Kover.
- La mise en page : `webtests/layout.test.js` ouvre la page dans un vrai navigateur (Playwright) à 8 largeurs, de 320 à 1024 px, et signale tout ce qui dépasse, est coupé ou glisse horizontalement ; il vérifie aussi que la position de défilement est gardée après une fenêtre et qu'une fenêtre ouverte depuis une autre est visible. En local il utilise Chrome ou Edge s'ils sont installés (sinon il est ignoré ; `npx playwright install chromium` dans `webtests/` pour l'activer) ; sur GitHub, le Chromium de Playwright est installé par la CI.
- La page : `webtests/` (Node.js + jsdom, données uniquement fictives) charge `index.html` avec un faux pont Android et vérifie l'écran d'accueil, la conversion des anciennes photos en fichiers, la sauvegarde .zip notée seulement après écriture, la restauration, le détail des coûts, les prix (gabarit, factures, votre fourchette), l'ajout d'un véhicule avec historique, le premier CT et la garantie constructeur, la sauvegarde automatique, l'apprentissage du plan d'entretien (carnet en main), les recharges et les contrats d'électricité (`ev.test.js`, `tempo.test.js` : heures creuses à la minute, week-end, Tempo avec couleurs et grille relues par un faux pont, sans accès réel à internet) et des parcours « utilisateur » sur téléphone (`navigation.test.js` : bouton retour, fenêtres l'une sur l'autre, suppression depuis un entretien, accords sans « (s) », statistiques par type d'énergie, kilométrage douteux quand un entretien ou un plein semble saisi sur le mauvais véhicule, vouvoiement dans tous les textes) et l'option « Frais à venir » (`budget.test.js` : case décochée par défaut, calcul des échéances et des mensualités, horizons, prix manquants, masquage complet sans perte de prix). En local : `cd webtests`, `npm ci`, `npm test` (ou `gradlew webTests`).
- `MainActivity`, `NativeBridge`, `Reminders`, `ReminderReceiver` et `AutoBackupFolder` (interface Android) sont exclus de la couverture. Konsist vérifie à la place que chaque méthode publique du pont est annotée `@JavascriptInterface`, que la page n'appelle que des méthodes qui existent, que le nom `MyCarNative` est identique des deux côtés, que la logique pure (`DataStore`, `FileNames`, `ReminderPlanner`, `AttachmentStore`, `BackupZip`, `AutoBackupPolicy`, `BarColors`, `OnlineFetch`) reste sans dépendance Android, que seules les permissions des rappels et d'internet sont déclarées, que seul `OnlineFetch` ouvre des connexions et uniquement vers les adresses de Tempo, et que `ReminderReceiver` n'est pas exporté.

Les mêmes contrôles tournent sur GitHub (`.github/workflows/ci.yml`) à chaque push et pull request, avec les tests de la page dans un job à part ;
puis les APK debug et release sont produits et publiés (onglet *Actions*, artefacts « MyCar-apk-debug » et « MyCar-apk-release »).
`ci.yml` est le seul workflow : l'ancien `build-apk.yml` faisait double emploi et doit être supprimé.
Sans secrets, la clé de signature change à chaque exécution : ces APK ne s'installent pas par-dessus ceux compilés sur ton PC.
Pour garder une clé unique, ajouter les secrets `KEYSTORE_B64` (le .jks encodé en base64), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Dépôt public : n'y mets pas la page avec tes vraies données, ou garde le dépôt privé.

**Premier lancement de la CI** : ktlint et Detekt peuvent signaler des détails de style sur le code. Garde « Corriger le style automatiquement » coché pour ktlint, et pour Detekt ajuste `config/detekt/detekt.yml` ou corrige selon le rapport.

## Contenu du projet

- `MainActivity.kt` : WebView, boîtes de dialogue `confirm`/`alert`, appareil photo et sélecteur de fichiers, bouton retour, impression.
- `NativeBridge.kt` : pont `window.MyCarNative` côté page (données, factures, sauvegardes, exports, impression, rappels, version).
- `DataStore.kt`, `FileNames.kt`, `ReminderPlanner.kt`, `AttachmentStore.kt`, `BackupZip.kt`, `AutoBackupPolicy.kt`, `BarColors.kt` : logique pure, testée sur PC.
- `AutoBackupFolder.kt` : écriture des sauvegardes automatiques dans le dossier choisi (accès Android « Storage Access Framework »).
- `Reminders.kt`, `ReminderReceiver.kt` : notifications, réveil quotidien vers 9 h, reprogrammation après redémarrage.
- `webtests/` : tests de la page. `konsist/` : règles d'architecture. `config/detekt/` et `.editorconfig` : réglages de qualité.
- `tools/MyCarCI.ps1` + `MyCar-CI.cmd` : la fenêtre CI.
- La même page fonctionne aussi dans un navigateur : sans le pont natif, elle se comporte comme avant.
