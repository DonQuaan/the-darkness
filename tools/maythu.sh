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
day) C -T "$(cygpath -m "${3:?}")" "$U/$h/tep?p=${4:?}"; echo;;
lay) C -o "$(cygpath -m "${4:?}")" "$U/$h/tep?p=${3:?}";;
cong) C -X POST -H 'x-bridge-token: local-test-token-000000' -d "${5:-{\}}" "$U/$h/cong/${3:?}${4:?}"; echo;;
*) sed -n 2,7p "$0"; exit 2;;
esac
