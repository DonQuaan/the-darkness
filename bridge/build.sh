#!/bin/bash
# Biên dịch mod quản trị (cần JDK 25). Thư viện để biên dịch nằm trong .ai-tmp/lib:
# các jar bên trong server-26.4.1.jar, fabric-loader và các module của fabric-api.
set -e
cd "$(dirname "$0")"
LIB=${LIB:-../.ai-tmp/lib}
CP=$(ls "$LIB"/*.jar | tr '\n' ';')
OUT=$(mktemp -d)
javac -proc:none -encoding UTF-8 --release 25 -Xlint:deprecation -cp "$CP" -d "$OUT" $(find src -name '*.java')
cp fabric.mod.json quantri.mixins.json "$OUT/"
rm -f dist/*.jar
jar --create --file dist/quantri-1.1.0.jar -C "$OUT" .
rm -rf "$OUT"
ls -l dist
