package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import dqboss.MdKyRungDamChuaReNgap.Dat;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Chúa Rễ Ngập Mặn: góc có cây thì yên, góc còn rễ thì trúng; một mình đi bộ, bị rễ ghìm vẫn né được cả ba triều và giữ đủ góc để boss khuỵu. */
public class ThuChuaReNgap {
	/** Đi bộ và chạy nhanh, khối mỗi tick; rễ ghìm chân bớt 15 %. */
	private static final double DI = 0.2158, CHAY = 0.2806, GHIM = 0.85, TRUC = 0.6;
	/** Một nhát đánh đầy lực bằng kiếm. */
	private static final int NHAT = 13;
	private static JsonObject so;

	private static double so(String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static boolean trung(double r, double g, boolean[] re, double tam) {
		return MdKyRungDamChuaReNgap.trung(Math.cos(g) * r, Math.sin(g) * r, TRUC, re, tam);
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_rung_dam_chua_re_ngap");
		so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt(), dot = MdKyRungDamChuaReNgap.DOT;
		boolean[] het = {true, true, true, true}, conBa = {true, true, false, true};
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int nhip = (int) so("nhip", muc), ben = (int) so("ben", muc);
			double dai = so("dai", muc), xa = so("xa", muc);
			double t0 = MdKyRungDamChuaReNgap.tam(0, dai), t1 = MdKyRungDamChuaReNgap.tam(1, dai), t2 = MdKyRungDamChuaReNgap.tam(2, dai);
			double giua2 = TRUC + Math.PI, giua1 = TRUC + Math.PI / 2;
			Kiem.dung(muc + ": trieu dau dung trong tam re thi trung, buoc ra khoi tam thi yen", trung(t0 - 0.5, giua1, het, t0) && !trung(t0 + 0.3, giua1, het, t0), t0);
			Kiem.dung(muc + ": trieu hai re bo xa hon", trung(t0 + 0.5, giua1, het, t1) && !trung(t1 + 0.3, giua1, het, t1), t1);
			Kiem.dung(muc + ": trieu chot chay ra xa van trung", trung(3, giua1, conBa, t2) && trung(45, giua1, conBa, t2), t2);
			Kiem.dung(muc + ": goc co cay thi yen o moi trieu, gan hay xa", !trung(3, giua2, conBa, t2) && !trung(xa, giua2, conBa, t1) && !trung(30, giua2 + 0.7, conBa, t2), xa);
			Kiem.dung(muc + ": sat ranh goc yen thi duoc nuong, qua ranh mot khoi thi trung", !trung(xa, giua2 + Math.PI / 4 + 0.3 / xa, conBa, t2) && trung(xa, giua2 + Math.PI / 4 + 1 / xa, conBa, t2), xa);

			// một mình bị rễ ghìm: ra khỏi tầm hai triều đầu kịp bằng đi bộ từ đúng giữa bãi
			Kiem.dung(muc + ": mot minh di bo ra khoi tam re kip", t0 / (DI * GHIM) < bao + nhip && (t1 - t0) / (DI * GHIM) < nhip, t1 / (DI * GHIM));
			// một mình không cần giỏi: từ mép tầm triều hai đi tới một gốc, chặt, cắm một cây là sống qua triều chót
			double motCay = (t1 + xa) / (DI * GHIM) + (ben + 1) * NHAT;
			Kiem.dung(muc + ": mot cay la du song, kip tu cho xa nhat trong hai trieu", motCay < 2 * nhip, motCay + " tick");
			// một mình chơi giỏi: chạy vòng qua đủ số góc, chặt, cắm, và chặt hai rễ lấn
			int can = MdKyRungDamChuaReNgap.can(1, 4);
			double gioi = can * (ben * NHAT + 4) + can * xa * Math.sqrt(2) / (CHAY * GHIM) + 2 * (NHAT + xa * Math.sqrt(2) / CHAY);
			Kiem.dung(muc + ": mot minh kip giu du goc de boss khuyu", gioi < bao + dot * nhip, gioi + " / " + (bao + dot * nhip));

			// chỗ trúng mà không có dải nâu dưới chân thì người chơi tưởng yên: trong tầm hai triều đầu, khe hở phải hẹp hơn một thân người
			double ho = 0;
			for (double r = 1; r <= t1; r += 0.25) for (double g = -Math.PI / 4; g <= Math.PI / 4; g += 0.01) {
				if (!trung(r, giua1 + g, het, t1)) continue;
				double gan = 99;
				for (int j = -MdKyRungDamChuaReNgap.DAI_BEN; j <= MdKyRungDamChuaReNgap.DAI_BEN; j++) {
					double lech = g - Math.toRadians(j * MdKyRungDamChuaReNgap.DAI_LECH);
					if (Math.cos(lech) > 0) gan = Math.min(gan, r * Math.abs(Math.sin(lech)) - MdKyRungDamChuaReNgap.DAI_RONG / 2);
				}
				ho = Math.max(ho, gan);
			}
			Kiem.dung(muc + ": dai nau phu gan kin cho se trung", ho < 0.3, ho);

			int thit = 0, dau = -1;
			for (int i = 0; i < bao + dot * nhip; i++) if (MdKyRungDamChuaReNgap.con(i, bao, nhip) == 1) {
				if (dau < 0) dau = i;
				Kiem.dung(muc + ": trieu " + thit + " thit dung luot", MdKyRungDamChuaReNgap.trieu(i, bao, nhip) == thit, i);
				thit++;
			}
			Kiem.dung(muc + ": dung ba trieu, lan dau bao tren 40 tick", thit == dot && dau >= bao + 40, dau);
			int tong = MdKyRungDamChuaReNgap.tong(bao, nhip);
			Kiem.dung(muc + ": dai 8 toi 14 giay", tong >= 160 && tong <= 280, tong / 20.0);
			double st = 0.05 * 1000, phan = so("phan", muc);
			Kiem.dung(muc + ": tren re boss hut lai, tren dat nguoi choi dau hon, ho trong thi khong doi", MdKyRungDamChuaReNgap.buMau(st, Dat.RE, phan, 1000) > 0 && MdKyRungDamChuaReNgap.buMau(st, Dat.RE, phan, 1000) < st
				&& MdKyRungDamChuaReNgap.buMau(st, Dat.CAY, phan, 1000) < 0 && MdKyRungDamChuaReNgap.buMau(st, Dat.TRONG, phan, 1000) == 0, phan);
			Kiem.dung(muc + ": ca bon goc con re hoi khong qua 3 phan tram mot trieu", 4 * so("hoi", muc) <= 0.03, so("hoi", muc));
		}
		Kiem.dung("don manh cung khong vuot tran 3 phan tram, boss hoi mau thi khong tinh la don", MdKyRungDamChuaReNgap.buMau(500, Dat.CAY, 0.6, 1000) == -30 && MdKyRungDamChuaReNgap.buMau(-20, Dat.RE, 0.5, 1000) == 0, -30);

		Kiem.dung("khong mat mau thi khong bu, dung nua phan tram thi bu dung phan", MdKyRungDamChuaReNgap.buMau(0, Dat.CAY, 0.5, 1000) == 0 && MdKyRungDamChuaReNgap.buMau(10, Dat.CAY, 0.5, 1000) == -5 && MdKyRungDamChuaReNgap.buMau(10, Dat.DA, 0.5, 1000) == 0, -5);
		Kiem.dung("bu mau khong hoi qua muc truoc don, khong giet boss, khong hoi cho boss con duoi mot mau", MdKyRungDamChuaReNgap.mauSauBu(90, 50, 100) == 100 && MdKyRungDamChuaReNgap.mauSauBu(90, 5, 100) == 95
			&& MdKyRungDamChuaReNgap.mauSauBu(5, -30, 20) == 1 && MdKyRungDamChuaReNgap.mauSauBu(0.5f, -3, 6) == 0.5f, 1);
		Kiem.dung("san vua trong nguoi van dem duoc so goc va suc nhat", MdKyRungDamChuaReNgap.can(0, 4) == 2 && MdKyRungDamChuaReNgap.can(0, 0) == 1 && MdKyRungDamChuaReNgap.suc(0) == 1, 2);

		// bốn góc phủ kín, mỗi góc đúng một phần tư, tâm mỗi góc thuộc đúng góc ấy với mọi trục
		boolean dung = true;
		int[] dem = new int[4];
		for (int v = 0; v < 90; v++) {
			double truc = v * Math.PI / 180;
			for (int k = 0; k < 4; k++) dung &= MdKyRungDamChuaReNgap.gocCua(Math.cos(truc + k * Math.PI / 2), Math.sin(truc + k * Math.PI / 2), truc) == k;
			for (int i = 0; i < 360; i++) dem[MdKyRungDamChuaReNgap.gocCua(Math.cos((i + 0.5) * Math.PI / 180), Math.sin((i + 0.5) * Math.PI / 180), truc)]++;
		}
		for (int d : dem) dung &= Math.abs(d - 90 * 90) <= 180;
		Kiem.dung("bon goc chia deu bai", dung, java.util.Arrays.toString(dem));

		Dat[] d = {Dat.CAY, Dat.RE, Dat.CAY, Dat.TRONG};
		Kiem.dung("re lan chon goc co cay, tranh goc vua lan", MdKyRungDamChuaReNgap.chonLan(d, 0, n -> 0) == 2 && MdKyRungDamChuaReNgap.chonLan(d, 2, n -> n - 1) == 0, 2);
		Kiem.dung("chi mot cay thi lan lai cay ay, khong cay thi thoi", MdKyRungDamChuaReNgap.chonLan(new Dat[] {Dat.RE, Dat.CAY, Dat.DA, Dat.RE}, 1, n -> 0) == 1
			&& MdKyRungDamChuaReNgap.chonLan(new Dat[] {Dat.RE, Dat.DA, Dat.TRONG, Dat.RE}, -1, n -> 0) == -1, -1);
		Kiem.dung("mot minh giu hai goc, hai nguoi ba, dong hon khep kin bon, goc da khong doi", MdKyRungDamChuaReNgap.can(1, 4) == 2 && MdKyRungDamChuaReNgap.can(2, 4) == 3 && MdKyRungDamChuaReNgap.can(3, 4) == 4 && MdKyRungDamChuaReNgap.can(3, 2) == 2 && MdKyRungDamChuaReNgap.can(1, 1) == 1, "2/3/4");
		Kiem.dung("dong nguoi thi tung nhat nhe di nhung ca doi van nhanh hon", MdKyRungDamChuaReNgap.suc(1) == 1 && MdKyRungDamChuaReNgap.suc(4) < 1 && 4 * MdKyRungDamChuaReNgap.suc(4) > 1, MdKyRungDamChuaReNgap.suc(4));
		for (String k : new String[] {"mangrove_roots", "muddy_mangrove_roots", "mud", "mangrove_propagule"}) Kiem.dung("co khoi " + k, BuiltInRegistries.BLOCK.containsKey(Identifier.withDefaultNamespace(k)), k);
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Mặn\",\"st\":13}").getAsJsonObject(), He.cua("trieu"));
		boolean du = l.st == 13 && l.bao >= 30;
		for (String k : new String[] {"nhip", "xa", "dai", "ben", "mau_boss", "hoi", "phan"}) du &= l.p.co(k);
		Kiem.dung("tep khai du moi tham so chieu can", du, l.bao);
		Kiem.xong();
	}
}
