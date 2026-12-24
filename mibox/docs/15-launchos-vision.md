# LaunchOS Vision : ce qui change dans l'accueil

**Statut (24/12/2026) : code et émulateur seulement. Rien n'est installé sur la box, rien n'est publié.** Les réglages Vision
sont dans un fichier à part (`vision`) : les anciens réglages, l'ordre des applis et la clé de signature ne bougent pas.

## Lot 2 : socle et accueil

- Accueil Vision : horloge, onglets Favoris, Récentes, Vidéo, Musique, Toutes, carte Reprendre (LaunchOS TV), capsule en haut à
  droite (réseau, sortie audio, minuterie, centre de contrôle, réglages).
- L'accueil classique reste là : Réglages → Apparence → Accueil → Classique. Le retour se fait par les anciens réglages, première
  ligne « LaunchOS Vision ».
- Filet de sécurité : trois plantages en cinq minutes coupent le fond et les effets ; trois de plus ramènent l'accueil classique.
- Avant le premier lancement, une copie des anciens réglages est gardée (`avant-vision.json`).

## Fonds animés

Treize thèmes dessinés par le code, sans image ni vidéo : Prisme, Aurore, Marée, Dunes, Pinède, Soie, Encre, Nébuleuse, Orbite,
Ville, Braises, Lignes, Bulles, plus Noir pur. Chacun accepte dix jeux de couleurs (dont celui de l'appli sélectionnée et celui de
l'heure), cinq animations ajoutées (poussière, neige, lucioles, pluie, étoiles filantes), quatre vitesses et trois luminosités.
Le thème peut changer tout seul, chaque jour ou chaque heure.

Sur l'émulateur : 15 images par seconde en « Lent », aucune image calculée en « Fixe ». Le fond est libéré 8 s après l'ouverture
d'une appli.

## Lot 3 : son

- Barre de volume LaunchOS en six styles, avec le nom de l'enceinte. Elle a besoin du service « Boutons de la télécommande
  LaunchOS » et disparaît devant SFR TV.
- **Son sur la TV : c'est la barre de la Samsung qui s'affiche**, LaunchOS ne reçoit alors aucun niveau (voir
  [08-etude-barre-de-volume.md](08-etude-barre-de-volume.md)).
- Plafond de nuit, désactivé d'origine.

## Lot 5 : veille, ouverture, contrôle

Sept ambiances de veille, ouverture de 2,8 s avec son cinématographique (muet de 22 h à 7 h), centre de contrôle, mode Ciné,
minuterie avec fondu du son pendant les 30 dernières secondes.

## Lot 6 : réglages

Treize familles avec aperçu, recherche, appui long pour revenir à la valeur d'origine, profils Quotidien, Cinéma et Nuit, carnet de
santé, export et import avec la liste des différences avant de changer quoi que ce soit.

## Audit des textes et des alignements (24 et 25/12/2026)

Les deux applis ont été relues écran par écran sur l'émulateur. Règles retenues :
[13-systeme-de-design.md](13-systeme-de-design.md), « Texte et alignement ». Corrigé :

- Textes : plus rien sous 13 dp dans l'accueil Vision ; dans les Réglages, petits textes à 13 sp et étiquettes à 12 sp ;
  apostrophes et espaces insécables ; lignes de longueurs voisines.
- Accueil : heure, date, cartes et onglets sur le même bord gauche ; « Reprendre » large de deux cartes.
- Centre de contrôle : les neuf lignes tiennent à l'écran, y compris « Mettre en veille ».
- Réglages : trois colonnes alignées en haut, valeurs longues affichées en entier.
- LaunchOS TV : vignettes, recherche, grilles et guide sur la marge de la page ; boutons et pastilles sélectionnés plus
  rognés ; petit écran du Direct dans la page.

## Limites connues

- Après une désinstallation, l'import ne peut pas relire le dossier Téléchargements.
- « En lecture » pour les autres applis demande l'accès aux notifications, à donner dans les réglages d'Android.
- La fluidité des fonds et le son d'ouverture ne se jugent que sur la vraie box.
