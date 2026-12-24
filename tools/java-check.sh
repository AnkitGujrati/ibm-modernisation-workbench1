#!/usr/bin/env bash
# Compiles one set and runs its JUnit tests without Maven, for machines that cannot reach Maven Central.
# Usage: tools/java-check.sh <set> [compile]     JUNIT_LIB = folder with junit-4 and hamcrest jars
# Database tests need the H2 driver, so here they are skipped; Maven and GitHub Actions run them.
set -euo pipefail
S="java/$1"; [ -d "$S/src/main/java" ] || { echo "no Java for set $1"; exit 2; }
LIB="${JUNIT_LIB:-/opt/gradle/lib}"
JUNIT=$(ls "$LIB"/junit-4*.jar 2>/dev/null | head -1 || true); HAM=$(ls "$LIB"/hamcrest*.jar 2>/dev/null | head -1 || true)
OUT="$S/target/local"; exec 9>"/tmp/java-check-$1.lock"; flock 9 2>/dev/null || true; rm -rf "$OUT"; mkdir -p "$OUT/main" "$OUT/test"
unset JAVA_TOOL_OPTIONS
javac --release 17 -Xlint:all -d "$OUT/main" $(find "$S/src/main/java" -name '*.java')
echo "main code compiles"; [ "${2:-}" = compile ] && exit 0
[ -n "$JUNIT" ] && [ -n "$HAM" ] || { echo "JUnit 4 jars not found in $LIB"; exit 2; }
javac --release 17 -d "$OUT/test" -cp "$OUT/main:$JUNIT:$HAM" $(find "$S/src/test/java" -name '*.java')
[ -d "$S/src/test/resources" ] && cp -r "$S/src/test/resources/." "$OUT/test/"
cp "$(dirname "$0")/RunTests.java" "$OUT/" && javac --release 17 -d "$OUT/test" -cp "$JUNIT" "$OUT/RunTests.java"
T=$(cd "$S/src/test/java" && find . -name '*Test.java' | sed 's#^\./##; s#/#.#g; s#\.java$##')
java -cp "$OUT/main:$OUT/test:$JUNIT:$HAM" RunTests $T
