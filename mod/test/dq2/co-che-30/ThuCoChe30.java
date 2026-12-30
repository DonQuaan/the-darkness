package dq2coche;

import chung.Kiem;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Mon2;
import dq2nen.Vung;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Bài thử phần tính của CC-195 tới CC-198 và dữ liệu của bốn cơ chế. */
public final class ThuCoChe30 {
	// Nhắc tên bốn cơ chế trước: các lớp phụ nằm chung tệp với chúng, javac chỉ thấy sau khi đã mở tệp ấy.
	private static final Class<?>[] LOP = {CcCanhDepGhiVaoSo.class, CcPhongSuuTap.class, CcYenMungChienThang.class, CcTinhToaNgoChieu.class};

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		canhDep();
		suuTap();
		yenMung();
		tinhToa();
		Kiem.xong();
	}

	private static void canhDep() {
		Kiem.gan("canh: dung yen thi dem len", CcCanhDepGhiVaoSo.dem(4, true), 5, 0);
		Kiem.gan("canh: cu dong thi dem lai tu dau", CcCanhDepGhiVaoSo.dem(19, false), 0, 0);
		Kiem.gan("canh: vung nhieu noi can 5", CcCanhDepGhiVaoSo.canBo(20, 5), 5, 0);
		Kiem.gan("canh: vung it noi can het", CcCanhDepGhiVaoSo.canBo(2, 5), 2, 0);
		Kiem.dung("canh: du bo dung nguong", CcCanhDepGhiVaoSo.duBo(5, 20, 5) && !CcCanhDepGhiVaoSo.duBo(4, 20, 5), "4/5");
		Kiem.dung("canh: vung khong co noi nao khong tinh du", !CcCanhDepGhiVaoSo.duBo(0, 0, 5), "0");
		JsonObject mot = new JsonObject(), nhap = new JsonObject();
		mot.addProperty("vung", "sa_mac");
		nhap.addProperty("vung", "sa_mac");
		nhap.addProperty("nhap", true);
		List<String> ds = CcCanhDepGhiVaoSo.cuaVung(Map.of("a", mot, "b", nhap), "sa_mac");
		Kiem.dung("canh: bo noi con nhap", ds.equals(List.of("a")), ds);
		int tong = Vung.TAT.stream().mapToInt(v -> CcCanhDepGhiVaoSo.cuaVung(Kho2.tatCa("congtrinh"), v).size()).sum();
		Kiem.dung("canh: co cong trinh that de ghi", tong > 0, tong);
		long that = Kho2.tatCa("congtrinh").values().stream().filter(o -> !Json2.co(o, "nhap", false)).count();
		Kiem.dung("canh: cong trinh that nao cung thuoc mot vung", tong == that, tong + "/" + that);
		Kiem.dung("canh: khoa ho so khong qua 48", Mon2.khoa("cc.canh_dep_ghi_vao_so.ve." + "x".repeat(30)).length() <= 48, "48");
	}

	private static void suuTap() {
		Set<String> mon = Set.of("nautilus_shell", "trident");
		Kiem.gan("suu tap: dem mon trong bo", CcPhongSuuTap.khop(Set.of("nautilus_shell", "dirt", "boss:moc_tinh"), mon, false), 1, 0);
		Kiem.gan("suu tap: bo boss tinh ca do boss", CcPhongSuuTap.khop(Set.of("trident", "boss:moc_tinh", "boss:hai_vuong", "dirt"), mon, true), 3, 0);
		Kiem.gan("suu tap: ke trong", CcPhongSuuTap.khop(Set.of(), mon, true), 0, 0);
		JsonObject bo = so("phong_suu_tap").getAsJsonObject("bo");
		List<String> hong = new ArrayList<>();
		for (String ma : bo.keySet()) {
			JsonObject b = bo.getAsJsonObject(ma);
			List<String> ds = Json2.dsChu(b, "mon");
			for (String m : ds) if (!coMon(m)) hong.add(m);
			if (Json2.nguyen(b, "can", 0) < 1 || Json2.nguyen(b, "can", 0) > ds.size()) hong.add(ma + " can");
			if (Json2.chu(b, "chuyen", "").length() < 40 || Json2.chu(b, "goi_y", "").isEmpty()) hong.add(ma + " chu");
		}
		Kiem.dung("suu tap: bo nao cung co mon that, so can dat duoc, co chuyen", bo.size() >= 3 && hong.isEmpty(), hong);
	}

	private static void yenMung() {
		Kiem.dung("yen: lay vung cua boss", CcYenMungChienThang.vungTiec("sa_mac", "phe_tich").equals("sa_mac"), "sa_mac");
		Kiem.dung("yen: boss khong co vung thi lay cho dang dung", CcYenMungChienThang.vungTiec("", "nether").equals("nether"), "nether");
		Kiem.dung("yen: con yen chua bay thi tin thang raid khong ghi de", CcYenMungChienThang.dangCho("bien_sau") && CcYenMungChienThang.dangCho("san_chuong"), "");
		Kiem.dung("yen: so trong hay da bay thi thang raid van hen yen", !CcYenMungChienThang.dangCho("") && !CcYenMungChienThang.dangCho("vung_la"), "");
		Map<String, Integer> thieu = CcYenMungChienThang.thieu(Map.of("bread", 6, "apple", 4), Map.of("bread", 2, "apple", 9));
		Kiem.dung("yen: bao dung so con thieu", thieu.equals(Map.of("bread", 4)), thieu);
		Kiem.dung("yen: du thi khong thieu", CcYenMungChienThang.thieu(Map.of("cod", 6), Map.of("cod", 6)).isEmpty(), "rong");
		JsonArray nho = new JsonArray();
		for (int i = 0; i < 25; i++) CcYenMungChienThang.ghiNho(nho, "d" + i, 20);
		Kiem.dung("yen: ky niem co tran, bo dong cu", nho.size() == 20 && nho.get(0).getAsString().equals("d5"), nho.size());
		JsonObject mon = so("yen_mung_chien_thang").getAsJsonObject("mon");
		Kiem.dung("yen: du 13 vung", mon.keySet().containsAll(Vung.TAT) && mon.size() == Vung.TAT.size(), mon.size());
		List<String> hong = new ArrayList<>();
		for (String v : mon.keySet()) mon.getAsJsonObject(v).entrySet().forEach(e -> {
			if (!coMon(e.getKey()) || e.getValue().getAsInt() < 1 || e.getValue().getAsInt() > 16) hong.add(v + ":" + e.getKey());
		});
		Kiem.dung("yen: dac san la mon that, so vua suc gom", hong.isEmpty(), hong);
		JsonObject ten = so("yen_mung_chien_thang").getAsJsonObject("ten_mon");
		List<String> thieuTen = mon.keySet().stream().flatMap(v -> mon.getAsJsonObject(v).keySet().stream()).filter(m -> Json2.chu(ten, m, "").isBlank()).toList();
		Kiem.dung("yen: dac san nao cung co ten tieng Viet", thieuTen.isEmpty(), thieuTen);
		Kiem.dung("yen: hai mon khac nhau khong trung ten", ten.entrySet().stream().map(e -> e.getValue().getAsString()).distinct().count() == ten.size(), ten.size());
	}

	private static void tinhToa() {
		Kiem.gan("toa: binh thuong can du so lan", CcTinhToaNgoChieu.canDung(40, 0, 100), 40, 0);
		Kiem.gan("toa: tinh thong cao can mot nua", CcTinhToaNgoChieu.canDung(40, 100, 100), 20, 0);
		List<String> ds = List.of("a", "b", "c");
		Map<String, Long> dung = Map.of("a", 40L, "b", 41L, "c", 3L);
		Kiem.dung("toa: ngo chieu da thao chua co dang truoc", "b".equals(chon(ds, dung, Map.of("a", 1), 2)), chon(ds, dung, Map.of("a", 1), 2));
		Kiem.dung("toa: het chieu trong thi doi dang", "a".equals(chon(ds, dung, Map.of("a", 1, "b", 2), 2)), chon(ds, dung, Map.of("a", 1, "b", 2), 2));
		Kiem.dung("toa: cung noi thi khong co gi moi", chon(ds, dung, Map.of("a", 2, "b", 2), 2) == null, "null");
		Kiem.dung("toa: chua thao thi khong ngo", chon(ds, Map.of(), Map.of(), 1) == null, "null");
		JsonObject so = so("tinh_toa_ngo_chieu"), noi = so.getAsJsonObject("noi"), dang = so.getAsJsonObject("dang");
		Kiem.dung("toa: moi dang co ten", dang.keySet().containsAll(CcTinhToaNgoChieu.DANG) && dang.size() == CcTinhToaNgoChieu.DANG.size(), dang.keySet());
		List<String> hong = noi.entrySet().stream().filter(e -> !CcTinhToaNgoChieu.DANG.contains(e.getValue().getAsString())
			|| !BuiltInRegistries.BLOCK.containsKey(Identifier.parse(e.getKey()))).map(Map.Entry::getKey).toList();
		Kiem.dung("toa: noi thieng la khoi that va ra dang co that", noi.size() > 0 && hong.isEmpty(), hong);
		Kiem.dung("toa: tinh thong sat nguong chua duoc giam", CcTinhToaNgoChieu.canDung(40, 99, 100) == 40 && CcTinhToaNgoChieu.canDung(1, 100, 100) == 1, "99, 1");
		Kiem.dung("toa: khoa ho so khong qua 48", Mon2.khoa("cc.tinh_toa_ngo_chieu.dung.phong_an_su.tuyet_ky").length() <= 48, "48");
	}

	private static String chon(List<String> ds, Map<String, Long> dung, Map<String, Integer> dang, int moi) {
		return CcTinhToaNgoChieu.chon(ds, c -> dung.getOrDefault(c, 0L), c -> dang.getOrDefault(c, 0), 40, moi);
	}

	private static JsonObject so(String ma) { return Kho2.mot("coche", ma).getAsJsonObject("so"); }

	private static boolean coMon(String ma) { return BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(ma)); }
}
