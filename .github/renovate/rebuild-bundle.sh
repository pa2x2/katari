#!/usr/bin/env bash
# Rebuilds an extension script bundle, with its SHA256SUMS, after Renovate has updated its packages. Installing and
# building are one renovate-task command, since each starts without what the one before it installed.
#
#     rebuild-bundle.sh tools/<bundle>
set -euo pipefail

if (( $# != 1 )); then
    sed -n 's/^#     //p' "$0" >&2
    exit 2
fi

cd -- "$1"
npm ci --ignore-scripts
npm run build
