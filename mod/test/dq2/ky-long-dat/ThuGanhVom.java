package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;

/** Gánh Vòm: sát cột còn đứng thì yên, chỗ khác thì trúng; hết cột thì chân boss là chỗ núp; một mình luôn kịp chạy và đủ cột để sống hết chiêu. */
public class ThuGanhVom {
	/** Đi bộ và chạy nhanh, khối mỗi tick. */
	private static final double DI = 0.2158, CHAY = 0.2806;
	private static JsonObject so;

	private static double so(String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static double[][] vong(int n, double xa) {
		double[][] ra = new double[n][];
		for (int k = 0; k < n; k++) ra[k] = new double[] {Math.cos(2 * Math.PI * k / n) * xa, Math.sin(2 * Math.PI * k / n) * xa};
		return ra;
	}

	private static boolean[] dung(int n, boolean co) {
		boolean[] ra = new boolean[n];
		java.util.Arrays.fill(ra, co);
		return ra;
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_long_dat_ganh_vom");
		so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int n = (int) so("cot", muc), dot = (int) so("dot", muc), nhip = (int) so("nhip", muc);
			double xa = so("xa", muc), che = so("che", muc), ben = so("ben", muc), cheBoss = 1.5 + che;
			double[][] c = vong(n, xa);
			boolean[] du = dung(n, true);
			Kiem.dung(muc + ": sat cot thi yen", MdKyLongDatGanhVom.nup(c[1][0] + che, c[1][1], c, du, che, 0, 0, cheBoss) == 1, che);
			Kiem.dung(muc + ": giua hai cot thi trung", MdKyLongDatGanhVom.nup((c[0][0] + c[1][0]) / 2, (c[0][1] + c[1][1]) / 2, c, du, che, 0, 0, cheBoss) == MdKyLongDatGanhVom.TRONG, xa);
			Kiem.dung(muc + ": chay ra ngoai vom van trung", MdKyLongDatGanhVom.nup(60, 0, c, du, che, 0, 0, cheBoss) == MdKyLongDatGanhVom.TRONG, 60);
			Kiem.dung(muc + ": con cot thi chan boss khong che", MdKyLongDatGanhVom.nup(0.5, 1.8, c, du, che, 0, 0, cheBoss) == MdKyLongDatGanhVom.TRONG, cheBoss);
			boolean[] mat = du.clone();
			mat[1] = false;
			Kiem.dung(muc + ": cot da do khong che nua", MdKyLongDatGanhVom.nup(c[1][0], c[1][1], c, mat, che, 0, 0, cheBoss) == MdKyLongDatGanhVom.TRONG, 1);
			Kiem.dung(muc + ": het cot thi chan boss che, xa boss thi trung", MdKyLongDatGanhVom.nup(cheBoss, 0, c, dung(n, false), che, 0, 0, cheBoss) == MdKyLongDatGanhVom.DUOI_BOSS
				&& MdKyLongDatGanhVom.nup(cheBoss + 1, 0, c, dung(n, false), che, 0, 0, cheBoss) == MdKyLongDatGanhVom.TRONG, cheBoss);

			// nhịp: đúng dot lần sập, lần đầu cách lúc báo hơn 24 tick, vòm chạm thấp nhất ở đúng tick sập
			int sap = 0, dau = -1;
			for (int i = 0; i < bao + dot * nhip; i++) if (MdKyLongDatGanhVom.con(i, bao, nhip) == 1) {
				sap++;
				if (dau < 0) dau = i;
			}
			Kiem.dung(muc + ": du so dot, dot cuoi sap o tick cuoi", sap == dot && dau >= bao + 24 && MdKyLongDatGanhVom.con(bao + dot * nhip - 1, bao, nhip) == 1, sap + " dot, dau o tick " + dau);
			double thap = 99;
			for (int i = 0; i < nhip; i++) thap = Math.min(thap, MdKyLongDatGanhVom.cao(nhip - i, nhip, false));
			Kiem.gan(muc + ": vom thap nhat dung luc sap", MdKyLongDatGanhVom.cao(1, nhip, false), thap, 1e-9);
			// cả phần báo và đợt đầu: vòm treo yên cho tới lúc rơi thật, không giật xuống giả; mọi nhịp sau không nhảy quá 1,2 khối một tick
			boolean yen = true, muot = true;
			double cu = MdKyLongDatGanhVom.cao(MdKyLongDatGanhVom.con(0, bao, nhip), nhip, true);
			for (int i = 0; i < bao + dot * nhip; i++) {
				int con = MdKyLongDatGanhVom.con(i, bao, nhip);
				double y = MdKyLongDatGanhVom.cao(con, nhip, i < bao + nhip);
				if (i < bao + nhip && con > MdKyLongDatGanhVom.VOM_ROI) yen &= y == cu;
				muot &= Math.abs(y - cu) <= 1.2;
				cu = y;
			}
			Kiem.dung(muc + ": dot dau vom treo yen toi luc roi that", yen, nhip);
			Kiem.dung(muc + ": vom khong nhay giat", muot, "1,2 khoi moi tick");
			int tong = MdKyLongDatGanhVom.tong(bao, dot, nhip);
			Kiem.dung(muc + ": dai 8 toi 14 giay", tong >= 160 && tong <= 280, tong / 20.0);

			// một mình, chỉ đi bộ: từ tâm cột này sang mép cột bên cạnh kịp trong một đợt
			double cach = 2 * xa * Math.sin(Math.PI / n) - che;
			Kiem.dung(muc + ": mot minh di bo kip sang cot khac", cach / DI < nhip, cach / DI + " tick, dot " + nhip);
			// một mình, không đập gì: dùng lần lượt các cột vẫn luôn còn cột cho tới hết chiêu
			Kiem.dung(muc + ": cot nguyen che dung mot dot, dot sau moi vo", MdKyLongDatGanhVom.nut(ben, ben) > 1e-6 && MdKyLongDatGanhVom.nut(MdKyLongDatGanhVom.nut(ben, ben), ben) <= 1e-6 && n >= dot, ben);
			// chọn cột vừa che mình mà đập nốt thì chỉ tốn một hai nhát, rẻ hơn cột nguyên
			double con = Math.ceil(MdKyLongDatGanhVom.nut(ben, ben) - 1e-6);
			Kiem.dung(muc + ": cot da nut re hon cot nguyen", con >= 1 && con <= 2 && con < ben, con + " nhat so voi " + ben);
			Kiem.dung(muc + ": mot minh van du dot de khuyu boss", MdKyLongDatGanhVom.canDo(n) <= dot, MdKyLongDatGanhVom.canDo(n) + " cot, " + dot + " dot");
		}
		// ghép tham số xấu nhất: cột vừa bị đồng đội đập đổ ngay trước khoá thì chạy nhanh vẫn kịp sang cột khác, hoặc tới chân boss
		double xauNhat = 2 * so("xa", "den") * Math.sin(Math.PI / so("cot", "tu")) - so("che", "tu");
		Kiem.dung("bi rut cot sat gio van kip chay", xauNhat / CHAY <= MdKyLongDatGanhVom.GIU, xauNhat / CHAY);
		Kiem.dung("het cot sat gio van kip toi chan boss", (so("xa", "den") - so("che", "tu") - 1.5) / DI <= MdKyLongDatGanhVom.GIU, MdKyLongDatGanhVom.GIU);
		Kiem.dung("trong gio khoa thi cot chua do, dung luc vom roi thi gap doi", MdKyLongDatGanhVom.giuLai(30) && !MdKyLongDatGanhVom.giuLai(31) && MdKyLongDatGanhVom.heSo(14) == 2 && MdKyLongDatGanhVom.heSo(15) == 1, "14/30");
		Kiem.dung("mot nua so cot, lam tron len", MdKyLongDatGanhVom.canDo(4) == 2 && MdKyLongDatGanhVom.canDo(5) == 3 && MdKyLongDatGanhVom.canDo(1) == 1, MdKyLongDatGanhVom.canDo(5));
		Kiem.dung("dong nguoi thi tung nhat nhe di nhung ca doi van nhanh hon", MdKyLongDatGanhVom.suc(1) == 1 && MdKyLongDatGanhVom.suc(4) < 1 && 4 * MdKyLongDatGanhVom.suc(4) > 1, MdKyLongDatGanhVom.suc(4));
		Kiem.dung("bam chuot phai khong loi hon danh day luc", MdKyLongDatGanhVom.nhat(1, true) < MdKyLongDatGanhVom.nhat(1, false), MdKyLongDatGanhVom.nhat(1, true));
		Kiem.dung("san khong co cho moc cot nao thi chan boss van che", MdKyLongDatGanhVom.nup(1, 0, new double[0][], new boolean[0], 2, 0, 0, 3) == MdKyLongDatGanhVom.DUOI_BOSS
			&& MdKyLongDatGanhVom.nup(9, 0, new double[0][], new boolean[0], 2, 0, 0, 3) == MdKyLongDatGanhVom.TRONG, 0);
		Kiem.dung("dung giua hai cot sat nhau thi tinh cot gan hon", MdKyLongDatGanhVom.nup(0.9, 0, new double[][] {{0, 0}, {1.5, 0}}, new boolean[] {true, true}, 2, 9, 9, 3) == 1, 1);
		Kiem.dung("khong con ai thi suc danh van la 1, khong chia 0", MdKyLongDatGanhVom.suc(0) == 1, MdKyLongDatGanhVom.suc(0));
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Vòm\",\"st\":13}").getAsJsonObject(), He.cua("gai"));
		Kiem.dung("tep khai du moi tham so chieu can", l.st == 13 && l.bao >= 30 && l.p.nguyen("cot") == 5 && l.p.co("dot") && l.p.co("nhip") && l.p.co("xa") && l.p.co("che") && l.p.co("ben") && l.p.co("mau_boss"), l.bao);
		Kiem.xong();
	}
}
