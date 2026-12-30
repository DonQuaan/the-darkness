package dqboss;

import chung.Kiem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dq2nen.He;
import dq2nen.Kho2;
import net.minecraft.world.phys.Vec3;

/** Hộ vệ khiên: số hộ vệ theo đội và trần lính, máu, vòng đứng, lúc nào bị kéo về; tham số của mọi boss dùng khuôn. */
public class ThuHeKhien {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "he_khien");
		JsonObject so = khai.getAsJsonObject("so").getAsJsonObject("so");

		for (String muc : new String[] {"tu", "mac", "den"}) {
			int n = so.get(muc).getAsInt();
			int motMinh = MdHeKhien.soGoi(n, 1, 0, 0);
			Kiem.dung(muc + ": mot minh van co khien nhung it hon doi dong", motMinh >= 1 && motMinh <= n && (n == 1 || motMinh < n), motMinh);
			Kiem.dung(muc + ": doi dong du so ho ve", MdHeKhien.soGoi(n, 4, 0, 0) == n, MdHeKhien.soGoi(n, 4, 0, 0));
			Kiem.dung(muc + ": khien con du thi khong goi chong", MdHeKhien.soGoi(n, 4, n, n) == 0, MdHeKhien.soGoi(n, 4, n, n));
			Kiem.dung(muc + ": khien tu chieu khac nhieu hon thi khong ra so am", MdHeKhien.soGoi(n, 4, n + 3, n + 3) == 0 && MdHeKhien.soGoi(n, 1, 8, 8) == 0, MdHeKhien.soGoi(n, 4, n + 3, n + 3));
			Kiem.dung(muc + ": khien con mot thi chi bu phan thieu", MdHeKhien.soGoi(n, 4, 1, 1) == n - 1, MdHeKhien.soGoi(n, 4, 1, 1));
			Kiem.dung(muc + ": pha het thi goi lai du", MdHeKhien.soGoi(n, 4, 0, 3) == n, MdHeKhien.soGoi(n, 4, 0, 3));
			Kiem.dung(muc + ": tran da kin thi thoi", MdHeKhien.soGoi(n, 4, 0, 8) == 0 && MdHeKhien.soGoi(n, 4, 0, 9) == 0, MdHeKhien.soGoi(n, 4, 0, 8));
			Kiem.dung(muc + ": con mot cho thi goi mot", MdHeKhien.soGoi(n, 4, 0, 7) == 1, MdHeKhien.soGoi(n, 4, 0, 7));

			// vòng đứng: chia đều, không đứa nào sinh ra đã bị coi là lạc
			double r = MdHeKhien.vong(1.2);
			for (int k = 0; k < n; k++) {
				Vec3 d = MdHeKhien.lech(MdHeKhien.gocThu(k, n, 17), r);
				Kiem.gan(muc + ": ho ve " + k + " dung tren vong", d.horizontalDistance(), r, 1e-6);
				Kiem.dung(muc + ": ho ve " + k + " dung dung cho thi khong bi keo", !MdHeKhien.lac(d.x, 0, d.z, 0, r, false) && !MdHeKhien.lac(d.x, 0, d.z, 0, r, true), d);
				if (n > 1) {
					double cach = d.distanceTo(MdHeKhien.lech(MdHeKhien.gocThu((k + 1) % n, n, 17), r));
					Kiem.dung(muc + ": ho ve " + k + " khong chong len dua ke", cach > 2, cach);
				}
			}
		}
		Kiem.dung("hai thanh mot khi choi mot minh", MdHeKhien.soGoi(2, 1, 0, 0) == 1, MdHeKhien.soGoi(2, 1, 0, 0));

		Kiem.gan("mau mot nguoi", MdHeKhien.mauHoVe(1), 20, 0);
		Kiem.gan("mau bon nguoi", MdHeKhien.mauHoVe(4), 44, 0);
		Kiem.gan("hai nguoi", MdHeKhien.mauHoVe(2), 28, 0);
		Kiem.gan("san vang thi van 20", MdHeKhien.mauHoVe(0), 20, 0);

		double r = MdHeKhien.vong(1.2), qua = r + MdHeKhien.LAC + 0.5, gan = r + MdHeKhien.LAC - 0.5;
		Kiem.dung("duoi nguoi trong tam thi de yen", !MdHeKhien.lac(gan, 0, 0, 0, r, false), gan);
		Kiem.dung("duoi qua xa thi keo ve", MdHeKhien.lac(0, 0, qua, 0, r, false), qua);
		Kiem.dung("boss bay tit tren dau khong lam ho ve bi keo", !MdHeKhien.lac(2, -20, 0, 0, r, false), r);
		Kiem.dung("duoi nuoc do ca chieu sau", MdHeKhien.lac(0, -qua, 0, 0, r, true), qua);
		Kiem.dung("tut xuong ho duoi san thi keo ve", MdHeKhien.lac(1, -10, 0, MdHeKhien.TUT + 1, r, false), MdHeKhien.TUT);

		LuotChieu mac = luot(khai, new JsonObject(), "tro");
		Kiem.dung("mac: khong sat thuong, bao du lau", mac.st == 0 && mac.bao >= 24 && mac.p.nguyen("so") == 2 && mac.p.nguyen("lau") == 400, mac.bao);

		int boss = 0;
		for (JsonObject b : Kho2.tatCa("boss").values()) {
			for (JsonElement e : b.getAsJsonArray("chieu")) {
				JsonObject c = e.getAsJsonObject();
				if (!c.has("modun") || !c.get("modun").getAsString().equals("he_khien")) continue;
				LuotChieu l = luot(khai, c, b.get("he").getAsString());
				int n = l.p.nguyen("so"), lau = l.p.nguyen("lau"), motMinh = MdHeKhien.soGoi(n, 1, 0, 0);
				Kiem.dung(b.get("ma").getAsString() + ": mot minh pha duoc, khien co han", motMinh >= 1 && motMinh <= 2 && lau >= 200 && lau <= 600 && l.bao >= 24, motMinh + "/" + lau);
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
