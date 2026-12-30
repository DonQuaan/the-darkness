package dqboss;

import chung.Kiem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dq2nen.He;
import dq2nen.Kho2;
import net.minecraft.world.phys.Vec3;

/**
 * Mầm hồi máu: chiêu không có đòn trúng hay trượt, né bằng cách phá mầm. Bài này kiểm: còn mầm thì boss hồi, phá hết thì không; số mầm và máu mầm
 * theo đội; một mình phá kịp; tham số của mọi boss dùng khuôn.
 */
public class ThuMamHoiMau {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "mam_hoi_mau");
		JsonObject so = khai.getAsJsonObject("so");

		for (String muc : new String[] {"tu", "mac", "den"}) {
			int n = so.getAsJsonObject("so").get(muc).getAsInt();
			int lau = so.getAsJsonObject("lau").get(muc).getAsInt();
			double mau = so.getAsJsonObject("mau").get(muc).getAsDouble();
			double hoi = so.getAsJsonObject("hoi").get(muc).getAsDouble();

			Kiem.dung(muc + ": mot minh chi mot mam", MdMamHoiMau.soGoi(n, 1, 0, 0, 30) == 1, MdMamHoiMau.soGoi(n, 1, 0, 0, 30));
			Kiem.dung(muc + ": khong con ai trong san van khong am, khong qua mot", MdMamHoiMau.soGoi(n, 0, 0, 0, 30) == 1, MdMamHoiMau.soGoi(n, 0, 0, 0, 30));
			Kiem.dung(muc + ": doi dong du so mam", MdMamHoiMau.soGoi(n, 4, 0, 0, 30) == n, MdMamHoiMau.soGoi(n, 4, 0, 0, 30));
			Kiem.dung(muc + ": mam con du thi khong moc chong", MdMamHoiMau.soGoi(n, 4, n, n, 30) == 0 && MdMamHoiMau.soGoi(n, 1, 1, 1, 30) == 0, MdMamHoiMau.soGoi(n, 4, n, n, 30));
			Kiem.dung(muc + ": doi tan con mot nguoi, mam thua khong thanh so am", MdMamHoiMau.soGoi(n, 1, 3, 3, 30) == 0, MdMamHoiMau.soGoi(n, 1, 3, 3, 30));
			Kiem.dung(muc + ": tran da kin thi thoi", MdMamHoiMau.soGoi(n, 4, 0, 8, 30) == 0 && MdMamHoiMau.soGoi(n, 4, 0, 9, 30) == 0, MdMamHoiMau.soGoi(n, 4, 0, 8, 30));
			Kiem.dung(muc + ": con mot cho thi moc mot", MdMamHoiMau.soGoi(n, 4, 0, 7, 30) == 1, MdMamHoiMau.soGoi(n, 4, 0, 7, 30));
			Kiem.dung(muc + ": server het suat quai thi khong moc", MdMamHoiMau.soGoi(n, 4, 0, 0, 0) == 0, MdMamHoiMau.soGoi(n, 4, 0, 0, 0));
			Kiem.dung(muc + ": con mot suat quai thi moc mot", MdMamHoiMau.soGoi(n, 4, 0, 0, 1) == 1, MdMamHoiMau.soGoi(n, 4, 0, 0, 1));

			Kiem.gan(muc + ": mau mam mot minh", MdMamHoiMau.mauMam(mau, 1), mau, 1e-9);
			Kiem.gan(muc + ": mau mam ba nguoi", MdMamHoiMau.mauMam(mau, 3), mau * 2, 1e-9);
			// kiếm sắt: 6 máu mỗi nhát, khoảng 13 tick một nhát đầy lực
			int phaMat = (int) Math.ceil(MdMamHoiMau.mauMam(mau, 1) / 6) * 13;
			Kiem.dung(muc + ": mot minh kiem sat pha kip truoc khi heo", phaMat < lau, phaMat + "/" + lau);

			// đứng sai (để mầm sống) thì boss hồi, né đúng (phá hết mầm) thì không
			float motMam = MdMamHoiMau.mauSauHoi(100, 400, hoi, 1, 1);
			Kiem.gan(muc + ": con mot mam thi hoi", motMam, 100 + 400 * hoi, 1e-3);
			Kiem.gan(muc + ": hoi theo so mam", MdMamHoiMau.mauSauHoi(100, 400, hoi, 1, n), 100 + 400 * hoi * n, 1e-3);
			Kiem.dung(muc + ": pha het mam thi khong hoi", MdMamHoiMau.mauSauHoi(100, 400, hoi, 1, 0) == 100, 100);
			Kiem.dung(muc + ": khong vuot tran giai doan", MdMamHoiMau.mauSauHoi(199.9f, 400, hoi, 0.5f, n) == 200, MdMamHoiMau.mauSauHoi(199.9f, 400, hoi, 0.5f, n));
			Kiem.dung(muc + ": tren tran thi giu nguyen", MdMamHoiMau.mauSauHoi(300, 400, hoi, 0.5f, n) == 300, MdMamHoiMau.mauSauHoi(300, 400, hoi, 0.5f, n));
			Kiem.dung(muc + ": boss da guc thi khong song lai", MdMamHoiMau.mauSauHoi(0, 400, hoi, 1, n) == 0, MdMamHoiMau.mauSauHoi(0, 400, hoi, 1, n));
		}

		double r = MdMamHoiMau.vong(1.2);
		Kiem.dung("mam moc cach than boss", r - 1.2 / 2 >= 3 && r <= 12, r);
		Vec3 m = Mau.xoayNgang(new Vec3(r, 0, 0), 137);
		Kiem.gan("xoay giu nguyen ban kinh", m.horizontalDistance(), r, 1e-4);

		LuotChieu mac = luot(khai, new JsonObject(), "gai");
		Kiem.dung("mac: khong sat thuong, bao du lau", mac.st == 0 && mac.bao >= 24 && mac.p.nguyen("so") == 2 && mac.p.nguyen("lau") == 240 && mac.p.so("mau") == 10, mac.bao);

		int boss = 0;
		for (JsonObject b : Kho2.tatCa("boss").values()) {
			for (JsonElement e : b.getAsJsonArray("chieu")) {
				JsonObject c = e.getAsJsonObject();
				if (!c.has("modun") || !c.get("modun").getAsString().equals("mam_hoi_mau")) continue;
				LuotChieu l = luot(khai, c, b.get("he").getAsString());
				// cả lượt không ai phá mầm: phần máu boss hồi được của một đội đông
				double het = l.p.so("hoi") * l.p.nguyen("so") * (l.p.nguyen("lau") / 20);
				Kiem.dung(b.get("ma").getAsString() + ": khong sat thuong, pha duoc, hoi co han", l.st == 0 && l.bao >= 24 && l.p.nguyen("lau") >= 160 && het < 1, het);
				boss++;
			}
		}
		Kiem.dung("co boss dung khuon", boss > 0, boss);
		Kiem.xong();
	}

	private static LuotChieu luot(JsonObject khai, JsonObject c, String he) {
		JsonObject o = c.deepCopy();
		if (!o.has("ten")) o.addProperty("ten", "Thử");
		return new LuotChieu(khai, o, He.cua(he));
	}
}
