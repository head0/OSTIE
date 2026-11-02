# Cartes hors ligne

OSTIE lit une carte en **un seul fichier PMTiles** posé sur le téléphone, sans menu d'import (exigence F-01).

## Construire la carte du Luxembourg

```bash
./construire-luxembourg.sh            # build Protomaps du jour
./construire-luxembourg.sh 20261101   # un build précis
```

Puis copier le fichier dans `Android/data/ostie.app/files/cartes/` sur le téléphone (la commande `adb` est affichée à la fin du script). L'appli prend le premier `.pmtiles` qu'elle y trouve.

## Feuille de route

| Couche | Source | Licence | État |
| --- | --- | --- | --- |
| Plan | OpenStreetMap via Protomaps | ODbL | Script prêt |
| Relief | Copernicus DEM (ombrage + courbes) | Copernicus, libre | À faire |
| Satellite | Orthophotos Luxembourg (data.public.lu), BD ORTHO IGN | Open data, Etalab 2.0 | À faire |
| Plan France | BD TOPO IGN, même style | Etalab 2.0 | À faire |
| Noms de lieux | Polices embarquées (glyphes) | — | À faire |

Le style (`app/src/main/assets/carte/style.json`) s'inspire du Plan IGN Classique : forêts vertes, eau bleue, routes blanches, jaunes et orange. Il n'affiche pas encore de noms : il faut d'abord embarquer les polices pour rester 100 % hors ligne.
