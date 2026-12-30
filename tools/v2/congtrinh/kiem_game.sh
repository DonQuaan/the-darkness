#!/bin/bash
# Nạp công trình 2.0 bằng mã của game và ghép jigsaw thử từng cái. Dòng cuối 'GOI: DAT, <n> cong trinh', mã thoát 0 là đạt.
#   bash tools/v2/congtrinh/kiem_game.sh [<thư mục data>]
# Mặc định mod/res/data. Nhận cả thư mục đã đưa cho gom.py --ra (có data/ bên trong). Phần nào thư mục ấy không có (khuôn, bảng rơi, chiều,
# quần xã) thì lấy từ mod/res/data/thapdem.
source "$(dirname "$0")/../moi_truong.sh"
A="${1:-$GOC/mod/res/data}"; [ -d "$A/data" ] && A="$A/data"
[ -d "$A/thapdem/worldgen/structure" ] || { echo "GOI: HONG, khong thay $A/thapdem/worldgen/structure (chay gom.py truoc)"; exit 1; }
A="$(cd "$A" && pwd)"
nen > /dev/null || { echo "GOI: HONG, khong co lop nen"; exit 1; }
CP="$(cat "$KHO_NEN/cp.txt")"
mkdir -p "$GOC/.ai-tmp/goi/ct-gom"
RA="$(mktemp -d "$GOC/.ai-tmp/goi/ct-gom/kiem.XXXXXX")"
trap 'rm -rf "$RA"' EXIT
mkdir -p "$RA/lop" "$RA/goi/data/thapdem/worldgen"
printf '{"pack":{"description":"Kiem","min_format":[129,0],"max_format":[129,0]}}' > "$RA/goi/pack.mcmeta"
for d in dimension dimension_type loot_table structure worldgen/biome worldgen/noise_settings worldgen/structure worldgen/structure_set worldgen/template_pool tags; do
	nguon="$A/thapdem/$d"; [ -d "$nguon" ] || nguon="$GOC/mod/res/data/thapdem/$d"
	cp -r "$nguon" "$RA/goi/data/thapdem/$d" || { echo "GOI: HONG, thieu $d"; exit 1; }
done
[ -d "$A/minecraft/tags/worldgen" ] && mkdir -p "$RA/goi/data/minecraft/tags" && cp -r "$A/minecraft/tags/worldgen" "$RA/goi/data/minecraft/tags/worldgen"
{ echo "-proc:none"; echo "-encoding UTF-8"; echo "--release 25"; echo "-nowarn"; echo "-cp \"$CP\""; echo "-d \"$(m "$RA/lop")\""; } > "$RA/bd.txt"
javac @"$(m "$RA/bd.txt")" "$(m "$GOC/tools/v2/congtrinh/KiemGoi.java")" > "$RA/bd.log" 2>&1 || { grep -v '^Note:' "$RA/bd.log"; echo "GOI: HONG, khong bien dich duoc"; exit 1; }
{ echo "-Xmx3g"; echo "-Dfile.encoding=UTF-8"; echo "-Dstdout.encoding=UTF-8"; echo "--enable-native-access=ALL-UNNAMED"; echo "--sun-misc-unsafe-memory-access=allow"
  echo "-cp \"$(m "$RA/lop");$CP\""; } > "$RA/ch.txt"
# chạy trong thư mục tạm để nhật ký của game không rơi ra gốc dự án
( cd "$RA" && timeout 900 java @"$(m "$RA/ch.txt")" KiemGoi "$(m "$RA/goi")" "$(m "$GOC/mod/res/dq2/congtrinh")" 2>&1 ) \
	| sed -u 's/^\[[^]]*\] \[[^]]*\]: \[STDOUT\]: //' | grep -v --line-buffered '^WARNING'
rc="${PIPESTATUS[0]}"
[ "$rc" = 0 ] || [ "$rc" = 1 ] || echo "GOI: HONG, java thoat ma $rc"
exit "$rc"
