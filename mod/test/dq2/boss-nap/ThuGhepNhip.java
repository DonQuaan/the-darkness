package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Chiêu ghép: nửa cắn theo nhịp không được mang sát thương của đòn nặng, nửa đánh một lần thì giữ nguyên 0,8. */
public class ThuGhepNhip {
	/** Khuôn có quãng kéo dài nhưng mỗi lượt chỉ đánh một lần, chỉ phạt khi người chơi tự đánh nhầm, hoặc không gây sát thương. */
	private static final Set<String> MOT_LAN = Set.of("dan_duoi", "day_troi", "goi_linh", "guong_nguoi", "hau_quan", "he_khien", "hut", "khien_phan", "mam_hoi_mau", "moc_no",
		"phan_than", "quay_mat", "trong_luc", "xich_keo");

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		soThat();
		caKho();
		phanLoai();
		Kiem.xong();
	}

	private static double st(String ma, double st) {
		JsonObject o = JsonParser.parseString("{\"ten\":\"Thử\",\"ghep\":[\"lao\",\"vung\"],\"st\":" + st + "}").getAsJsonObject();
		return DlChieu.luotGhep(ma, o, He.cua("tro")).st;
	}

	private static void soThat() {
		// số lúc lỗi được báo: Hút Lò (hut + vung) 13, Chu Tước Phần Thiên (lao + vung) 12
		Kiem.gan("Hut Lo st 13: nua hut giu don nang", st("hut", 13), 10.4, 1e-9);
		Kiem.gan("Hut Lo st 13: vung chi con 3 moi nhip, truoc la 10,4", st("vung", 13), 3, 1e-9);
		Kiem.gan("Chu Tuoc st 12: nua lao giu don nang", st("lao", 12), 9.6, 1e-9);
		Kiem.gan("Chu Tuoc st 12: vung chi con 3 moi nhip, truoc la 9,6", st("vung", 12), 3, 1e-9);
		Kiem.gan("st nho hon muc khai thi khong bi nang len", st("vung", 2), 1.6, 1e-9);
		JsonObject trong = JsonParser.parseString("{\"ten\":\"Thử\"}").getAsJsonObject();
		Kiem.gan("chieu khong khai st: moi nua theo tep khuon", DlChieu.luotGhep("vung", trong, He.cua("tro")).st, 3, 1e-9);
		Kiem.gan("chieu don khong bi kep", new LuotChieu(Kho2.mot("modun", "vung"), JsonParser.parseString("{\"ten\":\"Thử\",\"st\":6}").getAsJsonObject(), He.cua("tro")).st, 6, 1e-9);
	}

	/** Mọi chiêu ghép trong dữ liệu thật. */
	private static void caKho() {
		List<String> hong = new ArrayList<>();
		int nhip = 0, nang = 0;
		for (var e : Kho2.tatCa("boss").entrySet()) for (JsonObject c : Json2.ds(e.getValue(), "chieu")) {
			if (!c.has("ghep")) continue;
			for (String ma : Json2.dsChu(c, "ghep")) {
				double khai = Json2.so(Kho2.mot("modun", ma), "st", 8), goc = Json2.so(c, "st", khai / DlChieu.GHEP) * DlChieu.GHEP;
				double ra = DlChieu.luotGhep(ma, c, He.cua("tro")).st;
				boolean can = DlChieu.CAN_NHIP.contains(ma);
				if (can) nhip++;
				else nang++;
				if (Math.abs(ra - (can ? Math.min(goc, khai) : goc)) > 1e-9) hong.add(e.getKey() + " " + c.get("ten").getAsString() + " " + ma + " " + ra);
			}
		}
		Kiem.dung("moi nua can nhip khong vuot st khai, nua danh mot lan giu 0,8", hong.isEmpty() && nhip > 0 && nang > 0, nhip + " nua can nhip, " + nang + " nua khac " + hong);
	}

	/** Khuôn mới có quãng kéo dài thì phải được xếp vào một trong hai nhóm, không lọt qua trong im lặng. */
	private static void phanLoai() {
		List<String> hong = new ArrayList<>();
		for (String ma : DlChieu.CAN_NHIP) if (Kho2.mot("modun", ma) == null || MOT_LAN.contains(ma)) hong.add(ma);
		for (var e : Kho2.tatCa("modun").entrySet()) {
			if (e.getKey().startsWith("ky_") || !e.getValue().has("so")) continue;
			JsonObject so = e.getValue().getAsJsonObject("so");
			boolean dai = so.has("lau") || so.has("nhip") || so.has("song") || so.has("han");
			if (dai && !DlChieu.CAN_NHIP.contains(e.getKey()) && !MOT_LAN.contains(e.getKey())) hong.add(e.getKey());
		}
		Kiem.dung("khuon keo dai nao cung da xep nhom", hong.isEmpty(), hong);
		int ky = 0;
		for (var e : Kho2.tatCa("boss").entrySet()) for (JsonObject c : Json2.ds(e.getValue(), "chieu")) if (c.has("ghep")) for (String ma : Json2.dsChu(c, "ghep")) if (ma.startsWith("ky_")) ky++;
		Kiem.dung("khong chieu ghep nao dung khuon ky ten", ky == 0, ky);
	}
}
