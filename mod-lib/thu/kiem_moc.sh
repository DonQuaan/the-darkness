#!/usr/bin/env bash
# Soát móc mixin với jar game (server và client) trên máy này, không chạy game. Là cổng của build.sh.
#   bash mod-lib/thu/kiem_moc.sh            soát mod-lib
#   bash mod-lib/thu/kiem_moc.sh <goc>      soát bản khác (chứa dqlib.mixins.json, fabric.mod.json và src/), để thử cổng
#   bash mod-lib/thu/kiem_moc.sh <goc> <lop> soát lớp đã biên dịch sẵn (build.sh dùng); không có <lop> thì tự biên dịch móc
set -eu
LIB=$(cd "$(dirname "$0")/.." && pwd)
GOC=$(cygpath -m -a "${1:-$LIB}")
LOP=${2:+$(cygpath -m -a "$2")}
cd "$LIB/.."
export PATH="/c/Program Files/Java/jdk-25.0.5/bin:$PATH"
V=$(python -I -X utf8 -c "import json,sys;print(json.load(open(sys.argv[1],encoding='utf8'))['depends']['minecraft'])" mod-lib/fabric.mod.json | tr -d '\r')
if [ -z "$LOP" ]; then
	T=$(mktemp -d); trap 'rm -rf "$T"' EXIT; mkdir "$T/mx" "$T/fa" "$T/ra"
	unzip -q -j mod/lib/fabric-loader-*.jar 'META-INF/jars/mixinextras-*.jar' -d "$T/mx"   # phải đứng trước sponge-mixin
	unzip -q -j client-mods/fabric-api-*.jar 'META-INF/jars/*.jar' -d "$T/fa"
	CP=$(for f in "$T"/mx/*.jar "$T"/fa/*.jar $(ls mod/lib/*.jar | grep -v '/fabric-[a-z-]*-v\?[0-9].*+') mod/clib/client.jar mod/clib/mixin.jar; do cygpath -m -a "$f"; done | tr '\n' ';')
	LOP=$(cygpath -m "$T/ra")
	javac -proc:none -encoding UTF-8 --release 25 -cp "$CP" -sourcepath "$GOC/src;$(cygpath -m "$LIB")/src-loot" -d "$LOP" "$GOC"/src/dqlib/mixin/*.java
fi
python -I -X utf8 mod-lib/thu/kiem_moc.py "$GOC" "$LOP" "mod/lib/server-$V.jar" mod/clib/client.jar
