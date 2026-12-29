"""Trước khi lên bản: có datapacks/trancao trong image thì jar trong mod/dist phải có chốt chống hạ trần (dqchung/TranCao), và số bản trong jar phải khớp package.json.
  python -I -X utf8 tools/kiem_jar_tran_cao.py [thư mục jar]     mã 0 khi đạt, 2 khi jar cũ."""
import json, pathlib, sys, zipfile

GOC = pathlib.Path(__file__).resolve().parent.parent
if not (GOC / "datapacks/trancao").is_dir():
    sys.exit(0)
ban = json.loads((GOC / "package.json").read_text(encoding="utf8"))["version"]
jar = sorted((pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else GOC / "mod/dist").glob("the-darkness-*.jar"))
if len(jar) != 1:
    sys.exit(print(f"mod/dist phải có đúng một jar the-darkness, đang có {len(jar)}") or 2)
with zipfile.ZipFile(jar[0]) as z:
    co, b = "dqchung/TranCao.class" in z.namelist(), json.loads(z.read("fabric.mod.json").decode("utf8"))["version"]
loi = ([] if co else ["jar chưa có dqchung/TranCao mà image có datapack trancao"]) + ([] if b == ban else [f"jar là bản {b}, package.json là {ban}"])
print("; ".join(loi) + ": chạy lại bash mod/build.sh" if loi else f"jar {b} có chốt chống hạ trần")
sys.exit(2 if loi else 0)
