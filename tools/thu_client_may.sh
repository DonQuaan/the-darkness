#!/bin/bash
# Thử client thật trên máy thử Cloudflare (không tốn RAM máy này). Cụm máy: như maythu.sh (mặc định 3). Phần trong container: tools/maythu/client.sh.
#   thu_client_may.sh dung <h>                      bật máy standard-4 (nếu chưa), cài gói, tải client + Fabric
#   thu_client_may.sh chay <h> [--goi <zip|thư mục mods>] [--them <jar>]... [--url <URL .jar Modrinth|file danh sách>]...
#                             [--bot <chữ trong tên jar>]... [--ten Bot1] [--lai-server]
#                             mặc định gói đang phát hành, tải thẳng trong container. --them/--url/--bot chỉ đổi mod phía client.
#                             --goi <.mrpack> cài như Prism (container tải mod theo index, kiểm sha512). --ram <4G|5G|...> = -Xmx của client, --jvm '<cờ>' thêm cờ JVM.
#                             options.txt lấy từ .mrpack trong gói (gói hình bật sẵn); --options <options.txt|.mrpack> để thay,
#                             --cauhinh <thư mục config> chép đè lên config của gói, --giu chạy tiếp options/config của lần trước,
#                             --nhu-that nối example.com qua relay (thử phần "chỉ ở server mình"), --tu-kiem bật tự kiểm của duongham.
#       mã thoát: 0 vào được thế giới | 1 lỗi chuẩn bị | 2 sai cú pháp | 3 server không lên | 4 bị đá | 5 crash | 6 quá giờ
#   thu_client_may.sh anh <h> <tên>                 -> .ai-tmp/v14/anh-client/<tên>.png
#   thu_client_may.sh bam <h> <x> <y> | phim <h> <phím|go:chữ>... | log <h> | nho <h> | tat <h>   (tat: chỉ tắt client; tắt máy: maythu.sh tat <h>)
set -u
export MSYS_NO_PATHCONV=1
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; M="$ROOT/tools/maythu.sh"
huong(){ sed -n 2,15p "$0"; exit 2; }
[ $# -ge 2 ] || huong
v=$1; h=$2; shift 2
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
# chạy trong container, trả đúng mã thoát ở dòng "[ma N]"
tu(){
  bash "$M" chay "$h" "$1" "${2:-600}" | tee "$TMP/ra"
  local ma; ma=$(tail -n 1 "$TMP/ra" | sed -n 's/^\[ma \([0-9]*\)\]$/\1/p')
  [ -n "$ma" ] || { echo "may thu khong tra ma thoat"; return 1; }
  return "$ma"
}
day(){ local r; r=$(bash "$M" day "$h" "$1" "$2"); [[ "$r" == *'"ma":0'* ]] || { echo "day $1 hong: $r"; exit 1; }; }
# file lớn: cắt khúc 90 MB (giới hạn thân request của Worker) rồi ghép lại trong container
day_lon(){
  split -b 90M "$1" "$TMP/khuc." || exit 1
  local k; for k in "$TMP"/khuc.*; do day "$k" "/opt/client/vao/${k##*/}"; rm -f "$k"; done
  tu "cd /opt/client/vao && cat khuc.* > $2 && rm khuc.*" >/dev/null || { echo "ghep $2 hong"; exit 1; }
}
kich_ban(){
  day "$ROOT/tools/maythu/sv.sh" /opt/sv.sh
  day "$ROOT/tools/maythu/client.sh" /opt/client/client.sh
  day "$ROOT/tools/thu_client.py" /opt/client/thu_client.py
  tu "sed -i 's/\r\$//' /opt/sv.sh /opt/client/client.sh && chmod +x /opt/sv.sh && ln -sf /opt/sv.sh /usr/local/bin/sv.sh" >/dev/null || exit 1
}
CL="bash /opt/client/client.sh"
case "$v" in
dung)
  bash "$M" bat "$h" standard-4 | tee "$TMP/bat"; grep -q '"chay":true' "$TMP/bat" || exit 1
  kich_ban; tu "$CL dung" 1500;;
chay)
  GOI=; TEN=Bot1; LAI=0; THEM=(); OPT=; CH=; CO=(); RAM=; JVM=; : > "$TMP/url.txt"; : > "$TMP/bot.txt"
  while [ $# -gt 0 ]; do
    case $1 in
    --goi) GOI=${2:?}; shift 2;;
    --them) [ -f "${2:?}" ] || { echo "khong co $2"; exit 2; }; THEM+=("$2"); shift 2;;
    --url) if [ -f "${2:?}" ]; then tr -d '\r' < "$2" >> "$TMP/url.txt"; echo >> "$TMP/url.txt"; else echo "$2" >> "$TMP/url.txt"; fi; shift 2;;
    --bot) echo "${2:?}" >> "$TMP/bot.txt"; shift 2;;
    --ten) TEN=${2:?}; shift 2;;
    --jvm) [[ "${2:?}" =~ ^[A-Za-z0-9:+=\ ._/-]+$ ]] || { echo "co jvm sai"; exit 2; }; JVM=$2; shift 2;;
    --ram) [[ "${2:?}" =~ ^[0-9]+[GM]$ ]] || { echo "ram sai"; exit 2; }; RAM=$2; shift 2;;
    --lai-server) LAI=1; shift;;
    --options) [ -f "${2:?}" ] || { echo "khong co $2"; exit 2; }; OPT=$2; shift 2;;
    --cauhinh) [ -d "${2:?}" ] || { echo "khong co $2"; exit 2; }; CH=$2; shift 2;;
    --nhu-that|--tu-kiem|--giu) CO+=("${1#--}"); shift;;
    *) huong;;
    esac
  done
  [[ "$TEN" =~ ^[A-Za-z0-9_]{1,16}$ ]] || { echo "ten sai"; exit 2; }
  [ -z "$GOI" ] || [ -f "$GOI" ] || [ -d "$GOI" ] || { echo "khong co $GOI"; exit 2; }
  kich_ban
  tu "rm -rf /opt/client/vao; mkdir -p /opt/client/vao/them" >/dev/null || exit 1
  if [ -d "$GOI" ]; then
    (cd "$GOI" && tar -cf "$TMP/goi.tar" -- *.jar) || exit 1
    day_lon "$TMP/goi.tar" goi.tar
  elif [[ "$GOI" == *.mrpack ]]; then day "$GOI" /opt/client/vao/goi.mrpack
  elif [ -n "$GOI" ]; then day_lon "$GOI" goi.zip
  fi
  for f in "${THEM[@]}"; do n=${f##*/}; day "$f" "/opt/client/vao/them/${n//[^A-Za-z0-9._-]/_}"; done
  for f in url bot; do [ -s "$TMP/$f.txt" ] && day "$TMP/$f.txt" "/opt/client/vao/$f.txt"; done
  if [ -n "$OPT" ]; then case $OPT in *.mrpack) day "$OPT" /opt/client/vao/options.mrpack;; *) day "$OPT" /opt/client/vao/options.txt;; esac; fi
  if [ -n "$CH" ]; then (cd "$CH" && tar -cf "$TMP/cauhinh.tar" -- *) || exit 1; day "$TMP/cauhinh.tar" /opt/client/vao/cauhinh.tar; fi
  [ $LAI = 1 ] && CO+=(lai-server)
  [ -z "$JVM" ] || { tu "echo '$JVM' > /opt/client/vao/jvm" >/dev/null || exit 1; }
  [ -z "$RAM" ] || { tu "echo $RAM > /opt/client/vao/ram" >/dev/null || exit 1; }
  [ ${#CO[@]} = 0 ] || { tu "cd /opt/client/vao && touch ${CO[*]}" >/dev/null || exit 1; }
  tu "$CL chay $TEN" 1700;;
anh)
  [[ "${1:-}" =~ ^[A-Za-z0-9._-]+$ ]] || huong
  O="$ROOT/.ai-tmp/v14/anh-client"; mkdir -p "$O"
  tu "$CL anh" 60 >/dev/null || { cat "$TMP/ra"; exit 1; }
  bash "$M" lay "$h" /tmp/anh.png "$O/$1.png" && echo "$O/$1.png";;
bam|phim|log|tat|nho)
  a=; for x in "$@"; do a+=" $(printf '%q' "$x")"; done
  tu "$CL $v$a" 120;;
*) huong;;
esac
