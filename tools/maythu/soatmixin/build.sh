#!/bin/bash
# Dựng soatmixin.jar (JDK 25) cho máy thử: chép vào /mods (server) và /opt/client/vao/them (client), 45 giây sau khi mod khởi động
# nó ép nạp mọi lớp có mixin rồi ghi "[SoatMixin] ... HONG n" vào log. Phải là HONG 0 trước khi phát hành: mixin sai chỉ làm văng game
# khi lớp đó được dùng tới (24/12: immersive-overlays chỉ văng lúc có người thứ hai vào). Không đưa jar này lên server thật.
set -e
cd "$(dirname "$0")"; G=../../..
OUT=$(mktemp -d); trap 'rm -rf "$OUT"' EXIT
javac --release 25 -encoding UTF-8 -d "$(cygpath -m "$OUT")" -cp "$G/tunnel/clib/mixin.jar;$(ls $G/bridge/lib/{fabric-loader,slf4j-api}*.jar | tr '\n' ';')" Soat.java
cp fabric.mod.json "$OUT/"
jar --create --file "${1:-../../../.ai-tmp/soatmixin.jar}" -C "$(cygpath -m "$OUT")" .
