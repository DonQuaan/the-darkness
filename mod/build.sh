#!/bin/bash
# Biên dịch mod The Darkness: MỘT jar cho cả server lẫn máy người chơi, ra mod/dist/the-darkness-<bản>.jar. Cần JDK 25.
# lib/: các jar bên trong server-26.4.1.jar + fabric-loader; clib/: client.jar 26.4.1 và sponge-mixin (đều không vào git).
# Mỗi gói Java là một phần: dqchung (dùng chung) dqboss dqraid dqmay dqduan dqquai dqtoiuu quantri chỉ chạy ở server; duongham chỉ ở client; dqruong dqcanbang cả hai.
set -e
cd "$(dirname "$0")"
export PATH="/c/Program Files/Java/jdk-25.0.5/bin:$PATH"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT; mkdir "$T/fa" "$T/mx" "$T/mce" "$T/ra"
w(){ cygpath -m "$@" | tr '\n' ';'; }
unzip -q -j lib/fabric-loader-*.jar 'META-INF/jars/mixinextras-*.jar' -d "$T/mx"   # chỉ để biên dịch; phải đứng trước sponge-mixin
unzip -q -j ../client-mods/fabric-api-*.jar 'META-INF/jars/*.jar' -d "$T/fa"
unzip -q -j ../server-mods/MCEndgame-*.jar 'META-INF/jars/maucon-framework-*.jar' 'META-INF/jars/kotlin-*.jar' -d "$T/mce"
S=../server-mods
CP="$(w "$T"/mx/*.jar)$(w "$T"/fa/*.jar)$(w $(ls lib/*.jar | grep -v '/fabric-[a-z-]*-v\?[0-9].*+'))$(w clib/client.jar clib/mixin.jar)$(w "$T"/mce/*.jar)$(w $S/lootr-*.jar $S/hardcorerevival-*.jar $S/waystones-*.jar $S/balm-*.jar $S/trinkets-*.jar $S/runeforged-*.jar)"
find src -name '*.java' > "$T/nguon.txt"
javac -proc:none -encoding UTF-8 --release 25 -Xlint:deprecation -cp "$CP" -d "$T/ra" @"$(cygpath -m "$T/nguon.txt")"
cp *.json "$T/ra/"; cp -r res/. "$T/ra/"
cp ../src/congtrinh.json "$T/ra/"   # bảng công trình dùng chung với trang bản đồ (tên Việt, cờ boss)
V=$(python -I -c "import json;print(json.load(open('fabric.mod.json',encoding='utf8'))['version'])" | tr -d '\r')
mkdir -p dist; rm -f dist/*.jar; J="dist/the-darkness-$V.jar"
jar --create --file "$J" -C "$T/ra" .
# thiếu một trong các tệp này thì game vẫn chạy nhưng không có mod: dừng ngay ở đây
jar --list --file "$J" | tr -d '\r' > "$T/ds.txt"
for f in fabric.mod.json congtrinh.json $(ls *.mixins.json); do grep -qx "$f" "$T/ds.txt" || { echo "jar thieu $f" >&2; rm -f "$J"; exit 1; }; done
ls -l dist
