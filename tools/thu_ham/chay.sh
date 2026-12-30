#!/bin/bash
# Chạy cả bàn thử đường hầm trên máy này (khoảng 2 phút, không đụng server thật): dựng Worker thử bằng wrangler dev, thử, rồi tắt.
#   tools/thu_ham/chay.sh [jar của mod, mặc định mod/dist] [chữ trong tên ca]     mã 0 mọi ca đạt, 1 có ca hỏng, 2 không chạy được
cd "$(dirname "$0")/../.." || exit 2
J=${1:-$(ls mod/dist/the-darkness-*.jar 2>/dev/null | tail -1)}; [ -f "$J" ] || { echo "khong thay jar cua mod"; exit 2; }
unzip -l "$J" | grep -q ' duongham/Tunnel.class' || { echo "jar cong khai khong co duong ham, bo qua"; exit 0; }
B=node_modules/.bin/wrangler; [ -e "$B" ] || B=../../../node_modules/.bin/wrangler # worktree dùng chung node_modules của checkout chính
CONG=$(node -e 'const s=require("net").createServer().listen(0,"127.0.0.1",()=>{console.log(s.address().port);s.close()})')
T=$(mktemp -d); W=
don(){ [ -z "$W" ] || MSYS_NO_PATHCONV=1 taskkill /PID "$(cat /proc/$W/winpid)" /T /F > /dev/null 2>&1; python -I -c "import time;time.sleep(1)"; rm -rf "$T"; }
trap don EXIT
"$B" dev -c tools/thu_ham/wrangler.jsonc --port "$CONG" --ip 127.0.0.1 --persist-to "$(cygpath -m "$T")" > "$T/wr.log" 2>&1 & W=$!
for _ in $(seq 60); do grep -q 'Ready on' "$T/wr.log" && break; python -I -c "import time;time.sleep(1)"; done
grep -q 'Ready on' "$T/wr.log" || { tail -20 "$T/wr.log"; echo "wrangler dev khong len"; exit 2; }
node tools/thu_ham/thu.mjs "$(cygpath -m "$J")" "$CONG" moi "${2:-}"
