# Règles du projet OSTIE

OSTIE doit rester simple à utiliser, simple à lire et simple à reprendre. Ces règles s'appliquent à chaque modification ; une modification qui en enfreint une est refusée, quelle que soit sa qualité par ailleurs.

## 1. KISS, vérifiable

- **Une phrase.** Chaque fonction s'explique en une phrase à quelqu'un qui n'a jamais vu l'appli. Sinon, elle est trop compliquée.
- **Budgets par version.** V0.1 : 5 écrans maximum, 5 réglages maximum. Dépasser un budget demande de retirer ou fusionner autre chose.
- **Une seule façon de faire chaque chose.** Pas deux chemins pour poser un point.
- **Pas de code « au cas où ».** On écrit ce que demande une exigence F-xx du [cahier des charges](docs/cahier-des-charges.md), rien d'autre.

## 2. Écrit pour le repreneur

- Toute décision structurante a sa fiche dans [docs/DECISIONS.md](docs/DECISIONS.md) : ce qui est choisi, pourquoi, ce qui est écarté. On ne revient pas sur une décision sans nouvelle fiche qui la remplace.
- Les commentaires expliquent **pourquoi**, jamais **quoi**.
- Code (noms, commentaires) en anglais, pour être repris hors de France. Documentation utilisateur et cahier des charges en français d'abord. *(Décision D-11, à valider.)*

## 3. Dépendances

- Bibliothèque reconnue plutôt que code maison dès que le problème est déjà résolu ailleurs.
- Chaque dépendance figure dans la liste ci-dessous avec sa raison. En ajouter une demande une fiche de décision.
- Versions figées dans `gradle/libs.versions.toml`, mises à jour volontairement.

| Dépendance | Rôle | Raison |
| --- | --- | --- |
| Kotlin stdlib, kotlinx.serialization | Langage, formats | Officiels JetBrains |
| Jetpack Compose, AndroidX | Interface | Standard Android actuel |
| MapLibre Native Android | Carte hors ligne | Open source, PMTiles |
| NGA mgrs-java *(à vérifier)* | Conversion MGRS | Maintenu par l'agence géospatiale américaine |
| Protobufs Meshtastic | Format Meshtastic | Interopérabilité, GPL-3.0 |

## 4. Tests

- Chaque exigence F-xx a au moins un test dont le nom commence par son numéro (`F17_persoObjectIsNeverSent`).
- Le cœur (`core/`) se teste sans Android.
- Aucune modification n'entre si la compilation, les tests ou la mise en forme automatique (ktlint) échouent.

## 5. Budgets mesurés

Mesurés sur l'appareil plancher, un Galaxy S7 (décision D-18) ; un dépassement bloque comme un test qui échoue.

| Budget | Seuil | Exigence |
| --- | --- | --- |
| Affichage de la carte | < 3 s | F-01 |
| Fluidité carte (déplacement, zoom) | ≥ 30 images/s | F-01 |
| Mémoire | < 300 Mo | — |
| Message de position | Tient dans un paquet Meshtastic (≤ 200 octets) | F-10 |
| Taille de l'appli | < 20 Mo hors cartes | — |
| Batterie | À fixer après la première mesure terrain | — |

## 6. Formats et versions

- Le fichier `.ostie` et les messages portent un numéro de version dès la première ligne. Une version ancienne doit toujours pouvoir être lue.
- Versions de l'appli numérotées (0.1.0, 0.2.0…), chaque version listée dans `CHANGELOG.md`.

## 7. Organisation

- Deux mainteneurs minimum avant la V1.
- Une modification = une demande de fusion, petite, liée à une exigence ou à un bug. Relue par un autre mainteneur.
