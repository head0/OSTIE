# OSTIE

*Open Source Tactical and Informational Equipment*

Une appli Android pour qu'un petit groupe sache où chacun se trouve, partage des points d'intérêt et communique, **sans serveur, sans compte et même sans réseau**. Pensée pour des gens qui ne sont pas des opérateurs : ce qu'ATAK fait en 25 minutes, OSTIE doit le faire en un appui de bouton.

> **État : squelette (V0.1 en construction).** Le cœur (journal d'événements, sessions, carroyage MGRS, registre de modules) est écrit et testé. L'appli Android est un premier écran carte, pas encore compilé.

## Le principe

1. **J'explore mon coin et je note** (V0.1, solo) : une session = une zone, sa carte hors ligne, mes points, notes et traces.
2. **Je partage avec mon crew** (V0.2) : la session devient un groupe, les autres la rejoignent par QR code.
3. **On travaille ensemble** (V0.3+) : carte partagée en direct, chat, PTT, sur le premier canal disponible (Wi-Fi local ou mesh OpenMANET, réseau mobile, Meshtastic, talkie).

Le solo est conçu comme déjà partagé : tout est un journal d'événements, chaque objet a un identifiant, un auteur et une visibilité (perso ou partageable). Partager, c'est envoyer les événements que l'autre n'a pas.

Le cahier des charges complet : [docs/cahier-des-charges.md](docs/cahier-des-charges.md).

## Organisation du code

| Dossier | Contenu |
| --- | --- |
| `core/` | Kotlin pur, sans Android : journal d'événements, sessions, fichiers `.ostie`, carroyage MGRS et référence courte, registre de modules. Testé. |
| `transport/` | L'interface commune des canaux et le routeur (premier canal disponible, silence radio, SOS sur tous les canaux). Testé. |
| `app/` | L'appli Android : carte MapLibre hors ligne, boutons physiques et manette. |
| `tools/carte/` | Fabrication du fichier de carte hors ligne (PMTiles). |
| `docs/` | Cahier des charges. |

## Compiler et tester

```bash
./gradlew :core:test :transport:test   # tests du cœur, sans Android
./gradlew :app:assembleDebug           # APK de test (SDK Android requis)
```

Chaque modification est compilée et testée par GitHub Actions ; l'APK de test est téléchargeable depuis l'onglet *Actions*.

Pour la carte : voir [tools/carte](tools/carte/README.md), puis copier le `.pmtiles` dans `Android/data/ostie.app/files/cartes/` sur le téléphone.

## Commandes (V0.1)

| Bouton | Action |
| --- | --- |
| Volume + | Poser un point au centre de la carte (perso par défaut) |
| Volume − | Changer de mode d'affichage |
| A (manette) | Revenir sur ma position |

Les affectations viennent du registre de modules et seront réglables.

## Licence

GPL-3.0, comme Meshtastic et OpenMANET. Voir [LICENSE](LICENSE).
