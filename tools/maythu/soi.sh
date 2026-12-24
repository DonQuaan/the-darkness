#!/bin/bash
# Chạy TRONG máy thử: soi luồng game đang tốn thời gian vào đâu.
#   soi.sh cpu <giây>     lấy mẫu bằng async-profiler, gộp theo mod và theo hàm
#   soi.sh thucthe        đếm entity theo loại
set -u
AP=/opt/async-profiler
case "${1:-}" in
cpu)
  if [ ! -x $AP/bin/asprof ]; then
    mkdir -p $AP
    u=$(curl -fsSL https://api.github.com/repos/async-profiler/async-profiler/releases/latest | jq -r '.assets[] | select(.name|test("linux-x64\\.tar\\.gz$")) | .browser_download_url' | head -1)
    curl -fsSL "$u" | tar -xz -C $AP --strip-components=1 || exit 1
  fi
  p=$(pgrep -x java | head -1)
  $AP/bin/asprof -d "${2:-30}" -e ctimer -i 2ms -t -o collapsed -f /tmp/soi.txt "$p" >/dev/null || exit 1
  python3 /usr/local/bin/soi.py /tmp/soi.txt;;
thucthe) sv.sh r "script run counts={};for(entity_selector('@e'),t=_~'type';counts:t+=1);sort_key(pairs(counts),-_:1)" | tr -d '\n' | cut -c1-3000; echo;;
*) sed -n 2,5p "$0"; exit 2;;
esac
