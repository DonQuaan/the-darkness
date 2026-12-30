package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Trận đồ ba cờ: mỗi lối có chỗ yên và chỗ trúng; cả ba lối chồng nhau vẫn còn khe đứng được và đi bộ kịp tới; đốn cờ thì lối ấy mất. */
public class ThuVanQuan {
	private static final double DI_BO = 0.2158;
	private static final int CUNG = 1, KY = 2, GIAO = 4;

	private static double so(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	/** Quãng xa nhất mà một người đứng bất kỳ trong sân phải đi để tới chỗ yên còn trong sân (chạy khỏi sân không tính là né); hướng vệt là trục x. */
	private static double xaNhat(int tap, double cung, double giao, double lech, double rong) {
		int n = 45;
		double buoc = 0.4;
		boolean[][] yen = new boolean[2 * n + 1][2 * n + 1];
		for (int i = -n; i <= n; i++) for (int j = -n; j <= n; j++) yen[i + n][j + n] = Math.hypot(i, j) * buoc <= MdKyBaiTrieuVanQuan.NGOAI && !MdKyBaiTrieuVanQuan.trung(tap, i * buoc, j * buoc, cung, giao, 1, 0, lech, rong);
		double ra = 0;
		for (int i = -n; i <= n; i += 2) for (int j = -n; j <= n; j += 2) {
			if (yen[i + n][j + n] || Math.hypot(i, j) * buoc > MdKyBaiTrieuVanQuan.NGOAI) continue;
			double gan = 1e9;
			for (int x = -n; x <= n; x++) for (int y = -n; y <= n; y++) if (yen[x + n][y + n]) gan = Math.min(gan, Math.hypot(x - i, y - j) * buoc);
			ra = Math.max(ra, gan);
		}
		return ra;
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_bai_trieu_van_quan");
		int bao = khai.get("bao").getAsInt();
		String[] ba = {"tu", "mac", "den"};
		for (String muc : ba) {
			double cung = so(khai, "vong_cung", muc), giao = so(khai, "vong_giao", muc), rong = so(khai, "rong_ky", muc);
			int nhip = (int) so(khai, "nhip", muc);
			double giua = (cung + giao) / 2;
			Kiem.dung(muc + ": cung, ap sat thi yen", !MdKyBaiTrieuVanQuan.trung(CUNG, giao, 0, cung, giao, 1, 0, 0, rong) && !MdKyBaiTrieuVanQuan.trung(CUNG, 0, cung, cung, giao, 1, 0, 0, rong), cung);
			Kiem.dung(muc + ": cung, dung xa thi trung", MdKyBaiTrieuVanQuan.trung(CUNG, 12, 0, cung, giao, 1, 0, 0, rong), 12);
			Kiem.dung(muc + ": giao, sat chan thi trung", MdKyBaiTrieuVanQuan.trung(GIAO, giao * 0.7, 0, cung, giao, 1, 0, 0, rong), giao);
			Kiem.dung(muc + ": giao, roi ra thi yen", !MdKyBaiTrieuVanQuan.trung(GIAO, giao + 0.1, 0, cung, giao, 1, 0, 0, rong), giao);
			double s = Math.sqrt(0.5);
			for (int i = -2; i <= 2; i++) {
				double n = 1 + i * MdKyBaiTrieuVanQuan.CACH_KY, khe = n + MdKyBaiTrieuVanQuan.CACH_KY / 2;
				Kiem.dung(muc + ": ky, giua vet " + i + " thi trung", MdKyBaiTrieuVanQuan.trung(KY, -s * n + s * 3, s * n + s * 3, cung, giao, s, s, 1, rong), n);
				Kiem.dung(muc + ": ky, trong khe " + i + " thi yen", !MdKyBaiTrieuVanQuan.trung(KY, -s * khe, s * khe, cung, giao, s, s, 1, rong), khe);
			}
			Kiem.dung(muc + ": cho cam co nam ngoai ca cung lan giao", !MdKyBaiTrieuVanQuan.trung(CUNG | GIAO, giua, 0, cung, giao, 1, 0, 0, rong), giua);
			for (int b : new int[] {bao, 90}) {
				int tong = MdKyBaiTrieuVanQuan.lucNo(MdKyBaiTrieuVanQuan.SO_HOI - 1, b, nhip) + MdKyBaiTrieuVanQuan.DU_AM;
				Kiem.dung(muc + ": dai 8 toi 14 giay khi bao " + b, tong >= 160 && tong <= 280, tong + " tick");
			}
		}
		// boss được trộn mức tham số tuỳ ý, nên thử mọi cặp, mọi tập cờ, vệt ngựa lệch hết cỡ
		double nhipIt = Math.min(bao, so(khai, "nhip", "tu")), dai = 0;
		for (String c : ba) for (String g : ba) for (String r : ba) for (int tap = 1; tap <= 7; tap++) for (double lech = -2.5; lech <= 2.5; lech += 1.25)
			dai = Math.max(dai, xaNhat(tap, so(khai, "vong_cung", c), so(khai, "vong_giao", g), lech, so(khai, "rong_ky", r)));
		Kiem.dung("dung dau trong san cung di bo kip toi cho yen, ke ca ba co cung danh", dai / DI_BO <= nhipIt, dai / DI_BO + " tick, co " + nhipIt);

		Kiem.dung("don co cung thi dung xa het trung", !MdKyBaiTrieuVanQuan.trung(MdKyBaiTrieuVanQuan.DU & ~CUNG, 12, 2.5, 8, 4, 1, 0, 0, 1.4) && MdKyBaiTrieuVanQuan.trung(MdKyBaiTrieuVanQuan.DU, 12, 2.5, 8, 4, 1, 0, 0, 1.4), 12);
		Kiem.dung("don het co thi khong con gi danh", !MdKyBaiTrieuVanQuan.trung(0, 0, 0, 8, 4, 1, 0, 0, 1.4) && MdKyBaiTrieuVanQuan.chon(0, 1, 3) == -1, 0);
		boolean dung = true;
		for (int tap = 1; tap <= 7; tap++) for (int truoc = -1; truoc < 3; truoc++) for (int so = 0; so < 6; so++) {
			int j = MdKyBaiTrieuVanQuan.chon(tap, truoc, so);
			dung &= MdKyBaiTrieuVanQuan.co(tap, j) && (j != truoc || Integer.bitCount(tap) == 1);
		}
		Kiem.dung("Soai chi co con dung, khong chi lien hai lan mot la", dung, 7);
		Kiem.dung("mau co theo so nguoi", MdKyBaiTrieuVanQuan.mauCo(3, 1) == 3 && MdKyBaiTrieuVanQuan.mauCo(3, 3) == 4 && MdKyBaiTrieuVanQuan.mauCo(3, 40) == 6, MdKyBaiTrieuVanQuan.mauCo(3, 40));
		for (String m : MdKyBaiTrieuVanQuan.CO) Kiem.dung("mon co that: " + m, BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(m)), m);
		double ngoai = MdKyBaiTrieuVanQuan.NGOAI;
		Kiem.dung("ca bien: ngoai tam 16 khoi thi khong lan nao toi", !MdKyBaiTrieuVanQuan.trung(MdKyBaiTrieuVanQuan.DU, ngoai + 0.01, 0, 8, 4, 1, 0, 0, 1.4) && MdKyBaiTrieuVanQuan.trung(CUNG, ngoai, 0, 8, 4, 1, 0, 0, 1.4), ngoai);
		Kiem.dung("ca bien: ngoai vet thu nam khong co vet thu sau", MdKyBaiTrieuVanQuan.trung(KY, 0, 10, 8, 4, 1, 0, 0, 1.4) && !MdKyBaiTrieuVanQuan.trung(KY, 0, 15, 8, 4, 1, 0, 0, 1.4), 15);
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Soái\",\"st\":13,\"so\":{\"mau\":2}}").getAsJsonObject(), He.cua("tich"));
		Kiem.dung("luot chieu doc dung", l.st == 13 && l.p.nguyen("mau") == 2 && l.bao == bao && !l.phep, l.bao);
		Kiem.xong();
	}
}
