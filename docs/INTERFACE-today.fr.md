# L'interface aujourd'hui

*État du 09/12/2026, après les blocs 1c et 1d. Version française de [`INTERFACE-today.md`](INTERFACE-today.md). Cette page liste chaque écran et chaque action de l'appli telle qu'elle est, avec ce que fait chacune et comment on y arrive. C'est la base de la refonte de l'interface demandée par Hugo (D-62) : elle décrit, elle ne propose rien.*

## 1. L'écran de carte

Toujours à l'écran. Tout se fait « là où est le réticule » : la carte bouge dessous.

| Où | Quoi | Si on le touche |
| --- | --- | --- |
| Au centre | Le réticule | Rien |
| En haut à gauche | Encart de position : MGRS, forme courte, altitude du sol | Ouvre **Formats de position** |
| En haut à gauche, dessous | Encart de navigation (flèche, cap magnétique, distance), seulement pendant une navigation | Rien |
| En haut à gauche, dessous | Encart de mesure (distance, cap, cercles, profil, D+ / D−, ligne de vue), seulement pendant une mesure | Rien |
| En bas à droite | Trois boutons : **Ma position**, **Chercher**, **Menu** | Fait l'action |
| En bas à gauche | Le crédit de la carte | La notice de la bibliothèque de carte |
| Sur la carte | La grille, les points, la trace, le point bleu | Un doigt déplace la carte, deux doigts zooment |

Des messages s'affichent quelques secondes en bas (*Point 3 · …*, *Carte dessus : …*, *Trace démarrée*).

## 2. Les touches

| Touche | Action | Dans un panneau |
| --- | --- | --- |
| Volume + | Poser un point | Monte dans la liste (gauche dans les symboles) |
| Volume − | Autre carte dessus | Descend dans la liste (droite dans les symboles) |
| Manette A | Ma position | Valider |
| Manette B | Y aller / Arrêter la navigation | Fermer |
| Manette X | Chercher | La deuxième action du panneau (Supprimer, Afficher, Oublier) |
| Manette Y | Cartes | Dans Cartes : Mettre à jour, Récupérer ce qui manque |
| START | Menu | Ferme le menu |
| SELECT | Formats de position | Dans Cartes : change l'aspect d'une carte |
| Flèches | Rien sur la carte | Se déplacer dans le panneau ; dans le menu, gauche et droite changent de groupe |

Les lettres ne sont écrites sur les boutons que quand une manette est branchée.

## 3. Le menu

Treize lignes en trois groupes titrés, douze quand le mode expert est éteint. Chaque action de l'appli y a sa ligne (D-44).

| Groupe | Ligne | Ce qu'elle fait | Aussi par | Expert seulement |
| --- | --- | --- | --- | --- |
| Carte | **Ma position** | Centre la carte sur le point bleu ; demande l'autorisation de localisation la première fois | Bouton de la carte, A | |
| Carte | **Chercher** | Ouvre le panneau de recherche | Bouton de la carte, X | |
| Carte | **Cartes** | Ouvre l'écran des cartes | Y | |
| Carte | **Autre carte dessus** | Passe la carte du dessus sous les autres, si bien que chaque carte monte à son tour ; un message nomme la nouvelle carte du dessus | Volume − | |
| Carte | **Grille** *oui / non* | Montre ou cache la grille MGRS | | |
| Points et mesures | **Poser un point** | Pose un point simple sous le réticule, nommé *Point N* | Volume + | |
| Points et mesures | **Point symbole…** | Ouvre le panneau des symboles : un nouveau point avec un symbole ou, réticule sur un point, changer ou supprimer ce point | | |
| Points et mesures | **Y aller** / **Arrêter la navigation** | Lance une navigation en ligne droite vers le réticule (flèche, cap, distance), ou l'arrête | B | |
| Points et mesures | **Mesurer** / **Fin de mesure** | Lance une mesure depuis le réticule : déplacer la carte trace la ligne ; ou la termine | | |
| Points et mesures | **Enregistrer ma trace** / **Arrêter la trace** | Enregistre le trajet en bleu tant qu'OSTIE est à l'écran, ou arrête | | |
| Réglages | **Formats de position** | Ouvre le panneau des formats | Toucher l'encart de position, SELECT | |
| Réglages | **Mode expert** *oui / non* | Montre ou cache les parties expert (section 5) | | |
| Réglages | **Sur écran verrouillé** *oui / non* | OSTIE reste utilisable par-dessus l'écran de verrouillage, sans le mot de passe ; un avertissement s'affiche | | Oui |

Le menu se ferme avec **Fermer**, B ou START.

## 4. Les panneaux

### Chercher

Un champ de texte et une liste de résultats, chacun avec sa distance. On y tape un lieu, une adresse, des coordonnées dans n'importe quel format, ou le nom d'un point. **123** passe sur un clavier de gros chiffres, **ABC** revient. Toucher un résultat y amène la carte et ferme le panneau.

### Cartes

Un seul écran, trois parties.

| Partie | Lignes | Actions sur la ligne choisie |
| --- | --- | --- |
| *Sur le téléphone, la carte du dessus en premier* | Une ligne par carte installée : nom, poids, *Au-dessus*, ce qui manque, *Mise à jour disponible* ; la place libre du téléphone en haut | **Passer au-dessus** (A) · **Supprimer** (X, demande d'abord) · **Récupérer ce qui manque** ou **Mettre à jour** (Y, poids affiché) |
| *Régions toutes faites* | Une ligne par région du catalogue, avec son poids ; il faut une connexion | **Télécharger** (A) |
| Mode expert seulement | **Importer un fichier carte…** ; une ligne par source de carte (**Découper cette vue**) ; **Ajouter une source de carte…** | Importer ouvre le sélecteur de fichiers du téléphone · **Découper** (A) · **Oublier** (X) |

Le mode expert ajoute aussi, sur une carte installée, le bouton **Aspect : …** (SELECT) :

- une carte image (découpée depuis une source) : opaque → 60 % → 30 % → une valeur à soi → opaque ; sur la valeur à soi, gauche et droite la changent de 10 % ;
- une carte dessinée (une région toute faite) : complet → traits seuls → complet.

Pour voir deux cartes à la fois, la carte transparente ou la carte en traits seuls doit être celle **du dessus**.

### Découper cette vue (expert)

Ouvert depuis la ligne d'une source. Il dit que la zone est ce que la carte affiche maintenant, puis le détail en mots et en mètres par point, **De :** la vue à l'écran **À :** le niveau le plus fin, qu'on change avec les flèches (depuis le bloc 1e), avec le nombre de tuiles et le poids approximatif. **Télécharger** (A), **Retour**. Plus de 20 000 tuiles, c'est refusé.

### Ajouter une source de carte (expert)

Deux champs, un nom et une adresse avec `{z}`, `{x}` et `{y}`, et un rappel de vérifier les conditions du fournisseur. **Ajouter**, **Retour**.

### Formats de position

La position du réticule écrite de trois façons : MGRS, latitude et longitude, degrés minutes secondes. **Copier** (A) met celle qui est choisie dans le presse-papiers ; **Afficher** (X) en fait le format de l'encart de position.

### Symboles

Une grille de symboles : huit du quotidien, ceux de l'OTAN (quatre camps par quatre fonctions), et un symbole perso (un émoji ou une à trois lettres). **Poser** (A) pour un nouveau point. Réticule sur un point, le panneau affiche son nom, avec **Changer** (A) et **Supprimer** (X). Le panneau s'ouvre sur le dernier symbole choisi.

### Premier lancement

Sans carte sur le téléphone, l'écran des cartes s'ouvre tout seul sur les régions toutes faites.

## 5. Ce que change le mode expert

Éteint au départ. L'interrupteur est une ligne du menu. Allumé :

1. le menu gagne une ligne, **Sur écran verrouillé** ;
2. l'écran des cartes gagne **Importer un fichier carte…**, les sources de carte avec **Découper cette vue**, et **Ajouter une source de carte…** ;
3. chaque carte installée gagne son bouton **Aspect**, et les aspects choisis sont appliqués (éteint, chaque carte est dessinée opaque et complète).

Rien d'autre ne change : l'écran de carte, les trois boutons et les autres panneaux sont les mêmes.

## 6. Bon à savoir avant de redessiner

- Deux lignes du groupe *Carte* touchent à l'ordre des cartes (**Cartes**, **Autre carte dessus**), et l'aspect d'une carte est un troisième endroit, dans **Cartes**.
- **Grille** est un réglage mais se trouve dans *Carte* ; **Formats de position** est une action (copier ma position) mais se trouve dans *Réglages*.
- Trois lignes changent de nom selon l'état (**Y aller**, **Mesurer**, **Enregistrer ma trace**) ; trois autres montrent leur état à droite (**Grille**, **Mode expert**, **Sur écran verrouillé**).
- Les boutons des panneaux portent leurs propres actions (A, X, Y, SELECT), qui changent d'un panneau à l'autre ; les touches de volume posent un point et échangent les cartes sur la carte, et déplacent le choix dans un panneau.
- Voir une photo à travers une carte prend quatre étapes : mode expert allumé, **Cartes**, la ligne de la carte, **Aspect** ; et la bonne carte doit être au-dessus.
- Il n'y a pas d'écran pour les points et les traces : un point se change ou se supprime réticule dessus ; une trace ne peut être ni supprimée ni renommée.
- Le détail d'un découpage est donné en numéros de zoom.
- En portrait les lignes du menu font 27 dp de haut et le menu expert couvre les encarts du haut (backlog).
