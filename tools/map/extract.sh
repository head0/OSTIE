#!/usr/bin/env bash
# Cuts a map out of the Protomaps world build (OpenStreetMap data) into one PMTiles file.
#
# Requires the `pmtiles` tool (https://github.com/protomaps/go-pmtiles/releases).
# Data licence: © OpenStreetMap contributors, ODbL.
#
# Usage: extract.sh BBOX MAXZOOM OUTPUT [YYYYMMDD]
#   BBOX = min lon,min lat,max lon,max lat
set -euo pipefail

BBOX="$1"
MAXZOOM="$2"
OUTPUT="$3"
BUILD="${4:-}"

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
pmtiles extract "https://build.protomaps.com/${BUILD}.pmtiles" "$OUTPUT" --bbox="$BBOX" --maxzoom="$MAXZOOM"
echo "Map written: $OUTPUT"
