#!/usr/bin/env bash
# Builds the offline map of Luxembourg and its surroundings (F-01), up to zoom 15 (D-18).
# Next steps (to come): Luxembourg LiDAR / Copernicus relief, BD TOPO for France.
#
# Usage: build-luxembourg.sh [YYYYMMDD] [output file]
set -euo pipefail
"$(dirname "$0")/extract.sh" "5.60,49.38,6.60,50.25" 15 "${2:-luxembourg.pmtiles}" "${1:-}"
