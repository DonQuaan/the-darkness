package dq2coche;

import chung.Kiem;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Phần tính của bốn cơ chế CC-124, CC-126, CC-127, CC-128 và dữ liệu thật của chúng. */
public class ThuCoChe17 {
	// Nhắc bốn lớp chính trước để javac nạp tệp nguồn của chúng, nhờ đó thấy cả các lớp phụ nằm cùng tệp.
	private static final Class<?>[] NAP = {CcBiaLoiNguoiDiTruoc.class, CcDaiNgamMoVung.class, CcDoiChieuCoVat.class, CcSoKhoBauCaNhan.class};

	private static JsonObject bia(long id, String noi, String ai, int x) {
		return GhiSo.doi("id", id, "noi", noi, "chieu", "minecraft:overworld", "x", x, "y", 64, "z", 0, "ai", ai, "ten", ai, "cau", LoiBia.cau(0, 0), "camOn", new JsonArray());
	}

	private static String maBia(JsonArray ds) {
		return ds.asList().stream().map(e -> e.getAsJsonObject().get("id").getAsString()).reduce("", (a, b) -> a + b + " ").strip();
	}

	public static void main(String[] a) {
		// CC-124
		Kiem.dung("ghep hai manh cau", LoiBia.cau(0, 0).equals("Coi chừng quái núp trong góc tối."), LoiBia.cau(0, 0));
		Kiem.dung("manh ngoai danh sach thi rong", LoiBia.cau(6, 0).isEmpty() && LoiBia.cau(0, 8).isEmpty() && LoiBia.cau(-1, 0).isEmpty(), "");
		JsonArray bias = new JsonArray();
		LoiBia.them(bias, bia(1, "n1", "an", 0), 2, 10);
		LoiBia.them(bias, bia(2, "n1", "binh", 3), 2, 10);
		LoiBia.them(bias, bia(3, "n1", "an", 6), 2, 10);
		Kiem.dung("dung lai thi thay tam cu cua minh", maBia(bias).equals("2 3"), maBia(bias));
		LoiBia.them(bias, bia(4, "n1", "chi", 9), 2, 10);
		Kiem.dung("noi day thi bo tam cu nhat", maBia(bias).equals("3 4"), maBia(bias));
		LoiBia.them(bias, bia(5, "n2", "an", 30), 2, 2);
		Kiem.dung("ca so day thi bo tam cu nhat", maBia(bias).equals("4 5"), maBia(bias));
		var sat = LoiBia.quanh(bias, "minecraft:overworld", 10, 64, 0.5, 6);
		Kiem.dung("tam doc chi lay bia o sat", sat.size() == 1 && sat.get(0).get("id").getAsLong() == 4, sat);
		Kiem.dung("tam thay lay ca bia o xa hon", LoiBia.quanh(bias, "minecraft:overworld", 10, 64, 0.5, 24).size() == 2, "");
		Kiem.dung("xa qua hoac khac chieu thi khong thay", LoiBia.quanh(bias, "minecraft:overworld", 100, 64, 0, 24).isEmpty() && LoiBia.quanh(bias, "minecraft:the_nether", 10, 64, 0, 24).isEmpty(), "");
		// CC-126
		Kiem.dung("du cao so voi trung vi mat dat", BanDoChung.duCao(84, List.of(64, 72, 70, 120), 12) && !BanDoChung.duCao(81, List.of(64, 72, 70, 120), 12), "");
		Kiem.dung("khong do duoc thi chua du", !BanDoChung.duCao(300, List.of(), 12), "");
		Kiem.dung("o ban do chia deu ca toa do am", BanDoChung.o("a", -1, 383, 384).equals("a|-1|0") && BanDoChung.o("a", 384, -384, 384).equals("a|1|-1"), BanDoChung.o("a", -1, 383, 384));
		Kiem.dung("huong la ban", BanDoChung.huong(0, -5).equals("Bắc") && BanDoChung.huong(5, 0).equals("Đông") && BanDoChung.huong(-3, 3).equals("Tây Nam") && BanDoChung.huong(-5, 0).equals("Tây"), "");
		JsonArray diem = new JsonArray();
		boolean moi = BanDoChung.them(diem, "c", false, "Làng", 10, 20, 2);
		JsonArray tuDia = JsonParser.parseString(diem.toString()).getAsJsonArray();
		Kiem.dung("diem da co (ke ca sau khi doc lai tu dia) thi bo qua", moi && !BanDoChung.them(diem, "c", false, "Làng", 10, 20, 2) && !BanDoChung.them(tuDia, "c", false, "Làng", 10, 20, 2), tuDia);
		BanDoChung.them(diem, "c", true, "Lồng sinh quái", 1, 1, 2);
		BanDoChung.them(diem, "c", true, "Lồng sinh quái", 2, 2, 2);
		Kiem.dung("qua tran thi bo diem cu nhat", diem.size() == 2 && diem.get(0).getAsJsonObject().get("x").getAsInt() == 1, diem);
		Kiem.dung("ten cong trinh cua game", BanDoChung.ten("minecraft", "village_plains").equals("Làng") && BanDoChung.ten("minecraft", "buried_treasure").isEmpty()
			&& BanDoChung.ten("khac", "x").equals("Công trình lạ"), "");
		var lech = BanDoChung.thuTu(2);
		int truoc = 0;
		boolean tang = true;
		for (int[] c : lech) {
			tang &= c[0] * c[0] + c[1] * c[1] >= truoc;
			truoc = c[0] * c[0] + c[1] * c[1];
		}
		Kiem.dung("quet tu gan ra xa, du o, khong trung", lech.size() == 25 && lech.get(0)[0] == 0 && lech.get(0)[1] == 0 && tang
			&& lech.stream().map(c -> c[0] + " " + c[1]).distinct().count() == 25 && BanDoChung.thuTu(0).size() == 1 && BanDoChung.thuTu(-1).isEmpty(), lech.size());
		// CC-127
		Kiem.dung("loai moi thuong nhieu hon", CcDoiChieuCoVat.thuong(true, 12, 2) == 12 && CcDoiChieuCoVat.thuong(false, 12, 2) == 2, "");
		Kiem.dung("ban phong hai lan lien thi lan ba chac chan that", !dq2nen.Mon2.trung(0.9, 0.75, 1, 3) && dq2nen.Mon2.trung(0.9, 0.75, 2, 3), "");
		// CC-128
		Kiem.dung("rut khong qua so co, so muon, cho trong", KhoBau.rut(10, 64, 100) == 10 && KhoBau.rut(100, 64, 100) == 64 && KhoBau.rut(100, 64, 5) == 5, "");
		Kiem.dung("khong bao gio am", KhoBau.rut(100, 64, -3) == 0 && KhoBau.rut(0, 64, 64) == 0, "");
		Kiem.dung("ma la bi tu choi", KhoBau.chiSo("diamond") == 1 && KhoBau.chiSo("bedrock") == -1, "");
		JsonArray bien = new JsonArray();
		for (int i = 1; i <= 4; i++) KhoBau.ghiBien(bien, GhiSo.doi("id", i, "tu", i % 2 == 0 ? "an" : "chi", "tuTen", "An", "den", "binh", "denTen", "Bình", "mon", "diamond", "sl", 3), 3);
		List<JsonObject> cua = KhoBau.cuaToi(bien, "an", 8);
		Kiem.dung("giu 3 bien nhan, loc theo nguoi, moi truoc", bien.size() == 3 && cua.size() == 2 && cua.get(0).get("id").getAsInt() == 4 && KhoBau.cuaToi(bien, "binh", 2).size() == 2, cua);
		Kiem.dung("dong bien nhan doc duoc", KhoBau.dong(cua.get(0)).equals("Biên nhận số 4: An chuyển 3 kim cương cho Bình."), KhoBau.dong(cua.get(0)));
		String rieng = KhoBau.dong(GhiSo.doi("id", 5, "tuTen", "An", "denTen", "Bình", "mon", "quartz", "sl", 1));
		Kiem.dung("ten rieng trong bien nhan giu chu hoa", rieng.equals("Biên nhận số 5: An chuyển 1 thạch anh Nether cho Bình."), rieng);
		// du lieu that
		Kiem.moGame();
		Kiem.moKho();
		for (String ma : List.of("bia_loi_nguoi_di_truoc", "dai_ngam_mo_vung", "doi_chieu_co_vat", "so_kho_bau_ca_nhan")) {
			JsonObject o = Kho2.mot("coche", ma);
			boolean dung = false;
			try {
				dung = o != null && !o.has("nhap") && Class.forName(o.get("lop").getAsString()).getDeclaredConstructor().newInstance() instanceof dq2nen.CoChe;
			} catch (ReflectiveOperationException e) {
				dung = false;
			}
			Kiem.dung("lop dung duoc: " + ma, dung, "");
		}
		StringBuilder hong = new StringBuilder();
		JsonObject bang = Kho2.mot("coche", "doi_chieu_co_vat").getAsJsonObject("so").getAsJsonObject("co_vat");
		for (var e : bang.entrySet()) {
			if (!BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(e.getKey()))) hong.append(e.getKey()).append(" khong co mon; ");
			if (e.getValue().getAsJsonArray().size() != 2) hong.append(e.getKey()).append(" thieu chu; ");
			if (!dq2nen.Mon2.khoa("cc.doi_chieu_co_vat.biet." + e.getKey()).matches("[a-z0-9_.]{1,48}")) hong.append(e.getKey()).append(" khoa hong; ");
		}
		long chuyen = bang.entrySet().stream().map(e -> e.getValue().getAsJsonArray().get(0).getAsString()).distinct().count();
		Kiem.dung("co vat co that, moi mon mot chuyen rieng", hong.isEmpty() && bang.size() >= 20 && chuyen == bang.size(), bang.size() + " " + hong);
		long thieu = java.util.Arrays.stream(KhoBau.MON).filter(m -> !BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(m[0]))).count();
		Kiem.dung("mon trong so kho bau co that", thieu == 0, thieu);
		Kiem.xong();
	}
}
