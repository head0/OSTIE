#!/usr/bin/env bash
# Fabrique la carte hors ligne du Luxembourg (exigence F-01) en un fichier PMTiles.
#
# Étape 1 (ce script) : fond de plan OpenStreetMap, extrait du build mondial Protomaps.
# Étapes suivantes (à venir) : relief Copernicus, orthophotos open data, BD TOPO côté France.
#
# Prérequis : l'outil `pmtiles` (https://github.com/protomaps/go-pmtiles/releases).
# Licence des données : © contributeurs OpenStreetMap, ODbL.
set -euo pipefail

# Build Protomaps du jour (format AAAAMMJJ). Liste : https://maps.protomaps.com/builds/
BUILD="${1:-$(date -u +%Y%m%d)}"
SOURCE="https://build.protomaps.com/${BUILD}.pmtiles"

# Luxembourg et ses abords immédiats (lon min, lat min, lon max, lat max).
BBOX="5.60,49.38,6.60,50.25"
SORTIE="${2:-luxembourg.pmtiles}"

pmtiles extract "$SOURCE" "$SORTIE" --bbox="$BBOX" --maxzoom=15
echo "Carte écrite : $SORTIE"
echo
echo "Pour la copier sur le téléphone (câble USB, débogage activé) :"
echo "  adb push $SORTIE /sdcard/Android/data/ostie.app/files/cartes/"
