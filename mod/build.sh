#!/bin/bash
# Biên dịch một mod server riêng: mod/build.sh <boss|quai|raid>. Cần JDK 25; thư viện dùng chung ở bridge/lib (không commit).
# Mỗi thư mục mod/<tên>/ có src/, fabric.mod.json, <id>.mixins.json (nếu cần), res/ (tài nguyên, tuỳ chọn); jar ra mod/<tên>/dist/.
set -e
cd "$(dirname "$0")/${1:?ten mod}"
export PATH="/c/Program Files/Java/jdk-25.0.5/bin:$PATH"
CP=$(ls ../../bridge/lib/*.jar | tr '\n' ';')
# raid gọi API của mod boss nên cần jar boss (dựng boss trước)
[ "$1" = raid ] && CP="$CP$(ls ../boss/dist/*.jar | tr '\n' ';')"
OUT=$(mktemp -d)
# MixinExtras nằm trong fabric-loader (jar lồng jar), chỉ cần để biên dịch; phải đứng trước mixin.jar
EXTRA=$(mktemp -d); unzip -q -j ../../bridge/lib/fabric-loader-*.jar 'META-INF/jars/mixinextras-*.jar' -d "$EXTRA"
CP="$(cygpath -m "$EXTRA"/mixinextras-*.jar);$CP"
javac -proc:none -encoding UTF-8 --release 25 -Xlint:deprecation -cp "$CP" -d "$OUT" $(find src -name '*.java')
cp *.json "$OUT/"; [ -d res ] && cp -r res/. "$OUT/"
VER=$(python -I -c "import json;print(json.load(open('fabric.mod.json',encoding='utf8'))['version'])" | tr -d '\r')
mkdir -p dist; rm -f dist/*.jar
jar --create --file "dist/dq-$1-$VER.jar" -C "$OUT" .
rm -rf "$OUT" "$EXTRA"; ls -l dist
