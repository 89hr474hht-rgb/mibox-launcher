# Plan de tests de compatibilité — avant / après

Appareil : Xiaomi Mi Box S 2e gén. (`MiTV-AFKR0`, build `RTT0.211222.001.773`), branchée sur une Samsung OLED 2023, avec une enceinte JBL en Bluetooth.

## Règles

- Chaque test est joué **avant toute modification** (état de référence), puis **après chaque étape sensible**. Il n'y a jamais deux modifications sensibles entre deux campagnes de tests.
- Une application qui **s'ouvre** n'est pas une application **compatible**. Le statut « Test réussi » exige que **tous** les critères de la ligne soient vérifiés.
- Colonne **Méthode** : `ADB` = je peux le vérifier moi-même par une commande en lecture seule. `MANUEL` = vous seul pouvez le constater (son entendu, image, télécommande physique). `MIXTE` = vous agissez, je confirme par ADB.
- Je ne marquerai jamais « Test réussi » un test `MANUEL` sans votre retour explicite.

**Statuts :** ✅ Test réussi · 🟡 Test partiel · ❌ Échec · ⬜ Non testé · 👁 Validation manuelle nécessaire

Étapes de modification prévues, chacune suivie d'une campagne de tests :

| Étape | Modification |
|---|---|
| E0 | Référence : aucune modification |
| E1 | Installation du launcher (sans le rendre HOME) |
| E2 | Launcher défini comme HOME |
| E3 | Désactivation de `launcherx` (Google TV) |
| E4 | Désactivation de `setupwraith` |
| E5+ | Désactivations optionnelles, **une catégorie à la fois** |

---

## A. Bluetooth et audio (prioritaire, à votre demande)

| ID | Test | Procédure | Critère de réussite | Méthode | E0 | E1 | E2 | E3 | E4 |
|---|---|---|---|---|---|---|---|---|---|
| BT-01 | Pile Bluetooth active | `dumpsys bluetooth_manager` | état `ON`, adaptateur présent | ADB | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| BT-02 | Télécommande Xiaomi appairée et réactive | Naviguer avec la télécommande Xiaomi | navigation, OK, Retour, Home et volume répondent | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| BT-03 | JBL toujours appairée | Liste des appareils associés | la JBL figure dans les appareils « bonded » | ADB | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| BT-04 | Lecture audio sur la JBL | Lancer une vidéo YouTube avec la JBL connectée | son sur la JBL, **pas** sur la TV, sans coupure pendant 5 min | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| BT-05 | Reconnexion JBL après veille | JBL allumée, Mi Box en veille 10 min, puis réveil | la JBL se reconnecte seule en moins d'une minute, le son revient | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| BT-06 | Reconnexion JBL après redémarrage | JBL allumée, redémarrage complet de la Mi Box | reconnexion automatique, son sur la JBL | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| BT-07 | Reconnexion JBL après coupure secteur | Débrancher la Mi Box 30 s, rebrancher | idem BT-06 | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| BT-08 | Retour du son sur la TV | Éteindre la JBL pendant une lecture | le son repasse sur les haut-parleurs de la Samsung | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| VOL-01 | Volume en mode JBL | Volume + et − sur la télécommande Xiaomi, JBL connectée | le volume de la JBL change, la TV n'affiche pas son propre volume | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| VOL-02 | Volume en mode TV (Xiaomi) | Volume + et − sur la télécommande Xiaomi, sans JBL | le volume de la Samsung change (barre de volume Samsung) | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| VOL-03 | Volume en mode TV (Samsung) | Volume + et − sur la télécommande Samsung | le volume de la Samsung change | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| VOL-04 | Muet | Touche muet de chaque télécommande, dans les deux modes | coupe le son et le rétablit | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |

## B. HDMI, CEC et télécommandes

| ID | Test | Procédure | Critère de réussite | Méthode | E0 | E1 | E2 | E3 | E4 |
|---|---|---|---|---|---|---|---|---|---|
| CEC-01 | Service CEC actif | `dumpsys hdmi_control` | CEC activé, la TV (adresse logique 0) est détectée | ADB | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| CEC-02 | Télécommande Samsung → Mi Box | Naviguer dans le launcher avec les flèches, OK et Retour Samsung | toutes ces touches fonctionnent | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| CEC-03 | Allumage groupé | Réveiller la Mi Box avec sa télécommande | la Samsung s'allume et bascule sur la bonne entrée HDMI | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| CEC-04 | Extinction groupée | Éteindre la Samsung | la Mi Box passe en veille (selon le réglage CEC) | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| CEC-05 | Lecture/pause Samsung | Touche lecture/pause Samsung pendant une vidéo | pause, puis reprise | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| RC-01 | Bouton Home (Xiaomi) | Appui depuis une app | retour **au launcher en vigueur à cette étape** | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| RC-02 | Retour répété | 10 appuis sur Retour depuis l'accueil | reste sur l'accueil, **jamais** d'écran Google TV (à partir de E3) | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| RC-03 | Boutons raccourcis | Netflix, YouTube, Prime, Apps | ouvrent l'application prévue (cassés à partir de E3 tant que le launcher ne les gère pas) | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| RC-04 | Bouton micro / Assistant | Appui long micro, « quelle heure est-il » | l'Assistant répond (si vous l'utilisez) | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| HD-01 | Résolution et HDR | Paramètres affichage, puis une vidéo HDR | sortie 4K, HDR10/HDR10+ reconnu par la Samsung (bandeau d'info Samsung) | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| HD-02 | Format audio HDMI | Réglage sortie audio, puis vidéo Dolby Digital | son correct, pas de silence ni de grésillement | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |

## C. Réseau, Cast et système

| ID | Test | Procédure | Critère de réussite | Méthode | E0 | E1 | E2 | E3 | E4 |
|---|---|---|---|---|---|---|---|---|---|
| NET-01 | Wi-Fi connecté | `dumpsys wifi`, `ping` | connecté, Internet validé | ADB | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| NET-02 | Propriétaire du réseau Wi-Fi | `dumpsys wifi`, réseaux enregistrés | savoir si `setupwraith` « possède » un réseau (bloquant pour E4) | ADB | ⬜ | — | — | — | — |
| NET-03 | Wi-Fi après redémarrage | Redémarrage | reconnexion automatique, sans redemander le mot de passe | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| NET-04 | Réseau local | Plex/VLC vers un serveur du réseau (si vous en avez un) | le contenu est listé et se lit | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| CAST-01 | Chromecast | Caster une vidéo YouTube depuis le téléphone | lecture sur la TV, contrôle depuis le téléphone | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| CAST-02 | Chromecast après redémarrage | Redémarrer, puis CAST-01 | idem | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| SYS-01 | Launcher HOME au démarrage | Démarrage à froid | arrive directement sur le bon launcher | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| SYS-02 | Veille et réveil | Veille 10 min, puis réveil | retour sur l'accueil ou l'app en cours, réseau OK | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| SYS-03 | Coupure secteur | Débrancher 30 s, rebrancher | démarrage, bonne heure, « Internet » OK (risque R7) | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| SYS-04 | USB | Clé USB avec vidéo et musique | détectée, lisible | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| SYS-05 | Paramètres accessibles | Ouvrir Paramètres, Réseau, Bluetooth, Applis | tout s'ouvre, rien ne plante | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| SYS-06 | Play Store et mises à jour d'apps | Ouvrir le Play Store, mettre à jour une app | OK | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| SYS-07 | Trois redémarrages consécutifs | Trois cycles complets | SYS-01, NET-03, BT-06 et CEC-03 OK à chaque cycle | MIXTE | ⬜ | — | ⬜ | ⬜ | ⬜ |

## C bis. SFR TV (conservation impérative)

| ID | Test | Procédure | Critère de réussite | Méthode | E0 | E1 | E2 | E3 | E4 |
|---|---|---|---|---|---|---|---|---|---|
| SFR-01 | Toujours installé et activé | `pm list packages -e` | `com.sfr.androidtv.launcher` et `.selfcare` présents et actifs | ADB | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| SFR-02 | Lancement depuis le launcher en vigueur | Ouvrir la tuile SFR TV | l'application s'ouvre sur son écran normal | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| SFR-03 | TV en direct | Regarder une chaîne 5 min | image, son, zapping chaîne +/− | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| SFR-04 | Replay / guide des programmes | Ouvrir le guide, lancer un replay | lecture OK | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| SFR-05 | Home depuis SFR TV | Bouton Home pendant une chaîne | retour sur **votre** launcher (à partir de E2/E4), pas sur l'accueil SFR | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| SFR-06 | Sortie de veille | Veille 10 min depuis votre launcher, puis réveil | **votre** launcher reste au premier plan (SFR ne prend pas la main) | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| SFR-07 | Rôle HOME après mise à jour ou redémarrage de SFR | Redémarrage, ou réinstallation de la même version de SFR TV si nécessaire | votre launcher reste l'écran d'accueil (`dumpsys role`), pas de sélecteur | ADB | — | — | ⬜ | ⬜ | ⬜ |
| SFR-08 | Son sur la JBL | Chaîne en direct avec la JBL connectée | son sur la JBL | MANUEL | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |
| SFR-09 | Retour depuis SFR TV | Retour répété dans SFR TV | sortie vers votre launcher, jamais vers Google TV | MIXTE | ⬜ | ⬜ | ⬜ | ⬜ | ⬜ |

## C ter. Désinstallation de Razorbill (étape R, avant E1)

| ID | Test | Critère | Méthode | Après R |
|---|---|---|---|---|
| RZ-01 | Package absent | `pm list packages` ne le liste plus | ADB | ✅ Absent du profil 0. Absent aussi du profil 10, où il n'avait jamais été installé. Inconnu de `dumpsys package` |
| RZ-02 | Accueil inchangé | le bouton Home affiche Google TV | MIXTE | 🟡 Côté ADB : HOME = launcherx, rôle HOME = launcherx. 👁 Appui sur Home à confirmer par vous |
| RZ-03 | SFR TV, Netflix, YouTube | se lancent normalement | MANUEL | 🟡 SFR TV : installé, activé, même version (7.1.0), même processus qu'avant, services actifs, toujours lançable. 👁 Lecture d'une chaîne à confirmer. Netflix et YouTube : packages inchangés, 👁 lancement à confirmer |
| RZ-04 | Redémarrage | Google TV au démarrage, Wi-Fi, télécommande et Bluetooth OK | MIXTE | ✅ Côté ADB (redémarrage le 5/11 à 21 h 20, démarrage terminé en moins d'une minute) : Google TV au premier plan, rôle HOME = launcherx, 118 packages et 0 désactivé, Wi-Fi + Internet validé, heure correcte, Bluetooth `ON`, télécommande reconnectée, CEC actif, SFR TV relancé tout seul **sans prendre le premier plan**, environ 876 Mo de RAM libre. ADB réseau revient seul après redémarrage. 👁 Image et télécommande à confirmer par vous |

Observation : l'adresse physique CEC reste invalide après le redémarrage (R17).

Exécution : 5 novembre 2026, 21 h 16. Une seule commande de modification envoyée (`pm uninstall com.razorbill.launcher` → `Success`). Journal : `audits/20261105-211617-razorbill/log.txt`.

## C quater. Mises à jour du launcher (F2 + F3)

Statuts possibles : Test réussi / Test partiel / Échec / Non testé / Validation manuelle nécessaire. Côté Mac, les vérifications automatiques ont déjà tourné (tests unitaires, lint, contrôle de l'APK). Elles ne remplacent aucun test ci-dessous.

| ID | Test | Procédure | Critère de réussite | Méthode | Résultat |
|---|---|---|---|---|---|
| UPD-01 | Version installée | Réglages du launcher → « Mises à jour du launcher » | La page affiche `1.0.0` | MANUEL | Non testé |
| UPD-02 | Autorisation d'installer | `appops get com.gathin.tvhome REQUEST_INSTALL_PACKAGES` | `allow` ; la page n'affiche pas l'avertissement orange | ADB + MANUEL | Non testé |
| UPD-03 | Vérification manuelle | « Vérifier maintenant », sans release plus récente | « Le launcher est à jour », sans erreur | MANUEL | Non testé |
| UPD-04 | Pastille | Publier `1.0.1`, puis revenir à l'accueil | Pastille en haut à droite, version et résumé ; la télécommande navigue entre les deux boutons | MANUEL | Non testé |
| UPD-05 | Plus tard | « Plus tard » ou Retour | La pastille disparaît et ne revient pas avant 24 h ; l'accueil reste utilisable | MANUEL | Non testé |
| UPD-06 | Installation | « Mettre à jour » | Progression, puis vérification, puis confirmation Android ; après « Installer » : retour à l'accueil, message « Launcher mis à jour : version 1.0.1 », historique « installée » | MANUEL | Non testé |
| UPD-07 | Annulation | Refuser la confirmation Android | Historique « annulée », la version 1.0.0 reste installée et fonctionne | MANUEL | Non testé |
| UPD-08 | Ignorer | « Ignorer cette version » | Plus de pastille pour cette version ; « La proposer à nouveau » la fait revenir | MANUEL | Non testé |
| UPD-09 | Refus d'un APK modifié | Release de test avec un fichier `.sha256` faux | « Empreinte SHA-256 différente : fichier refusé », rien n'est installé | MANUEL | Non testé |
| UPD-10 | Pas de réseau | Wi-Fi coupé, « Vérifier maintenant » | Message « Impossible de joindre GitHub », aucun plantage | MANUEL | Non testé |
| UPD-11 | Vérification quotidienne | `dumpsys jobscheduler \| grep -A3 com.gathin.tvhome` | Une tâche périodique de 24 h, contrainte réseau, persistante | ADB | Non testé |
| UPD-12 | Rien d'autre ne change | `pm list packages -d` avant et après une mise à jour | Liste identique : une mise à jour ne désactive rien | ADB | Non testé |

## C quinquies. Réglages et Bluetooth du launcher (1.1.0, 1.1.1)

| ID | Test | Procédure | Critère de réussite | Méthode | Résultat |
|---|---|---|---|---|---|
| LST-01 | Bouton Paramètres | Accueil → Paramètres | Les réglages du launcher s'ouvrent : « Mises à jour du launcher » en tête, « Paramètres de l'appareil » en dernier | MANUEL | Non testé |
| LST-02 | Paramètres de l'appareil | Dernière ligne | Les paramètres d'Android TV s'ouvrent | MANUEL | Non testé |
| BTP-01 | Pastille sans audio | Aucune enceinte connectée | La pastille affiche « Bluetooth » | MANUEL | Non testé |
| BTP-02 | Pastille avec la JBL | Allumer la JBL Go 3 | Après quelques secondes : « JBL Go 3 » | MANUEL | Non testé |
| BTP-03 | Nom long | Connecter un appareil au nom long (AirPods) | Le nom défile, puis s'arrête ; il redéfile quand la pastille est sélectionnée | MANUEL | Non testé |
| BTP-04 | Navigation | Haut, Bas, Gauche et Droite depuis la pastille | Bas revient sur la tuile d'origine, Haut reste dans la barre | MANUEL | Non testé |
| BTP-05 | Menu Bluetooth | OK sur la pastille | Un menu s'ouvre sous la pastille : appareils connectés en tête (disque bleu, point vert), puis les autres ; « Associer un appareil… » ouvre l'appairage de Google TV ; Retour ferme le menu | MANUEL | Non testé |
| BTP-06 | Rien ne change | `pm list packages -d` et `dumpsys bluetooth_manager` avant et après | La page ne fait que lire : aucun changement | ADB | Non testé |

## C sexies. Nouveautés 1.2.0

Vérifié sur l'émulateur Android TV 12 (1920 × 1080, même densité que la box) avec l'APK de release : réglages, menu réseau, infos sur l'app, fond animé et horloge s'affichent et réagissent comme décrit ci-dessous. **Rien n'est encore testé sur la box.**

| ID | Test | Procédure | Critère de réussite | Méthode | Résultat |
|---|---|---|---|---|---|
| SET-01 | Nouvelle page de réglages | Accueil → Réglages du launcher | Titre, « Édition Mi Box · version 1.2.0 », sections avec icônes de couleur ; la sélection (fond blanc) suit la télécommande du haut en bas, sans ligne inaccessible | MANUEL | Non testé |
| SET-02 | Réglages toujours actifs | Changer « Applis par ligne », puis revenir à l'accueil ; remettre la valeur d'origine | L'accueil suit le réglage ; le choix actif est encadré | MANUEL | Non testé |
| NETM-01 | Menu réseau | OK sur la pastille réseau | Un menu s'ouvre sous la pastille : Ethernet, Wi-Fi, Internet, adresse IP, DNS privé, avec un point vert pour ce qui fonctionne | MANUEL | Non testé |
| NETM-02 | Passage en Ethernet | Brancher le câble Ethernet, menu ouvert | La ligne Ethernet passe à « Connecté » et l'état en haut à « Ethernet » | MANUEL | Non testé |
| NETM-03 | Réglages réseau | « Paramètres réseau… » ; appui long sur la pastille | Le premier ouvre « Réseau et Internet » d'Android ; l'appui long ouvre les réglages Wi-Fi comme avant | MANUEL | Non testé |
| APPI-01 | Infos sur l'app | Appui long sur une app → « Infos sur l'application » | Fenêtre avec icône, nom, version, dates, provenance, Android visé, taille | MANUEL | Non testé |
| APPI-02 | Boutons | « Ouvrir », puis « Plus d'infos… », puis Retour | L'app se lance ; la page d'Android s'ouvre ; Retour ferme la fenêtre et revient à l'accueil | MANUEL | Non testé |
| GLOW-01 | Fond animé | Rester 30 s sur l'accueil, puis changer d'app | Le fond bouge doucement aux couleurs de l'app, puis glisse vers celles de la suivante ; la navigation reste fluide | MANUEL | Non testé |
| GLOW-02 | Pas d'effet en arrière-plan | Lancer une vidéo, puis `dumpsys gfxinfo com.gathin.tvhome` | Aucune image dessinée par le launcher pendant la vidéo | ADB | Non testé |
| CLK-01 | Animation de l'heure | Regarder l'horloge au changement de minute | Les chiffres qui changent roulent vers le haut, les autres ne bougent pas, rien ne reste en double | MANUEL | Non testé |

## C septies. Accueil sans Google TV et sans commande vocale (E4, E3, E11)

Plan détaillé : [07-plan-accueil-et-voix.md](07-plan-accueil-et-voix.md). Les tests RC, SFR, BT, CEC, NET et
SYS des sections précédentes sont repassés après E3 (colonne E3).

Exécution : 6 novembre 2026, vers 11 h 55, box en Ethernet, launcher 1.2.0. Contrôle préalable
`precheck-accueil.sh` : 12 OK, 0 point à regarder. Sauvegarde : `audits/20261106-115424-avant-e4-e3/`.
E4 puis E3, chacun par `tools/disable.sh` (enregistrements de retour arrière dans `~/.cleanyourtv/`).
Côté ADB après E3 : seuls `setupwraith` et `launcherx` sont désactivés, liste rouge active, Internet par
Ethernet, CEC activé, Bluetooth `ON`. Pas de redémarrage pour l'instant. Aucune capture d'écran.

Stockage, le même jour, à votre demande : `pm trim-caches` (caches des applis seulement, recréés au besoin).
Espace libre sur `/data` : 877 Mo avant, 1,6 Go après. Aucun fichier ni aucune donnée d'appli supprimés.

Suite, le même jour vers 12 h 30, télé libre, à votre demande. Vous avez supprimé les 7 fichiers APK du
dossier Téléchargements (environ 525 Mo) ; caches vidés de nouveau. Espace libre : 2,1 Go. Sauvegarde :
`audits/20261106-122834-avant-e5-e11/`. Puis, chacune par `tools/disable.sh` avec le contrôle préalable entre
deux étapes (12 OK à chaque fois) : E11, E5, E6, E7, E8, et E10 après avoir choisi l'horloge du launcher comme
écran de veille (`screensaver_components` = `com.gathin.tvhome/.ClockDream`, ancienne valeur
`com.google.android.apps.tv.dreamx/.service.Backdrop`). Puis un redémarrage (HOME-03).

| ID | Test | Procédure | Critère de réussite | Méthode | Résultat |
|---|---|---|---|---|---|
| HOME-01 | Home après E3 | `cmd package resolve-activity` (HOME), puis bouton rond depuis une appli | `com.gathin.tvhome/.MainActivity` ; le bouton rond ouvre votre launcher | ADB + MANUEL | Test réussi : côté ADB, Home = `com.gathin.tvhome/.MainActivity`, rôle HOME = `com.gathin.tvhome` ; bouton rond confirmé par vous le 6/11 |
| HOME-02 | Boutons raccourcis | Netflix, YouTube, Prime, Apps | Ne font rien (attendu jusqu'à E9), rien ne plante | MANUEL | Non testé |
| HOME-03 | Après redémarrage | Redémarrage, puis `precheck-accueil.sh` | Home = votre launcher, mêmes paquets désactivés, Ethernet, télécommande et JBL revenus | MIXTE | Test partiel : redémarrage du 6/11 à 12 h 30, côté ADB Home = votre launcher, les 17 paquets désactivés le restent, Ethernet, Bluetooth `ON`, CEC activé. Télécommande et JBL à confirmer par vous |
| VOIX-01 | Micro coupé | Après E11, appui sur le bouton micro | Rien ne se passe ; le reste de la télécommande répond | MANUEL | Non testé |
| VOIX-02 | Retour possible | `restore.sh mibox/lists/E11-assistant.txt` (seulement si vous voulez la voix) | Le micro relance l'Assistant | MIXTE | Non testé |

## C octies. Nettoyage invisible, écran de veille et bouton YouTube (E5 à E10)

| ID | Test | Procédure | Critère de réussite | Méthode | Résultat |
|---|---|---|---|---|---|
| NET-E5 | Après E5 à E8 | `precheck-accueil.sh` après chaque étape, puis après le redémarrage | 12 OK, Home = votre launcher, Ethernet, liste rouge active | ADB | Test réussi : 12 OK après chaque étape et après le redémarrage du 6/11 |
| VEILLE-01 | Écran de veille | Laisser la box sans toucher la télécommande jusqu'à l'écran de veille | L'horloge du launcher s'affiche ; une touche ramène là où vous étiez | MANUEL | Non testé |
| YT-01 | Bouton YouTube (E9, 1.3.0) | Après avoir activé « Boutons de la télécommande LaunchOS » (Accessibilité) : bouton YouTube depuis l'accueil, puis depuis une autre appli | YouTube s'ouvre une seule fois | MANUEL | Non testé |
| YT-02 | Netflix et Prime | Boutons Netflix et Prime Video | Ne font rien, comme vous l'avez choisi ; rien ne plante | MANUEL | Non testé |

## C nonies. LaunchOS 1.3.0

Vérifié sur l'émulateur Android TV (1920 × 1080) avec l'APK de release signé : écran de démarrage après un
redémarrage, page des mises à jour (recherche puis « à jour »), réglages renommés, page des boutons de la
télécommande et sa liste d'applis, service des boutons chargé par Android. Sur l'émulateur, Android ouvre YouTube
pour les trois touches même sans le service, et les touches simulées par ADB ne passent pas par lui : le remappage
ne peut être prouvé qu'avec la vraie télécommande. La carte « Mise à jour disponible » n'a pas pu être affichée
(aucune version plus récente publiée). **Rien n'est encore testé sur la box.**

| ID | Test | Procédure | Critère de réussite | Méthode | Résultat |
|---|---|---|---|---|---|
| LOS-01 | Nom et icône | Paramètres → Applications ; rangée d'applis d'Android TV | « LaunchOS », nouvelle icône et bannière | MANUEL | Non testé |
| BOOT-01 | Écran de démarrage | Redémarrer la box | Logo, nom, barre, au moins 4 s, puis l'accueil ; les touches ne font rien pendant ce temps | MANUEL | Test partiel : vu sur l'émulateur après un redémarrage, pas sur la box |
| BOOT-02 | Pas au retour à l'accueil | Ouvrir une appli, puis bouton rond | L'accueil revient directement, sans écran de démarrage | MANUEL | Non testé |
| FONT-01 | Police | Accueil, réglages, menus, mises à jour | Inter partout, rien de coupé ni de mal aligné | MANUEL | Test partiel : émulateur seulement |
| UPD-01 | Page des mises à jour | Réglages → Mises à jour de LaunchOS → Vérifier maintenant | Ondes autour du logo pendant au moins 1,6 s, puis coche verte « LaunchOS est à jour » ; la sélection reste sur le bouton | MANUEL | Test partiel : émulateur seulement |
| UPD-02 | Carte de mise à jour | À la prochaine version publiée | La carte glisse depuis la droite, le logo rebondit ; « Plus tard » ou Retour la fait repartir | MANUEL | Non testé |
| GLOW-03 | Fond plus visible | Rester sur l'accueil, changer d'app | Couleurs nettement visibles et en mouvement, navigation fluide | MANUEL | Non testé |
| NAME-01 | Nom en surbrillance | Se déplacer dans le dock, puis dans les rangées en dessous | Grand nom avec halo et reflet au-dessus du dock ; pastille blanche sous les tuiles des rangées | MANUEL | Non testé |
| RK-01 | Activer le service | Paramètres → Accessibilité → « Boutons de la télécommande LaunchOS » → Activer | L'avertissement orange disparaît de la page des boutons | MANUEL | Non testé |
| RK-02 | Remappage | Régler le bouton Netflix sur une autre appli, puis appuyer sur le vrai bouton | L'appli choisie s'ouvre une seule fois ; remettre « Aucune action » ensuite si vous le souhaitez | MANUEL | Validation manuelle nécessaire |
| RK-03 | Autres touches intactes | Volume, OK, Retour, Home, micro avec le service actif | Tout répond comme avant | MANUEL | Non testé |
| RK-04 | Dessin de la télécommande | Réglages de LaunchOS → Boutons de la télécommande, passer d'une ligne à l'autre, choisir une appli | La télécommande ressemble à la vraie ; le bouton de la ligne sélectionnée se soulève et s'éclaire, le projecteur le suit ; le choix d'une appli l'enfonce et fait sortir des ondes du haut. La télécommande zoome un peu sur le bouton sélectionné, plus pendant le choix, sans être coupée. Fluide sur la box | MANUEL | Test partiel (émulateur, 2026-11-06) |
| FR-01 | Tout en français | Ouvrir l'accueil, les réglages de LaunchOS, Mises à jour, Boutons de la télécommande | Aucun texte de LaunchOS en anglais (les noms d'applis et les écrans d'Android suivent la langue de la box) | MANUEL | Test partiel (émulateur réglé en anglais, 2026-11-06) |
| NAME-02 | Capsule du nom | Accueil, passer d'une appli à l'autre dans le dock | Le nom est dans une capsule de verre qui suit sa largeur et rebondit légèrement ; le texte reste aligné sur le dock | MANUEL | Test partiel (émulateur, 2026-11-06) |
| BOOT-03 | Démarrage dès la première image | Redémarrer la box | Aucun flash de l'accueil avant l'écran LaunchOS ; on voit tout : logo, nom, barre, puis l'accueil | MANUEL | Test partiel (émulateur, vidéo du démarrage, 2026-11-06) |

## C decies. LaunchOS TV 0.1.0 (appli séparée, compte Xtream)

Vérifié sur l'émulateur Android TV (1920 × 1080, même densité que la box) avec l'APK de release signé, contre le
faux serveur `mibox/tv/mock/xtream_mock.py` (compte demo / demo). **Jamais contre ton serveur, rien sur la box.**
Sur la box, les tests `MANUEL` ci-dessous sont à faire par toi, avec ton compte, quand personne ne regarde : un
abonnement limité à une connexion coupe l'autre lecture.

| ID | Test | Procédure | Critère de réussite | Méthode | Résultat |
|---|---|---|---|---|---|
| TV-01 | Saisie du compte | Compte → serveur, identifiant, mot de passe → Enregistrer et tester | « Connecté », date de fin d'abonnement, connexions, formats | MANUEL | Test partiel (émulateur, faux serveur) |
| TV-02 | Mauvais identifiants | Changer le mot de passe → Enregistrer et tester | Message rouge « refusé » ; l'ancien compte reste enregistré | MANUEL | Test partiel (émulateur, faux serveur) |
| TV-03 | Compte gardé | Mettre à jour ou relancer l'appli | Le compte est toujours là, sans le retaper | MANUEL | Test partiel (émulateur : gardé après réinstallation par-dessus) |
| TV-04 | Chaînes | Chaînes → catégories → logos | Catégories et chaînes de ton fournisseur, logos affichés ou initiales | MANUEL | Test partiel (émulateur, faux serveur) |
| TV-05 | Direct et zapping | OK sur une chaîne, puis CH+/CH− ou Haut/Bas | Image et son ; nom de la chaîne 4 s ; zapping dans la catégorie | MANUEL | Test partiel (émulateur, faux serveur ; son non vérifié) |
| TV-06 | Films | Films → catégorie → OK sur une affiche | Le film se lance ; OK affiche les commandes, Gauche/Droite recule de 10 s et avance de 30 s | MANUEL | Test partiel (émulateur, faux serveur) |
| TV-07 | Séries | Séries → OK sur une série → saison → épisode | Saisons, épisodes et résumés ; l'épisode se lance | MANUEL | Test partiel (émulateur, faux serveur, épisodes en liste et en tableau, avec redirections) |
| TV-08 | Serveur coupé | Lancer un film ou une chaîne sans réseau | Message « Lecture impossible » clair ; OK réessaie ; le direct réessaie seul deux fois puis en HLS | MANUEL | Test partiel (émulateur, faux serveur arrêté) |
| TV-09 | Son | Direct et film, sur la Samsung puis sur la JBL | Son correct, y compris Dolby (AC3/EAC3) si ton fournisseur en envoie | MANUEL | Non testé |
| TV-10 | Gros catalogue | Parcourir de grosses catégories de ton fournisseur | Listes fluides, pas de fermeture de l'appli | MANUEL | Non testé |
| TV-11 | Adresse introuvable | Serveur `serveur.invalid:8080` | Message « Adresse du serveur introuvable » | MANUEL | Non testé |
| TV-12 | Tuile sur l'accueil | Accueil LaunchOS, bibliothèque d'applis | « LaunchOS TV » apparaît avec sa bannière | MANUEL | Test partiel (émulateur) |
| TV-13 | Menu Actualiser | Actualiser → Tout actualiser, puis Retour | Chaque ligne passe à « À jour » ; de retour, la section se recharge | MANUEL | Test partiel (émulateur) |
| TV-14 | Guide sur les chaînes | Chaînes, une catégorie | Le programme en cours et une barre sous les chaînes qui ont un guide ; rien sous les autres | MANUEL | Test partiel (émulateur) |
| TV-15 | Guide en direct | Une chaîne, puis OK | Heures, titre en cours, barre d'avancement et « Ensuite » | MANUEL | Test partiel (émulateur) |
| TV-16 | Guide de ton fournisseur | Plusieurs chaînes françaises | Titres lisibles (accents compris) et heures justes | MANUEL | Non testé |
| TV-UPD-01 | Écran Mises à jour | Mises à jour (en bas à gauche) → Rechercher maintenant | « LaunchOS TV est à jour » et la date ; pas de cadre rouge sur la box (installation autorisée) | MANUEL | Test partiel (émulateur, vrai GitHub, aucune version TV publiée ; cadre rouge attendu sur l'émulateur) |
| TV-UPD-02 | Mise à jour proposée | 0.1.0 installée sur la box, 0.2.0 publiée | Bandeau en haut à droite et « Mise à jour ! » dans le menu ; Installer → téléchargement, vérification, confirmation d'Android ; le compte est gardé | MANUEL | Non testé |
| TV-UPD-03 | LaunchOS pas gêné | Réglages de LaunchOS → Mises à jour → Vérifier | LaunchOS ne propose jamais une version de LaunchOS TV | MANUEL | Non testé |

Retour du propriétaire le 6 novembre 2026 : « J'ai testé et ça fonctionne », sur la box avec son compte, sans
détail test par test. Les lignes ci-dessus gardent leur statut tant que chaque point n'est pas confirmé.

## C duodecies. LaunchOS TV 0.3.0 (facilité d'utilisation)

Vérifié sur l'émulateur Android TV (1920 × 1080) avec l'APK de release signé, contre le faux serveur
`mibox/tv/mock/xtream_mock.py` (demo / demo), dont les noms imitent un vrai fournisseur (« FR: … FHD », groupes
« |FR| SPORT ★ » dans le désordre, un groupe vide). Navigation faite avec les touches de la télécommande envoyées à
l'émulateur. **Rien sur la box.** Planches : `audits/launchos-tv-0.3.0-chaines.png`, `-films.png`, `-series.png`
(dossier non versionné).

Sur l'émulateur, le direct se fige après 3 à 5 s : le décodeur H.264 de l'émulateur (`c2.goldfish.h264.decoder`)
échoue sur le flux de test. C'est propre à l'émulateur ; le retour du propriétaire du 6 novembre 2026 (« les chaînes
en général fonctionnent ») porte sur la 0.2.0 installée sur la box.

| ID | Test | Procédure | Critère de réussite | Méthode | Résultat |
|---|---|---|---|---|---|
| TV3-01 | Menu de gauche séparé | Gauche depuis le bord d'une page, Haut/Bas, Droite | Fine bande d'icônes à part des colonnes ; elle s'ouvre avec les noms par-dessus la page, la page s'assombrit ; Droite revient à l'endroit quitté | MANUEL | Test partiel (émulateur) |
| TV3-02 | Touches dans les colonnes | Chaînes : Haut/Bas dans chaque colonne, Gauche/Droite entre elles, Retour | Haut/Bas ne sortent jamais d'une colonne ; Droite va aux chaînes puis au mini-lecteur ; Retour remonte d'un cran | MANUEL | Test partiel (émulateur) |
| TV3-03 | Groupes rangés | Chaînes, Films, Séries | Groupes de A à Z, sans « FR \| », étoiles, majuscules ni numérotation ; groupe vide absent | MANUEL | Test partiel (émulateur, faux serveur) |
| TV3-04 | Noms des chaînes | Liste des chaînes | Noms sans préfixe ni qualité ; la qualité en étiquette (HD, FHD, 4K, HEVC) | MANUEL | Test partiel (émulateur, faux serveur) |
| TV3-05 | Favoris | Regarder une chaîne plus d'une minute, revenir à la liste | Groupe Favoris en haut, la chaîne dedans, « Regardée N min » dans le détail | MANUEL | Test partiel (émulateur) |
| TV3-06 | Mini-lecteur | OK sur une chaîne, puis Retour, puis OK sur une autre | La chaîne passe en haut à droite, la sélection revient sur elle ; l'autre chaîne repart en plein écran ; Retour ferme le mini-lecteur | MANUEL | Test partiel (émulateur : passage plein écran ↔ mini vu ; image figée par le décodeur de l'émulateur) |
| TV3-07 | Films à l'affiche | Films | Grande image, titre, année, durée, genre, note ; fondu vers le film suivant toutes les 8 s ; points d'avancement | MANUEL | Test partiel (émulateur ; fondu non filmé) |
| TV3-08 | Rangées | Films et Séries, Bas puis Droite | Une rangée à la fois en haut de l'écran, l'image de fond suit l'affiche choisie, le titre de la rangée reste lisible | MANUEL | Test partiel (émulateur) |
| TV3-09 | Tout voir et tri | Tout voir, puis Récents / A → Z / Mieux notés / Année | Grille de 6 affiches, l'ordre change et reste choisi au retour | MANUEL | Test partiel (émulateur : A → Z vu) |
| TV3-10 | Recherche | Rechercher, taper « phare » | Résultats pendant la frappe, par Films / Séries / Chaînes, sans doublon | MANUEL | Test partiel (émulateur, clavier de l'émulateur) |
| TV3-11 | Options d'un groupe | Appui long sur OK sur un groupe → Épingler en haut, Masquer, Renommer | Le groupe monte en haut (ou disparaît, ou change de nom) et la sélection reste dessus | MANUEL | Test partiel (émulateur : épingler vu ; masquer et renommer non faits) |
| TV3-12 | Fiche série | OK sur une série | Image de fond, saisons, épisodes avec durée ; « Regarder S1 · É1 » | MANUEL | Test partiel (émulateur) |
| TV3-13 | Reprendre et épisode suivant | Arrêter un film après 2 min, revenir ; finir un épisode | « Reprendre » sur la fiche et dans la rangée ; l'épisode suivant se lance seul | MANUEL | Non testé |
| TV3-14 | Gros catalogue | Ton fournisseur, Films puis Séries | Ouverture sans fermeture de l'appli, défilement fluide | MANUEL | Non testé |
| TV3-15 | Télécommande réelle | Toute l'appli avec la télécommande Xiaomi | Mêmes déplacements qu'à l'émulateur, appui long sur OK reconnu | MANUEL | Validation manuelle nécessaire |

## C undecies. LaunchOS 1.4.0 : boutons ronds et minuteur de veille

Vérifié sur l'émulateur Android TV 12 (1920 × 1080) avec l'APK de release signé. Pour ne pas attendre 15 minutes,
une version de test locale (jamais publiée) proposait 2 minutes. Le service d'accessibilité de LaunchOS est actif
sur la box (lu par ADB), et HDMI-CEC aussi (`hdmi_control_enabled` et `hdmi_control_auto_device_off_enabled` à 1).

| ID | Test | Action | Attendu | Type | Résultat |
|---|---|---|---|---|---|
| L14-01 | Boutons ronds | Haut depuis le dock, puis Droite le long de la barre | Seul le bouton sélectionné s'allonge avec son nom ; le précédent se referme ; les ronds sont alignés ; la date s'affiche en entier | MANUEL | Test partiel (émulateur) |
| L14-02 | Icône Réglages | Barre du haut | Curseurs à la place de la maison | MANUEL | Test partiel (émulateur) |
| L14-03 | Menu Minuteur | OK sur Minuteur | 15 min à 2 h ; « Arrêter le minuteur » quand il tourne ; le bouton dit « Veille dans … » | MANUEL | Test partiel (émulateur) |
| L14-04 | Dernière minute | Minuteur lancé, regarder une appli | À 60 s, pastille en haut et écran « Ajouter 30 min » par-dessus l'appli | MANUEL | Test partiel (émulateur, par-dessus LaunchOS TV) |
| L14-05 | Ajouter 30 min | OK sur l'écran de la dernière minute | L'écran part, le bouton dit « Veille dans 31 min » | MANUEL | Test partiel (émulateur) |
| L14-06 | Retour | Retour sur l'écran de la dernière minute | Minuteur arrêté, la box ne se met pas en veille | MANUEL | Test partiel (émulateur : les deux alarmes sont supprimées ; la suite n'a pas pu être observée, un autre minuteur ayant été lancé juste après) |
| L14-07 | Mise en veille | Laisser finir | La box passe en veille, la Samsung s'éteint (CEC), la JBL se coupe | MANUEL | Test partiel (émulateur : veille « Asleep ») ; télé et JBL non testées |
| L14-08 | Par-dessus Netflix / SFR TV | Minuteur pendant une vidéo | L'écran de la dernière minute s'affiche, la vidéo reprend après « Ajouter 30 min » | MANUEL | Non testé |
| L14-09 | Réveil | Réveiller la box après la veille | Accueil normal, minuteur arrêté, BT et CEC comme avant (BT-05, CEC-03) | MANUEL | Non testé |

## C terdecies. LaunchOS 1.5.0 : SFR TV sans le message « mode Accessibilité »

Pourquoi et comment : [10-sfr-tv-et-accessibilite.md](10-sfr-tv-et-accessibilite.md). Prérequis sur la box, avec
votre accord : LaunchOS 1.5.0 installé, puis `pm grant com.gathin.tvhome android.permission.WRITE_SECURE_SETTINGS`.
SFR TV ne s'installe pas sur l'émulateur (APK 32 bits seulement) : les essais émulateur ont été faits avec une appli
sonde qui porte le nom de paquet de SFR TV et fait le même contrôle `isEnabled()`.

| ID | Test | Action | Attendu | Type | Résultat |
|---|---|---|---|---|---|
| A15-01 | Ouverture de SFR TV | Ouvrir SFR TV depuis LaunchOS | Pas de message « mode Accessibilité » (au pire un éclair) ; `enabled_accessibility_services` sans LaunchOS | MIXTE | Test partiel (émulateur, appli sonde : services retirés, sonde « coupée ») |
| A15-02 | Touche OK dans SFR TV | Menus, chaîne, guide, replay avec OK | OK agit partout | MANUEL | Test partiel (émulateur, appli sonde : 7 clics sur 7) |
| A15-03 | Accueil depuis SFR TV | Bouton Accueil pendant une chaîne | LaunchOS devant ; les 3 services de nouveau actifs (`dumpsys accessibility`) | MIXTE | Test partiel (émulateur) |
| A15-04 | Retour depuis SFR TV | Retour jusqu'à LaunchOS | Comme A15-03 | MIXTE | Non testé |
| A15-05 | Boutons d'applis | Netflix / YouTube / Prime dans SFR TV, puis sur l'accueil | Rien dans SFR TV (limite connue) ; sur l'accueil, YouTube ouvre YouTube | MANUEL | Test partiel (émulateur : YouTube ouvert hors SFR) |
| A15-06 | Minuteur par-dessus SFR TV | Minuteur 15 min, regarder SFR TV | Dernière minute affichée ; veille à zéro (télé éteinte par CEC) ; services de nouveau retirés | MANUEL | Test partiel (émulateur, appli sonde : services remis à la dernière minute, veille « Asleep », services retirés au retour de la sonde ; télé et CEC non testés) |
| A15-07 | « Ajouter 30 min » par-dessus SFR TV | OK sur « Ajouter 30 min » | SFR TV reprend sans message, OK marche | MANUEL | Non testé |
| A15-08 | Réveil après A15-06 | Réveiller la box | SFR TV ou l'accueil sans message ; BT et CEC comme avant | MANUEL | Test partiel (émulateur : sonde devant, services toujours retirés, aucun « activé ») |
| A15-09 | Redémarrage pendant SFR TV | Redémarrer la box SFR TV ouvert | À l'accueil LaunchOS, les 3 services reviennent | ADB | Non testé |
| A15-10 | Autres applis | Ouvrir Netflix, YouTube, LaunchOS TV | Les 3 services restent actifs | ADB | Non testé |

## C quaterdecies. LaunchOS TV 0.4.0 : menu complet et nouvelle apparence

Vérifié sur l'émulateur Android TV (1920 × 1080) avec l'APK de release signé, contre le faux serveur
`mibox/tv/mock/xtream_mock.py`. Animations filmées avec `screenrecord` sur l'émulateur, puis regardées image par
image. **Rien sur la box.** Planches : `audits/launchos-tv-0.4.0-*.png` (dossier non versionné).

| ID | Test | Procédure | Critère de réussite | Méthode | Résultat |
|---|---|---|---|---|---|
| TV4-01 | Menu jusqu'en bas | Gauche, puis Bas jusqu'à Compte, puis Haut jusqu'à Rechercher ; OK sur chaque entrée | Bas passe Séries et va à Actualiser, Réglages, Mises à jour, Compte ; OK ouvre chaque écran | MANUEL | Test partiel (émulateur) |
| TV4-02 | Entrée dans Films et Séries | Depuis le menu, Bas sur Films puis Droite | La sélection arrive sur « Regarder », même si le catalogue charge encore | MANUEL | Test partiel (émulateur) |
| TV4-03 | Écrans secondaires | Actualiser, Réglages, Mises à jour, Compte, Groupes | Même en-tête (icône, titre, une ligne) ; lignes avec icône et sections ; la ligne choisie devient blanche, coins arrondis entiers | MANUEL | Test partiel (émulateur) |
| TV4-04 | Interrupteurs | Réglages → Mini-lecteur, OK deux fois | L'interrupteur passe à gauche (gris) puis à droite (bleu), en fondu ; le réglage suit | MANUEL | Test partiel (émulateur) |
| TV4-05 | Mises à jour | Ouvrir l'écran | Encadré avec icône (coche verte si à jour) et la date de la dernière vérification ; historique ligne par ligne avec icône | MANUEL | Test partiel (émulateur) |
| TV4-06 | Compte | Ouvrir l'écran, Enregistrer et tester | Icônes dans les champs et les boutons ; résultat dans un encadré avec icône | MANUEL | Test partiel (émulateur : écran vu ; Enregistrer et tester non refait) |
| TV4-07 | Tris de la grille | Tout voir | Récents, A → Z, Mieux notés, Année avec leur icône | MANUEL | Test partiel (émulateur) |
| TV4-08 | Animations | Menu, changement de section, affiche ↔ rangées, cartes, fond, fenêtre d'options, plein écran ↔ mini-lecteur | Pas d'à-coup ni d'élément coupé | MANUEL | Test partiel (émulateur, filmé) |
| TV4-09 | Résumé d'un film | Parcourir « Récemment ajoutés » | Le résumé arrivé avec la fiche apparaît en fondu, pas d'un coup | MANUEL | Test partiel (émulateur) |
| TV4-10 | Télécommande réelle | Toute l'appli avec la télécommande Xiaomi, sur la Samsung | Mêmes déplacements qu'à l'émulateur ; lisible à distance | MANUEL | Validation manuelle nécessaire |

## C quindecies. LaunchOS TV 0.5.0 : rangement intelligent, gestion des chaînes, menu court

**Ni émulateur ni box pour cette version** (émulateur indisponible). Vérifié : tests unitaires du rangement
(`SmartTest` : thèmes, pays, adultes, numéros TNT, doublons, ordre des groupes), lint sans erreur, APK de release
construit. Tout ce qui se voit à l'écran reste à vérifier sur la box, avec la télécommande.

| ID | Test | Procédure | Critère de réussite | Méthode | Résultat |
|---|---|---|---|---|---|
| TV5-01 | Menu court | Gauche, puis Haut/Bas | Rechercher, Chaînes, Films, Séries, Réglages ; Bas s'arrête à Réglages | MANUEL | Non testé |
| TV5-02 | Réglages regroupés | OK sur Réglages | Compte (« Connecté en tant que … »), Actualiser, Mises à jour en haut ; chaque ligne ouvre son écran | MANUEL | Non testé |
| TV5-03 | Rangement intelligent | Chaînes, ton fournisseur | Groupes français d'abord, généralistes puis info, sport, cinéma… ; icône de thème sur chaque groupe | MANUEL | Test partiel (tests unitaires) |
| TV5-04 | Changer le rangement | Réglages → Rangement des groupes, OK plusieurs fois, revenir à Chaînes | Intelligent → A à Z → Fournisseur ; la liste suit | MANUEL | Non testé |
| TV5-05 | Numéros TNT | Groupe des chaînes françaises | TF1 1, France 2 2… en tête avec leur numéro, puis les autres de A à Z | MANUEL | Test partiel (tests unitaires) |
| TV5-06 | Doublons | Groupe avec TF1 SD / HD / FHD | Une seule ligne TF1 (FHD) ; en coupant le réglage, les trois reviennent | MANUEL | Test partiel (tests unitaires) |
| TV5-07 | Groupes adultes | Fournisseur avec un groupe « XXX » ou « Adultes » | Absent de Chaînes et de la recherche ; visible et réaffichable dans Groupes des chaînes | MANUEL | Test partiel (tests unitaires de la détection) |
| TV5-08 | Favori à la main | Appui long sur OK sur une chaîne → Ajouter aux favoris | Étoile sur la ligne ; la chaîne en tête de Favoris ; Retirer l'enlève | MANUEL | Non testé |
| TV5-09 | Chaîne masquée | Appui long → Masquer cette chaîne ; Réglages → Chaînes masquées | Disparaît des listes et de la recherche ; OK dans Chaînes masquées la fait revenir | MANUEL | Non testé |
| TV5-10 | Gros catalogue | Toutes les chaînes chez ton fournisseur | Ouverture sans attente visible de plus qu'avant | MANUEL | Non testé |

## C sexdecies. LaunchOS 1.6.0 : réglages en deux colonnes et veille OLED

**Ni émulateur ni box pour cette version.** Vérifié : build de l'édition Mi Box (`-Pmibox`), 352 tests du
lanceur, lint sans erreur, APK de 543 972 octets (sous la limite de 589 824), suite Python du dépôt. La box ne
répondait pas en ADB pendant le travail : ses réglages d'économiseur n'ont pas été lus. Avant le premier essai, lire
(sans rien changer) `settings get secure screensaver_components`, `screensaver_enabled`,
`screensaver_activate_on_sleep`, `sleep_timeout`, `attentive_timeout` et `settings get system screen_off_timeout`,
et noter les valeurs pour pouvoir revenir en arrière.

| ID | Test | Action | Attendu | Type | Résultat |
|---|---|---|---|---|---|
| L16-01 | Deux colonnes | Ouvrir les réglages de LaunchOS | Catégories à gauche sur fond noir, Général choisi et sa page à droite | MANUEL | Non testé |
| L16-02 | Changer de catégorie | Haut/Bas dans la colonne de gauche | La page de droite suit en fondu ; la catégorie montrée reste éclairée | MANUEL | Non testé |
| L16-03 | Entrer et sortir | Droite depuis une catégorie, puis Gauche depuis une ligne ou le premier choix | Droite va à la première ligne ; Gauche revient à la catégorie ; Haut/Bas ne quittent pas la page | MANUEL | Non testé |
| L16-04 | Réglages existants | Colonnes, lignes, dock, horloge, fond, animations, démarrage | Chaque choix marche comme en 1.5.2 | MANUEL | Non testé |
| L16-05 | Activer la veille | Veille → Écran de veille LaunchOS (avec la permission) | Coche verte, « Activé » ; `screensaver_components` = LaunchOS ; sans la permission, le message l'explique | MIXTE | Non testé |
| L16-06 | Démarre après | Choisir 5 min, laisser la box sans télécommande, sans vidéo | Écran noir avec l'heure et la date au bout de 5 min | MANUEL | Non testé |
| L16-07 | Anti-marquage | Regarder la veille plus de 2 min | Le texte change de place chaque minute en fondu ; rien d'autre n'est allumé | MANUEL | Non testé |
| L16-08 | Styles et nuit | Horloge / Heure et date / Discret / Noir ; Aperçu ; le soir après 22 h | L'aperçu suit le choix ; texte plus sombre la nuit ; une touche ferme l'aperçu | MANUEL | Non testé |
| L16-09 | Réveil | Une touche de la télécommande pendant la veille | Retour où l'on était ; BT et CEC comme avant (BT-05, CEC-03) | MANUEL | Non testé |
| L16-10 | Éteint la télé après | Choisir 1 h | La box se met en veille et la Samsung s'éteint (CEC) ; « Jamais » l'empêche | MANUEL | Non testé |
| L16-11 | Désactiver | Décocher Écran de veille LaunchOS | L'économiseur d'avant revient (`screensaver_components`) | ADB | Non testé |
| L16-12 | Pendant une vidéo | Netflix, SFR TV, LaunchOS TV en lecture | La veille ne coupe pas une vidéo en cours | MANUEL | Non testé |

## C septdecies. LaunchOS TV 0.6.0 : refonte LaunchTV OS

**Essayé sur l'émulateur Android TV (API 31, 1920 × 1080) avec le faux serveur du dépôt
(`mibox/tv/mock/xtream_mock.py`, compte démo), pas sur la box.** Vérifié aussi : 78 tests unitaires, lint sans
erreur, build release. « Test partiel (émulateur) » veut dire vu fonctionner à l'émulateur, avec des données
inventées ; l'essai sur la box et à la télécommande reste à faire.

| ID | Test | Action | Attendu | Type | Résultat |
|---|---|---|---|---|---|
| TV6-01 | Accueil | Ouvrir LaunchOS TV | Accueil : en haut le titre en cours (ou la nouveauté) sur son image, en dessous Reprendre, Vos chaînes, derniers films et séries | MANUEL | Test partiel (émulateur) |
| TV6-02 | Rangées de l'Accueil | Bas, Gauche/Droite dans les rangées | Carte agrandie avec bordure bleue ; le haut suit la carte ; la rangée précédente ne déborde pas | MANUEL | Test partiel (émulateur) |
| TV6-03 | Menu de gauche | Survoler Chaînes puis descendre jusqu'à Guide TV | La sélection reste dans le menu ; Guide TV s'ouvre | MANUEL | Test partiel (émulateur) |
| TV6-04 | Guide TV | Ouvrir Guide TV, Haut/Bas, Droite au bout de la grille | Programme en cours sélectionné et détaillé en haut ; ligne de l'heure ; Droite avance d'une demi-heure | MANUEL | Test partiel (émulateur) |
| TV6-05 | Guide → chaîne | OK sur un programme | La chaîne démarre dans Chaînes ; Retour la met en mini-lecteur en bas à droite | MANUEL | Test partiel (émulateur) |
| TV6-06 | Grille de films | Films → Tous les films | En-tête fixe, colonnes selon l'écran ; filtres de genres si le fournisseur donne des genres | MANUEL | Test partiel (émulateur, sans genres) |
| TV6-07 | Fiche d'un film | OK sur un film | Affiche floutée en fond, infos à gauche, affiche et Regarder à droite ; Bande-annonce si le fournisseur en donne une | MANUEL | Test partiel (émulateur, sans bande-annonce) |
| TV6-08 | Affichage du lecteur | Regarder un film | Titre et heure en haut, barre fine, commandes au centre, audio, sous-titres et mini-lecteur à droite ; disparaît après 3 s | MANUEL | Test partiel (émulateur) |
| TV6-09 | Lecteur à la télécommande | Gauche/Droite caché, Retour, Lecture/Pause, Audio, Sous-titres | Recule de 10 s / avance de 30 s ; Retour cache puis quitte ; les menus listent les pistes | MANUEL | Test partiel (émulateur, une seule piste) |
| TV6-10 | Mini-lecteur du film | Bouton mini-lecteur dans le lecteur | Le film continue en petit (si la box le permet) | MANUEL | Non testé |
| TV6-11 | Réglages en deux colonnes | Ouvrir Réglages | Catégories à gauche, page à droite ; Droite/OK entre, Gauche/Retour revient | MANUEL | Test partiel (émulateur) |
| TV6-12 | Jauges d'actualisation | Mise à jour & Cache → Chaînes, Films, Séries | La jauge se remplit, passe au vert puis revient avec le nouveau nombre | MANUEL | Test partiel (émulateur) |
| TV6-13 | Actualiser en quittant | Lancer Tout actualiser puis quitter et revenir | Les jauges ont continué | MANUEL | Non testé |
| TV6-14 | Vider le cache | Mise à jour & Cache → Vider le cache | Message en haut « Cache vidé · … libérés » ; la taille des images revient à ~0 | MANUEL | Test partiel (émulateur) |
| TV6-15 | Connexion | Réglages → Compte | Carte de verre en deux parties sur les affiches à 15 % ; l'œil montre le mot de passe ; Se connecter puis Continuer | MANUEL | Test partiel (émulateur) |
| TV6-16 | Premier lancement | Sans compte enregistré | La connexion s'ouvre seule, une fois | MANUEL | Non testé |
| TV6-17 | Calculs | Guide, flou, genres, progression des jauges | Tests `TimelineTest`, `BlurTest`, `SyncStoreTest` | AUTO | Test réussi (tests unitaires) |
| TV6-18 | Tout le reste | Rangement, ordre TNT, favoris, chaînes masquées, reprise, épisode suivant | Comme en 0.5.0 | MANUEL | Non testé |

## C octodecies. LaunchOS 1.7.0 : lecteur de musique

**Essayé sur l'émulateur Android TV (API 31, 1920 × 1080) avec trois MP3 dans le stockage interne, pas sur la
box ni avec une clé USB.** Vérifié aussi : 368 tests (dont `LrcTest`, `Id3LyricsTest`, `MusicLibraryTest`), lint
sans erreur, APK de 583 099 octets (limite 737 280). Détail : [12-lecteur-musique.md](12-lecteur-musique.md).

| ID | Test | Action | Attendu | Type | Résultat |
|---|---|---|---|---|---|
| M17-01 | Carte sur l'accueil | Ouvrir l'accueil | Carte « Musique » au-dessus du dock à droite, à la hauteur du nom de l'appli | MANUEL | Test partiel (émulateur) |
| M17-02 | Accès | Haut depuis le dock, OK, « Autoriser l'accès », Autoriser | La carte prend le focus ; Android demande ; la collection apparaît | MANUEL | Test partiel (émulateur) |
| M17-03 | Clé USB | Brancher une clé avec un dossier de MP3 | La collection apparaît seule, au nom du dossier ; Réglages → Musique montre la clé, sa place et ses pistes | MANUEL | Non testé |
| M17-04 | Ordre et recherche | Ouvrir la collection, taper un mot ou un numéro | Pistes dans l'ordre des noms ; la recherche filtre | MANUEL | Test partiel (émulateur) |
| M17-05 | Paroles synchronisées | Lancer une piste avec des paroles dans le MP3 | La ligne en cours en grand, la traduction dessous, le texte défile avec le son | MANUEL | Test partiel (émulateur) |
| M17-06 | Paroles sur la carte | Revenir à l'accueil pendant la lecture | La carte montre la ligne en cours et la progression ; la lecture continue | MANUEL | Test partiel (émulateur) |
| M17-07 | Écran de veille | Laisser l'écran de veille LaunchOS démarrer pendant la lecture | L'heure, la ligne de paroles et sa traduction ; la musique continue ; le bloc bouge chaque minute | MANUEL | Test partiel (émulateur) |
| M17-08 | Reprise | Redémarrer la box, revenir à l'accueil | La carte propose « Reprendre » sur la dernière piste ; OK puis Lecture reprend | MANUEL | Test partiel (émulateur, appli relancée) |
| M17-09 | Autre son | Lancer Netflix ou SFR TV pendant la musique | La musique se met en pause | MANUEL | Non testé |
| M17-10 | Mise en veille | Minuteur de veille pendant la musique | La box se met en veille et la musique s'arrête | MANUEL | Non testé |
| M17-11 | Télécommande | Lecture/Pause de la télécommande, hors du lecteur | Met en pause et reprend | MANUEL | Non testé |
| M17-12 | Enceinte JBL | Écouter sur l'enceinte Bluetooth | Le son sort sur la JBL ; BT-05 toujours bon | MANUEL | Non testé |
| M17-13 | Clé retirée | Retirer la clé pendant la lecture | La lecture s'arrête sans planter ; la collection disparaît | MANUEL | Non testé |
| M17-14 | Réglages | Réglages → Musique | Les 7 catégories sont joignables (la colonne défile) ; la carte se coupe et revient | MANUEL | Test partiel (émulateur) |

## C novodecies. LaunchOS 1.8.0 : hub du lecteur, paroles mot par mot, bulle, nouvelle identité

**Essayé sur l'émulateur Android TV (API 31, 1920 × 1080, rendu par la carte graphique du Mac) avec quatre MP3 dans le
stockage interne, pas sur la box.** Les mots s'allument au bon moment sur les pistes essayées. La lenteur et le décalage
vus sur la box ne sont pas reproduits ici : à revérifier sur la box (M18-03). Détail :
[12-lecteur-musique.md](12-lecteur-musique.md).

| ID | Test | Action | Attendu | Type | Résultat |
|---|---|---|---|---|---|
| M18-01 | Hub | Ouvrir le lecteur | Le hub : le nom d'album (ou du dossier) plus grand que l'écran derrière, presque noir, qui glisse lentement jusqu'à montrer tout le mot ; une lumière passe sur les lettres ; menu en lecture/reprendre, Favoris, collections, Rechercher, options | MANUEL | Test partiel (émulateur) |
| M18-02 | Hub → page → hub | OK sur une collection, puis Retour | La page de la collection ; Retour revient au hub ; Retour depuis le hub ferme le lecteur | MANUEL | Test partiel (émulateur) |
| M18-03 | Paroles à l'ouverture | Lancer une longue piste depuis la clé | Les paroles s'affichent tout de suite et suivent le son | MANUEL | Validation manuelle nécessaire |
| M18-04 | Mot par mot | Écouter une piste aux paroles mot par mot | Chaque mot s'allume pendant qu'il est chanté ; la traduction reste dessous | MANUEL | Test partiel (émulateur) |
| M18-05 | Décalage | Options des paroles → Décalage, Gauche/Droite, OK | Les paroles avancent ou reculent par pas de 0,1 s ; OK remet à zéro | MANUEL | Non testé |
| M18-06 | Options | Taille, traduction, mot par mot | Le texte change aussitôt ; Haut/Bas restent dans le panneau ; Retour le ferme | MANUEL | Test partiel (émulateur) |
| M18-07 | Favoris | ♥ pendant la lecture ; appui long sur une piste | La piste rejoint Favoris (hub et menu) ; encore là après avoir rebranché la clé | MANUEL | Test partiel (émulateur, sans clé) |
| M18-08 | Menu et « En lecture » | Gauche depuis la liste ; « En lecture » | Le menu s'ouvre avec ses noms ; les paroles prennent toute la largeur | MANUEL | Test partiel (émulateur) |
| M18-09 | Bulle | Autoriser dans Réglages → Musique, lancer une piste, ouvrir YouTube sans vidéo | Bulle en haut à droite avec le titre ; disparaît à la pause, sur LaunchOS et sur l'écran de veille | MANUEL | Test partiel (émulateur, Réglages Android) |
| M18-10 | Carte de l'accueil | Accueil pendant la lecture | Carte compacte centrée sur le nom de l'appli : « En lecture », titre, ligne en cours, progression | MANUEL | Test partiel (émulateur) |
| M18-11 | Démarrage | Redémarrer la box | Écran noir : le monogramme s'écrit, le point se pose, le nom vient ; puis l'accueil | MANUEL | Test partiel (émulateur) |
| M18-12 | Icônes | Applis d'Android TV, dock | Nouvelles bannières de LaunchOS et LaunchOS TV | MANUEL | Test partiel (émulateur, LaunchOS TV) |
| M18-14 | Démarrage de LaunchOS TV | Ouvrir LaunchOS TV depuis l'accueil | Le monogramme s'écrit, le point corail, « LaunchOS TV », puis l'appli ; une touche le passe ; rien au retour d'un film | MANUEL | Test partiel (émulateur) |
| M18-13 | Son | Écouter une longue piste sur la TV et sur la JBL | Aucun grésillement, aucun à-coup | MANUEL | Validation manuelle nécessaire |

## C vicies. LaunchOS 2.0.0 : système de design commun et fiabilité

Résultats remplis après la campagne sur l'émulateur Android TV (API 31). La box, la clé USB et l'enceinte ne sont pas
disponibles à l'émulateur : ces lignes restent à valider sur la box. Système de design :
[13-systeme-de-design.md](13-systeme-de-design.md).

| ID | Test | Action | Attendu | Type | Résultat |
|---|---|---|---|---|---|
| M20-01 | Accueil | Passer d'une appli à l'autre au D-pad | La lueur change de couleur en un tiers de seconde puis reste fixe ; nom de l'appli sans reflet | MANUEL | Test réussi (émulateur) |
| M20-02 | Pastilles du haut | Parcourir les pastilles | Blanches au focus, sombres sinon ; le nom s'ouvre à côté de l'icône | MANUEL | Test réussi (émulateur) |
| M20-03 | Menus Bluetooth et réseau | Ouvrir chaque menu | Apparition courte ; appareil connecté dans un disque doré ; Retour ferme | MANUEL | Test partiel (émulateur, aucun appareil Bluetooth) |
| M20-04 | Réglages | Parcourir toutes les catégories | Icônes au trait fin, focus blanc, coches dorées ; aucune ligne coupée | MANUEL | Test partiel (émulateur, Général et Écran d'accueil) |
| M20-05 | Lecteur | Hub, collection, recherche, En lecture, options | Focus visible partout ; Retour revient au hub ; aucune animation en boucle | MANUEL | Test partiel (émulateur, après corrections ; recherche non testée) |
| M20-06 | Lecteur, erreurs | Fichier illisible, fin de liste | La lecture s'arrête proprement ; l'appli reste utilisable | MANUEL | Non testé |
| M20-07 | Télécommande illustrée | Boutons de la télécommande → changer de bouton | Le projecteur glisse vers le bouton puis tout s'arrête | MANUEL | Test réussi (émulateur) |
| M20-08 | Mises à jour | Vérifier sans réseau | Anneau rouge et message « GitHub ne répond pas… » | MANUEL | Test réussi (émulateur, réseau coupé) |
| M20-09 | Animations coupées | Options pour les développeurs → échelles à 0 | Tout s'affiche, rien ne bouge | MANUEL | Test réussi (émulateur, accueil et lecteur) |
| M20-10 | Sur la box | Bluetooth (JBL), CEC, volume, SFR TV après installation | Comme avant | MANUEL | Validation manuelle nécessaire |

## C unvicies. LaunchOS TV 0.8.0 : système de design commun, stabilité, vie privée

Résultats remplis après la campagne sur l'émulateur avec le serveur factice (`mibox/tv/mock`). Le vrai serveur Xtream
n'est pas testé.

| ID | Test | Action | Attendu | Type | Résultat |
|---|---|---|---|---|---|
| T08-01 | Démarrage | OK ou Retour pendant l'écran de démarrage | Il se ferme et la touche agit | MANUEL | Test réussi (émulateur) |
| T08-02 | Menu latéral | Ouvrir, fermer, parcourir | Rubrique choisie en corail ; Droite revient dans la page | MANUEL | Test réussi (émulateur) |
| T08-03 | Connexion | Se connecter, puis supprimer le compte | Pas de saisie automatique ; Supprimer demande un second OK ; tout est effacé | MANUEL | Non testé (la suppression du compte n'a pas été lancée) |
| T08-04 | Accueil, Films, Séries | Haut et Bas entre les rangées, vite | Le focus suit sans se perdre | MANUEL | Test réussi (émulateur, après correction) |
| T08-05 | Erreurs | Couper le serveur, puis Réessayer | Message simple et bouton Réessayer qui marche | MANUEL | Test partiel (message et bouton vus ; la page se recharge seule au retour du serveur ; appui sur Réessayer non testé) |
| T08-06 | Guide TV | Parcourir, Gauche et Droite | Premier programme choisi, textes lisibles | MANUEL | Test réussi (émulateur, après corrections) |
| T08-07 | Film et Série | Ouvrir une fiche de chaque | Même mise en page ; bande-annonce seulement si YouTube | MANUEL | Test partiel (bande-annonce non vue) |
| T08-08 | Lecteur | Lecture, avance, épisode suivant | Comme avant | MANUEL | Test partiel (film lu ; épisode suivant et mini-lecteur non testés ; le direct factice s'arrête à la fin de son extrait) |
| T08-09 | Réglages | Jauges, Vider le cache, effacer les favoris | Second OK demandé ; textes lisibles sur le focus blanc | MANUEL | Test partiel (double confirmation des favoris vérifiée ; Vider le cache non testé) |
| T08-10 | Vrai serveur | Chaînes, films, séries sur la box | Comme avant | MANUEL | Validation manuelle nécessaire |

## C duovicies. LaunchOS 2.1.0 et LaunchOS TV 0.9.0 : réglages, menus, transitions, barre du haut, rangement TV

Émulateur Android TV (API 31) ; serveur factice pour LaunchOS TV, avec des cas difficiles (versions HD/SD/4K, même
chaîne dans deux groupes, chaînes étrangères, noms décorés ou vides, sans logo, sans guide). Mesures de fluidité :
`audits/apercus/2.1.0/mesures.md` (non versionné).

| ID | Test | Action | Attendu | Type | Résultat |
|---|---|---|---|---|---|
| M21-01 | Réglages | Parcourir les 5 catégories | Sections titrées, une icône par fonction, chaque page ouverte sur son titre | MANUEL | Test réussi (émulateur) |
| M21-02 | Réglages conservés | Changer 4 réglages en 2.0.0, installer 2.1.0 | Applis par ligne, dock, format de l'heure, carte musique inchangés | MANUEL | Test réussi (émulateur) |
| M21-03 | Menus du haut | Ouvrir et fermer réseau, Bluetooth, minuteur, avec Retour | Même présentation ; fermeture animée ; le focus revient sur la pastille | MANUEL | Test réussi (émulateur, sans appareil Bluetooth) |
| M21-04 | Transitions | Ouvrir et fermer Réglages, Mises à jour, Boutons, fiche d'une appli | Fondu court ; Retour rend le focus à l'élément qui a ouvert | MANUEL | Test réussi (émulateur) |
| M21-05 | Animations coupées | Échelles d'animation à 0 | Menus et pages s'affichent à l'instant, rien ne reste à l'écran | MANUEL | Test réussi (émulateur) |
| M21-06 | Veille sans permission | Ouvrir Veille sans `WRITE_SECURE_SETTINGS` | Choix grisés, message clair, réglage Android accessible | MANUEL | Non testé (permission accordée sur l'émulateur pour l'étude) |
| T09-01 | Barre du haut | Haut depuis une page, Gauche/Droite, Bas | Entre sur la section affichée, change de section, revient dans la page | MANUEL | Test réussi (émulateur) |
| T09-02 | Barre qui s'efface | Descendre dans les rangées de Films puis remonter | La barre s'efface puis revient | MANUEL | Test réussi (émulateur) |
| T09-03 | Rayons TV | Parcourir Favoris, Récentes, thèmes, pays, groupes du fournisseur | Rayons justes ; Retour depuis les groupes revient aux rayons | MANUEL | Test réussi (émulateur) |
| T09-04 | Versions | Appui long sur une chaîne en HD et 4K | « Regarder en 4K » proposé ; Favoris et Masquer agissent sur la chaîne | MANUEL | Test partiel (lancement d'une autre version non testé) |
| T09-05 | Favori sur une version | Ajouter une version aux favoris | L'étoile apparaît, le rayon Favoris la contient | MANUEL | Test réussi (émulateur) |
| T09-06 | En direct / Guide | Haut depuis les rayons, Droite, OK, Retour | Le guide s'ouvre et Retour revient à TV | MANUEL | Test réussi (émulateur) |
| T09-07 | Vraies listes | Rangement avec le fournisseur réel sur la box | Rayons cohérents, aucune chaîne perdue | MANUEL | Validation manuelle nécessaire |

## C tervicies. LaunchOS 2.2.0 et LaunchOS TV 0.10.0 : aperçu de l'accueil, sélecteurs, réglages TV

Émulateur Android TV (API 31), serveur factice pour LaunchOS TV. Fluidité mesurée pendant la navigation
(`dumpsys gfxinfo`) : 0 image saccadée ; 99ᵉ centile 9 ms (choix de disposition avec aperçu), 8 ms (catégories
LaunchOS), 21 ms (catégories TV), 9 ms (sélecteurs et interrupteurs TV), 8 ms (défilement d'une page TV).

| ID | Test | Action | Attendu | Type | Résultat |
|---|---|---|---|---|---|
| M22-01 | Aperçu de l'accueil | Passer sur 4, 5, 7 colonnes, 2 rangées, 30 % | L'aperçu suit, marqué « Aperçu », sans rien changer avant OK | MANUEL | Test réussi (émulateur) |
| M22-02 | Aperçu fidèle | Garder 5 colonnes puis 2 rangées et 30 %, revenir à l'accueil | Même taille de tuiles, dock à la même hauteur (à ~10 dp près), même opacité | MANUEL | Test réussi (émulateur) |
| M22-03 | Sélecteur | OK sur une autre valeur ; Haut/Bas vers une ligne de valeurs | La pastille glisse ; le focus arrive sur la valeur choisie | MANUEL | Test réussi (émulateur) |
| M22-04 | Animations coupées | Échelles d'animation à 0, changer une valeur | Pastille et aperçu changent à l'instant | MANUEL | Test réussi (émulateur) |
| M22-05 | Réglages compacts | Ouvrir Réglages de LaunchOS et de LaunchOS TV | Texte et lignes plus petits, page de largeur fixe, espace libre à droite, rien de coupé | MANUEL | Test réussi (émulateur) |
| M23-01 | Box inconnue | Émulateur : Réglages › Système › Boutons de la télécommande | « La télécommande de cette box n'est pas une de celles que LaunchOS connaît », aucun bouton listé | MANUEL | Test réussi (émulateur) |
| M23-02 | Mi Box S 2e génération | Netflix, YouTube, Prime Video sur la vraie télécommande | Comme en 2.2.0 | MANUEL | Validation manuelle nécessaire |
| M23-03 | Mi Box S (1re génération) | Netflix puis Live sur sa télécommande | Netflix ouvre Netflix, Live ouvre Mi TV+ | MANUEL | Validation manuelle nécessaire |
| M23-04 | Touche Netflix, Mi Box S, Netflix désactivé | Bouton Netflix réglé sur une autre appli ; touche Netflix | L'appli choisie s'ouvre | MANUEL | Non testé |
| M24-01 | Écran de démarrage | Redémarrer la box | Anneaux de lumière depuis le centre, « LaunchOS » au milieu, puis l'accueil | MANUEL | Test réussi (émulateur) |
| M24-02 | Animations coupées | Échelles d'animation à 0, redémarrer | Une image fixe de l'onde et le nom, puis l'accueil | MANUEL | Test réussi (émulateur) |
| M24-03 | Sur la Mi Box S 2e génération | Redémarrer la box | Onde fluide, pas d'écran noir ni de saccade | MANUEL | Validation manuelle nécessaire |
| M24-04 | Sur la Mi Box S | Redémarrer la box | Onde (moins fine) ou le nom seul sur fond noir, jamais d'écran bloqué | MANUEL | Validation manuelle nécessaire |
| T10-10 | Démarrage plus court | Ouvrir LaunchOS TV depuis l'accueil ; appuyer sur une touche pendant l'animation | Animation d'environ 1,5 s puis l'appli ; une touche l'affiche tout de suite et compte | MANUEL | Test réussi (émulateur) |
| T10-11 | Lecture plus rapide | Lancer une chaîne et un film, zapper | L'image arrive plus vite, sans coupures nouvelles | MANUEL | Validation manuelle nécessaire |

### LaunchOS TV 0.11.0 (émulateur, 15/11/2026)

| ID | Test | Étapes | Attendu | Type | Statut |
|---|---|---|---|---|---|
| T11-01 | Ouvrir sur Favoris | Réglages › Général › Ouvrir sur › Favoris ; relancer deux fois depuis l'accueil | Une chaîne favorite au hasard en plein écran, étiquette « Favoris » | MANUEL | Test réussi (émulateur) |
| T11-02 | Zapping des favoris | Pendant la lecture ouverte sur Favoris : Haut, puis Retour | Haut passe à l'autre favori ; Retour mène à l'étagère Favoris | MANUEL | Test réussi (émulateur) |
| T11-03 | Bas dans les Favoris | Mini-lecteur allumé, étagère Favoris : Bas | Le mini-lecteur passe à la chaîne sélectionnée, cadre bien placé | MANUEL | Test réussi (émulateur) |
| T11-04 | Films et Séries | Ouvrir Films puis Séries ; descendre dans les rangées puis remonter | Carte arrondie avec texte, boutons, étiquette ; elle se replie puis se rouvre | MANUEL | Test réussi (émulateur) |
| T11-05 | Barre centrée | Passer d'une section à l'autre | Section affichée en pastille grise, barre centrée | MANUEL | Test réussi (émulateur) |
| T11-06 | Sur la box | Mêmes tests avec le vrai fournisseur et de vraies images | Même comportement, fluide | MANUEL | Validation manuelle nécessaire |

### LaunchOS TV 0.12.0 (émulateur, 15/11/2026)

| ID | Test | Étapes | Attendu | Type | Statut |
|---|---|---|---|---|---|
| T12-01 | Accueil en carte | Ouvrir l'Accueil, sélectionner Regarder | Carte arrondie, bouton sélectionné entier | MANUEL | Test réussi (émulateur) |
| T12-02 | Déplacer un favori | Favoris : appui long sur la 2e chaîne › Monter | Elle passe en tête, le panneau propose Descendre, la sélection suit | MANUEL | Test réussi (émulateur) |
| T12-03 | Mes chaînes seulement | Retirer l'étoile d'une chaîne très regardée, activer l'option | Sans l'option elle reste (sans étoile) ; avec, l'étagère ne garde que les chaînes étoilées | MANUEL | Test réussi (émulateur) |
| T12-04 | Créer le code | Code parental : 1234, puis confirmation fausse, puis juste | La confirmation fausse est refusée ; « Code actif » | MANUEL | Test réussi (émulateur) |
| T12-05 | Montrer les contenus adultes | Avec un code : désactiver « Masquer », code faux puis juste | Code faux refusé ; le bon montre les groupes | MANUEL | Test réussi (émulateur) |
| T12-06 | Verrou au départ | Après déverrouillage : Accueil de la box, revenir | Les contenus adultes sont de nouveau masqués | MANUEL | Test réussi (émulateur) |
| T12-07 | Supprimer le code | Code parental › code › Supprimer | « Aucun code », contenus adultes masqués | MANUEL | Test réussi (émulateur) |
| T12-08 | Groupe adulte réaffiché | Avec un code : Groupes des chaînes › groupe adulte › Afficher | Le code est demandé | MANUEL | Non testé |
| T12-09 | Sur la box | Mêmes tests avec le vrai fournisseur | Même comportement | MANUEL | Validation manuelle nécessaire |

### LaunchOS TV 0.13.0 (émulateur, 15/11/2026)

| ID | Test | Étapes | Attendu | Type | Statut |
|---|---|---|---|---|---|
| T13-01 | Identifiant seul | Compte : code du compte à code unique en identifiant, mot de passe vide | Connecté, compte enregistré | MANUEL | Test réussi (émulateur) |
| T13-02 | Identifiant seul refusé | Identifiant inconnu, mot de passe vide | « Ce fournisseur refuse l'identifiant seul… », compte enregistré inchangé | MANUEL | Test réussi (émulateur) |
| T13-03 | Avec le vrai fournisseur | Essayer l'identifiant seul | Selon le fournisseur : connecté, ou refus clair | MANUEL | Validation manuelle nécessaire |

### LaunchOS TV 0.14.0 (tests unitaires, 03/12/2026)

| ID | Test | Étapes | Attendu | Type | Statut |
|---|---|---|---|---|---|
| T14-01 | Rayon Chaînes TNT | Ouvrir la TV | « Chaînes TNT » juste après Favoris et Récentes : TF1, France 2, France 3… dans l'ordre | AUTO + MANUEL | Test réussi (tests unitaires) ; Validation manuelle nécessaire |
| T14-02 | Ordre par numéro | Un rayon ou un groupe dont le fournisseur envoie 4000 avant 1 | 1, 2, 3… puis 4000 | AUTO + MANUEL | Test réussi (tests unitaires) ; Validation manuelle nécessaire |
| T14-03 | Une entrée par chaîne | Groupe du fournisseur avec TF1 FHD, HD et SD ; appui long sur TF1 | Une seule TF1 ; l'appui long propose HD et SD | AUTO + MANUEL | Test réussi (tests unitaires) ; Validation manuelle nécessaire |
| T14-04 | Groupes français d'abord | Groupes du fournisseur, ordre Intelligent | Groupes FR, puis sans pays, puis Belgique/Suisse…, puis le reste | AUTO + MANUEL | Test réussi (tests unitaires) ; Validation manuelle nécessaire |
| T14-05 | Avec le vrai fournisseur | Chercher TF1, France 2, M6 dans la TV | Présentes dans Chaînes TNT | MANUEL | Validation manuelle nécessaire |

### LaunchOS TV 0.14.1 (tests unitaires, 09/12/2026)

| ID | Test | Étapes | Attendu | Type | Statut |
|---|---|---|---|---|---|
| T141-01 | Une chaîne par ligne dans Favoris et Récentes | Regarder TF1 HD puis TF1 FHD ; ouvrir Récentes | Une seule TF1 (FHD, la plus récente) ; l'appui long propose HD | AUTO + MANUEL | Test réussi (tests unitaires) ; Validation manuelle nécessaire |
| T10-01 | Réglages TV | Parcourir les 5 catégories | Sections titrées, une icône par fonction, valeurs côte à côte | MANUEL | Test réussi (émulateur) |
| T10-02 | Ouvrir sur | Choisir Dernière chaîne, relancer depuis l'accueil | La dernière chaîne démarre ; Haut/Bas zappent 18 → 19 → 20 | MANUEL | Test réussi (émulateur) |
| T10-03 | Ouvrir sur TV | Choisir TV, relancer | L'appli s'ouvre sur TV | MANUEL | Test réussi (émulateur) |
| T10-04 | Zapping inversé | Activer, relancer, Haut | De la chaîne 20 à la 19 | MANUEL | Test réussi (émulateur) |
| T10-05 | Touches Chaîne + / − | Avec l'inversion | Inchangées | MANUEL | Validation manuelle nécessaire (pas de touche Chaîne sur l'émulateur) |
| T10-06 | Décalage du guide | +1 h | « Météo » de 10:00 passe à 11:00 | MANUEL | Test réussi (émulateur) |
| T10-07 | Format de l'image | Vidéo 4:3, Adapté puis Zoom | Bandes noires, puis image pleine rognée en haut et en bas | MANUEL | Test partiel (TV testée ; Étiré, films et séries non testés) |
| T10-08 | Actualiser les listes | 12 h ou 24 h | Les listes ne se rechargent qu'après ce délai | MANUEL | Non testé (délai trop long pour l'émulateur) |
| T10-09 | Réglages conservés | Mise à jour 0.9.0 → 0.10.0 sur la box | Tous les choix d'avant gardés | MANUEL | Validation manuelle nécessaire |

### LaunchOS TV, prochaine version (non publiée) : à faire sur la box

Préparé le 24/12/2026. Rien n'est installé sur la box.

| ID | Test | Étapes | Attendu | Type | Statut |
|---|---|---|---|---|---|
| L1-01 | Mise à jour par-dessus 0.14.1 | Installer la nouvelle version sur l'ancienne | Compte, favoris, historique, groupes, réglages et code parental gardés | MANUEL | Non testé |
| L1-02 | Contenus adultes, code verrouillé | Parcourir Accueil, TV, Films, Séries, Recherche, Guide, Groupes, Chaînes masquées | Aucun titre ni groupe pour adultes | MANUEL | Non testé |
| L1-03 | Démarrage sur Dernière chaîne, code verrouillé | Regarder une chaîne protégée, quitter, rouvrir | La dernière chaîne permise démarre, pas la chaîne protégée | MANUEL | Non testé |
| L1-04 | Verrou en quittant l'appli | Donner le code, ouvrir une fiche protégée, Home, revenir | Le code est redemandé avant d'afficher la fiche | MANUEL | Non testé |
| L1-05 | Cinq codes faux | Taper cinq codes faux | Attente d'une minute, puis nouvel essai possible | MANUEL | Non testé |
| L1-06 | Compte enregistré | Réglages › Compte | Ni identifiant ni mot de passe affichés ; Se connecter fonctionne avec les champs vides | MANUEL | Non testé |
| L1-07 | Numéros TNT | TV › Chaînes TNT | 1 TF1 à 26 Paris Première, pour les chaînes que propose le fournisseur ; aucune chaîne étrangère mal numérotée | MANUEL | Non testé |
| L1-08 | Ordre du zapping | Lancer une chaîne depuis Accueil, Recherche et Guide, puis Haut et Bas | Même ordre que la liste TV, sans doublon | MANUEL | Non testé |
| L1-09 | Coupure du flux | Débrancher le réseau 10 s pendant une chaîne | « Nouvelle tentative… », puis reprise ou message clair | MANUEL | Non testé |
| L1-10 | Actualiser avec le vrai catalogue | Réglages › Données › Tout actualiser | Les listes restent affichées, puis sont remplacées ; pas de ralentissement ni de plantage | MANUEL | Non testé |
| L4-01 | Ouverture sans réseau | Ouvrir l'appli une fois, couper le Wi-Fi, la rouvrir | Les listes s'affichent quand même | MANUEL | Test partiel (émulateur, serveur éteint) |
| L4-02 | Direct une heure | Regarder une chaîne pendant une heure | Ni arrêt, ni plantage, ni image figée | MANUEL | Non testé (le décodeur de l'émulateur tombe toutes les 10 à 15 s) |
| L4-03 | Appuis longs dans le direct | Maintenir Haut, puis OK, avec la vraie télécommande | Chaîne précédente ; options de la chaîne | MANUEL | Non testé |
| L4-04 | Rappel du guide | Poser un rappel, regarder un film | Message deux minutes avant, sans couper le film | MANUEL | Test partiel (émulateur) |
| L4-05 | Fin du film | Lecteur › Minuterie › Fin du film, aller à la fin | La lecture s'arrête et rien d'autre ne démarre | MANUEL | Test partiel (émulateur, choix seulement) |
| L4-06 | JBL débranchée | Lancer un film sur la JBL, l'éteindre | Le film se met en pause | MANUEL | Non testé |
| L4-07 | Depuis l'accueil LaunchOS | Carte Reprendre, puis recherche d'un film | Le film reprend au bon endroit ; la fiche s'ouvre ; rien pour adultes | MANUEL | Test partiel (émulateur, sans code parental) |
| L4-08 | Fréquence d'écran (expérimental) | Réglages › Lecture, l'activer, lancer un film | Image fluide ; un court écran noir est normal | MANUEL | Non testé |

## C quatervicies. LaunchOS Vision (lots 2, 3, 5 et 6)

Vérifié sur l'émulateur Android TV (1920 × 1080) avec l'APK de release signé, le 24/12/2026. **Rien sur la box.** Détail :
[15-launchos-vision.md](15-launchos-vision.md).

| ID | Test | Procédure | Critère de réussite | Méthode | Résultat |
|---|---|---|---|---|---|
| VIS-01 | Mise à jour par-dessus | Installer sur la version actuelle | Anciens réglages et ordre des applis gardés, accueil Vision affiché | MIXTE | Test partiel (box, 25/12/2026 : mise à jour faite, accueil affiché ; à confirmer par le propriétaire) |
| VIS-02 | Navigation | Les quatre directions depuis chaque bord, avec la vraie télécommande | La sélection ne se perd jamais, tout reste fluide | MANUEL | Test partiel (émulateur) |
| VIS-03 | Fond animé | Rester 10 min sur l'accueil, en « Lent » puis « Normal » | Animation fluide, box pas plus chaude, navigation rapide | MANUEL | Non testé |
| VIS-04 | Retour au classique | Réglages → Apparence → Accueil → Classique, puis retour | Les deux accueils s'affichent, rien n'est perdu | MANUEL | Test partiel (émulateur) |
| VIS-05 | Barre et JBL | Volume + et − sur la JBL | Seule la barre LaunchOS s'affiche, avec le nom de l'enceinte | MANUEL | Test partiel (box, touches envoyées par ADB et son en HDMI : seule la barre LaunchOS se voit ; JBL et vraie télécommande à faire) |
| VIS-06 | Barre et TV | Volume + et −, son sur la Samsung | Une seule barre : celle de LaunchOS si la box règle le son, sinon celle de la Samsung | MANUEL | Non testé |
| VIS-07 | SFR TV | Ouvrir SFR TV, changer le volume | SFR TV marche, sans barre LaunchOS | MANUEL | Non testé |
| VIS-08 | Ouverture | Redémarrer la box en journée | Les cordes de lumière suivent le son, « Vision » s'ouvre, puis les applis arrivent ; son au bon volume | MANUEL | Test partiel (box, filmé ; son à juger à l'oreille) |
| VIS-09 | Minuterie | 15 min, attendre la fin | Le son descend pendant 30 s, veille, puis volume d'avant au réveil | MANUEL | Test partiel (émulateur : 7 à 0 en 30 s, volume rendu, y compris en quittant l'écran pendant le fondu) |
| VIS-10 | Veille | Laisser la box jusqu'à l'écran de veille | Le fond choisi, assombri, avec la date et l'heure, sans son ; une touche ramène là où tu étais | MANUEL | Test partiel (box : lancée seule après 10 min, aperçu mesuré ; retour par la vraie télécommande à vérifier) |
| VIS-11 | Textes et alignements | Depuis le canapé : accueil, centre de contrôle, Réglages, puis Accueil, Direct, Films et Réglages de LaunchOS TV | Tout se lit sans se pencher, rien de coupé, bords gauches alignés | MANUEL | Test partiel (émulateur, écrans revus un par un) |
| VIS-12 | Heure et police | Essayer les cinq polices de l'heure depuis le canapé | Heure nette, chiffres qui glissent, choix gardé | MANUEL | Test partiel (émulateur) |
| VIS-13 | Volume au bout | JBL au maximum puis à zéro, appuyer encore | La barre se montre et bute légèrement | MANUEL | Non testé (l'émulateur ne peut pas envoyer la vraie touche) |
| VIS-14 | Menu de LaunchOS TV | Gauche depuis chaque page, choisir une section, Retour | Le menu s'ouvre avec les noms, la page choisie s'affiche | MANUEL | Test partiel (émulateur) |
| VIS-15 | Petit écran du Direct | OK sur une chaîne, Retour, Retour | La sélection reste sur la chaîne regardée | MANUEL | Test partiel (émulateur) |
| VIS-16 | Fond animé dans la durée | Laisser l'accueil affiché 30 min puis naviguer | Le fond reste entier | MANUEL | Test partiel (émulateur, quelques minutes) |
| VIS-17 | Contour de sélection | Passer d'une appli à l'autre, vite et lentement | Le contour reste entier, sans coins isolés ni teinte sur la voisine | MANUEL | Test partiel (box, filmé avec des touches envoyées par ADB) |
| VIS-18 | Touche Accueil | Depuis les Paramètres d'Android, puis depuis l'accueil déjà affiché | L'accueil apparaît, sur le premier onglet et la première appli | MANUEL | Test partiel (box, touche envoyée par ADB) |
| VIS-19 | Galerie des fonds | Réglages, Fonds d'écran, Galerie, parcourir vite puis s'arrêter | Aucun à-coup, le fond s'anime quand la sélection s'arrête | MANUEL | Test partiel (box, mesuré avec des touches envoyées par ADB) |
| VIS-20 | Appui long | OK maintenu sur une appli, descendre dans le menu | La ligne choisie est la seule éclairée ; « Désinstaller » absent des applis à garder | MANUEL | Test partiel (box, touche Menu envoyée par ADB, désinstallation annulée) |
| VIS-21 | Performances et Système | Réglages, Performances, Moniteur en direct, puis Système | Les courbes avancent chaque seconde, toutes les lignes se lisent | MANUEL | Test partiel (box, par ADB) |
| VIS-22 | Icônes animées | Passer sur les boutons du haut, le centre de contrôle, les réglages | Un geste court par icône, puis plus rien ne bouge | MANUEL | Test partiel (box, filmé avec des touches envoyées par ADB) |
| VIS-23 | Changement de minute | Regarder l'heure de l'accueil passer à la minute suivante | Seul le chiffre qui change roule, sans saut | MANUEL | Test partiel (box, filmé) |
| VIS-24 | Glissement entre les applis | Gauche et Droite, un par un puis maintenu | Le contour glisse sans saut et s'arrête net | MANUEL | Test partiel (box, mesuré avec des touches envoyées par ADB) |
| VIS-25 | La veille dans la durée | Regarder la veille 25 minutes | L'heure change de place toutes les 2 minutes ; le fond s'éteint au bout de 20 minutes | MANUEL | À tester |
| VIS-26 | Touches de LaunchOS TV | Droite maintenue en bout de rangée, double OK, Retour maintenu, Haut et Bas en plein écran | Rien ne s'ouvre ni ne change sans l'avoir voulu | MANUEL | Test partiel (box, Droite et double OK envoyés par ADB) |

### Lecteur de musique refait

Essayé sur l'émulateur Android TV (1920 × 1080) le 25/12/2026, avec 61 pistes fabriquées pour l'essai (pochettes, paroles, sans
étiquettes), puis 1 561. **Pas encore avec une vraie clé USB sur la box.** Ces lignes remplacent M17 et M18 pour le lecteur
lui-même. Détail : [12-lecteur-musique.md](12-lecteur-musique.md).

| ID | Test | Procédure | Critère de réussite | Méthode | Résultat |
|---|---|---|---|---|---|
| MUS-01 | Premier lancement | Ouvrir Musique sans l'autorisation | Une phrase et un bouton ; la bibliothèque arrive après l'accord | MANUEL | Test partiel (émulateur) |
| MUS-02 | Clé USB | Brancher une clé avec des dossiers de musique | Les albums arrivent seuls, avec leurs pochettes et les accents justes | MANUEL | Non testé |
| MUS-03 | Navigation | Les quatre directions partout, touche maintenue, Retour | La sélection ne se perd jamais ; Retour retrouve la place d'avant | MANUEL | Test partiel (émulateur, dont 600 touches au hasard) |
| MUS-04 | Lecture | Lancer un titre, avancer sur la barre, titre suivant | Le son suit, les titres s'enchaînent | MANUEL | Test partiel (émulateur, sans écouter) |
| MUS-05 | Aléatoire et répétition | Les deux boutons, puis laisser finir un titre | L'ordre change ; tout, ou un seul titre, recommence | MIXTE | Test partiel (tests unitaires ; émulateur, boutons et ordre de la file) |
| MUS-06 | Paroles | Une piste avec paroles, sur la TV puis sur la JBL | Les mots s'éclairent avec la voix ; le décalage se corrige | MANUEL | Test partiel (émulateur, sans écouter) |
| MUS-07 | File | Appui long, « Lire ensuite », puis « À suivre » | Le titre passe juste après ; OK dans la liste y va | MANUEL | Test partiel (émulateur, le titre choisi arrive en tête) |
| MUS-08 | Recherche | Quelques lettres, puis un numéro | Titres, artistes et albums pendant la frappe | MANUEL | Test partiel (émulateur, lettres) |
| MUS-09 | Repos | 12 secondes sans rien toucher pendant la lecture | Les boutons s'effacent ; la première touche ne fait que les ramener | MANUEL | Test partiel (émulateur) |
| MUS-10 | Clé retirée | La retirer pendant la lecture | La musique s'arrête, rien ne plante, la liste se met à jour | MANUEL | Test partiel (émulateur, dossier effacé) |
| MUS-11 | Accueil | Laisser changer de titre sur l'accueil | La carte change de titre et de pochette | MANUEL | Test partiel (émulateur) |
| MUS-12 | Fluidité sur la box | Faire défiler Titres et Albums, ouvrir un album | Aucun à-coup | MIXTE | Non testé |

### Mi Box S de 1re génération (LaunchOS 3.0.0)

| ID | Sujet | Étapes | Attendu | Type | Résultat |
|---|---|---|---|---|---|
| ONE-01 | Mise à jour | Réglages › Mises à jour, vérifier, installer | 3.0.0 installée, réglages et ordre des applis gardés | MANUEL | Non testé |
| ONE-02 | Édition légère | Réglages › Fonds d'écran | Trois fonds fixes et Noir pur, aucun autre | MANUEL | Test partiel (émulateur) |
| ONE-03 | Fluidité | Parcourir l'accueil et les réglages | Aucun à-coup gênant | MANUEL | Non testé |
| ONE-04 | Redémarrage | Couper et remettre le courant | Ouverture courte, puis LaunchOS | MANUEL | Non testé |
| ONE-05 | Nettoyage | Maintenir OK sur « Mises à jour de LaunchOS », lancer, accepter | Tout est coupé, la page ne revient plus | MANUEL | Test partiel (émulateur) |
| ONE-06 | Télécommande | Netflix puis Live | Les applis choisies en novembre s'ouvrent | MANUEL | Non testé |
| ONE-07 | Débogage | Après « Couper le débogage », essayer de se connecter | Port 5555 fermé | MANUEL | Non testé |

## D. Applications

La liste est à ajuster après l'audit, selon les applications réellement installées et celles que vous utilisez.

Critères, à vérifier dans l'ordre : ① installée · ② se lance · ③ navigable à la télécommande · ④ connectée au compte · ⑤ lecture vidéo · ⑥ son (TV **et** JBL) · ⑦ qualité attendue (HD/4K/HDR) · ⑧ OK après redémarrage.

| App | Package | ① | ② | ③ | ④ | ⑤ | ⑥ | ⑦ | ⑧ | Statut E0 |
|---|---|---|---|---|---|---|---|---|---|---|
| Netflix | `com.netflix.ninja` | | | | | | | | | ⬜ |
| YouTube | `com.google.android.youtube.tv` | | | | | | | | | ⬜ |
| YouTube Music | `com.google.android.youtube.tvmusic` | | | | | | | | | ⬜ |
| Prime Video | `com.amazon.amazonvideo.livingroom` | | | | | | | | | ⬜ |
| Disney+ | à confirmer | | | | | | | | | ⬜ |
| Max | `com.wbd.stream` | | | | | | | | | ⬜ |
| MyCANAL | à confirmer | | | | | | | | | ⬜ |
| Molotov | à confirmer | | | | | | | | | ⬜ |
| Plex | à confirmer | | | | | | | | | ⬜ |
| VLC | `org.videolan.vlc` | | | | | | | | | ⬜ |
| Spotify | `com.spotify.tv.android` | | | | | | | | | ⬜ |
| Kodi | `org.xbmc.kodi` | | | | | | | | | ⬜ |
| IPTV Smarters | `com.nst.iptvsmarterstvbox` | | | | | | | | | ⬜ |
| IronTV Max | `com.mbm_soft.irontvmax` | | | | | | | | | ⬜ |
| **SFR TV** | `com.sfr.androidtv.launcher` | | | | | | | | | ⬜ (voir C bis) |

**DRM :** le niveau Widevine (L1 attendu) sera vérifié au moyen des informations de lecture des applications (par exemple la résolution affichée par Netflix). Aucune vérification ne nécessite de modifier l'appareil.
