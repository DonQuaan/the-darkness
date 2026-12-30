#!/bin/bash
# Nạp hai chiều và 13 quần xã bằng mã của game, dựng đất và trồng cây thử. Dòng cuối 'CHIEU: DAT', mã thoát 0 là đạt.
#   bash tools/v2/the_gioi/kiem.sh [<thư mục data>]      mặc định mod/res/data; chỉ lấy phần chiều, quần xã, bộ nhiễu nên tệp dở của gói khác không ảnh hưởng
source "$(dirname "$0")/../moi_truong.sh"
DATA="${1:-$GOC/mod/res/data}/thapdem"
RA="$GOC/.ai-tmp/goi/mien-chieu/kiem"
rm -rf "$RA"; mkdir -p "$RA/lop" "$RA/goi/data/thapdem/worldgen"
printf '{"pack":{"description":"Kiem","min_format":[129,0],"max_format":[129,0]}}' > "$RA/goi/pack.mcmeta"
for d in dimension dimension_type worldgen/biome worldgen/noise_settings; do cp -r "$DATA/$d" "$RA/goi/data/thapdem/$d" || { echo "CHIEU: HONG, thieu $DATA/$d"; exit 1; }; done
CP="$(for f in "$CHINH"/mod/lib/*.jar; do printf '%s;' "$(m "$f")"; done)"
{ echo "-proc:none"; echo "-encoding UTF-8"; echo "--release 25"; echo "-nowarn"; echo "-cp \"$CP\""; echo "-d \"$(m "$RA/lop")\""; } > "$RA/bd.txt"
javac @"$(m "$RA/bd.txt")" "$(m "$GOC/tools/v2/the_gioi/KiemChieu.java")" 2>&1 | grep -v '^Note:'
[ "${PIPESTATUS[0]}" = 0 ] || { echo "CHIEU: HONG, khong bien dich duoc"; exit 1; }
{ echo "-Xmx3g"; echo "-Dfile.encoding=UTF-8"; echo "-Dstdout.encoding=UTF-8"; echo "--enable-native-access=ALL-UNNAMED"; echo "--sun-misc-unsafe-memory-access=allow"
  echo "-cp \"$(m "$RA/lop");$CP\""; } > "$RA/ch.txt"
cd "$RA" && java @"$(m "$RA/ch.txt")" KiemChieu "$(m "$RA/goi")" "$(m "$GOC/mod/res/dq2/quai")" 2>&1 | tee "$RA/log.txt" | sed 's/^\[[^]]*\] \[[^]]*\]: \[STDOUT\]: //' | grep -v '^WARNING'
exit "${PIPESTATUS[0]}"
