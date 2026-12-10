# OSTIE pour les nuls

*Version française du [guide en anglais](guide.md). État du 09/12/2026 : ce guide décrit ce que l'appli fait aujourd'hui, pas ce qui est prévu.*

OSTIE est une carte qui marche sans réseau. Tu télécharges une région une fois ; ensuite tu peux te repérer, poser des points, mesurer et enregistrer ton trajet en mode avion. Rien ne sort du téléphone.

## 1. Démarrer

1. Installe l'appli (le fichier `.apk`) et ouvre-la.
2. Au premier lancement, elle te propose des régions. Choisis-en une et télécharge-la, en Wi-Fi de préférence : une région pèse entre 70 et 400 Mo.
3. C'est tout. La carte reste sur le téléphone et n'expire jamais.

Pas de réseau, ou une carte faite ailleurs ? Allume le **Mode expert** (voir plus bas), puis sur l'écran **Cartes** la ligne **Importer un fichier carte…** prend un fichier carte (`.pmtiles`) présent sur le téléphone : reçu de quelqu'un, ou fabriqué sur un ordinateur avec les scripts du dépôt OSTIE-Maps. Une carte importée ainsi vient pour l'instant sans ses noms de lieux, son relief ni ses courbes de niveau.

### Plusieurs cartes

Chaque carte que tu télécharges, ouvres ou découpes s'ajoute aux autres : rien n'est effacé. **Cartes** les liste sous *Sur le téléphone*, celle qui est dessinée au-dessus en premier. La dernière carte installée passe au-dessus.

Là où deux cartes couvrent le même endroit, **une seule est dessinée** : celle du dessus cache celle du dessous sur tout son rectangle, si bien qu'aucune route ni aucun nom n'apparaît en double. Chaque carte garde son ombrage et ses courbes de niveau.

- **A · Passer au-dessus**, sur une carte, change celle que tu vois là où elles se recouvrent.
- **X · Supprimer** retire une carte avec ses noms de lieux, son relief et ses courbes de niveau, après confirmation. Les autres cartes restent. Une région toute faite peut être téléchargée de nouveau.
- Une région téléchargée de nouveau remplace sa propre copie, et rien d'autre. Une carte ouverte depuis un fichier, ou découpée sur un serveur de cartes, est une carte de plus, nommée d'après sa date.
- La recherche lit les noms de lieux de toutes les cartes (un lieu présent dans deux cartes n'est listé qu'une fois). L'altitude, le profil et la ligne de vue viennent de la carte du dessus qui couvre le point et qui a un relief.
- Une carte qui était déjà sur ton téléphone avant cette version reste, listée sous sa date.
- Chaque carte montre ce que pèsent ses fichiers sur le téléphone, et le haut de l'écran donne la place libre.
- **Un téléchargement qui ne s'est pas terminé** (tu as quitté l'écran, le Wi-Fi a coupé) : la carte est là, et sa ligne dit ce qui manque, par exemple *Manque : les courbes de niveau*, même sans réseau. Avec une connexion, **Y · Récupérer ce qui manque** ne télécharge que ces fichiers, pas la carte une seconde fois ; le poids en Mo est annoncé avant.
- **L'écran s'éteint pendant un téléchargement** (téléphone dans la poche) : Android continue le transfert ; OSTIE attend et ne touche pas à la carte tant que tu ne rallumes pas. Il installe alors la carte, l'affiche et le dit. Les noms, le relief et les courbes de niveau d'une région viennent après sa carte : si la carte est arrivée écran éteint, ils sont récupérés une fois l'écran rallumé.
- **Mise à jour disponible :** quand tu ouvres l'écran avec une connexion, une région dont les fichiers ont changé au catalogue le dit. **Y · Mettre à jour** télécharge la région de nouveau (le poids est sur le bouton) et remplace sa propre copie. Rien n'est jamais téléchargé sans que tu appuies.
- Une carte qui était sur ton téléphone avant cette version, ou que tu as ouverte depuis un fichier ou découpée toi-même, ne dit jamais *manque* ni *mise à jour disponible* : l'app ne sait pas d'où elle vient. Télécharge sa région une fois de nouveau et elle le saura.
- La carte du monde est sous toutes les autres et n'est pas dans la liste.

### Voir deux cartes à la fois

Pour les experts : c'est caché tant que le mode expert est éteint (voir plus bas), et mode éteint chaque carte est dessinée opaque et complète, quoi que tu aies choisi. Ton choix revient quand tu rallumes le mode expert et il est gardé après un redémarrage.

Sur **Cartes**, une carte du téléphone a un **aspect**, affiché sous son nom et sur la touche **SELECT**. **SELECT** le change :

- **Une carte découpée depuis un serveur de photos ou de tuiles (carte image) :** opaque → 60 % → 30 % → *à moi* → opaque. Une carte image transparente laisse voir la carte dessous : mets-la **au-dessus** de la carte à voir à travers (**A · Passer au-dessus**). Le palier *à moi* est une valeur que tu règles : la carte étant sur ce palier, **gauche** et **droite** la changent de 10 % (de 10 à 90 %) ; c'est la même valeur pour toutes les cartes.
- **Une carte dessinée (une région toute faite) :** complète → *traits seuls* → complète. Les traits seuls enlèvent les couleurs du sol et l'ombrage du relief et gardent chemins, routes, courbes de niveau, rivières, bâtiments et noms de lieux, avec un liseré clair, fin et doux, pour rester lisibles sur la forêt sombre comme sur un sol clair. Mets-la au-dessus d'une photo pour lire la photo avec les traits de la carte.

La recherche, l'altitude, le profil et la ligne de vue ne changent pas.

### Une carte venue d'un autre serveur

OSTIE peut aussi découper une carte dans un serveur de cartes que tu connais, du moment qu'il publie son adresse sous la forme habituelle (avec `{z}`, `{x}` et `{y}` dedans).

C'est pour les experts : les lignes ci-dessous sont cachées tant que le mode expert est éteint. **Menu** → **Mode expert** (la ligne dit *non*) l'allume ; la même ligne l'éteint. Il est éteint au départ et le choix est gardé après un redémarrage. L'éteindre cache ces lignes sans rien perdre : tes sources reviennent quand tu le rallumes, et les cartes déjà découpées ou ouvertes depuis un fichier restent sur le téléphone. Ouvrir un fichier carte depuis une autre app (**Ouvrir avec OSTIE**) marche dans les deux modes.

1. **Cartes** → **Ajouter une source de carte…** : donne-lui un nom et colle son adresse. Ça se fait une seule fois.
2. Affiche à l'écran la zone que tu veux, au zoom de départ que tu veux.
3. **Cartes** → la ligne de ta source (**Découper cette vue**) → **A · Découper**.
4. Choisis le détail avec les flèches (ou ▲ ▼). Le panneau dit ce que la carte montrera, de la vue à l'écran (*De*) au détail le plus fin que tu demandes (*À*), et combien de mètres de terrain couvre un point de l'image :

   | Dans le panneau | Ce qu'on y voit |
   | --- | --- |
   | vue large | villes et grandes routes |
   | secteur | villages et routes |
   | terrain | pistes et bâtiments |
   | fin | maisons et sentiers |
   | très fin | arbres et voitures |

   Il annonce aussi le nombre de tuiles et le poids approximatif en Mo. **A · Télécharger**.

**Une source depuis un fichier.** Mobile Atlas Creator et ATAK gardent chaque source de carte dans un petit fichier `.xml` (un *customMapSource* : un nom, des zooms et une adresse). Envoie ce fichier sur le téléphone (par mail, une messagerie ou un câble USB), puis touche-le et choisis **Ouvrir avec OSTIE**, ou passe par **Cartes** → **Importer un fichier carte…**. En mode expert, sa ligne rejoint les sources de l'écran Cartes, avec ses zooms (*zooms 10 à 16*), et une découpe reste ensuite dedans. Mode expert éteint, OSTIE le dit et n'ajoute rien.

Le plus petit fichier de ce genre, à écrire à la main avec l'adresse d'un serveur que tu as le droit d'utiliser :

```xml
<customMapSource>
  <name>My server</name>
  <minZoom>10</minZoom>
  <maxZoom>17</maxZoom>
  <url>https://tiles.example.org/{$z}/{$x}/{$y}.png</url>
</customMapSource>
```

- Une source du même nom est remplacée par celle du fichier : renvoyer un fichier corrigé, c'est comme ça qu'on corrige une source.
- Une adresse qui commence par `http://` est demandée en `https://`, comme pour toute source ; un serveur qui ne répond qu'en `http` ne donne aucune tuile.
- OSTIE refuse, dit pourquoi et n'ajoute rien quand le fichier n'est pas une source de carte de ces outils, n'a pas de nom ou pas d'adresse, a des zooms manquants, inversés ou hors de 0 à 22, numérote ses tuiles autrement (`{$q}` façon Bing, lignes comptées depuis le sud, projection autre qu'EPSG:3857), déclare un DOCTYPE, ou dépasse 64 Ko. Seul le type *customMapSource* est lu : les sources WMS et multicouches de Mobile Atlas Creator ne le sont pas.

Bon à savoir :

- Le serveur voit quelle zone tu demandes. Le droit de garder ses cartes hors ligne se règle entre toi et son fournisseur : **vérifie ses conditions d'utilisation**.
- Une telle carte est faite d'images : elle s'affiche telle quelle, mais la recherche ne trouve pas ses noms de lieux, et elle n'a pas de relief.
- Si le réseau tombe pendant la découpe, les tuiles qui ne sont pas arrivées sont redemandées une fois à la fin. S'il en manque encore, la carte est installée quand même et OSTIE dit *Carte installée avec des trous : N tuiles sur M manquent* : ces parties restent vides. Supprime-la et redécoupe-la avec du réseau.
- Plus de 20 000 tuiles d'un coup, c'est refusé : demande moins de détail, ou une zone plus petite.
- **X · Oublier** retire une source de la liste. Les cartes déjà découpées restent.

### Une carte faite sur un ordinateur (MBTiles)

Aussi pour les experts. Mobile Atlas Creator, QGIS et GDAL savent enregistrer une carte en un seul fichier **MBTiles** (`.mbtiles`). Envoie-le sur le téléphone (mail, messagerie ou câble USB dans `Download/`), puis touche-le et choisis **Ouvrir avec OSTIE**, ou passe par **Cartes** → **Importer un fichier carte…**. Mode expert activé, OSTIE le convertit sur le téléphone en sa propre carte (*Conversion de … en carte… N %* ; **RETOUR** annule et ne laisse rien) et l'installe au-dessus des autres, sous le nom écrit dans le fichier. Mode expert désactivé, OSTIE le dit et n'ajoute rien.

- Dans Mobile Atlas Creator : *Atlas format* → **MBTiles SQLite**. Dans QGIS : *Traitement* → **Générer des tuiles XYZ (MBTiles)**, en PNG ou JPEG.
- Seules les cartes en images sont lues (PNG, JPEG ou WebP, un seul type par fichier). Un MBTiles vectoriel (`pbf`) est refusé : le style d'OSTIE ne sait pas dessiner un autre schéma.
- Le téléphone doit avoir de la place libre pour environ deux fois le fichier pendant la conversion ; sinon OSTIE le dit et n'ajoute rien.
- Sur l'émulateur de test, un fichier de 43 Mo a pris environ 2 secondes.
- OSTIE refuse, dit pourquoi et n'ajoute rien quand le fichier n'est pas un MBTiles, n'a pas de tuiles, mélange des types d'images, a des niveaux de zoom hors de 0 à 22 ou des limites hors du monde, contient plus de 500 000 tuiles, ou est abîmé ou coupé.
- Comme une carte découpée, elle est faite d'images : pas de noms de lieux à chercher, pas de relief.

### Garder OSTIE utilisable par-dessus l'écran de verrouillage

Aussi pour les experts : ça ne marche que si le mode expert est allumé. **Menu** → **Sur écran verrouillé** (la ligne dit *non*) l'allume ; la même ligne l'éteint. C'est éteint au départ et le choix est gardé après un redémarrage.

Quand c'est allumé, l'écran s'éteint comme d'habitude, et en rallumant le téléphone tu retrouves OSTIE tout de suite, sans taper le mot de passe. **Quiconque rallume le téléphone voit ta carte, ta position et tes points sans le mot de passe.** Le téléphone reste verrouillé pour tout le reste : la touche Accueil ou une autre application demande le mot de passe. Si tu éteins le mode expert, OSTIE repasse tout de suite derrière l'écran de verrouillage ; le choix revient quand tu rallumes le mode expert. Importer un fichier carte ouvre le sélecteur de fichiers du téléphone, qui demande d'abord le mot de passe.

## 2. L'écran

| Où | Quoi |
| --- | --- |
| Au centre | Le **réticule** (une petite croix). Tout se fait « là où est le réticule » : tu déplaces la carte dessous, pas l'inverse. |
| En haut à gauche | La **position du réticule**, en MGRS. La deuxième ligne (« 92 99-6 ») est la version courte, facile à dire à la voix. En dessous, l'**altitude** du sol à cet endroit (« alt. 524 m »). |
| En bas à droite | Trois **boutons** : **Ma position**, **Chercher** et **Menu**. Tout le reste est une ligne du menu. Quand une manette est branchée, la lettre du bouton de la manette qui fait la même chose s'écrit devant le nom (**A · Ma position**) ; sans manette, il n'y a aucune lettre nulle part. |
| En bas à gauche | Le crédit de la carte (OpenStreetMap). |
| Sur la carte | La **grille** : des traits sombres fins avec des numéros (voir plus bas). |

Tu déplaces la carte avec un doigt et tu zoomes avec deux, comme partout.

## 3. Les gestes de base

| Je veux… | Je fais |
| --- | --- |
| Voir où je suis | Le bouton **Ma position** (**A** sur une manette). La première fois, accepte la demande de localisation. Un point bleu apparaît ; dehors, compte jusqu'à 30 secondes. |
| Poser un point | Mets le réticule à l'endroit voulu, puis appuie sur **Volume +**. |
| Trouver un endroit | Le bouton **Chercher** (**X** sur une manette), puis tape un nom, une adresse ou des coordonnées. Touche un résultat : la carte s'y rend. |
| Aller quelque part | Mets le réticule sur la destination, puis **Menu** → **Y aller** (**B** sur une manette). Une flèche, un cap et une distance s'affichent. La même ligne, devenue **Arrêter la navigation**, y met fin. |
| Voir l'autre carte | **Volume −**, ou **Menu** → **Autre carte dessus**. La carte du dessus passe sous les autres, donc chaque carte que tu as monte à son tour (avec deux cartes, elles s'échangent). Un court message dit quelle carte est maintenant dessus ; avec une seule carte, il dit qu'il n'y a rien à changer. Appuyé plusieurs fois vite, la carte dessinée suit le dernier appui, et le message nomme la carte qui est dessus maintenant. L'ordre est gardé après un redémarrage, comme **Passer au-dessus** dans **Cartes**. |
| Tout, y compris ce qui précède | **Menu** : chaque action y a sa ligne, en trois groupes (**Carte**, **Points et mesures**, **Réglages**), une ligne chacune. Un réglage montre son état à droite, en gras quand il est allumé (**Grille** *oui*). Les flèches pour choisir (gauche et droite sautent au groupe voisin), valider (**A**) pour faire, fermer (**B**) ou **Menu** pour fermer. |

## La grille

C'est la grille MGRS, celle dans laquelle est écrite la position en haut à gauche. Ce qu'elle montre dépend du zoom :

| Vue | Traits |
| --- | --- |
| Large | Tous les 10 km. Très large : tous les 100 km, marqués des lettres des carrés. De plus loin encore : pas de grille. |
| Moyenne | Des carrés de 1 km, numérotés comme la position courte : dans « 92 99-6 », le carré est à droite du trait **92** et au-dessus du trait **99**. |
| Proche | La même chose, et chaque carré coupé en neuf par des traits plus fins. Ils se numérotent comme un pavé de chiffres : 1 2 3 en bas, 7 8 9 en haut. Le « -6 » de la position dit lequel. |

Pour la cacher ou la remontrer : **Menu** → **Grille** (la ligne dit *oui* ou *non*). L'appli retient ton choix.

Le **trait épais** marque la jonction de deux fuseaux UTM (le méridien 6° E traverse le Luxembourg, près d'Useldange). De part et d'autre, les grilles penchent en sens inverse, les traits s'arrêtent au trait épais et les numéros changent : c'est normal, comme sur une carte papier. Chaque trait est numéroté au bord haut de l'écran (traits verticaux) ou au bord gauche (traits horizontaux) ; un trait horizontal qui s'arrête au trait épais est numéroté à cet endroit. Les encarts en haut à gauche (position, navigation, mesure) ne cachent jamais un numéro : un numéro qui tomberait dessous est écrit juste après eux, à leur droite pour un trait horizontal et en dessous pour un trait vertical.

## 4. Chercher

Dans la recherche, tu peux taper :

- **un lieu** : `marseille`, `gap` ;
- **une adresse** : `31 route de peppange bettembourg`. Si le numéro n'est pas connu, l'appli propose la rue ;
- **des coordonnées**, dans le format que tu veux : `32U KV 92814 99399`, `92 99-6`, `49.6116, 6.1319`, `49°36'42"N 6°07'55"E`. Point ou virgule, les deux marchent ;
- **le nom d'un de tes points** : `Point 3`.

Le bouton **123** passe sur un clavier de chiffres à grosses touches, **ABC** revient au clavier complet.

Chaque résultat affiche sa distance. Si elle est énorme, tu as sans doute fait une faute de frappe.

Les lieux et adresses viennent d'un fichier téléchargé avec la région. Si la recherche ne trouve aucun nom, retélécharge ta région (**Cartes**).

## 5. Les points et leurs symboles

**Volume +** pose un point simple, d'un seul appui (ou **Menu** → **Poser un point**).

Pour un point avec un symbole : **Menu** → **Point symbole…**, choisis, puis **A · Poser**.

| Symboles | Pour quoi |
| --- | --- |
| Du quotidien | Danger, point de ralliement, ressource, véhicule, personne, eau, soins, observation. |
| OTAN | La forme et la couleur disent **qui** : rectangle bleu = ami, losange rouge = hostile, carré vert = neutre, trèfle jaune = inconnu. Le dessin dedans dit **quoi** : vide = unité, croix en X = infanterie, ovale = blindé, croix droite = santé. |
| Perso | Le crayon, en dernier : tape un émoji ou 1 à 3 lettres (« PC », « ⛺ »). |

Bon à savoir :

- **Volume +** pose toujours un point simple : un symbole se choisit toujours exprès, dans le panneau. Le panneau s'ouvre sur le dernier symbole choisi, pour poser vite dix points du même type.
- **Changer ou supprimer un point** : mets le réticule dessus, ouvre le même menu. Le panneau affiche le nom du point, avec **A · Changer** et **X · Supprimer**.
- **Enregistré tout de suite :** un point posé, changé ou supprimé est écrit dans le téléphone aussitôt. Si OSTIE ou le téléphone s'arrête, il est là au démarrage suivant.

## 6. Mesurer

**Menu** → **Mesurer**. Le départ est sous le réticule. Déplace ensuite la carte : une ligne suit, avec la distance et le cap. Des cercles autour du départ donnent l'échelle ; le panneau dit leur écart (« Cercles tous les 500 m »).

Quand la carte s'arrête de bouger, le panneau ajoute ce que fait le terrain sur cette ligne droite :

- le **profil** : le sol vu en coupe, départ à gauche ;
- **D+ / D−** : ce qu'il faut monter et descendre en allant tout droit ;
- **En vue** ou **Masqué à 1.2 km** : est-ce que quelqu'un debout au départ voit quelqu'un debout à l'arrivée, et sinon à quelle distance le terrain coupe la vue. Les arbres et les bâtiments ne sont pas comptés.

Pour finir : **Menu** → **Fin de mesure**.

## 7. Enregistrer ma trace

**Menu** → **Enregistrer ma trace**. Ton trajet se dessine en bleu et reste dans l'appli après fermeture. Pour arrêter : même menu → **Arrêter la trace**.

**Attention : la trace ne s'enregistre que quand OSTIE est à l'écran.** Téléphone verrouillé ou dans la poche, rien n'est enregistré pour l'instant.

## 8. Donner ma position à quelqu'un

Touche la position en haut à gauche (ou **Menu** → **Formats de position**). Tu vois la même position écrite de trois façons :

- **MGRS** : pour quelqu'un qui a une carte militaire ou OSTIE ;
- **latitude, longitude** : pour les secours, Google Maps et à peu près tout le reste ;
- **degrés, minutes, secondes** : pour un GPS de randonnée ou marin.

**A · Copier** la met dans le presse-papiers, prête à coller dans un message. **X · Afficher** change le format affiché en haut à gauche.

## 9. Le cap et la flèche

Le cap affiché est **magnétique** : c'est le chiffre que montre une boussole à main. Pour que la flèche soit juste, tiens le téléphone **à plat**, comme une boussole.

OSTIE ne calcule pas d'itinéraire : la flèche montre la ligne droite, à toi de choisir le chemin.

## 10. Avec une manette

Tout se fait sans toucher l'écran, sauf taper du texte.

| Bouton | Action |
| --- | --- |
| Volume + | Poser un point |
| Volume − | Autre carte dessus |
| A | Ma position ; dans un panneau : valider |
| B | Y aller / Arrêter la navigation ; dans un panneau : fermer |
| X | Chercher |
| Y | Cartes |
| START | Menu (toutes les actions y sont) |
| SELECT | Formats de position |
| Flèches | Se déplacer dans un panneau ; dans le menu, gauche et droite changent de groupe |

## 11. Ça ne marche pas

| Problème | Quoi faire |
| --- | --- |
| Pas de point bleu | Tu es peut-être à l'intérieur : sors, attends 30 secondes. Vérifie que la localisation du téléphone est activée. |
| La carte est floue quand je zoome | Tu es en dehors de la région téléchargée : il ne reste que la carte du monde, peu détaillée. |
| « Pas de connexion » dans Cartes | Le téléchargement d'une région a besoin de réseau, une seule fois. Tout le reste marche sans. |
| La recherche ne trouve pas mon adresse | Tous les numéros de maison ne sont pas dans les données, surtout en France. Cherche la rue seule. |
| Pas d'altitude ni d'ombrage du relief | Le relief est un fichier téléchargé avec la région. Retélécharge ta région (**Cartes**), ou appuie sur **Y · Récupérer ce qui manque** si la ligne de la carte dit que le relief manque. |
| Pas de courbes de niveau | Elles s'affichent à partir du zoom 11, seulement pour les régions qui en ont (le Luxembourg pour l'instant), et viennent avec une région téléchargée depuis décembre 2026. Retélécharge ta région (**Cartes**). |
| « Ce fichier de carte est abîmé ou incomplet : il n'est pas installé » | Le fichier a été vérifié avant d'être installé et ne tient pas debout : une copie arrêtée en route, ou un fichier abîmé. Rien n'a été installé. Recopie le fichier depuis là où tu l'as eu. |
| « Carte … écartée : OSTIE s'est arrêté en la dessinant » | OSTIE s'est fermé en dessinant cette carte, donc au démarrage suivant il ne la dessine plus. Son fichier est gardé. Dans **Cartes** sa ligne dit *(écartée)* : **Supprimer** l'enlève, **Passer au-dessus** la réessaie (si OSTIE se ferme encore, le démarrage suivant l'écarte de nouveau). |
| La flèche part dans tous les sens | Éloigne le téléphone du métal et des aimants (coque aimantée, voiture) et tiens-le à plat. |
