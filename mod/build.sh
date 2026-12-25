#!/bin/bash
# Biên dịch một mod server riêng: mod/build.sh <chung|boss|quai|raid|canbang|may|toiuu|duan|ruong>. Cần JDK 25; thư viện dùng chung ở bridge/lib (không commit).
# Mỗi thư mục mod/<tên>/ có src/, fabric.mod.json, <id>.mixins.json (nếu cần), res/ (tài nguyên, tuỳ chọn); jar ra mod/<tên>/dist/.
set -e
cd "$(dirname "$0")/${1:?ten mod}"
export PATH="/c/Program Files/Java/jdk-25.0.5/bin:$PATH"
CP=$(ls ../../bridge/lib/*.jar | tr '\n' ';')
# phần dùng chung: raid, boss, quai, may, duan, toiuu cần jar chung (dựng chung trước)
case "$1" in raid|boss|quai|may|duan|toiuu) CP="$CP$(ls ../chung/dist/*.jar | tr '\n' ';')";; esac
# raid gọi API của mod boss nên cần jar boss (dựng boss trước); duan cần cả boss và raid
case "$1" in raid|duan) CP="$CP$(ls ../boss/dist/*.jar | tr '\n' ';')";; esac
[ "$1" = duan ] && CP="$CP$(ls ../raid/dist/*.jar | tr '\n' ';')"
[ "$1" = duan ] && CP="$CP$(ls ../may/dist/*.jar | tr '\n' ';')"
# toiuu sửa thẳng lớp của MCEndgame: cần jar thư viện lồng trong mod đó
MCE=$(mktemp -d); [ "$1" = toiuu ] && unzip -q -j ../../server-mods/MCEndgame-*.jar 'META-INF/jars/maucon-framework-*.jar' 'META-INF/jars/kotlin-*.jar' -d "$MCE" && CP="$CP$(cygpath -m "$MCE"/*.jar | tr '\n' ';')"
[ "$1" = toiuu ] && CP="$CP$(cygpath -m ../../server-mods/lootr-*.jar);"
# chung hỏi mod Hardcore Revival xem ai đang gục (Guc.java)
[ "$1" = chung ] && CP="$CP$(cygpath -m ../../server-mods/hardcorerevival-*.jar);"
# may đặt cột dịch chuyển qua API của Waystones
[ "$1" = may ] && CP="$CP$(cygpath -m ../../server-mods/waystones-*.jar);$(cygpath -m ../../server-mods/balm-*.jar);"
# ruong có màn hình phía người chơi: cần client.jar và Fabric API đầy đủ (jar lồng trong gói fabric-api)
FA=$(mktemp -d); [ "$1" = ruong ] && unzip -q -j ../../client-mods/fabric-api-*.jar 'META-INF/jars/*.jar' -d "$FA" && CP="$(cygpath -m ../../tunnel/clib/client.jar);$(cygpath -m "$FA"/*.jar | tr '\n' ';')$CP"
OUT=$(mktemp -d)
# MixinExtras nằm trong fabric-loader (jar lồng jar), chỉ cần để biên dịch; phải đứng trước mixin.jar
EXTRA=$(mktemp -d); unzip -q -j ../../bridge/lib/fabric-loader-*.jar 'META-INF/jars/mixinextras-*.jar' -d "$EXTRA"
CP="$(cygpath -m "$EXTRA"/mixinextras-*.jar);$CP"
javac -proc:none -encoding UTF-8 --release 25 -Xlint:deprecation -cp "$CP" -d "$OUT" $(find src -name '*.java')
cp *.json "$OUT/"; [ -d res ] && cp -r res/. "$OUT/"
VER=$(python -I -c "import json;print(json.load(open('fabric.mod.json',encoding='utf8'))['version'])" | tr -d '\r')
mkdir -p dist; rm -f dist/*.jar
jar --create --file "dist/dq-$1-$VER.jar" -C "$OUT" .
rm -rf "$OUT" "$EXTRA" "$MCE" "$FA"; ls -l dist
