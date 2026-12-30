#!/bin/bash
# Chạy MỌI bài thử ngoài game ở mod/test/dq2/*/ (trừ chung), 6 gói một lúc. bash tools/v2/chay_thu_tat.sh [đợt]
# Có số đợt: chỉ các gói của đợt ấy trong goi-viec.json (cùng thư mục nen). Dòng cuối 'THU TAT CA: DAT' hoặc liệt kê gói hỏng, mã thoát 1.
source "$(dirname "$0")/moi_truong.sh"
nen > /dev/null || exit 1
LOG="$GOC/.ai-tmp/thu-tat"; rm -rf "$LOG"; mkdir -p "$LOG"
cd "$GOC"
ls mod/test/dq2 | grep -vx chung > "$LOG/ds.txt"
if [ -n "$1" ]; then
	{ echo nen; python -I -X utf8 -c "import json,sys; [print(g['ma']) for g in json.load(open('tai-lieu/v2.0/nuoc-rut/goi-viec.json',encoding='utf8')) if g['dot']==int(sys.argv[1])]" "$1" | tr -d '\r'; } > "$LOG/dot.txt"
	grep -xFf "$LOG/dot.txt" "$LOG/ds.txt" > "$LOG/ds2.txt"; mv "$LOG/ds2.txt" "$LOG/ds.txt"
fi
xargs -a "$LOG/ds.txt" -P 6 -I{} bash -c 'bash tools/v2/chay_thu_goi.sh "$1" > "$2/$1.log" 2>&1 || echo "$1" >> "$2/hong.txt"' _ {} "$LOG"
echo "$(wc -l < "$LOG/ds.txt") goi, $(cat "$LOG"/*.log 2>/dev/null | grep -c '^DAT ') phep thu dat"
if [ -s "$LOG/hong.txt" ]; then
	while read -r g; do echo "--- $g"; grep -E 'HONG|error|Exception|khong' "$LOG/$g.log" | head -12; done < "$LOG/hong.txt"
	echo "THU TAT CA: HONG $(sort "$LOG/hong.txt" | tr '\n' ' ')"; exit 1
fi
echo "THU TAT CA: DAT"
