#!/bin/bash
# Khởi động: (0) nạp thế giới lần đầu, (1) cổng trạng thái cho Worker, (2) Minecraft. Người chơi vào qua Worker (/play), không cần đường hầm riêng.
set -u

# Chờ Worker đổ bản lưu từ R2 vào /data (nếu có) rồi mới khởi động. Khôi phục hỏng thì Worker tự tắt máy này, nên chờ lâu không hại gì
if [ "${WAIT_RESTORE:-}" = "1" ]; then
  for _ in $(seq 1 3000); do [ -f /tmp/restore-done ] && break; sleep 1; done
  [ -f /tmp/restore-done ] || { echo "khong nhan duoc ban luu, dung"; exit 1; }
  rm -f /tmp/restore-done
fi

# Lần chạy đầu: nạp thế giới có sẵn. Khi đã khôi phục từ R2, /data đã có world nên bỏ qua.
if [ ! -d /data/world ]; then
  mkdir -p /data && cp -a /seed/. /data/
fi

# Datapack của mình luôn lấy bản mới nhất trong image
mkdir -p /data/world/datapacks && for d in /datapacks/*/; do rm -rf "/data/world/datapacks/$(basename "$d")"; done && cp -a /datapacks/. /data/world/datapacks/

# Dữ liệu của mod quản trị nằm cùng thế giới để được lưu theo
mkdir -p /data/world/quantri

# Cấu hình mod của mình (cân bằng, an toàn cho farm) luôn đè lên bản mod tự sinh
[ -d /cauhinh ] && mkdir -p /data/config && cp -a /cauhinh/. /data/config/

# Minecraft và Fabric có sẵn trong image
cp -an /opt/san/. /data/

# Tệp vừa khôi phục thuộc root; game chạy bằng tài khoản minecraft nên phải trao quyền
chown -R minecraft:minecraft /data

# Trạng thái + số người chơi (Prometheus) tại :8080/metrics
mc-monitor export-for-prometheus -servers localhost:25565 -port 8080 &

# Ghi vị trí máy chủ vào log (để biết server đang đặt ở đâu)
(curl -s -m 10 https://www.cloudflare.com/cdn-cgi/trace | grep -E "^(colo|loc)=" | tr "\n" " " | sed "s/^/[vi-tri] /"; echo) &

# Cloudflare báo trước khi dời máy (SIGTERM, còn khoảng 15 phút): không tắt ngay, đánh dấu để Worker lưu rồi bật ở máy mới
trap 'touch /tmp/draining; echo "[he-thong] may chu sap duoc doi, cho luu"' TERM

# Game sập: đĩa vẫn còn nên bật lại tại chỗ, không mất gì. Sập 3 lần liền thì thoát để Worker dựng máy mới từ bản lưu.
FAILS=0
while :; do
  T=$(date +%s)
  setsid /start & PID=$!
  while kill -0 "$PID" 2>/dev/null; do wait "$PID"; CODE=$?; done
  [ $(( $(date +%s) - T )) -gt 600 ] && FAILS=0
  FAILS=$((FAILS + 1))
  echo "[he-thong] game dung (ma $CODE), lan $FAILS"
  [ "$FAILS" -ge 3 ] && exit 1
  sleep 3
done
