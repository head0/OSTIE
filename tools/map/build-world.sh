#!/usr/bin/env bash
# Builds the light world map shipped inside the app (D-23): zoom 5, about 15 MB.
#
# Usage: build-world.sh [output file] [YYYYMMDD]
set -euo pipefail
"$(dirname "$0")/extract.sh" "-180,-85,180,85" 5 "${1:-world.pmtiles}" "${2:-}"
