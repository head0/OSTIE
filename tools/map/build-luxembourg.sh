#!/usr/bin/env bash
# Builds the offline map of Luxembourg (F-01) as one PMTiles file.
#
# Step 1 (this script): OpenStreetMap base map, extracted from the Protomaps world build.
# Next steps (to come): Luxembourg LiDAR / Copernicus relief, open-data orthophotos, BD TOPO for France.
#
# Requires the `pmtiles` tool (https://github.com/protomaps/go-pmtiles/releases).
# Data licence: © OpenStreetMap contributors, ODbL.
#
# Usage: build-luxembourg.sh [YYYYMMDD] [output file]
set -euo pipefail

# Luxembourg and its immediate surroundings (min lon, min lat, max lon, max lat).
BBOX="5.60,49.38,6.60,50.25"
BUILD="${1:-}"
OUTPUT="${2:-luxembourg.pmtiles}"

# Without a date, take the most recent daily build: today's may not be published yet.
if [ -z "$BUILD" ]; then
  for days_ago in 0 1 2 3 4 5 6 7; do
    candidate="$(date -u -d "-${days_ago} day" +%Y%m%d)"
    if curl -sfI "https://build.protomaps.com/${candidate}.pmtiles" > /dev/null; then
      BUILD="$candidate"
      break
    fi
  done
  if [ -z "$BUILD" ]; then
    echo "No Protomaps build found in the last 8 days. List: https://maps.protomaps.com/builds/" >&2
    exit 1
  fi
fi

echo "Protomaps build: $BUILD"
pmtiles extract "https://build.protomaps.com/${BUILD}.pmtiles" "$OUTPUT" --bbox="$BBOX" --maxzoom=15
echo "Map written: $OUTPUT"
