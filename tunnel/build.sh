#!/bin/bash
# Biên dịch mod đường hầm cho người chơi (JDK 25). clib/: client.jar 26.4.1 và sponge-mixin; thư viện chung ở ../bridge/lib (đều không vào git).
set -e
cd "$(dirname "$0")"
LIB=../bridge/lib
CP="clib/client.jar;clib/mixin.jar;$(ls $LIB/{brigadier,fastutil,joml,jspecify,guava,slf4j,netty-transport-4,netty-common,datafixer,gson,fabric-loader}*.jar | tr '\n' ';')"
OUT=$(mktemp -d)
# MixinExtras nằm trong fabric-loader (jar lồng jar): lấy ra chỉ để biên dịch
EXTRA=$(mktemp -d)
unzip -q -j "$LIB"/fabric-loader-*.jar 'META-INF/jars/mixinextras-*.jar' -d "$EXTRA"
CP="$(cygpath -m "$EXTRA"/mixinextras-*.jar);$CP" # đứng trước mixin.jar, đứng sau thì javac không thấy
javac -proc:none -encoding UTF-8 --release 25 -cp "$CP" -d "$OUT" $(find src -name '*.java')
cp fabric.mod.json duongham.mixins.json "$OUT/"
rm -f dist/*.jar
jar --create --file dist/duongham-1.3.0.jar -C "$OUT" .
rm -rf "$OUT" "$EXTRA"
ls -l dist
