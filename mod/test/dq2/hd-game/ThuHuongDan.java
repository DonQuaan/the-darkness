package dq2vai;

import chung.Kiem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.loi.Json2;
import dqchung.Man;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Trang hướng dẫn dựng từ dữ liệu thật: đủ trường, không trang nào quá dài, thiếu dữ liệu thì bỏ mục; và luật bảy việc bước đầu. */
public class ThuHuongDan {
	static int dai, nhieuKhoi;

	static JsonObject doc(Man m) {
		String json = m.json();
		dai = Math.max(dai, json.getBytes(StandardCharsets.UTF_8).length);
		JsonObject o = JsonParser.parseString(json).getAsJsonObject();
		nhieuKhoi = Math.max(nhieuKhoi, o.getAsJsonArray("khoi").size());
		return o;
	}

	/** Toàn bộ chữ của các khối, mỗi khối một dòng. */
	static String chu(JsonObject man) {
		StringBuilder b = new StringBuilder();
		for (JsonElement k : man.getAsJsonArray("khoi")) b.append(k.getAsJsonObject().get("chu").getAsString()).append('\n');
		return b.toString();
	}

	static JsonObject trang(String vai, String muc) {
		Man m = new Man("so2.hd." + vai, "thu");
		HuongDan.trang(m, vai, muc);
		return doc(m);
	}

	static List<String> thieu(String chu, List<String> can) {
		return can.stream().filter(s -> !chu.contains(s)).toList();
	}

	static void moiVai() {
		Kiem.dung("co it nhat mot vai", !Kho2.tatCa("vai").isEmpty(), Kho2.tatCa("vai").size());
		Kho2.tatCa("vai").forEach((vai, v) -> {
			Map<String, String> muc = HuongDan.cacMuc(vai);
			StringBuilder tat = new StringBuilder();
			boolean chuTot = true, nutTot = true;
			for (String ma : muc.keySet()) {
				JsonObject man = trang(vai, ma);
				String c = chu(man);
				tat.append(c);
				chuTot &= !man.getAsJsonArray("khoi").isEmpty() && !c.contains("null") && !c.contains("\n\n") && !c.startsWith("\n");
				// So2 còn thêm nút quay về
				nutTot &= man.getAsJsonArray("nut").size() + 1 <= 32;
			}
			Kiem.dung(vai + ": chu khong rong, khong null", chuTot, muc.keySet());
			Kiem.dung(vai + ": khong co hai dau cham lien nhau", !tat.toString().replace("...", "").contains(".."), "");
			Kiem.dung(vai + ": so nut trong gioi han", nutTot, muc.size());

			List<String> can = new ArrayList<>(List.of(Json2.chu(v, "ten", "?"), Json2.chu(v, "y", "?"), Json2.chu(v, "nhom", "?")));
			for (String khoa : List.of("noi_tai", "tuyet_ky")) {
				JsonObject o = v.getAsJsonObject(khoa);
				can.add(Json2.chu(o, "ten", "?"));
				can.add(Json2.chu(o, "mo_ta", "?"));
			}
			for (JsonObject c : Json2.ds(v, "chieu")) {
				can.add(Json2.chu(c, "ten", "?"));
				can.add(Json2.chu(c, "mo_ta", "?"));
				can.add("Hồi " + ChieuVai.giay(Json2.nguyen(c, "hoi", 0)) + " giây");
			}
			for (JsonObject l : Json2.ds(v, "loi_dung")) can.addAll(List.of(Json2.chu(l, "ten", "?"), Json2.chu(l, "do", "?"), Json2.chu(l, "khi", "?")));
			can.addAll(Json2.dsChu(v, "meo"));
			Kiem.dung(vai + ": du chieu, phim, noi tai, loi dung, meo", thieu(tat.toString(), can).isEmpty(), thieu(tat.toString(), can));
			Kiem.dung(vai + ": co ba loi dung", Json2.ds(v, "loi_dung").size() >= 3, Json2.ds(v, "loi_dung").size());
			// phần bù khi đi một mình đứng ngay sau câu nội tại; vai không khai thì tới thẳng chiêu
			String dau = chu(trang(vai, "gioi")), noiTai = Json2.chu(v.getAsJsonObject("noi_tai"), "mo_ta", "?"), motMinh = TrangVai.dongMotMinh(v);
			Kiem.dung(vai + ": phan bu di mot minh dung cho", dau.contains(noiTai + "\n" + (motMinh.isEmpty() ? "Chiêu " : motMinh + "\n")), motMinh);

			String cay = chu(trang(vai, "cay:0")) + chu(trang(vai, "cay:1"));
			List<String> canCay = new ArrayList<>();
			Kho2.tatCa("bac").values().forEach(b -> {
				canCay.add(Json2.chu(b, "ten", "?"));
				if (b.get("gia") instanceof JsonObject g) for (String nl : g.keySet()) {
					canCay.add(NguyenLieu.ten(nl) + " " + g.get(nl).getAsInt());
					canCay.add(NguyenLieu.ten(nl) + ": " + Json2.chu(Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc").getAsJsonObject(nl), "nguon", "?"));
				}
			});
			Kho2.tatCa("vukhi").forEach((ma, o) -> {
				if (ma.startsWith("cay_" + vai + "_") && HuongDan.sanSang(o)) canCay.add(Json2.chu(o, "ten", "?"));
			});
			Kiem.dung(vai + ": cay du 12 bac, gia, cho kiem, ten mon", Kho2.tatCa("bac").size() == 12 && thieu(cay, canCay).isEmpty(), thieu(cay, canCay));

			StringBuilder rieng = new StringBuilder();
			muc.keySet().stream().filter(m -> m.startsWith("doc:")).forEach(m -> rieng.append(chu(trang(vai, m))));
			List<String> canDoc = new ArrayList<>();
			for (JsonObject o : Kho2.tatCa("vukhi").values()) {
				if (!Json2.chu(o, "loai", "").equals("doc") || !Json2.chu(o, "vai", "").equals(vai) || !HuongDan.sanSang(o)) continue;
				if (!(o.get("nguon") instanceof JsonObject n) || !n.has("boss")) continue;
				JsonObject boss = Kho2.mot("boss", n.get("boss").getAsString());
				if (HuongDan.sanSang(boss)) canDoc.addAll(List.of(Json2.chu(o, "ten", "?"), "Rơi từ " + Json2.chu(boss, "ten", "?")));
			}
			Kiem.dung(vai + ": doc ban va boss roi ra", thieu(rieng.toString(), canDoc).isEmpty(), canDoc.size() / 2 + " mon, thieu " + thieu(rieng.toString(), canDoc));
			Kiem.dung(vai + ": trang doc ban chi cach toi mien va goi boss", muc.keySet().stream().filter(m -> m.startsWith("doc:"))
				.allMatch(m -> thieu(chu(trang(vai, m)), List.of("/mien", "trang Miền Thắp Đêm", "bốn bệ lửa")).isEmpty()), muc.keySet());
		});
		Kiem.dung("vai la khong nem loi", chu(trang("khong_co", "gioi")).contains("Chưa có"), "");
		Kiem.dung("muc la thi ve muc dau", chu(trang("hiep_si", "doc:99")).equals(chu(trang("hiep_si", "gioi"))), "");
	}

	static void buocDau() {
		int tat = 0x7F;
		Kiem.dung("bay viec", BuocDau.VIEC.size() == 7, BuocDau.VIEC.size());
		// người không phải op chỉ gõ được lệnh đăng ký ở LenhChoi, /boss không nằm trong đó
		Kiem.dung("khong bao nguoi choi go /boss", BuocDau.VIEC.stream().noneMatch(v -> v.cach().contains("/boss")), "");
		String toiMien = BuocDau.VIEC.get(BuocDau.CONG_TRINH).cach();
		Kiem.dung("viec cong trinh chi /mien, trang trong So va So Tay San Boss", toiMien.contains("/mien")
			&& toiMien.contains("trang Miền Thắp Đêm") && toiMien.contains("Sổ Tay Săn Boss"), toiMien);
		Kiem.dung("nguoi moi bat dau o viec 1", BuocDau.hienTai(0, false, tat) == 0 && BuocDau.tinhDuoc(false) == tat, BuocDau.hienTai(0, false, tat));
		Kiem.dung("co netherite bat dau o viec 4", BuocDau.hienTai(0, true, tat) == 3 && BuocDau.tinhDuoc(true) == 0x78, BuocDau.tinhDuoc(true));
		Kiem.dung("lam truoc viec sau van toi luot viec dau con thieu", BuocDau.hienTai(0b100101, false, tat) == 1, BuocDau.hienTai(0b100101, false, tat));
		Kiem.dung("xong het", BuocDau.hienTai(tat, false, tat) == -1 && BuocDau.hienTai(0x78, true, tat) == -1, "");
		Kiem.dung("viec chua mo thi khong toi luot", BuocDau.hienTai(0, false, tat & ~1) == 1 && BuocDau.hienTai(0, false, 0) == -1, BuocDau.hienTai(0, false, tat & ~1));
		Kiem.dung("mo het cong tac va du du lieu thi ca bay viec lam duoc", BuocDau.dangMo(k -> true) == tat, BuocDau.dangMo(k -> true));
		Kiem.dung("tat het thi khong viec nao lam duoc", BuocDau.dangMo(k -> false) == 0, BuocDau.dangMo(k -> false));
		int khongBoss = BuocDau.dangMo(k -> !k.equals("nd.boss"));
		Kiem.dung("tat nd.boss chi dong viec boss", khongBoss == (tat & ~(1 << BuocDau.BOSS)), khongBoss);
		int khongLo = BuocDau.dangMo(k -> !k.equals("bac"));
		Kiem.dung("tat lo ren dong viec nhan mon va ren", khongLo == (tat & ~(1 << BuocDau.VU_KHI | 1 << BuocDau.REN)), khongLo);
		Man dongBot = new Man("so2.hd.buocdau", "Bước đầu");
		BuocDau.veViec(dongBot, 0b1011111, false, tat & ~(1 << BuocDau.BOSS));
		String db = chu(doc(dongBot));
		Kiem.dung("con lai viec dong thi noi ro, khong bao da di het", db.contains("Hạ một boss hạng B (chưa mở)") && db.contains("chưa mở trên thế giới này")
			&& !db.contains("đã đi hết"), "");
		Kiem.dung("do netherite", BuocDau.laDoNetherite("netherite_sword") && BuocDau.laDoNetherite("netherite_boots") && BuocDau.laDoNetherite("netherite_pickaxe")
			&& !BuocDau.laDoNetherite("netherite_ingot") && !BuocDau.laDoNetherite("netherite_block") && !BuocDau.laDoNetherite("diamond_sword")
			&& !BuocDau.laDoNetherite("netherite_upgrade_smithing_template"), "");

		List<BuocDau.Tui> trong = List.of();
		for (int i = 0; i < 7; i++) {
			Kiem.dung("ho so trong thi viec " + (i + 1) + " chua dat", !BuocDau.dat(i, "", k -> 0, trong), "");
		}
		String quai = Kho2.tatCa("quai").keySet().iterator().next(), ct = Kho2.tatCa("congtrinh").keySet().iterator().next();
		String boss = Kho2.tatCa("boss").keySet().iterator().next();
		Kiem.dung("nhan vai", BuocDau.dat(BuocDau.VAI, "hiep_si", k -> 0, trong), "");
		Kiem.dung("ha quai doc tu ho so", BuocDau.dat(BuocDau.HA_QUAI, "", k -> k.equals(Mon2.khoa("quai." + quai)) ? 1 : 0, trong), quai);
		Kiem.dung("cong trinh doc tu ho so", BuocDau.dat(BuocDau.CONG_TRINH, "", k -> k.equals(Mon2.khoa("diachi." + ct)) ? 1 : 0, trong), ct);
		Kiem.dung("boss doc tu ho so", BuocDau.dat(BuocDau.BOSS, "", k -> k.equals(Mon2.khoa("boss2." + boss)) ? 1 : 0, trong), boss);
		Kiem.dung("so san chi danh dau bang nut", !BuocDau.dat(BuocDau.SO_SAN, "hiep_si", k -> 1, trong), "");
		List<BuocDau.Tui> mot = List.of(new BuocDau.Tui("cay_hiep_si_04", 1)), hai = List.of(new BuocDau.Tui("cay_hiep_si_04", 2));
		List<BuocDau.Tui> docBan = List.of(new BuocDau.Tui("doc_bai_trieu_mo_neo", 9));
		Kiem.dung("mon cay trong tui la co vu khi", BuocDau.dat(BuocDau.VU_KHI, "", k -> 0, mot) && !BuocDau.dat(BuocDau.VU_KHI, "", k -> 0, docBan), "");
		Kiem.dung("ren bac II can mon cay bac tu 2", !BuocDau.dat(BuocDau.REN, "", k -> 0, mot) && BuocDau.dat(BuocDau.REN, "", k -> 0, hai)
			&& !BuocDau.dat(BuocDau.REN, "", k -> 0, docBan), "");

		// quà năm việc đầu đủ Tro Canh để làm việc cuối
		int tro = BuocDau.VIEC.subList(0, 5).stream().filter(v -> v.qua().equals("nl:tro_canh")).mapToInt(BuocDau.Viec::so).sum();
		int gia = Json2.nguyen(Kho2.mot("bac", "b02").getAsJsonObject("gia"), "tro_canh", 0);
		Kiem.dung("qua du de ren bac II", tro >= gia, tro + " >= " + gia);
		Kiem.dung("qua la nguyen lieu co that", BuocDau.VIEC.stream().allMatch(v -> v.qua().startsWith("nl:") && !NguyenLieu.ten(v.qua().substring(3)).equals(v.qua().substring(3))), "");

		for (int xong : new int[] {0, 1, 0b111, 0b111111, tat}) {
			for (boolean netherite : new boolean[] {false, true}) {
				Man m = new Man("so2.hd.buocdau", "Bước đầu");
				BuocDau.veViec(m, xong, netherite, tat);
				JsonObject man = doc(m);
				String c = chu(man);
				List<String> can = BuocDau.VIEC.stream().map(BuocDau.Viec::ten).toList();
				int nut = 0;
				for (JsonElement k : man.getAsJsonArray("khoi")) if (k.getAsJsonObject().has("nut")) nut += k.getAsJsonObject().getAsJsonArray("nut").size();
				Kiem.dung("trang buoc dau " + xong + (netherite ? " netherite" : ""), thieu(c, can).isEmpty() && nut + 1 <= 32 && !c.contains("null"), nut + " nut");
			}
		}
		Man m = new Man("so2.hd.buocdau", "Bước đầu");
		BuocDau.veViec(m, 0b111111, false, tat);
		Kiem.dung("viec ren ke gia tu tep bac", chu(doc(m)).contains("Cần: " + NguyenLieu.ten("tro_canh") + " " + gia), "");
	}

	/** Bản chép dữ liệu thật đã gỡ cờ nháp: soát mọi mục khi tất cả đã mở, cũng là lúc trang dài nhất. */
	static void moHetNhap() throws IOException {
		Path nguon = Path.of(System.getProperty("dq2.res")), dich = Path.of("mo-het");
		try (var cay = Files.walk(nguon)) {
			for (Path f : cay.filter(x -> x.toString().endsWith(".json")).toList()) {
				JsonObject o = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
				o.remove("nhap");
				Path ra = dich.resolve(nguon.relativize(f).toString());
				Files.createDirectories(ra.getParent());
				Files.writeString(ra, o.toString());
			}
		}
		Kho2.nap(dich);
		moiVai();
		int rieng = Kho2.tatCa("vai").keySet().stream().mapToInt(v -> HuongDan.docBan(v).size()).sum();
		Kiem.dung("mo het thi co doc ban de ke", rieng > 0, rieng);
	}

	/** Chỗ gặp boss viết sẵn dấu chấm không được thành hai dấu chấm. */
	static void choGap() throws IOException {
		Path goc = Path.of("cho-gap");
		ghi(goc, "boss/co_cham.json", "{'ma':'co_cham','ten':'Con A','hang':'B','vung':'sa_mac','noi_gap':'Giếng đá lúc hoàng hôn.'}");
		ghi(goc, "boss/khong_cham.json", "{'ma':'khong_cham','ten':'Con B','hang':'B','vung':'sa_mac','noi_gap':'Giếng đá lúc hoàng hôn'}");
		Kho2.nap(goc);
		for (String ma : List.of("co_cham", "khong_cham")) {
			String c = HuongDan.noiRoi(JsonParser.parseString("{\"nguon\":{\"boss\":\"" + ma + "\"}}").getAsJsonObject());
			Kiem.dung("cho gap " + ma + " ket bang mot dau cham", c.endsWith("Chỗ gặp: Giếng đá lúc hoàng hôn."), c);
		}
		moKhoLai();
	}

	/** Kho chỉ có một vai thiếu gần hết trường và một độc bản có nguồn còn nháp: trang vẫn dựng, mục thiếu thì không hiện. */
	static void thieuDuLieu() throws IOException {
		Path goc = Path.of("thieu");
		ghi(goc, "vai/tron.json", "{'ma':'tron','ten':'Vai Trơn'}");
		ghi(goc, "vai/nhap.json", "{'ma':'nhap','ten':'Vai Nháp','nhap':true}");
		ghi(goc, "vukhi/doc_nhap.json", "{'ma':'doc_nhap','ten':'Món Nguồn Nháp','loai':'doc','vai':'tron','bac':8,'nguon':{'boss':'con_nhap'}}");
		ghi(goc, "vukhi/doc_mat.json", "{'ma':'doc_mat','ten':'Món Nguồn Mất','loai':'doc','vai':'tron','bac':8,'nguon':{'boss':'khong_co'}}");
		ghi(goc, "boss/con_nhap.json", "{'ma':'con_nhap','ten':'Con Nháp','nhap':true}");
		Kho2.nap(goc);
		Kiem.dung("vai tron chi co muc dau", HuongDan.cacMuc("tron").keySet().equals(java.util.Set.of("gioi")), HuongDan.cacMuc("tron").keySet());
		String c = chu(trang("tron", "gioi"));
		Kiem.dung("vai tron van dung duoc trang", c.contains("Vai Trơn") && !c.contains("null") && !c.contains("Tuyệt kỹ ") && !c.contains("Nội tại"), c.lines().count());
		Kiem.dung("bieu tuong khi chua co mon", HuongDan.bieuTuong("tron").equals("minecraft:book"), HuongDan.bieuTuong("tron"));
		Kiem.dung("vai nhap bi giau", !HuongDan.sanSang(Kho2.mot("vai", "nhap")) && HuongDan.sanSang(Kho2.mot("vai", "tron")), "");
		moKhoLai();
	}

	static void ghi(Path goc, String ten, String json) throws IOException {
		Path p = goc.resolve(ten);
		Files.createDirectories(p.getParent());
		Files.writeString(p, json.replace('\'', '"'));
	}

	static void moKhoLai() {
		Kiem.moKho();
	}

	public static void main(String[] a) throws IOException {
		Kiem.moKho();
		moiVai();
		String hiepSi = chu(trang("hiep_si", "gioi"));
		Kiem.dung("hiep si di mot minh noi so that", hiepSi.contains("thì đánh mạnh hơn 8 % và chịu đòn nhẹ hơn 5 %."), hiepSi.lines().count());
		buocDau();
		moHetNhap();
		Kiem.dung("khong trang nao qua 30000 byte", dai < 30_000, dai);
		Kiem.dung("khong trang nao qua 200 khoi", nhieuKhoi <= 200, nhieuKhoi);
		thieuDuLieu();
		choGap();
		Kiem.xong();
	}
}
