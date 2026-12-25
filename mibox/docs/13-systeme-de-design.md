# Système de design commun (LaunchOS et LaunchOS TV)

Un seul jeu de valeurs pour les deux applis, dans [`mibox/design`](../design/README.md). Les deux builds y prennent
leurs ressources et trois classes Java ; une valeur changée là change les deux applis.

## Principes

- **Presque noir** pour le fond (un noir bleuté dans LaunchOS TV, une nuit bleue qui descend vers le noir dans les pages de
  LaunchOS), trois surfaces plates au-dessus. Des groupes arrondis séparent les lignes, sans filet.
- **Un accent par appli** : or pour LaunchOS, corail pour LaunchOS TV (`lo_accent`, défini dans chaque appli). Le
  crème de la marque sert au texte principal.
- **Un seul focus** : l'élément choisi devient ivoire avec un texte sombre, et grandit de 5 % (2,5 % pour une large
  ligne). Une vignette d'image reçoit un anneau ivoire de 2,5 dp, détaché de l'image.
- **Des animations rares** : deux courbes (`Motion.ENTER` pour ce qui arrive, `Motion.MOVE` pour ce qui se déplace),
  trois durées (120, 220, 360 ms). Rien ne tourne en boucle. Animations d'Android coupées : rien ne bouge.

## Transitions (LaunchOS 2.1)

- Un écran du module Mi Box s'ouvre en fondu en montant de 2,5 % (220 ms) et se ferme en descendant (160 ms) ; un
  écran ouvert depuis une ligne des Réglages entre par la droite et repart par la droite. Le module les pose sur
  chaque fenêtre ; le thème du launcher d'origine n'est pas modifié.
- Une page de réglages arrive du côté vers lequel la télécommande s'est déplacée.
- Les menus du haut s'ouvrent en descendant de la pastille et se ferment de même, Retour compris.
- LaunchOS TV : un menu vertical à gauche, réduit à ses icônes, s'ouvre avec les noms quand il a la sélection ; la page se voile derrière.
- Un choix parmi quelques valeurs est un `SegmentBar` : une piste sombre, une pastille qui glisse
  (220 ms) jusqu'à la valeur choisie. Un interrupteur glisse de même. Un réglage qui change l'écran se montre en
  aperçu avant OK (l'aperçu de l'accueil de LaunchOS).

## Valeurs

| Jeton | Valeur | Usage |
|---|---|---|
| `lo_black` | #000000 | Fond des écrans |
| `lo_surface_1/2/3` | gris bleutés très sombres | Panneaux, champs, éléments choisis |
| `lo_text`, `lo_text_2`, `lo_text_3` | crème à 100, 72 et 62 % | Texte principal, secondaire, discret |
| `lo_focus`, `lo_on_focus` | ivoire, presque noir | Élément qui a le focus |
| `lo_error`, `lo_ok` | rouge, vert | États |
| Tailles de texte | 40, 28, 20, 16, 14 sp (13 pour les étiquettes) | Affichage, titre, intitulé, texte, petit |
| Réglages (lo_settings.xml) | 20, 16, 14, 13 sp (12 pour les étiquettes) ; catégories 224 dp, page 520 dp, lignes 42 dp | Plus petit que le reste : une page de réglages se lit de près, et la page ne remplit pas l'écran |
| Rayons | 14 dp (ligne), 24 dp (panneau), pilule | |
| LaunchOS TV | titre d'un film 46 sp, titre de page 34 sp, extra-gras et serré (`Title.Large`) | |
| Espacements | pas de 4 et 8 dp ; cadre de page 48 × 27 dp | Zone sûre de Google TV |

## Pièces prêtes à l'emploi

- Fonds : `lo_focus_row`, `lo_focus_button`, `lo_button_primary`, `lo_focus_chip`, `lo_focus_tile`, `lo_panel`,
  `lo_field`, `lo_track`, `lo_progress`.
- Couleurs selon le focus : `lo_text_on_focus`, `lo_text_2_on_focus`, `lo_icon_on_focus`, `lo_text_on_accent`.
- Java (`com.gathin.launchos.design`) : `Motion`, `Focus.lift(vue)`, `Monogram` (la forme de référence du « lo »),
  `SegmentBar` (les couleurs de la piste et de la pastille lui sont passées par l'appli).
- Icônes : 24 dp, au trait de 1,75, blanches, teintées par la ligne qui les porte.
- Titre mis en avant (LaunchOS TV, Accueil, Films, Séries) : l'image remplit la page, le texte est posé en bas à gauche juste
  au-dessus des rangées, étiquette en couleur d'accent ; boutons translucides (`Button.Glass`), ivoire une fois choisis.
- Lecteurs (LaunchOS TV) : aucun panneau ; titre, barre et boutons posés sur l'image, dans un voile sombre en bas.
- Réglages (LaunchOS TV) : `Rows.section` ouvre un nouveau groupe arrondi, `Rows.add` et `Rows.choice` y ajoutent une ligne.
- Saisie d'un code (LaunchOS TV, `PinDialog`) : quatre cases, celle en cours blanche ; Haut et Bas changent le
  chiffre, Gauche et Droite la case, OK valide ; un code refusé secoue les cases et le dit en couleur d'accent.
- Menu de gauche (LaunchOS TV, `Rail`) : 76 dp fermé, 232 dp ouvert ; la section affichée porte une pastille grise (`nav_tab_bg`).

## Texte et alignement

- Police : Manrope, la même partout, du normal à l'extra-gras. L'heure de l'accueil a cinq dessins au choix (Réglages → Apparence).
- Vision (`Vision.text`) : 40, 28, 20, 16, 14 et 13 dp, jamais moins de 13. Les lettres se resserrent de 2 % à partir de 28 et
  de 1 % à partir de 20.
- Une colonne a un seul bord gauche : pas de lignes avec et sans icône dans la même liste.
- Accueil : une carte de 176 dp et un espace de 16 dp ; « Reprendre » en occupe deux.
- Un texte de plusieurs lignes est coupé en lignes de longueurs voisines (`balanced`), sauf s'il peut finir par « … ».
- Français : apostrophe courbe, espace insécable avant « : » et entre un nombre et son unité, espace fine avant « ? », « ! »
  et « % ». `Vision.french` le fait pour les textes écrits en Java.
- Un champ de saisie et une vignette choisis portent le même trait ivoire.

## Règles pour une nouvelle vue

1. Prendre une couleur, une taille et un fond parmi les jetons ; aucune valeur en dur.
2. Le focus passe par un fond `lo_focus_*` et `Focus.lift`, jamais par une animation maison.
3. Une animation n'accompagne qu'un changement (ouverture, sélection) et vérifie `Motion.on()`.
4. Un texte visible vient des ressources, en français et en anglais.
