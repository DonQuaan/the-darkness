#!/bin/bash
# Biên dịch mod đường hầm cho người chơi (JDK 25). clib/: client.jar 26.4.1 và sponge-mixin; thư viện chung ở ../bridge/lib (đều không vào git).
set -e
cd "$(dirname "$0")"
LIB=../bridge/lib
CP="clib/client.jar;clib/mixin.jar;$(ls $LIB/{brigadier,fastutil,joml,jspecify,guava,slf4j,netty-transport-4,netty-buffer,netty-common,datafixer,gson,fabric-loader}*.jar | tr '\n' ';')"
OUT=$(mktemp -d)
# MixinExtras nằm trong fabric-loader (jar lồng jar): lấy ra chỉ để biên dịch
EXTRA=$(mktemp -d)
unzip -q -j "$LIB"/fabric-loader-*.jar 'META-INF/jars/mixinextras-*.jar' -d "$EXTRA"
CP="$(cygpath -m "$EXTRA"/mixinextras-*.jar);$CP" # đứng trước mixin.jar, đứng sau thì javac không thấy
# Fabric API phía client (phím, gói tin, tick): jar con trong gói fabric-api của người chơi, chỉ để biên dịch
unzip -q -j ../client-mods/fabric-api-*.jar 'META-INF/jars/fabric-api-base-*.jar' 'META-INF/jars/fabric-key-mapping-api-v1-*.jar' 'META-INF/jars/fabric-networking-api-v1-*.jar' 'META-INF/jars/fabric-lifecycle-events-v1-*.jar' -d "$EXTRA"
CP="$(ls "$EXTRA"/fabric-*.jar | xargs -n1 cygpath -m | tr '\n' ';')$CP"
javac -proc:none -encoding UTF-8 --release 25 -cp "$CP" -d "$OUT" $(find src -name '*.java')
cp fabric.mod.json duongham.mixins.json "$OUT/"
cp -r res/. "$OUT/"
rm -f dist/*.jar
VER=$(python -I -c "import json;print(json.load(open('fabric.mod.json',encoding='utf8'))['version'])" | tr -d '\r')
jar --create --file "dist/duongham-$VER.jar" -C "$OUT" .
rm -rf "$OUT" "$EXTRA"
ls -l dist
