"""Nén /data/khuon thành /khuon/khuon.zip trên máy thử (xem khuon/HUONG-DAN.txt). Tệp bên trong đã nén sẵn nên zip chỉ gói lại."""
import os
import zipfile

VAO, RA = "/data/khuon", "/khuon/khuon.zip"
ds = sorted(f for f in os.listdir(VAO) if f.endswith(".nbt"))
os.makedirs(os.path.dirname(RA), exist_ok=True)
with zipfile.ZipFile(RA, "w", zipfile.ZIP_STORED) as z:
    for f in ds:
        with open(os.path.join(VAO, f), "rb") as t:
            z.writestr(zipfile.ZipInfo(f, (2026, 1, 1, 0, 0, 0)), t.read())
print(len(ds), "khuon,", os.path.getsize(RA) // 1_000_000, "MB")
