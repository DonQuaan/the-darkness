#!/bin/bash
# Khởi động: (0) nạp thế giới lần đầu, (1) cổng trạng thái cho Worker, (2) playit tunnel nếu có khóa, (3) Minecraft.
set -u

# Lần chạy đầu: nạp thế giới có sẵn. Khi khôi phục snapshot, /data đã có world nên bỏ qua.
if [ ! -d /data/world ]; then
  mkdir -p /data && cp -a /seed/. /data/
fi

# Trạng thái + số người chơi (Prometheus) tại :8080/metrics
mc-monitor export-for-prometheus -servers localhost:25565 -port 8080 &

if [ -n "${PLAYIT_SECRET:-}" ]; then
  # Khóa nằm trong biến môi trường của container (Worker secret), không ghi ra log/đĩa
  /opt/playit/playit --secret "$PLAYIT_SECRET" --platform-docker &
fi

exec /start
