# LaunchOS Vision : ce qui change dans l'accueil

**Statut (26/12/2026) : publié dans la version 3.0.0. Édition légère de la 1re génération :
[16-mi-box-s-1re-generation.md](16-mi-box-s-1re-generation.md).** Les réglages Vision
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

Dix familles avec aperçu, recherche, appui long pour revenir à la valeur d'origine, profils Quotidien, Cinéma et Nuit, carnet de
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

## Premier passage sur la box (25/12/2026)

Installation par-dessus, réglages gardés. Mesures et films faits par ADB, sans la vraie télécommande.

- **Ouverture** : environ 57 images par seconde. Images en retard : quatre avant le préchauffage des dessins ; ensuite une (50 ms) au premier
  redémarrage et trois (50 à 83 ms) au second, juste après une installation. Gain réel mais à confirmer.
- **Contour de sélection** : pendant le fondu il était coupé en quatre coins, puis apparaissait d'un coup. Il reste maintenant
  entier, et ne teinte plus l'appli voisine. Son halo est une petite image fixe, au lieu d'un flou recalculé à chaque image.
- **Paramètres restés à l'écran après la touche Accueil** : juste après une mise à jour, Android 11 pouvait prendre l'accueil pour une
  fenêtre transparente. L'accueil se déclare maintenant opaque à chaque retour.
- **Touche Accueil** alors que l'accueil est déjà là : retour au premier onglet et à la première appli.
- **Volume** : voir [08-etude-barre-de-volume.md](08-etude-barre-de-volume.md).

## Fluidité, réglages et icônes animées (25/12/2026)

Mesuré sur la box par ADB, part des images en retard, même parcours avant et après :

- Galerie des fonds : 93,4 % avant, 0 à 0,9 % après. Chaque fond est d'abord montré par sa petite image, puis animé quand la sélection
  s'arrête ; les fonds préparés sont gardés sur la box ; un fond trop lourd est dessiné en plus petit.
- Réglages, d'une famille à l'autre : 15,5 % avant, 1 à 4 % après, une fois l'appli rodée (17 % au tout premier passage qui suit
  une installation). Chaque famille n'est construite qu'une fois.
- Accueil : 0,5 % avant, 0,1 % après.

Ce qui change :

- **Appui long** : la ligne choisie est bien celle qui s'éclaire. « Désinstaller » apparaît pour les applis ajoutées, jamais pour celles
  à garder. Android demande confirmation, avec « OK » déjà sélectionné.
- **Réglages** en dix familles : Accueil, Fonds d'écran, Son et volume, Écran de veille, Démarrage, Télécommande, Connexions,
  Performances, Système, Sauvegarde.
- **Performances** : processeur, mémoire, réseau, fluidité en courbes sur 60 s, stockage. Rien n'est lu hors de cette page.
- **Système** : appareil, Android, écran, vidéo, son, réseau, mémoire et stockage, LaunchOS.
- **Heure** : la police de l'interface (Manrope), simple. Trois autres au choix : Fine, Large, Compacte. Le mot « Vision » de l'ouverture
  est en Source Serif 4 (police libre, SIL OFL 1.1). Le chiffre qui change roule dans sa
  fenêtre, les autres ne bougent pas.
- **Veille** : le fond choisi, assombri, avec la date, l'heure et le titre en cours, qui changent de coin toutes les 2 minutes ; le fond
  s'éteint au bout de 20 minutes.
- **Démarrage** : « Vision » glisse sous le nom ; son de cordes, plus doux que l'ancien d'environ 2 LU.
- **Icônes** : un geste court quand la sélection arrive dessus, depuis la bibliothèque commune (`mibox/design`).

## L'ouverture et le glissement (25/12/2026)

**Ouverture** : sept cordes de lumière suivent le volume réel du son de cordes, se rejoignent en une ligne, puis « Vision » s'ouvre.
Environ 57 images par seconde sur la box. « Revoir l'ouverture » la rejoue en grand avec son son.
Aux vrais démarrages, pendant que la box lance ses autres applis, l'arrivée de l'accueil accrochait (jusqu'à sept images en retard, et
une fois un gel de 467 ms). Désormais le noir s'efface d'abord, les éléments arrivent ensuite, et rien ne se met à jour derrière
l'ouverture (réseau, enceinte, Reprendre). Mesures dans le journal, ligne « opening: ».

**Rangée d'applis** : un seul contour glisse d'une carte à l'autre, et la rangée avance avec lui. Un favori qu'on déplace glisse aussi ;
au bout de la rangée, un léger rebond. Sur la box : 650 images, aucune en retard.

**LaunchOS TV** : accueil, Films et Séries refaits (voir `mibox/tv/CHANGELOG.md`). Sur la box, avec le vrai catalogue, images en
retard : accueil 62 % avant, 12 % à la première ouverture puis 0,2 % ; Films 46 % avant, 1 à 2 % après ; Séries 0,3 %.

**Taille** : les quatre images d'Halloween du projet d'origine, jamais affichées dans cette édition, sont remplacées par des images vides
dans `launcher/mibox/app-res`.

## Limites connues

- Après une désinstallation, l'import ne peut pas relire le dossier Téléchargements.
- « En lecture » pour les autres applis demande l'accès aux notifications, à donner dans les réglages d'Android.
- La fluidité des fonds et le son d'ouverture ne se jugent que sur la vraie box.
- Volume : la barre d'Android ne peut pas être désactivée sans root. La nôtre la recouvre (réglage « Remplacer la barre d'Android »).
  Dans SFR TV, où les services d'accessibilité s'effacent, c'est celle d'Android qui se voit.
- Forcer l'arrêt de LaunchOS coupe le service « Boutons de la télécommande LaunchOS », donc la barre de volume : il faut le rallumer.

## Lecteur de musique

Refait entièrement le 25/12/2026 dans le même style : bibliothèque sous six onglets, vraies pochettes, page d'album, lecture en
plein écran avec paroles ou suite, aléatoire, répétition et file. Détail : [12-lecteur-musique.md](12-lecteur-musique.md).
