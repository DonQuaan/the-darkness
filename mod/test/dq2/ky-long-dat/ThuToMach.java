package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.Random;

/** Tổ Mạch: trên vệt đỏ thì trúng, giữa hai vệt thì yên; cắt kiểu gì cũng còn sàn lành và một mình đi bộ vẫn kịp tới đó. */
public class ThuToMach {
	private static final double DI = 0.2158, GOC = 0.7;
	private static JsonObject so;

	private static double so(String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}

	/** Điểm cách tim r, lệch trục mạch k một góc bằng phan của nửa múi. */
	private static double[] diem(int k, int n, double r, double phan) {
		double g = MdKyLongDatToMach.truc(k, n, GOC) + phan * Math.PI / n;
		return new double[] {Math.cos(g) * r, Math.sin(g) * r};
	}

	private static boolean sut(double x, double z, boolean[] song, int n, double dai) {
		for (int k = 0; k < n; k++) if (!song[k] && MdKyLongDatToMach.trongMui(x, z, k, n, GOC, dai)) return true;
		return false;
	}

	private static boolean vet(double x, double z, boolean[] song, int n, double rong, double dai) {
		for (int k = 0; k < n; k++) if (song[k] && MdKyLongDatToMach.trongVet(x, z, k, n, GOC, rong, dai)) return true;
		return false;
	}

	/** Quãng ngắn nhất từ (x, z) tới chỗ yên bên trong sân (cách tim dưới dai), chừa 0,2 khối quanh người. */
	private static double toiChoYen(double x, double z, boolean[] song, int n, double rong, double dai, boolean coVet) {
		for (double r = 0; r < dai; r += 0.25) for (int i = 0; i < 48; i++) {
			double g = i * Math.PI / 24, u = x + Math.cos(g) * r, v = z + Math.sin(g) * r;
			if (Math.hypot(u, v) < dai && !sut(u, v, song, n, dai) && !(coVet && vet(u, v, song, n, rong + 0.2, dai))) return r;
		}
		return 99;
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_long_dat_to_mach");
		so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int n = (int) so("mach", muc), dap = (int) so("dap", muc), nhip = (int) so("nhip", muc);
			double rong = so("rong", muc), dai = so("dai", muc);
			boolean[] du = new boolean[n];
			java.util.Arrays.fill(du, true);

			double[] tren = diem(1, n, dai * 0.6, 0), giua = diem(1, n, dai * 0.6, 1);
			Kiem.dung(muc + ": dung tren vet thi trung", vet(tren[0], tren[1], du, n, rong, dai), rong);
			Kiem.dung(muc + ": dung giua hai vet thi yen du moi mach cung phun", !vet(giua[0], giua[1], du, n, rong, dai), dai * 0.6);
			double[] ngoai = diem(1, n, dai + 1, 0);
			Kiem.dung(muc + ": qua dau vet thi yen", !vet(ngoai[0], ngoai[1], du, n, rong, dai), dai + 1);

			boolean[] mot = du.clone();
			mot[2] = false;
			double[] trong = diem(2, n, dai * 0.5, 0.5), canh = diem(3, n, dai * 0.5, -0.5), sat = diem(2, n, 2.5, 0);
			Kiem.dung(muc + ": mach dut thi mui ay sut, mui ben canh va san sat tim van lanh", sut(trong[0], trong[1], mot, n, dai) && !sut(canh[0], canh[1], mot, n, dai) && !sut(sat[0], sat[1], mot, n, dai), dai);
			boolean chia = true;
			int kin = 0;
			for (int i = 0; i < 720; i++) {
				double x = Math.cos(i * Math.PI / 360) * dai * 0.7, z = Math.sin(i * Math.PI / 360) * dai * 0.7;
				int dem = 0;
				for (int k = 0; k < n; k++) if (MdKyLongDatToMach.trongMui(x, z, k, n, GOC, dai)) dem++;
				chia &= dem <= 1;
				kin += dem;
			}
			Kiem.dung(muc + ": cac mui phu kin vong ma khong chong len nhau", chia && kin >= 720 - 2 * n, kin);

			// người vừa đập đứt đứng quanh nút (tay với 3 khối) đi bộ kịp ra sàn lành trước khi sụt và ăn đòn, kể cả khi mọi múi khác cắt được đều đã sụt
			boolean[] it = new boolean[n];
			it[n / 2] = it[n / 2 + 1] = true;
			double xa = 0;
			for (double dx = -3; dx <= 3; dx += 0.5) for (double dz = -3; dz <= 3; dz += 0.5) {
				if (Math.hypot(dx, dz) > 3) continue;
				double[] nut = diem(0, n, MdKyLongDatToMach.NUT, 0);
				xa = Math.max(xa, toiChoYen(nut[0] + dx, nut[1] + dz, it, n, rong, dai, false));
			}
			Kiem.dung(muc + ": dap xong di bo kip ra san lanh", xa / DI <= MdKyLongDatToMach.SUT_BAO + MdKyLongDatToMach.SUT_CHO, xa / DI + " tick");

			// nhịp cuối: thử mọi kiểu cắt chưa đủ để boss quỵ; từ bất cứ chỗ sàn lành nào cũng đi bộ kịp tới khe giữa hai vệt
			double te = 0;
			for (int m = 0; m < 1 << n; m++) {
				if (Integer.bitCount(m) >= MdKyLongDatToMach.canCat(n)) continue;
				boolean[] song = new boolean[n];
				for (int k = 0; k < n; k++) song[k] = (m >> k & 1) == 0;
				for (double r = 3.5; r < dai - 0.5; r += 1.5) for (int i = 0; i < 36; i++) {
					double x = Math.cos(i * Math.PI / 18) * r, z = Math.sin(i * Math.PI / 18) * r;
					if (!sut(x, z, song, n, dai)) te = Math.max(te, toiChoYen(x, z, song, n, rong, dai, true));
				}
			}
			Kiem.dung(muc + ": nhip cuoi luon co khe dung va di bo kip", te / DI < nhip, te / DI + " tick, nhip " + nhip);

			int tong = MdKyLongDatToMach.tong(bao, dap, nhip);
			Kiem.dung(muc + ": dai 8 toi 14 giay, moi vet bao tren 24 tick", tong >= 160 && tong <= 280 && nhip >= 24, tong / 20.0);
			Kiem.dung(muc + ": boss khong hoi qua so mau mot mach dut dung luc do", so("hoi", muc) <= 2 * so("mau_boss", muc), so("hoi", muc));
		}

		boolean dung = true;
		Random r = new Random(7);
		for (int lan = 0; lan < 2000; lan++) {
			int n = 5 + r.nextInt(4), con = 0;
			boolean[] song = new boolean[n], truoc = new boolean[n];
			for (int k = 0; k < n; k++) if (song[k] = r.nextBoolean()) con++;
			if (con < 2) continue;
			truoc[r.nextInt(n)] = true;
			int so = MdKyLongDatToMach.soDo(r.nextInt(6), 6, con), ra = 0;
			boolean[] kq = MdKyLongDatToMach.chonDo(song, truoc, so, r::nextInt);
			boolean lai = false;
			for (int k = 0; k < n; k++) {
				if (kq[k]) ra++;
				dung &= !kq[k] || song[k];
				lai |= kq[k] && truoc[k];
			}
			dung &= ra == so && (!lai || so == con);
		}
		Kiem.dung("mach do: dung so, chi mach con song, khong lap lai khi con mach khac", dung, "2000 lan");
		Kiem.dung("nhip dau mot mach, sau hai mach, nhip cuoi het", MdKyLongDatToMach.soDo(0, 5, 6) == 1 && MdKyLongDatToMach.soDo(2, 5, 6) == 2 && MdKyLongDatToMach.soDo(4, 5, 6) == 6 && MdKyLongDatToMach.soDo(3, 5, 2) == 1, "1, 2, 6");
		Kiem.dung("luon con hai mach, can cat khong qua muc cat duoc", MdKyLongDatToMach.catHet(5) == 3 && MdKyLongDatToMach.canCat(5) == 3 && MdKyLongDatToMach.canCat(6) == 3 && MdKyLongDatToMach.catHet(8) == 6 && MdKyLongDatToMach.canCat(8) == 4, "5, 6, 8");
		boolean quy = true;
		for (int n = 5; n <= 8; n++) {
			int can = MdKyLongDatToMach.canCat(n), het = MdKyLongDatToMach.catHet(n);
			quy &= MdKyLongDatToMach.duQuy(can, n, true) && !MdKyLongDatToMach.duQuy(can - 1, n, true) && !MdKyLongDatToMach.duQuy(0, n, true);
			quy &= MdKyLongDatToMach.duQuy(het, n, false) && !MdKyLongDatToMach.duQuy(het - 1, n, false);
		}
		Kiem.dung("nhip cuoi du nua so mach la quy ngay, nhip truoc thi phai cat het muc", quy, "5 toi 8 mach");
		Kiem.dung("khong con mach nao thi khong chon mach do", java.util.stream.IntStream.range(0, 5).noneMatch(k -> MdKyLongDatToMach.chonDo(new boolean[5], new boolean[5], 1, x -> 0)[k]), 0);
		int lan = 0;
		for (int d = 1; d <= 60; d++) if (MdKyLongDatToMach.anSut(d)) lan++;
		Kiem.dung("chay bang qua cho sut khong sao, dung li thi mat mau moi giay", !MdKyLongDatToMach.anSut(9) && MdKyLongDatToMach.anSut(10) && !MdKyLongDatToMach.anSut(11) && MdKyLongDatToMach.anSut(30) && lan == 3, lan);
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Mẫu\",\"st\":13}").getAsJsonObject(), He.cua("gai"));
		Kiem.dung("tep khai du moi tham so chieu can", l.st == 13 && l.bao >= 30 && l.p.nguyen("mach") == 6 && l.p.co("dap") && l.p.co("nhip") && l.p.co("rong") && l.p.co("dai") && l.p.co("ben") && l.p.co("mau_boss") && l.p.co("hoi"), l.bao);
		Kiem.xong();
	}
}
