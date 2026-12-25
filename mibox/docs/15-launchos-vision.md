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

## Relecture à l'écran (25/12/2026)

Tous les écrans revus un par un sur l'émulateur. Corrigé :

- Accueil : la bannière d'une appli mise à jour change aussitôt ; avant, l'ancienne restait jusqu'au redémarrage de l'accueil.
- Réglages : le cadre de la carte choisie n'est plus coupé dans l'aperçu ; « Animation : Aucune » dans la galerie de fonds.
- LaunchOS TV, accueil : une chaîne n'affiche plus son logo étiré en plein écran, et les boutons du titre mis en avant
  s'effacent quand la page parle d'un autre titre.
- LaunchOS TV, série : descendre depuis « Regarder » ou remonter des épisodes garde la saison affichée.
- LaunchOS TV, guide : une catégorie vide n'affiche plus ni la ligne de l'heure ni le programme d'avant ; l'initiale de la
  chaîne choisie reste lisible.

## Refonte de l'apparence (25/12/2026)

Demandée après les photos : l'heure, la barre de volume et LaunchOS TV ne plaisaient pas. Code et émulateur seulement.

- **Police** : Manrope partout à la place d'Inter ; heure très grande, à chiffres qui glissent, en cinq dessins.
- **Accueil** : date au-dessus de l'heure, boutons ronds en haut à droite, ligne d'onglets avec une pastille qui glisse, cartes
  arrondies avec un anneau ivoire et un halo de la couleur de l'appli, arrivée des éléments l'un après l'autre.
- **Volume** : barre fine et blanche dans une pastille sombre, sans dégradé, avec le nombre et le nom de l'enceinte.
- **Réglages** : page à trois colonnes, lignes en groupes arrondis, aperçu en direct, explication de la ligne choisie, vrais
  interrupteurs. « Bluetooth et réseau » s'appelle « Connexions ». Musique, mises à jour et boutons prennent le même fond.
- **Démarrage** : une étoile s'étire en horizon, bleu d'un côté et orange de l'autre ; sa lumière gagne le nom depuis le milieu
  pendant que les lettres se resserrent, le nom se reflète au sol, un dernier éclat le traverse (3,4 s). Son refait : des notes
  pures sans souffle, un accord large et une fin douce, coupé de 22 h à 7 h. L'accueil se prépare derrière le noir (1,5 s au
  plus) puis ne bouge plus, pour laisser la box à l'animation. À la fin, le nom s'efface, le noir se lève, l'heure et les
  boutons arrivent, les applis montent l'une après l'autre, et le fond animé démarre en dernier.
- **Icône de LaunchOS TV** : un écran cerné de la même lumière, avec le bouton lecture, sur un fond bleu nuit et braise. Elle
  sert aussi à la bannière, au menu, au compte et à l'ouverture de l'appli.
- **LaunchOS TV** : menu vertical à gauche, grands titres, page TV refaite (groupes en ligne, chaînes, petit écran et programme),
  guide, grille, recherche, fiches, lecteurs sans panneau, réglages en groupes, compte en deux moitiés, ouverture assortie.
- Corrigé au passage : après avoir fermé le petit écran d'une chaîne, la sélection reste sur cette chaîne.
- Corrigé aussi : le fond animé pouvait perdre sa moitié haute après quelques minutes (mémoire libérée trop tôt).

## Limites connues

- Après une désinstallation, l'import ne peut pas relire le dossier Téléchargements.
- « En lecture » pour les autres applis demande l'accès aux notifications, à donner dans les réglages d'Android.
- La fluidité des fonds et le son d'ouverture ne se jugent que sur la vraie box.
- Volume : sur l'émulateur, la barre d'Android s'affiche en même temps que la nôtre. Le propriétaire n'en voit aucune sur la box avec la JBL.
  L'affichage au maximum et à zéro dépend de la vraie touche, que l'émulateur ne sait pas envoyer : à essayer sur la box.
- Forcer l'arrêt de LaunchOS coupe le service « Boutons de la télécommande LaunchOS », donc la barre de volume : il faut le rallumer.
