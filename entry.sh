#!/bin/bash
# Khởi động: (0) nạp thế giới lần đầu, (1) cổng trạng thái cho Worker, (2) playit tunnel nếu có khóa, (3) Minecraft.
set -u

# Chờ Worker đổ bản lưu từ R2 vào /data (nếu có) rồi mới khởi động
if [ "${WAIT_RESTORE:-}" = "1" ]; then
  for _ in $(seq 1 600); do [ -f /tmp/restore-done ] && break; sleep 1; done
  [ -f /tmp/restore-done ] || { echo "khong nhan duoc ban luu, dung"; exit 1; }
  rm -f /tmp/restore-done
fi

# Lần chạy đầu: nạp thế giới có sẵn. Khi đã khôi phục từ R2, /data đã có world nên bỏ qua.
if [ ! -d /data/world ]; then
  mkdir -p /data && cp -a /seed/. /data/
fi

# Datapack của mình luôn lấy bản mới nhất trong image
mkdir -p /data/world/datapacks && rm -rf /data/world/datapacks/bonusloot && cp -a /datapacks/. /data/world/datapacks/

# Trạng thái + số người chơi (Prometheus) tại :8080/metrics
mc-monitor export-for-prometheus -servers localhost:25565 -port 8080 &

if [ -n "${PLAYIT_SECRET:-}" ]; then
  # Khóa nằm trong biến môi trường của container (Worker secret), không ghi ra log/đĩa
  /opt/playit/playit --secret "$PLAYIT_SECRET" --platform-docker &
fi

# Ghi vị trí máy chủ vào log (để biết server đang đặt ở đâu)
(curl -s -m 10 https://www.cloudflare.com/cdn-cgi/trace | grep -E "^(colo|loc)=" | tr "\n" " " | sed "s/^/[vi-tri] /"; echo) &

exec /start
