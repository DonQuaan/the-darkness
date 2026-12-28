import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dqlib.LegacyLoot;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Doi chieu dqlib.LegacyLoot voi ket qua cua tools/sua_loot.py. Khong dong goi vao jar mod.
 *   DoiChieuLoot <thu_muc_mods> <thu_muc_sualoot_mau> <thu_muc_tam>
 *   DoiChieuLoot --tu-kiem
 */
public class DoiChieuLoot {
    record Bang(String jar, String ten, String id, JsonElement json) {}

    public static void main(String[] args) throws IOException {
        if (args.length == 1 && args[0].equals("--tu-kiem")) System.exit(tuKiem());
        if (args.length != 3) {
            System.err.println("Cach dung: DoiChieuLoot <mods> <sualoot_mau> <thu_muc_tam> | --tu-kiem");
            System.exit(2);
        }
        System.exit(doiChieu(Path.of(args[0]), Path.of(args[1]).toAbsolutePath(), Path.of(args[2])));
    }

    static JsonElement doc(byte[] b) {
        String s = new String(b, StandardCharsets.UTF_8);
        if (s.startsWith("\uFEFF")) s = s.substring(1);
        return JsonParser.parseString(s);
    }

    /** Cung thu tu va cung cach loc voi ham quet cua sua_loot.py, ke ca jar long trong jar. */
    static void quet(File jar, String goc, Path tam, BiConsumer<String, JsonElement> nhan) throws IOException {
        try (ZipFile z = new ZipFile(jar)) {
            for (ZipEntry e : Collections.list(z.entries())) {
                String n = e.getName();
                if (n.endsWith(".jar")) {
                    Path p = Files.createTempFile(tam, "long", ".jar");
                    try {
                        try (InputStream in = z.getInputStream(e)) {
                            Files.copy(in, p, StandardCopyOption.REPLACE_EXISTING);
                        }
                        quet(p.toFile(), goc, tam, nhan);
                    } finally {
                        Files.delete(p);
                    }
                } else if (n.startsWith("data/") && n.contains("/loot_table/") && n.endsWith(".json")) {
                    try (InputStream in = z.getInputStream(e)) {
                        nhan.accept(n, doc(in.readAllBytes()));
                    } catch (RuntimeException x) {
                        throw new IOException("JSON hong: " + goc + " " + n, x);
                    }
                }
            }
        }
    }

    static String maBang(String ten) {
        String[] p = ten.split("/", 3); // data / ns / phan con lai
        String duong = p[2].startsWith("loot_table/") ? p[2].substring("loot_table/".length()) : p[2];
        return p[1] + ":" + duong.substring(0, duong.length() - ".json".length());
    }

    static boolean an(Path goc, Path p) {
        for (Path x : goc.relativize(p)) if (x.toString().startsWith(".")) return true;
        return false;
    }

    /** Tap "de" cua sua_loot.py: tep trong data/ cua cac datapack dung canh ban mau. */
    static Set<String> cacGoiKhac(Path dp) throws IOException {
        Set<String> de = new HashSet<>();
        List<Path> goi;
        try (Stream<Path> s = Files.list(dp)) {
            goi = s.filter(Files::isDirectory).toList();
        }
        for (Path g : goi) {
            Path data = g.resolve("data");
            if (!Files.isDirectory(data) || g.getFileName().toString().startsWith(".")) continue;
            try (Stream<Path> s = Files.walk(data)) {
                s.filter(p -> p.toString().endsWith(".json") && !an(data, p) && !dp.relativize(p).toString().contains("sualoot"))
                        .forEach(p -> de.add(dp.relativize(p).toString().replace('\\', '/').split("/data/", 2)[1]));
            }
        }
        return de;
    }

    static int doiChieu(Path mods, Path mau, Path tam) throws IOException {
        Files.createDirectories(tam);
        Set<String> de = cacGoiKhac(mau.getParent());

        Map<String, JsonElement> goiMau = new TreeMap<>();
        List<String> khac = new ArrayList<>();
        int tepMau = 0;
        List<Path> tep;
        try (Stream<Path> s = Files.walk(mau)) {
            tep = s.filter(Files::isRegularFile).toList();
        }
        for (Path p : tep) {
            tepMau++;
            String n = mau.relativize(p).toString().replace('\\', '/');
            if (n.startsWith("data/") && n.contains("/loot_table/") && n.endsWith(".json")) goiMau.put(n, doc(Files.readAllBytes(p)));
            else khac.add(n);
        }

        File[] jars = mods.toFile().listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".jar") && !n.startsWith("."));
        if (jars == null || jars.length == 0) throw new IOException("Khong thay jar trong " + mods);
        Arrays.sort(jars, Comparator.comparing(File::getName));
        List<Bang> tatCa = new ArrayList<>();
        for (File j : jars) quet(j, j.getName(), tam, (n, d) -> tatCa.add(new Bang(j.getName(), n, maBang(n), d)));

        Map<String, JsonElement> ra = new TreeMap<>();
        Set<String> boQuaDoGoiKhac = new TreeSet<>();
        Map<String, List<Bang>> theoTen = new HashMap<>();
        for (Bang b : tatCa) {
            theoTen.computeIfAbsent(b.ten, k -> new ArrayList<>()).add(b);
            JsonElement moi = LegacyLoot.fix(b.id, b.json);
            boolean can = LegacyLoot.needsFix(b.id, b.json);
            if (can && moi == b.json) System.out.println("QUAY-VE-BAN-GOC " + b.id + " (" + b.jar + ")");
            if (moi == b.json) continue;
            if (de.contains(b.ten.substring(5))) boQuaDoGoiKhac.add(b.ten);
            else ra.put(b.ten, moi);
        }

        List<String> lech = new ArrayList<>(), chiJava = new ArrayList<>(), chiMau = new ArrayList<>();
        int khop = 0;
        for (var e : ra.entrySet()) {
            JsonElement m = goiMau.get(e.getKey());
            if (m == null) chiJava.add(e.getKey());
            else if (chuan(m).equals(chuan(e.getValue()))) khop++;
            else lech.add(e.getKey());
        }
        for (String n : goiMau.keySet()) if (!ra.containsKey(n)) chiMau.add(n);

        System.out.println("mods: " + jars.length + " jar · datapack mau: " + tepMau + " tep (" + goiMau.size() + " bang roi, "
                + khac.size() + " tep khac " + khac + ")");
        System.out.println("Java sua: " + ra.size());
        System.out.println("Mau co: " + goiMau.size());
        System.out.println("Khop: " + khop);
        in("Lech", lech);
        in("Chi-Java", chiJava);
        in("Chi-mau", chiMau);

        // Nhung cho ket qua Python khong chi phu thuoc (ma bang, JSON)
        List<String> phuThuoc = new ArrayList<>();
        int trungKhac = 0;
        for (var e : theoTen.entrySet()) {
            List<Bang> ds = e.getValue();
            if (ds.stream().map(Bang::json).distinct().count() < 2) continue;
            trungKhac++;
            if (ra.containsKey(e.getKey())
                    && ds.stream().map(b -> LegacyLoot.fix(b.id, b.json)).distinct().count() > 1)
                phuThuoc.add(e.getKey() + " " + ds.stream().map(Bang::jar).toList());
        }
        Collections.sort(phuThuoc);
        System.out.println("Trung duong dan, noi dung khac nhau: " + trungKhac);
        in("Phu-thuoc-thu-tu-jar", phuThuoc);
        in("Can-sua-nhung-bo-vi-datapack-khac", new ArrayList<>(boQuaDoGoiKhac));

        doThoiGian(tatCa);
        // mau rong la chua so gi; tep khac ngoai pack.mcmeta la mau khong phai thu sua_loot.py sinh
        boolean dat = !goiMau.isEmpty() && khac.stream().allMatch("pack.mcmeta"::equals)
                && khop == goiMau.size() && chiJava.isEmpty() && chiMau.isEmpty();
        System.out.println(dat ? "KET QUA: DAT" : "KET QUA: HONG");
        return dat ? 0 : 1;
    }

    /** Dang chuan de so chat: khoa da sap xep, so nguyen va so thuc khac nhau (1 khong bang 1.0). */
    static String chuan(JsonElement v) {
        if (v instanceof JsonObject o) {
            StringJoiner s = new StringJoiner(",", "{", "}");
            new TreeMap<>(o.asMap()).forEach((k, x) -> s.add(new JsonPrimitive(k) + ":" + chuan(x)));
            return s.toString();
        }
        if (v instanceof JsonArray a) {
            StringJoiner s = new StringJoiner(",", "[", "]");
            for (JsonElement x : a) s.add(chuan(x));
            return s.toString();
        }
        if (v instanceof JsonPrimitive p && p.isNumber()) {
            String t = p.getAsString();
            return t.matches("-?[0-9]+") ? t : "f" + Double.parseDouble(t);
        }
        return v.toString();
    }

    static void in(String ten, List<String> ds) {
        System.out.println(ten + ": " + ds.size());
        ds.stream().limit(20).forEach(x -> System.out.println("    " + x));
    }

    /** Uoc luong chi phi luc khoi dong: predicate + fix tren moi bang, mot luong, khong tinh doc va phan tich JSON. */
    static void doThoiGian(List<Bang> tatCa) {
        List<Bang> that = tatCa.stream().filter(b -> b.ten.split("/", 4)[2].equals("loot_table")).toList();
        System.out.println("Bang roi trong cac jar (data/<ns>/loot_table): " + that.size() + " ban, "
                + that.stream().map(Bang::id).distinct().count() + " ma rieng; tep khac co /loot_table/ trong duong dan: "
                + (tatCa.size() - that.size()));
        for (int lan = 1; lan <= 5; lan++) {
            int can = 0, sua = 0;
            long t = System.nanoTime();
            for (Bang b : that) {
                if (LegacyLoot.needsFix(b.id, b.json)) can++;
                if (LegacyLoot.fix(b.id, b.json) != b.json) sua++;
            }
            System.out.printf(Locale.ROOT, "Do lan %d: %.1f ms (can sua %d, da sua %d)%n", lan, (System.nanoTime() - t) / 1e6, can, sua);
        }
    }

    // ---- tu kiem ----

    static int dat, hong;

    static void kiem(String ten, boolean ok) {
        if (ok) dat++;
        else {
            hong++;
            System.out.println("HONG " + ten);
        }
    }

    static JsonElement j(String s) {
        return JsonParser.parseString(s.replace('\'', '"'));
    }

    static void nguyen(String ten, String s) {
        JsonElement v = j(s);
        JsonElement r = LegacyLoot.fix("thu:a", v);
        kiem(ten, r == v && r.equals(j(s)));
    }

    static void thanh(String ten, String vao, String mongDoi) {
        JsonElement v = j(vao);
        JsonElement r = LegacyLoot.fix("thu:a", v);
        kiem(ten, LegacyLoot.needsFix("thu:a", v) && r != v && r.equals(j(mongDoi)) && v.equals(j(vao)));
    }

    static int tuKiem() {
        nguyen("doi-tuong-rong", "{}");
        nguyen("goc-la-mang", "[{'functions':[{'function':'x'}]}]");
        nguyen("goc-la-so", "7");
        nguyen("goc-la-chuoi", "'x'");
        nguyen("goc-null", "null");
        kiem("tham-so-null", LegacyLoot.fix("thu:a", null) == null && !LegacyLoot.needsFix("thu:a", null));
        kiem("json-null", LegacyLoot.fix(null, JsonNull.INSTANCE) == JsonNull.INSTANCE);
        nguyen("kieu-moi", "{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':'a',"
                + "'modifier':[{'type':'minecraft:set_count','count':2}]}],'condition':{'type':'minecraft:survives_explosion'}}]}");
        nguyen("chi-survives-explosion", "{'pools':[{'conditions':[{'condition':'minecraft:survives_explosion'}]}]}");
        nguyen("chi-conditions-cap-bang", "{'conditions':[{'type':'forge:mod_loaded'}],'pools':[]}");
        nguyen("truong-null", "{'pools':null,'functions':null,'conditions':null}");
        nguyen("danh-sach-rong", "{'pools':[{'functions':[],'conditions':[]}]}");
        nguyen("dieu-kien-khong-phai-doi-tuong", "{'pools':[{'conditions':[5]}]}");
        nguyen("predicate-la", "{'pools':[{'conditions':[{'condition':'c','entity':'this','predicate':3}]}]}");
        JsonElement hongSau = j("{'pools':[{'conditions':[{'condition':'c','entity':'this','predicate':3}]}]}");
        kiem("quay-ve-ban-goc-nhan-ra-duoc", LegacyLoot.needsFix("thu:a", hongSau) && LegacyLoot.fix("thu:a", hongSau) == hongSau);

        thanh("dieu-kien-la", "{'conditions':[1],'pools':[{'conditions':[{'condition':'mod:chua_biet','x':null}]}]}",
                "{'pools':[{'condition':{'type':'mod:chua_biet','x':null}}]}");
        thanh("nhieu-dieu-kien", "{'pools':[{'conditions':[{'condition':'a:b'},{'condition':'a:c','term':{'condition':'a:d',"
                        + "'block':'s','properties':{'p':'1'}}}]}]}",
                "{'pools':[{'condition':{'type':'minecraft:all_of','terms':[{'type':'a:b'},{'type':'a:c','term':{'type':'a:d',"
                        + "'blocks':'s','state':{'p':'1'}}}]}}]}");
        thanh("uniform-va-copy-components", "{'pools':[{'rolls':{'min':1,'max':2},'functions':[{'function':'copy_components',"
                        + "'components':['a']}],'x':null}]}",
                "{'pools':[{'rolls':{'type':'minecraft:uniform','min':1,'max':2},'modifier':[{'type':'minecraft:copy_components',"
                        + "'include':['a']}],'x':null}]}");
        thanh("predicate-thuc-the", "{'pools':[{'conditions':[{'condition':'c','entity':'this','predicate':{'flags':1,'a:b':2}}]}]}",
                "{'pools':[{'condition':{'type':'c','entity':'this','predicate':{'minecraft:flags':1,'a:b':2}}}]}");

        JsonElement sau = long_(60, "{'type':'i','functions':{'function':'f'}}", "children");
        JsonElement mong = long_(60, "{'type':'i','modifier':[{'type':'minecraft:f'}]}", "children");
        kiem("long-sau-60", LegacyLoot.fix("thu:a", sau).equals(mong));
        JsonElement vucSau = long_(200_000, "{'functions':[{'function':'f'}]}", "entries");
        kiem("long-200000-khong-nem", LegacyLoot.fix("thu:a", vucSau) == vucSau);

        JsonElement ship = j("{'pools':[{'functions':[{'function':'f'}]}]}");
        String ma = "farmingforblockheads:gameplay/shipping_bin";
        kiem("shipping-bin-bo-qua", !LegacyLoot.needsFix(ma, ship) && LegacyLoot.fix(ma, ship) == ship);
        kiem("ma-khac-thi-sua", LegacyLoot.fix("thu:a", ship) != ship);
        kiem("sua-hai-lan", LegacyLoot.fix("thu:a", LegacyLoot.fix("thu:a", ship)).equals(LegacyLoot.fix("thu:a", ship))
                && !LegacyLoot.needsFix("thu:a", LegacyLoot.fix("thu:a", ship)));

        String bang = "{'pools':[{'entries':[{'type':'minecraft:loot_table','value':{'pools':[{'functions':[{'function':'f'}]}]}}]}]}";
        String bangMoi = "{'pools':[{'entries':[{'type':'minecraft:loot_table','value':{'pools':[{'modifier':[{'type':'minecraft:f'}]}]}}]}]}";
        thanh("bang-long-trong-entry", bang, bangMoi);
        JsonElement sot = j("{'pools':[{'functions':[{'function':'h'}],'cho_la':{'functions':[{'function':'f'}]}}]}");
        kiem("con-khoa-cu-thi-giu-ban-goc", LegacyLoot.needsFix("thu:a", sot) && LegacyLoot.fix("thu:a", sot) == sot);
        JsonElement loiDo = j("{'pools':[{'conditions':['abc']},{'functions':[{'function':'f'}]}]}");
        kiem("loi-luc-do-van-dem-duoc", LegacyLoot.needsFix("thu:a", loiDo) && LegacyLoot.fix("thu:a", loiDo) == loiDo);
        kiem("so-chat-nguyen-thuc", !chuan(j("{'a':1}")).equals(chuan(j("{'a':1.0}"))));
        kiem("so-chat-khong-ke-thu-tu-khoa", chuan(j("{'a':1,'b':[0.5]}")).equals(chuan(j("{'b':[0.50],'a':1}"))));

        System.out.println("TU KIEM: DAT " + dat + " · HONG " + hong + " · TONG " + (dat + hong));
        return hong == 0 ? 0 : 1;
    }

    static JsonElement long_(int tang, String la, String khoa) {
        JsonElement x = j(la);
        for (int i = 0; i < tang; i++) {
            JsonArray a = new JsonArray();
            a.add(x);
            JsonObject o = new JsonObject();
            o.add(khoa, a);
            x = o;
        }
        return x;
    }
}
