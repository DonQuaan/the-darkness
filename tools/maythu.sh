#!/bin/bash
# Máy thử trên Cloudflare (tools/maythu). Mỗi máy h1..h7 là một container riêng, tự tắt sau 20 phút không dùng.
#   maythu.sh bat <h1..h7> [standard-3] [số giờ tối đa]   |  tat <h>  |  xem <h>
#   maythu.sh chay <h> '<lệnh bash>' [giây]               chạy lệnh trong container, in kết quả
#   maythu.sh day <h> <file ở máy> </đường/dẫn/trong/container>   |  lay <h> </đường/dẫn> <file ở máy>
#   maythu.sh cong <h> <cổng> </đường/dẫn> '<json>'       gọi HTTP vào cổng trong container (mod quantri: 8081)
set -u
D="$(cd "$(dirname "$0")/.." && pwd)"; U=https://your-test-worker-${CUM:-3}.your-subdomain.workers.dev.invalid # chỉ còn cụm 3 (h1..h7); cần thêm máy thì đẩy lại wrangler.2.jsonc rồi đặt CUM=2
K="$D/.secrets/thu-key.txt"; H="$(mktemp)"; trap 'rm -f "$H"' EXIT
printf 'x-thu-key: %s\n' "$(tr -d '\r\n' < "$K")" > "$H"
C(){ curl -sS -m "${GIAY:-900}" -H @"$(cygpath -m "$H")" "$@"; }
v=${1:?}; h=${2:?}
case "$v" in
bat) C -X POST "$U/$h/bat?loai=${3:-standard-3}&gio=${4:-1}"; echo;;
tat) C -X POST "$U/$h/tat"; echo;;
xem) C "$U/$h/xem"; echo;;
chay) GIAY=$(( ${4:-600} + 30 )); printf '%s' "${3:?}" | C -X POST --data-binary @- "$U/$h/chay?giay=${4:-600}";;
day) # mạng nhà hay treo giữa chừng khi gửi tệp lớn: cắt khúc 2 MB, khúc nào quá 20 giây thì gửi lại, rồi ghép và đối chiếu sha256
  f=${3:?}; p=${4:?}; gui(){ for _ in 1 2 3 4 5 6 7 8; do GIAY=20 C -T "$(cygpath -m "$1")" "$U/$h/tep?p=$2" 2>/dev/null | grep -q '"ma":0' && return 0; done; echo "khong gui duoc $1" >&2; return 1; }
  if [ "$(stat -c %s "$f")" -lt 4000000 ]; then gui "$f" "$p" && echo "da gui $(basename "$p")"; exit; fi
  k="$(mktemp -d)"; trap 'rm -rf "$H" "$k"' EXIT; split -b 2M -a 3 "$f" "$k/k."; for x in "$k"/k.*; do gui "$x" "/tmp/.day.${x##*.}" || exit 1; done
  s=$(sha256sum < "$f" | cut -c1-64); "$0" chay "$h" "cat /tmp/.day.* > '$p' && rm -f /tmp/.day.* && sha256sum < '$p' | grep -q $s && echo 'da gui $(basename "$p"), khop sha256'" 120 | grep khop;;
lay) C -o "$(cygpath -m "${4:?}")" "$U/$h/tep?p=${3:?}";;
cong) C -X POST -H 'x-bridge-token: local-test-token-000000' -d "${5:-{\}}" "$U/$h/cong/${3:?}${4:?}"; echo;;
*) sed -n 2,7p "$0"; exit 2;;
esac
