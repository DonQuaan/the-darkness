"""Thử datapacks/trancao: chỉ đổi chiều cao, mọi thứ khác y như game gốc, và không bao giờ thấp hơn trần đã phát hành.
  python -I -X utf8 tools/thu_tran_cao.py [server-26.4.1.jar]      mã 0 là đạt. Lên bản game mới thì chạy lại: dimension_type gốc có thể đã đổi."""
import json, pathlib, sys, zipfile

GOC = pathlib.Path(__file__).resolve().parent.parent
DINH_THAP_NHAT = 1023  # đã lên server thật bằng số này thì chỉ được tăng: hạ là mất khối
P = "data/minecraft/dimension_type/overworld.json"
game = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else next((GOC / "mod" / "lib").glob("server-*.jar"))
z = zipfile.ZipFile(game)
goc, moi = json.loads(z.read(P)), json.loads((GOC / "datapacks" / "trancao" / P).read_text("utf-8"))
goi = json.loads((GOC / "datapacks" / "trancao" / "pack.mcmeta").read_text("utf-8"))["pack"]
ban = json.loads(z.read("version.json"))["pack_version"]
cao = moi["height"]
ca = {
    "ngoài height và logical_height, mọi khoá y như game gốc": {k: v for k, v in goc.items() if "height" not in k} == {k: v for k, v in moi.items() if "height" not in k},
    "đáy giữ nguyên": moi["min_y"] == goc["min_y"],
    f"đỉnh y {moi['min_y'] + cao - 1} không thấp hơn {DINH_THAP_NHAT}": moi["min_y"] + cao - 1 >= DINH_THAP_NHAT,
    "bội số 16 và trong giới hạn của game (đáy + chiều cao không quá 2032)": cao % 16 == 0 and moi["min_y"] + cao <= 2032,
    "logical_height bằng height": moi["logical_height"] == cao,
    "datapack khai đúng bản dữ liệu của game": goi["min_format"][0] <= ban["data_major"] <= goi["max_format"][0],
    "datapack chỉ có một tệp dữ liệu": [p.name for p in (GOC / "datapacks" / "trancao" / "data").rglob("*") if p.is_file()] == ["overworld.json"],
}
for ten, ok in ca.items():
    print("đạt " if ok else "HỎNG", ten)
sys.exit(0 if all(ca.values()) else 1)
