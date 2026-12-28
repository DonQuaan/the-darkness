package dqlib;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Map;
import java.util.Set;

/**
 * Doi bang roi do kieu cu (functions / conditions / function) sang kieu 26.4.1 (modifier / condition / type).
 * Chuyen nguyen nghia dieu_kien, doi, dang_sua cua tools/sua_loot.py.
 *
 * Khong giu trang thai, khong doc ghi gi: goi song song tu nhieu luong duoc.
 * Khong bao gio nem loi: gap du lieu la thi tra lai dung ban vao.
 * Noi goi muon dem so lan phai quay ve ban goc: needsFix(..) dung ma fix(..) == ban vao. Gom ca bang khong do noi
 * (needsFix tra true) va bang sua xong van con khoa cu o cho khong biet doi (nhu assert cua sua_loot.py).
 */
public final class LegacyLoot {
    /** Tham so rieng cua mod khong khai bao trong loai bang nao: doi sang kieu moi la server khong len. */
    private static final Set<String> BO_QUA = Set.of("farmingforblockheads:gameplay/shipping_bin");
    /** Bi bo qua cung khong sao: khoi no thi van roi. */
    private static final String VO_HAI = "minecraft:survives_explosion";

    private LegacyLoot() {}

    /** Bang nay co khoa cu lam sai ket qua khong. Khong tao doi tuong moi. */
    public static boolean needsFix(String id, JsonElement table) {
        if (!(table instanceof JsonObject o) || (id != null && BO_QUA.contains(id))) return false;
        try {
            return dangSua(o, true);
        } catch (RuntimeException | StackOverflowError e) {
            return true; // khong do noi: fix(..) tra ban goc, noi goi dem duoc
        }
    }

    /** Tra chinh ban vao neu khong co gi can sua, nguoc lai tra ban sao sau da sua. */
    public static JsonElement fix(String id, JsonElement table) {
        if (!(table instanceof JsonObject o) || (id != null && BO_QUA.contains(id))) return table;
        try {
            if (!dangSua(o, true)) return table;
            // "conditions" o cap bang la dieu kien nap cua Forge, khong phai cua loot: bo.
            JsonObject goc = new JsonObject();
            for (Map.Entry<String, JsonElement> e : o.entrySet())
                if (!e.getKey().equals("conditions")) goc.add(e.getKey(), e.getValue());
            JsonElement moi = doi(goc);
            return conKhoaCu(moi) ? table : moi; // sua nua voi thi khong tra ra
        } catch (RuntimeException | StackOverflowError e) {
            return table; // du lieu la: tra ban goc, noi goi nhan ra bang needsFix
        }
    }

    private static boolean dangSua(JsonElement el, boolean capBang) {
        if (el instanceof JsonArray a) {
            for (JsonElement x : a) if (dangSua(x, false)) return true;
            return false;
        }
        if (!(el instanceof JsonObject o)) return false;
        if (co(o.get("functions")) && !o.has("modifier")) return true;
        JsonElement c = capBang ? null : o.get("conditions");
        if (co(c) && !o.has("condition")) {
            if (c instanceof JsonArray a) {
                for (JsonElement x : a) if (!voHai(x)) return true;
            } else if (!voHai(c)) return true;
        }
        for (Map.Entry<String, JsonElement> e : o.entrySet())
            if ((laNhanh(e.getKey()) || laBangLong(o, e.getKey())) && dangSua(e.getValue(), false)) return true;
        return false;
    }

    /** Bang long thang trong entry: {"type": "minecraft:loot_table", "value": {"pools": [..]}}. */
    private static boolean laBangLong(JsonObject o, String k) {
        JsonElement loai = o.get("type");
        return k.equals("value") && o.get(k).isJsonObject() && laChuoi(loai)
                && (loai.getAsString().equals("minecraft:loot_table") || loai.getAsString().equals("loot_table"));
    }

    private static boolean conKhoaCu(JsonElement el) {
        if (el instanceof JsonArray a) {
            for (JsonElement x : a) if (conKhoaCu(x)) return true;
        } else if (el instanceof JsonObject o) {
            for (Map.Entry<String, JsonElement> e : o.entrySet()) {
                String k = e.getKey();
                if (k.equals("functions") || k.equals("conditions") || k.equals("function") || conKhoaCu(e.getValue())) return true;
            }
        }
        return false;
    }

    private static boolean voHai(JsonElement x) {
        JsonObject o = x.getAsJsonObject(); // khong phai doi tuong thi nem, noi goi giu nguyen ban vao
        JsonElement ten = o.get("condition");
        if (!co(ten)) ten = o.get("type");
        return laChuoi(ten) && ten.getAsString().equals(VO_HAI);
    }

    private static boolean laNhanh(String k) {
        return k.equals("pools") || k.equals("entries") || k.equals("children") || k.equals("modifier");
    }

    /** Gia tri "co that" theo cach xet cua Python. */
    private static boolean co(JsonElement v) {
        if (v == null || v.isJsonNull()) return false;
        if (v instanceof JsonArray a) return !a.isEmpty();
        if (v instanceof JsonObject o) return !o.isEmpty();
        JsonPrimitive p = v.getAsJsonPrimitive();
        if (p.isBoolean()) return p.getAsBoolean();
        if (p.isString()) return !p.getAsString().isEmpty();
        return p.getAsDouble() != 0;
    }

    private static boolean laChuoi(JsonElement v) {
        return v instanceof JsonPrimitive p && p.isString();
    }

    private static JsonElement dieuKien(JsonElement el) {
        if (el instanceof JsonArray a) {
            JsonArray ds = moiPhanTu(a);
            if (ds.size() == 1) return ds.get(0);
            JsonObject r = new JsonObject();
            r.addProperty("type", "minecraft:all_of");
            r.add("terms", ds);
            return r;
        }
        if (!(el instanceof JsonObject o)) return el.deepCopy();
        JsonObject r = new JsonObject();
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            String k = e.getKey();
            JsonElement v = e.getValue();
            if (k.equals("condition") && laChuoi(v)) r.add("type", v.deepCopy());
            else if (k.equals("block") && !o.has("blocks")) r.add("blocks", v.deepCopy());
            else if (k.equals("properties")) r.add("state", v.deepCopy());
            else if (k.equals("predicate") && o.has("entity")) {
                JsonObject p = new JsonObject();
                for (Map.Entry<String, JsonElement> t : v.getAsJsonObject().entrySet())
                    p.add(t.getKey().indexOf(':') >= 0 ? t.getKey() : "minecraft:" + t.getKey(), t.getValue().deepCopy());
                r.add(k, p);
            } else if (k.equals("terms") || k.equals("term")) r.add(k, v instanceof JsonArray a ? moiPhanTu(a) : dieuKien(v));
            else r.add(k, v.deepCopy());
        }
        return r;
    }

    private static JsonArray moiPhanTu(JsonArray a) {
        JsonArray r = new JsonArray(a.size());
        for (JsonElement x : a) r.add(dieuKien(x));
        return r;
    }

    /** Ban moi cua mot nut (bang, pool, entry, modifier). */
    private static JsonElement doi(JsonElement el) {
        if (el instanceof JsonArray a) {
            JsonArray r = new JsonArray(a.size());
            for (JsonElement x : a) r.add(doi(x));
            return r;
        }
        if (!(el instanceof JsonObject o)) return el.deepCopy();
        JsonObject r = new JsonObject();
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            String k = e.getKey();
            JsonElement v = e.getValue();
            if (k.equals("functions")) {
                if (co(v) && !o.has("modifier")) {
                    JsonElement ds = v;
                    if (!(v instanceof JsonArray)) {
                        JsonArray mot = new JsonArray(1);
                        mot.add(v);
                        ds = mot;
                    }
                    r.add("modifier", doi(ds));
                }
            } else if (k.equals("conditions")) {
                if (co(v) && !o.has("condition")) r.add("condition", dieuKien(v));
            } else if (k.equals("function") && laChuoi(v)) {
                String ten = v.getAsString();
                r.addProperty("type", ten.indexOf(':') >= 0 ? ten : "minecraft:" + ten);
            } else if (k.equals("condition")) r.add(k, dieuKien(v));
            else if (laNhanh(k) || laBangLong(o, k)) r.add(k, doi(v));
            else if (v instanceof JsonObject m && m.size() == 2 && m.has("min") && m.has("max")) {
                JsonObject u = new JsonObject(); // thieu type la server khong len
                u.addProperty("type", "minecraft:uniform");
                for (Map.Entry<String, JsonElement> t : m.entrySet()) u.add(t.getKey(), t.getValue().deepCopy());
                r.add(k, u);
            } else r.add(k, v.deepCopy());
        }
        JsonElement loai = r.get("type");
        if (laChuoi(loai) && loai.getAsString().equals("minecraft:copy_components") && r.has("components"))
            r.add("include", r.remove("components"));
        return r;
    }
}
