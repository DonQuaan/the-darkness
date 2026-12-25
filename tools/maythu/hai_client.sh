#!/bin/bash
# Hai client thật ở hai máy thử (h1 = A, h7 = B) vào CÙNG một server thử ở h5, bằng gói mrpack đang có trong cây này.
#   hai_client.sh dung            bật h1, h7, đẩy đồ nghề + gói; relay ở h5 (h5 phải đang chạy server: sv.sh bat that 8G)
#   hai_client.sh vao A|B <tên> [RAM, mặc định 4G]   mở client và đợi vào thế giới
#   hai_client.sh S "<lệnh>"...   gửi lệnh vào server thử   |  A|B '<lệnh bash>'  chạy trong máy client, có sẵn P <phím...> và S <giây>
#   hai_client.sh anh A|B <tệp.jpg>
#   hai_client.sh fps A|B         khung hình mỗi giây (llvmpipe, chỉ để so hai gói mod với nhau), trung bình và nhỏ nhất của 60 mẫu cuối
# Đường đi: mod duongham -> cau.py (127.0.0.1:8766) -> Worker máy thử -> relay 8765 ở h5 -> server. /opt/khoa chỉ nằm trong máy thử, tắt máy là mất.
set -u
cd "$(dirname "$0")/../.."; M=tools/maythu.sh; v=${1:-}; shift || true
may(){ [ "$1" = A ] && echo h1 || echo h7; }
# pkill -f không được khớp chính dòng lệnh đang chứa nó, nên tên chương trình đi qua biến
case $v in
dung)
  for h in h1 h7; do
    bash $M bat $h standard-3 3
    for f in tools/maythu/client.sh:/opt/client/client.sh tools/thu_client.py:/opt/client/thu_client.py tools/maythu/that.sh:/tmp/that.sh tools/maythu/cau.py:/opt/cau.py \
      .secrets/thu-key.txt:/opt/khoa mods-cho-ban-be.mrpack:/opt/client/vao/goi.mrpack; do bash $M day $h "${f%%:*}" "${f##*:}"; done
    bash $M chay $h 'chmod 600 /opt/khoa; chmod +x /opt/client/client.sh; ln -sf /opt/client/client.sh /usr/local/bin/client.sh; client.sh dung' 900
  done
  bash $M day h5 tools/thu_client.py /opt/client/thu_client.py
  # thu_client.py chỉ nghe trong máy; ở đây Worker nối vào từ ngoài nên bản chép phải nghe mọi địa chỉ
  bash $M chay h5 'r=/opt/client/relay; sed "s/\"127.0.0.1\", cong)/\"0.0.0.0\", cong)/" /opt/client/thu_client.py > $r.py; pkill -f "relay.p[y]"; setsid nohup python3 $r.py relay 8765 127.0.0.1:25565 > /tmp/relay.log 2>&1 < /dev/null & sleep 1; pgrep -af "relay.p[y]"; cat /tmp/relay.log' 30;;
vao)
  bash $M chay "$(may "$1")" 'cp /opt/client/vao/goi.mrpack /tmp/goi.mrpack 2>/dev/null; pkill -f "cau.p[y]"; c=/opt/cau; setsid nohup python3 $c.py h5 > /tmp/cau.log 2>&1 < /dev/null &
sed -i "s#rm -rf \$V/\*#rm -rf \$V/them; cp /tmp/goi.mrpack \$V/goi.mrpack; cp /tmp/goi.mrpack \$V/options.mrpack#" /tmp/that.sh
rm -rf /opt/client/hud; mkdir -p /opt/client/hud; export GALLIUM_HUD=fps GALLIUM_HUD_VISIBLE=false GALLIUM_HUD_DUMP_DIR=/opt/client/hud
URL_HAM=ws://127.0.0.1:8766/play bash /tmp/that.sh '"$2 ${3:-4G}" 900;;
S) q=; for c in "$@"; do q="$q $(printf %q "$c")"; done; bash $M chay h5 "sv.sh r $q" 60 | grep -v '^$\|\[ma 0\]';;
A|B) bash $M chay "$(may $v)" "export DISPLAY=:99 LC_ALL=C.UTF-8; S(){ python3 -c \"import time;time.sleep(\$1)\"; }; P(){ client.sh phim \"\$@\"; }; $*" 120 | grep -v '^$\|\[ma 0\]';;
anh) bash $M chay "$(may "$1")" 'DISPLAY=:99 import -window root /tmp/a.png && convert /tmp/a.png -quality 88 /tmp/a.jpg' 30 >/dev/null; bash $M lay "$(may "$1")" /tmp/a.jpg "$2";;
fps) bash $M chay "$(may "$1")" 'tail -60 /opt/client/hud/fps | sort -n | awk "{a[NR]=\$1;s+=\$1}END{printf \"tb %.2f trung vi %.2f nho nhat %.2f (%d mau)\\n\",s/NR,a[int((NR+1)/2)],a[1],NR}"' 30 | grep tb;;
*) sed -n 2,9p "$0"; exit 2;;
esac
