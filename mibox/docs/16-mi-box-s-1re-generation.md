# Mi Box S de 1re génération : édition légère et nettoyage

Box `MIBOX4`, nom de code `oneday`, Android TV 9, 2 Go de mémoire, puce graphique Mali-450. **Statut (26/12/2026) : essayé sur
émulateur seulement, jamais sur la vraie box.**

## Édition légère

LaunchOS la choisit seul, d'après le nom de code de la box (`Light.java`). Le même fichier s'installe sur les deux box ; la 2e
génération ne change pas.

| | 2e génération | 1re génération |
|---|---|---|
| Fonds | treize, animés | Prisme, Aurore, Dunes : des images fixes, plus Noir pur |
| Moteur 3D (OpenGL) | oui | jamais lancé : les fonds demandent une précision que cette puce n'a pas |
| Ouverture | 3,6 s, cordes de lumière | 2,2 s, le nom seul |
| Animations | complètes | réduites au départ, modifiable |
| Barre de volume LaunchOS | activée | coupée au départ, modifiable |
| Écran de veille | sept ambiances | heure seule, noir, en lecture |

Pour l'essayer sur un émulateur : `./gradlew -Pmibox -PmiboxLight :app:assembleRelease`. À ne jamais publier. Le workflow
`android9.yml` démarre cette édition sur Android TV 9 et échoue au moindre plantage.

## Installer la mise à jour

1. Réglages › Système › Mises à jour de LaunchOS › Vérifier maintenant.
2. Mettre à jour, puis accepter la fenêtre d'Android.

## Nettoyage à usage unique

1. Activer le débogage USB : Réglages d'Android › Préférences relatives à l'appareil › À propos, sept fois OK sur « Build », puis Options
   pour les développeurs › Débogage USB.
2. LaunchOS : Réglages › Système, **maintenir OK** sur « Mises à jour de LaunchOS ».
3. « Lancer le nettoyage », puis OK (ou Autoriser) dans la fenêtre d'Android. Ne pas cocher « Toujours ».
4. À la fin, « Couper le débogage et terminer ». La page ne revient plus.

Il désactive, pour l'utilisateur 0, les paquets de [oneday-nettoyage.txt](../lists/oneday-nettoyage.txt), et eux seuls : ce sont ceux
choisis le 15/11/2026. L'accueil de Google n'est coupé que si LaunchOS est bien l'accueil. Netflix est à part, décoché au départ.
Il compile ensuite LaunchOS et LaunchOS TV pour le processeur (`cmd package compile -m speed`).

Une appli ne peut pas en désactiver une autre : la page passe donc par le port de débogage de la box elle-même (127.0.0.1), avec une clé
créée pour l'occasion et jamais enregistrée. Si le nettoyage échoue, la page reste disponible.

**Annuler** : `tools/restore.sh mibox/lists/oneday-nettoyage.txt` depuis un ordinateur, ou paquet par paquet dans les réglages
d'Android, page Applications.
