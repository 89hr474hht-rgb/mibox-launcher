# Lot 7 : debloat, fiches prêtes à appliquer

**Statut (24/12/2026) : préparé, rien n'est appliqué.** Aucune commande de cette page n'a été lancée sur la box.
Chaque étape attend l'accord explicite du propriétaire, pour cette étape, à un moment où personne ne regarde la télé.

Règles : une étape à la fois, désactivation seulement (`pm disable-user --user 0`), jamais de désinstallation. Les paquets
de la liste rouge de [mibox/AGENTS.md](../AGENTS.md) ne sont dans aucune fiche.

## Avant chaque étape

1. Relever l'état, en lecture seule : liste des paquets désactivés, `dumpsys meminfo` (mémoire libre), Home actif.
2. Vérifier que l'étape précédente est validée.
3. Montrer la fiche au propriétaire et attendre son accord.

## Fiche E9 : personnalisation partenaire

| | |
|---|---|
| Paquet | `com.xiaomi.android.tvsetup.partnercustomizer` |
| Liste | [E9-remote-shortcuts.txt](../lists/E9-remote-shortcuts.txt) |
| Rôle | Gère les boutons raccourcis de la télécommande quand Google TV est l'accueil |
| Pourquoi | LaunchOS gère déjà le bouton YouTube ; environ 14 Mo |
| Risque | Bouton YouTube muet si le service « Boutons de la télécommande LaunchOS » est coupé |
| **Bloquant** | Le vrai bouton YouTube doit d'abord ouvrir YouTube une seule fois (test YT-01, **non testé**) |
| Appliquer | `TV_HOST=<box> tools/disable.sh mibox/lists/E9-remote-shortcuts.txt` |
| Annuler | `TV_HOST=<box> tools/restore.sh mibox/lists/E9-remote-shortcuts.txt` |
| Tests | YT-01, YT-02, volume, Home, Retour, puis redémarrage et YT-01 de nouveau |

## Fiche E12 : Chromecast intégré

| | |
|---|---|
| Paquet | `com.google.android.apps.mediashell` |
| Liste | [E12-cast.txt](../lists/E12-cast.txt) |
| Rôle | Reçoit les vidéos envoyées depuis un téléphone |
| Pourquoi | Pas utilisé dans la maison ; environ 34 Mo |
| Risque | Plus aucune diffusion depuis un téléphone, y compris le bouton « Diffuser » de YouTube et Netflix |
| À demander | Quelqu'un de la famille diffuse-t-il depuis son téléphone ? |
| Appliquer | `TV_HOST=<box> tools/disable.sh mibox/lists/E12-cast.txt` |
| Annuler | `TV_HOST=<box> tools/restore.sh mibox/lists/E12-cast.txt` |
| Tests | Netflix, YouTube et Prime Video lisent une vidéo ; télécommande ; redémarrage |

## Fiche E13 : Miracast

| | |
|---|---|
| Paquet | `com.xiaomi.wfdsinkhelperservice` |
| Liste | [E13-miracast.txt](../lists/E13-miracast.txt) |
| Rôle | Recopie l'écran d'un téléphone sur la télé |
| Pourquoi | Une surface d'accès en moins si personne ne s'en sert ; mémoire non relevée |
| Risque | Le projet d'origine le garde actif sur ce modèle et personne ne l'a signalé désactivé. Le paquet tourne avec l'identité système. |
| Appliquer | `TV_HOST=<box> tools/disable.sh mibox/lists/E13-miracast.txt` |
| Annuler | `TV_HOST=<box> tools/restore.sh mibox/lists/E13-miracast.txt` |
| Tests | Image et son HDMI, JBL, télécommande, mise en veille et réveil, redémarrage |

## À étudier, sans fiche : `com.xiaomi.tvqs.overseas`

Collecteur de journaux et de plantages Xiaomi (ses récepteurs s'appellent `UPLOAD`, `LOG`, `DROPBOX_ENTRY_ADDED`). Jamais
testé désactivé, ici ou dans le projet d'origine, et il tourne avec l'identité système. Il reste actif. Première étape
proposée : regarder pendant une journée s'il envoie quelque chose, en lecture seule, avant de décider.

## Ordre proposé

1. YT-01 avec la vraie télécommande, puis **E9**.
2. **E12**, si personne ne diffuse depuis un téléphone.
3. **E13**, seulement après une semaine sans souci.

## Après chaque étape

Comparer la mémoire libre avant et après, cocher les tests dans [02-plan-de-tests.md](02-plan-de-tests.md) avec le retour du
propriétaire, puis attendre un jour avant l'étape suivante. Au moindre doute : la commande « Annuler », sans chercher plus loin.
