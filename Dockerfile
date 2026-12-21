FROM itzg/minecraft-server:java25

# Thế giới của bạn chạy Paper 26.4.1 (build alpha 81), nên giữ đúng bản này.
# Không thể hạ phiên bản vì world đã lưu ở định dạng mới.
ENV EULA=TRUE TYPE=PAPER VERSION=26.4.1 PAPER_CHANNEL=ALPHA \
    USE_AIKAR_FLAGS=true \
    MAX_PLAYERS=10 VIEW_DISTANCE=8 SIMULATION_DISTANCE=6 \
    SYNC_CHUNK_WRITES=false ENABLE_RCON=true TZ=Asia/Ho_Chi_Minh \
    ENABLE_QUERY=false ENABLE_JMX=false \
    DIFFICULTY=easy MODE=survival ALLOW_FLIGHT=true \
    ENABLE_WHITELIST=true ENFORCE_WHITELIST=true ONLINE_MODE=false \
    MODRINTH_PROJECTS="chunky" \
    MOTD="Server ban be"

# Dữ liệu ban đầu (thế giới đang chơi). Chỉ chép vào /data ở lần chạy đầu.
COPY seed /seed
ADD https://github.com/playit-cloud/playit-agent/releases/latest/download/playit-linux-amd64 /opt/playit/playit
RUN chmod +x /opt/playit/playit
COPY entry.sh /opt/entry.sh
RUN chmod +x /opt/entry.sh
EXPOSE 8080 25565
ENTRYPOINT ["/opt/entry.sh"]
