#!/usr/bin/env bash
# Thử ngoài game bộ đếm, công tắc và việc quay về bản gốc của SuaLoot (bộ giải mã giả) (không chạy Minecraft, không thử móc mixin).
#   bash mod-lib/thu/thu_sua_loot.sh
set -eu
cd "$(dirname "$0")/../.."
export PATH="/c/Program Files/Java/jdk-25.0.5/bin:$PATH"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT; mkdir "$T/mx" "$T/fa" "$T/ra" "$T/cfg"
unzip -q -j mod/lib/fabric-loader-*.jar 'META-INF/jars/mixinextras-*.jar' -d "$T/mx"
unzip -q -j client-mods/fabric-api-*.jar 'META-INF/jars/*.jar' -d "$T/fa"
CP=$(for f in "$T"/mx/*.jar "$T"/fa/*.jar $(ls mod/lib/*.jar | grep -v '/fabric-[a-z-]*-v\?[0-9].*+') mod/clib/client.jar mod/clib/mixin.jar; do cygpath -m -a "$f"; done | tr '\n' ';')
RA=$(cygpath -m "$T/ra")
javac -proc:none -encoding UTF-8 --release 25 -cp "$CP" -sourcepath "mod-lib/src;mod-lib/src-loot" -d "$RA" mod-lib/thu/ThuSuaLoot.java
java -cp "$RA;$CP" dqlib.ThuSuaLoot "$(cygpath -m "$T/cfg")"
echo "== cong tac tat"
java -Ddqlib.sualoot=false -cp "$RA;$CP" dqlib.ThuSuaLoot
