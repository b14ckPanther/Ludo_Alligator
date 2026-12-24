#!/bin/sh
# Renders every picture of the Damascus mode. render_all.sh WORK_DIR PYTHON (needs Blender, and Python with numpy and Pillow)
set -e
here=$(cd "$(dirname "$0")" && pwd)
out=$1; py=$2
res="$here/../../src/main/resources/damascus"
mkdir -p "$out/raw" "$res"
b() { blender -b -P "$here/scene.py" -- "$out/raw" "$@" | grep -E "CORNERS|Error" || true; }
b normal 15 100 128
b safe 15 100 128
for n in 17 19; do for kind in normal safe easy medium hard surprise; do b $kind $n 100 128; done; done
b small 15 150 96
"$py" "$here/pack.py" "$out/raw" "$res"
