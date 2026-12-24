#!/usr/bin/env bash
# Builds dist/Ludo_Alligator.jar from the sources. Needs JDK 17 or newer.
# Maven is not required (mvn package also works and writes target/Ludo_Alligator.jar).
set -euo pipefail
cd "$(dirname "$0")"

BIN=""
if [[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/javac" ]]; then
  BIN="$JAVA_HOME/bin/"
elif ! command -v javac >/dev/null 2>&1 && [[ -x /usr/libexec/java_home ]]; then
  BIN="$(/usr/libexec/java_home -v 17+)/bin/"
fi
"${BIN}javac" -version >/dev/null 2>&1 || { echo "javac not found. Install JDK 17+ or set JAVA_HOME."; exit 1; }

rm -rf build
mkdir -p build/classes dist

# JavaFX (intro video only) for Windows, Linux and Apple Silicon Macs, all in the one jar.
# Elsewhere the intro is skipped and the game starts as usual.
CP=$(ls lib/javafx/*.jar | tr '\n' ':')
echo "Adding JavaFX..."
for j in lib/javafx/*.jar; do
  (cd build/classes && "${BIN}jar" xf "../../$j")
done
rm -rf build/classes/module-info.class build/classes/javafx-swt.jar build/classes/META-INF/MANIFEST.MF

# SQLite driver for the question database, with its native part for Linux, macOS and Windows
# (64-bit Intel and ARM); the other systems it supports are left out to keep the jar small
echo "Adding SQLite..."
(cd build/classes && "${BIN}jar" xf ../../lib/sqlite/sqlite-jdbc-*.jar)
N=build/classes/org/sqlite/native
rm -rf "$N/FreeBSD" "$N/Linux-Musl" "$N/Linux-Android" "$N/Linux/arm" "$N/Linux/armv6" "$N/Linux/armv7" \
  "$N/Linux/ppc64" "$N/Linux/riscv64" "$N/Linux/x86" "$N/Windows/armv7" "$N/Windows/x86" build/classes/META-INF/MANIFEST.MF

echo "Compiling..."
"${BIN}javac" --release 17 -encoding UTF-8 -cp "$CP" -d build/classes $(find src/main/java -name '*.java')
cp -R src/main/resources/. build/classes/ 2>/dev/null || true

echo "Packaging dist/Ludo_Alligator.jar..."
"${BIN}jar" --create --file dist/Ludo_Alligator.jar --manifest src/main/jar/manifest.txt -C build/classes .

echo "Done. Start the game with ./run.sh or: java -jar dist/Ludo_Alligator.jar"
