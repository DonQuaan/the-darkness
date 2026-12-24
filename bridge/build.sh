#!/bin/bash
# Biên dịch mod quản trị (cần JDK 25). Thư viện để biên dịch nằm trong bridge/lib (không commit):
# các jar bên trong server-26.4.1.jar, fabric-loader và các module của fabric-api.
set -e
cd "$(dirname "$0")"
LIB=${LIB:-lib}
CP=$(ls "$LIB"/*.jar | tr '\n' ';')
OUT=$(mktemp -d)
# MixinExtras nằm trong fabric-loader (jar lồng jar), chỉ cần để biên dịch; phải đứng trước mixin.jar
EXTRA=$(mktemp -d)
unzip -q -j "$LIB"/fabric-loader-*.jar 'META-INF/jars/mixinextras-*.jar' -d "$EXTRA"
CP="$(cygpath -m "$EXTRA"/mixinextras-*.jar);$CP"
# Trinkets (kho đồ đọc được ô phụ kiện) lấy thẳng từ bộ mod của server
for j in ../server-mods/trinkets-*.jar; do CP="$CP;$(cygpath -m "$j")"; done
# phần dùng chung (công tắc, lệnh người chơi, màn hình): dựng trước bằng mod/build.sh chung
for j in ../mod/chung/dist/*.jar; do CP="$CP;$(cygpath -m "$j")"; done
javac -proc:none -encoding UTF-8 --release 25 -Xlint:deprecation -cp "$CP" -d "$OUT" $(find src -name '*.java')
cp fabric.mod.json quantri.mixins.json "$OUT/"
VER=$(python -I -c "import json;print(json.load(open('fabric.mod.json',encoding='utf8'))['version'])" | tr -d '\r')
# bảng công trình dùng chung với trang bản đồ (tên Việt, cờ boss)
cp ../src/congtrinh.json "$OUT/"
rm -f dist/*.jar
jar --create --file "dist/quantri-$VER.jar" -C "$OUT" .
# jar thiếu một trong hai tệp này thì game vẫn chạy nhưng không có mod: dừng ngay ở đây
for f in fabric.mod.json quantri.mixins.json; do jar --list --file "dist/quantri-$VER.jar" | tr -d '\r' | grep -qx "$f" || { echo "jar thieu $f" >&2; rm -f dist/*.jar; exit 1; }; done
rm -rf "$OUT" "$EXTRA"
ls -l dist
