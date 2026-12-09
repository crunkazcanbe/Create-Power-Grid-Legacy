#!/bin/sh
# Create Legacy+ classes (MCP names) to compile against; run after building ~/mc-mods/create-legacy
set -e
L="$(cd "$(dirname "$0")/../libs" && pwd)"
cd ~/mc-mods/create-legacy/build/classes/java/main && jar cf "$L/create-legacy-plus-dev.jar" .
