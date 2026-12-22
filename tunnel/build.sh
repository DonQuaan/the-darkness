#!/bin/bash
# Biên dịch mod đường hầm cho người chơi (JDK 25). clib/: client.jar 26.4.1 và sponge-mixin; thư viện chung ở ../bridge/lib (đều không vào git).
set -e
cd "$(dirname "$0")"
LIB=../bridge/lib
CP="clib/client.jar;clib/mixin.jar;$(ls $LIB/{brigadier,fastutil,joml,jspecify,guava,slf4j,netty-transport-4,netty-common,datafixer,gson,fabric-loader}*.jar | tr '\n' ';')"
OUT=$(mktemp -d)
javac -proc:none -encoding UTF-8 --release 25 -cp "$CP" -d "$OUT" $(find src -name '*.java')
cp fabric.mod.json duongham.mixins.json "$OUT/"
rm -f dist/*.jar
jar --create --file dist/duongham-1.2.1.jar -C "$OUT" .
rm -rf "$OUT"
ls -l dist
