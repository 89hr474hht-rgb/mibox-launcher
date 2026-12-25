# 12 — Lecteur de musique de LaunchOS

Le lecteur de musique lit les fichiers audio de la box et des clés USB, montre leurs pochettes et affiche des paroles
synchronisées qui s'éclairent mot par mot. Il est arrivé avec LaunchOS 1.7.0 et a été refait entièrement dans le style
Vision : le contour de sélection, les textes et les icônes sont ceux de l'accueil. Il n'utilise que les outils d'Android
(MediaPlayer, l'index des médias, MediaSession) et la liste défilante que le launcher contient déjà. Aucun appel réseau.

## Ce que voit la famille

- **La bibliothèque**, à l'ouverture, sous six onglets. Un onglet s'ouvre quand la sélection s'y arrête ; Bas entre dans
  la page.
  - **Accueil** : ce qui joue (ou « Reprendre »), les albums écoutés récemment, puis les derniers ajoutés.
  - **Albums** : un dossier de fichiers audio est un album.
  - **Artistes** : tous leurs titres, même s'ils sont dans plusieurs dossiers. « A feat. B » est rangé avec A.
  - **Titres** : tout, par ordre alphabétique, avec Lecture et Aléatoire en tête.
  - **Favoris**.
  - **Recherche** : titres, artistes, albums ou numéro de piste. Les résultats arrivent pendant la frappe.
  - Hors de l'onglet Accueil, ce qui joue est rappelé en haut à droite : OK ouvre la lecture.
- **Un album ou un artiste** : la pochette, la durée, Lecture, Aléatoire et les titres. La lumière de la page vient de la
  pochette.
- **La lecture**, sur tout l'écran.
  - À gauche : pochette, titre, barre de progression, aléatoire, précédent, lecture, suivant, répéter (tout, puis un seul
    titre).
  - Sur la barre, Gauche et Droite déplacent de 10 s, de plus en plus vite si la touche reste enfoncée.
  - À droite : **Paroles** ou **À suivre**. Sans paroles, la page montre d'elle-même la suite ; OK sur un titre y va.
  - En haut à droite : réglages des paroles, cœur des favoris, arrêt automatique (15 minutes à 2 heures).
  - Après 12 secondes sans toucher la télécommande, il ne reste que la pochette, le titre et les paroles. La première touche
    rallume la page et ne fait rien d'autre.
- **Appui long** sur un titre : lire ensuite, ajouter à la file, favoris, voir l'artiste. Sur un album ou un artiste : lecture
  ou lecture aléatoire.
- **Retour** revient à la page d'avant, là où était la sélection, puis à l'onglet Accueil, puis ferme le lecteur. Une touche
  encore enfoncée quand la page change est ignorée.
- **Les pochettes** viennent des fichiers (image ID3, ou image du dossier quand Android la trouve). Sans image, le lecteur
  en dessine une : une couleur et des initiales, toujours les mêmes pour un même nom.
- **Les paroles.**
  - La ligne chantée est en blanc : ses mots s'éclairent un à un pendant qu'ils sont chantés, le reste attend en gris.
  - La traduction est dessous, les lignes voisines sont estompées et s'effacent vers les bords.
  - Une pause entre deux lignes montre trois points qui respirent.
  - Leurs réglages : taille, traduction, mot par mot, et « Paroles plus tard » ou « plus tôt » par pas de 0,1 s, jusqu'à
    3 s (une enceinte Bluetooth retarde le son).
- **Les favoris** sont gardés par nom de dossier et de fichier, et reviennent quand la clé est rebranchée.
- **L'accueil Vision** montre ce qui joue sur une carte, avec la pochette. Elle suit les changements de titre. OK met en
  pause, un appui long ouvre la lecture. L'accueil classique garde sa carte au-dessus du dock.
- **La bulle par-dessus les autres applis.** Pendant la lecture, quand une autre appli est devant (les menus de
  YouTube, les réglages de la box…), une petite bulle en haut à droite montre ce qui joue.
  - Elle ne prend ni le focus ni les touches.
  - Elle part dès la pause, ou dès qu'un écran de LaunchOS ou l'écran de veille revient.
  - Elle se décale de quelques pixels chaque minute, pour l'écran OLED.
- **L'écran de veille** montre le titre et la pochette, ou la ligne de paroles, selon la veille choisie.
- **Réglages → Musique** : ouvrir le lecteur, la carte au-dessus du dock, la bulle, l'accès aux fichiers audio, les espaces
  de stockage.

## Comment le lecteur range la musique

- Chaque **dossier** qui contient des fichiers audio devient un **album**, nommé comme le dossier. Il
  apparaît de lui-même quand la clé est branchée.
- Les pistes sont rangées par **nom de fichier**, dans l'ordre naturel : `2` avant `10`, et `001 …`, `002 …` dans
  l'ordre.
- Le **titre** vient des étiquettes du fichier (ID3 `TIT2`). Sinon, ou si Android n'a pas su décoder l'étiquette, c'est le nom du
  fichier sans son numéro de tête.
- Un album se lit jusqu'au bout, sauf si la répétition est choisie. En aléatoire, chaque titre passe une fois. La dernière
  piste et sa position sont gardées, ainsi que l'aléatoire et la répétition ; une file composée à la main ne l'est pas.
- La **recherche** ignore les accents et la casse, et retrouve aussi un numéro : « 2 » trouve `002 - …`.

## Paroles synchronisées

Le format est le LRC (`[mm:ss.xx]texte`). Le lecteur lit aussi :
- `[offset:±ms]`, `[ti:]`, `[ar:]`, `[al:]` ;
- plusieurs temps sur une même ligne.

Deux lignes au **même instant** forment une paire : la première est affichée en grand, la seconde en petit dessous.
Les applis de musique font ainsi pour les paroles traduites.

**Mot par mot** : le format LRC « enrichi » place un temps devant chaque mot (`<mm:ss.xx>`, ou `[mm:ss.xx]` une fois
le texte commencé). Un temps collé à la fin d'un mot dit quand il se termine, avant une pause. Sans ces temps, la
ligne s'éclaire à un rythme régulier, jusqu'à la ligne suivante.

```
[00:12.40]<00:12.40>Première <00:12.90>ligne<00:13.60> <00:14.10>ici<00:14.80>
[00:12.40]First line, translated
[00:17.05]Ligne suivante
[00:17.05]Next line
```

Le lecteur cherche les paroles à deux endroits, dans cet ordre :

1. **Un fichier `.lrc` du même nom** à côté de la piste (`Titre.mp3` et `Titre.lrc`), quand Android le laisse lire.
2. **Les paroles enregistrées dans le MP3** (étiquette ID3v2 `USLT`, texte au format LRC). Beaucoup d'outils de
   musique savent les écrire.

Il faut le second endroit sur une clé USB : depuis Android 11, une appli qui n'a que l'accès « médias » lit les
fichiers audio, mais pas les fichiers texte rangés à côté. Pour que les paroles suivent sur la box, il faut donc les
mettre **dans** le MP3. Un `.lrc` à côté reste utile pour les autres lecteurs.

**Rapidité** :
- Les lignes sont mises en page quand elles arrivent à l'écran, pas toutes à l'ouverture de la piste.
- Les paroles des dernières pistes sont gardées en mémoire.
- La vue ne se redessine qu'en cas de besoin : environ 25 fois par seconde pendant qu'un mot s'allume, sinon seulement
  à la ligne suivante.
- La position suit le son en douceur, entre deux lectures du lecteur.
- Une liste ne fabrique que les lignes visibles. Les pochettes sont lues en arrière-plan, en petit pour les lignes, et
  gardées dans 14 Mo au plus ; en défilement rapide, celles des lignes déjà passées ne sont pas lues.
- La lumière d'une page est une petite image calculée une fois par pochette.

## Permissions (édition Mi Box seulement)

| Permission | Pourquoi |
|---|---|
| `READ_EXTERNAL_STORAGE` (≤ Android 12), `READ_MEDIA_AUDIO` (13 +) | Lire les fichiers audio. Android le demande à l'écran (« Autoriser l'accès » du lecteur, ou Réglages → Musique). Sous Android 11, la fenêtre parle de « photos et médias » : c'est le nom de cette permission, mais le lecteur ne lit que l'audio. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Continuer la lecture derrière l'écran de veille ou une autre appli (`MusicService`). |
| `SYSTEM_ALERT_WINDOW` | La bulle par-dessus les autres applis. Elle s'accorde dans l'écran d'Android « Afficher par-dessus d'autres applis », que Réglages → Musique ouvre. Sans elle, il n'y a pas de bulle. |

Le build CleanYourTV d'origine (sans `-Pmibox`) ne change pas : rien de tout cela n'y est.

## Comportement avec le reste de la box

- **Une autre appli qui joue du son**, par exemple un film, met la musique en pause (audio focus). La bulle part avec.
  Une annonce courte baisse seulement la musique.
- **La box qui se met en veille** (minuteur de veille, bouton d'alimentation) met la musique en pause.
- **Les touches média de la télécommande** marchent partout grâce à la MediaSession.
- **Une clé retirée pendant la lecture** arrête la lecture, puis la bibliothèque est relue.

## Fichiers

`mibox/src/main/java/com/gathin/tvhome/mibox/` :
- `MusicLibrary` : l'index des médias, les albums, les artistes, les volumes, les favoris, le tri et la recherche ;
- `MusicQueue` : l'ordre de lecture (suite, aléatoire, répétition), sans rien d'Android ;
- `MusicPlayer` : la lecture, l'audio focus, la session, la position lissée, le décalage et la mémoire ;
- `MusicService` : la lecture au premier plan ;
- `MusicCovers` (lecture et mémoire des pochettes), `MusicArt` (pochettes dessinées, lumière des pages), `CoverView` ;
- `Lrc` (temps par ligne et par mot), `Id3Lyrics`, `LyricsStyle` (les options), `LyricsView` ;
- `MusicActivity` (la bibliothèque, la page d'un album, le passage d'une page à l'autre), `MusicNow` (la lecture),
  `MusicList` (toutes les listes), `MusicUi` (boutons, barre, durées) ;
- `MusicPrefs` (les préférences du lecteur) et `Receivers` (les récepteurs) ;
- `MusicCard` (l'accueil classique), `PlayingBubble` (la bulle), `MusicSettings` (les Réglages) ;
- `OledClockView` : les paroles sur l'écran de veille.

Les tests sont `MusicQueueTest`, `MusicArtTest`, `MusicLibraryTest`, `LrcTest` (dont le mot par mot) et `Id3LyricsTest`. Les
essais à la télécommande sont les lignes MUS du [plan de tests](02-plan-de-tests.md).
