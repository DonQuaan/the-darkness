package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;

/** Mặt Đồng Hồ Nắng: bóng che đúng chỗ, giờ nổ đúng múi, vặn kim thì né được; và chạy thử cả chiêu với một người đi theo bóng. */
public class ThuNhatQuy {
	private static final double CHAY = 0.26, XA_BOSS = 7, THAN_BOSS = 0.42;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_sa_mac_nhat_quy"), so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt();
		kim();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int nhip = (int) lay(so, "nhip", muc), nac = (int) lay(so, "nac", muc);
			double rong = lay(so, "rong", muc), troi = MdKySaMacNhatQuy.GIO / nhip;
			int dai = bao + MdKySaMacNhatQuy.DOT * nhip + MdKySaMacNhatQuy.KET;
			Kiem.dung(muc + ": ca chieu 8 toi 14 giay", dai >= 160 && dai <= 280, dai);
			Kiem.dung(muc + ": van het nac van kip quay xong truoc gio diem", nac * MdKySaMacNhatQuy.GIO / MdKySaMacNhatQuy.QUAY <= MdKySaMacNhatQuy.KHOA, nac);
			hinhHoc(muc, rong);
			for (int thu = 0; thu < MdKySaMacNhatQuy.DOT; thu++) ne(muc, thu, rong, nac);
			for (int chieu = -1; chieu <= 1; chieu += 2) {
				int[] gioi = chay(nhip, nac, rong, chieu, 2), theo = chay(nhip, nac, rong, chieu, 1), im = chay(nhip, nac, rong, chieu, 0);
				Kiem.dung(muc + ", chieu " + chieu + ": mot minh van chot theo chieu troi thi phu duoc boss, khong trung gi", gioi[0] > 0 && gioi[1] == 0 && gioi[2] == 0, "phu o dot " + gioi[0] + ", bong " + gioi[1] + ", no " + gioi[2]);
				Kiem.dung(muc + ", chieu " + chieu + ": keo bong lui moi dot thi ne het", theo[0] == 0 && theo[1] == 0 && theo[2] == 0, "bong " + theo[1] + ", no " + theo[2]);
				int[] mep = chay(nhip, nac, rong, chieu, 3);
				Kiem.dung(muc + ", chieu " + chieu + ": khong cham duoc chot thi bam mep sau cua bong van song", mep[0] == 0 && mep[1] == 0 && mep[2] == 0, "bong " + mep[1] + ", no " + mep[2]);
				Kiem.dung(muc + ", chieu " + chieu + ": di theo bong ma khong van thi dot nao cung no trung, boss khong tu bi phu", im[0] == 0 && im[2] == MdKySaMacNhatQuy.DOT, im[2]);
			}
			Kiem.dung(muc + ": mot dot troi dung mot gio", Math.abs(troi * nhip - 30) < 1e-9, troi);
		}
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Quỹ\",\"st\":13,\"so\":{}}").getAsJsonObject(), He.cua("quang"));
		Kiem.dung("tep khai doc duoc, bao tu 30", l.bao >= 30 && l.p.nguyen("nac") == 2, l.bao);
		Kiem.dung("chu ky cua dung con", "sa_mac_nhat_quy".equals(khai.get("rieng").getAsString()), khai.get("rieng"));
		Kiem.xong();
	}

	private static double lay(JsonObject so, String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static double cos(double g) {
		return Math.cos(Math.toRadians(g));
	}

	private static double sin(double g) {
		return Math.sin(Math.toRadians(g));
	}

	private static void kim() {
		MdKySaMacNhatQuy.Kim k = new MdKySaMacNhatQuy.Kim();
		k.nac = 2;
		boolean ba = k.van(1) & k.van(1) & !k.van(1);
		double toi = k.toi(0.5, 60);
		for (int i = 0; i < 60; i++) k.tick(0.5);
		Kiem.dung("het nac thi khong van duoc nua", ba, k.nac);
		Kiem.gan("hai nac cong mot gio troi la ba gio", k.u, 90, 1e-6);
		Kiem.gan("doan truoc dung cho bong se toi", toi, k.u, 1e-6);
		k.nac = 1;
		k.van(-1);
		for (int i = 0; i < 60; i++) k.tick(0.5);
		Kiem.gan("keo lui mot nac thi bong ve lai cho cu", k.u, 90, 1e-6);
		Kiem.dung("hai dot dau no mot gio, hai dot cuoi no hai gio", MdKySaMacNhatQuy.gioNo(0, 1).length == 1 && MdKySaMacNhatQuy.gioNo(60.0001, 2)[1] == 120, MdKySaMacNhatQuy.gioNo(60.0001, 2)[0]);
		int phoi = 0;
		for (int i = 0; i < 19; i++) phoi = MdKySaMacNhatQuy.phoi(phoi, false);
		Kiem.dung("chay ngang nang duoi mot giay thi chua bong, vao bong thi nguoi nhanh", phoi < MdKySaMacNhatQuy.PHOI && MdKySaMacNhatQuy.phoi(phoi, true) == 16 && MdKySaMacNhatQuy.phoi(1, true) == 0, phoi);
	}

	private static void hinhHoc(String muc, double rong) {
		boolean che = true, ho = true;
		for (int thu = 0; thu < MdKySaMacNhatQuy.DOT; thu++) for (double g = 0; g < 360; g += 15) {
			double dai = MdKySaMacNhatQuy.daiBong(thu);
			for (double xa = 1.6; xa < dai; xa += 0.4) {
				che &= MdKySaMacNhatQuy.trongBong(cos(g) * xa, sin(g) * xa, g, dai, rong, MdKySaMacNhatQuy.THAN);
				double x = cos(g) * xa - sin(g) * (rong + 0.5), z = sin(g) * xa + cos(g) * (rong + 0.5);
				ho &= !MdKySaMacNhatQuy.trongBong(x, z, g, dai, rong, MdKySaMacNhatQuy.THAN) && !MdKySaMacNhatQuy.trongBong(-cos(g) * xa, -sin(g) * xa, g, dai, rong, MdKySaMacNhatQuy.THAN);
			}
			ho &= !MdKySaMacNhatQuy.trongBong(0.3, 0, g, dai, rong, MdKySaMacNhatQuy.THAN) && !MdKySaMacNhatQuy.trongBong(cos(g) * (dai + 1), sin(g) * (dai + 1), g, dai, rong, MdKySaMacNhatQuy.THAN);
		}
		Kiem.dung(muc + ": dung doc bong thi duoc che", che, rong);
		Kiem.dung(muc + ": lech ra ngoai, phia sau kim, sat chan kim, qua dau bong thi bi nang", ho, rong);
		Kiem.dung(muc + ": giua mui gio thi trung, sang mui ben hay ra ngoai mat so thi yen", MdKySaMacNhatQuy.trongGio(cos(170) * 5, sin(170) * 5, -190) && !MdKySaMacNhatQuy.trongGio(cos(186) * 5, sin(186) * 5, 170) && !MdKySaMacNhatQuy.trongGio(13, 0, 0), 30);
		Kiem.dung(muc + ": dot cuoi bong van voi toi boss", MdKySaMacNhatQuy.trongBong(XA_BOSS, 0, 0, MdKySaMacNhatQuy.daiBong(3), rong, THAN_BOSS), MdKySaMacNhatQuy.daiBong(3));
	}

	/** Không vặn thì giữa bóng trúng; ở mỗi đợt đều có cách vặn (kể cả chỉ một nấc) mà giữa bóng vừa mát vừa yên. */
	private static void ne(String muc, int thu, double rong, int nac) {
		double[] no = MdKySaMacNhatQuy.gioNo(30 * thu, thu);
		double cuoi = 30 * (thu + 1), dai = MdKySaMacNhatQuy.daiBong(thu);
		boolean dungIm = true, lui = true, het = true;
		for (double xa = 2; xa <= dai; xa += 0.5) {
			dungIm &= no(cos(cuoi) * xa, sin(cuoi) * xa, no);
			lui &= !no(cos(cuoi - 30) * xa, sin(cuoi - 30) * xa, no);
			het &= !no(cos(cuoi + 30 * nac) * xa, sin(cuoi + 30 * nac) * xa, no);
		}
		Kiem.dung(muc + ", dot " + thu + ": khong van thi giua bong bi no", dungIm, cuoi);
		Kiem.dung(muc + ", dot " + thu + ": lui mot nac hay day het nac thi giua bong yen", lui && het, no.length);
	}

	private static boolean no(double x, double z, double[] no) {
		for (double g : no) if (MdKySaMacNhatQuy.trongGio(x, z, g)) return true;
		return false;
	}

	/** kieu: 0 chỉ đi theo bóng, 1 mỗi đợt kéo lui một nấc, 2 đẩy tới cho phủ lên boss, 3 không vặn mà đi lệch về mép sau của bóng. Trả {đợt phủ được boss, số lần bỏng, số lần trúng giờ nổ}. */
	private static int[] chay(int nhip, int nac, double rong, int chieu, int kieu) {
		MdKySaMacNhatQuy.Kim k = new MdKySaMacNhatQuy.Kim();
		double troi = MdKySaMacNhatQuy.GIO / nhip, x = 3.4, z = 0;
		int phoi = 0, phu = 0, bong = 0, trung = 0, hoi = 0;
		double[] no = new double[0];
		for (int i = 0; i < MdKySaMacNhatQuy.DOT * nhip; i++) {
			int thu = i / nhip, m = i % nhip;
			double dai = MdKySaMacNhatQuy.daiBong(thu);
			if (m == 0) {
				k.nac = nac;
				no = MdKySaMacNhatQuy.gioNo(k.u, thu);
			}
			if (hoi > 0) hoi--;
			boolean muonVan = kieu == 1 ? k.nac == nac : kieu == 2 && k.toi(troi, nhip - m) < 179;
			if (muonVan && m >= 4 && m < nhip - MdKySaMacNhatQuy.KHOA && hoi == 0 && Math.hypot(x, z) < 3.8 && k.van(kieu == 1 ? -1 : 1)) hoi = 13; // hồi đòn kiếm
			k.tick(troi);
			double g = chieu * k.u, dung = kieu == 3 ? g - chieu * 19 : g, tx = cos(dung) * 3.4 - x, tz = sin(dung) * 3.4 - z, xa = Math.hypot(tx, tz);
			if (xa > 1e-6) {
				x += tx / xa * Math.min(CHAY, xa);
				z += tz / xa * Math.min(CHAY, xa);
			}
			phu = MdKySaMacNhatQuy.trongBong(-XA_BOSS, 0, g, dai, rong, THAN_BOSS) ? phu + 1 : 0;
			if (phu >= MdKySaMacNhatQuy.GIU) return new int[] {thu + 1, bong, trung};
			phoi = MdKySaMacNhatQuy.phoi(phoi, MdKySaMacNhatQuy.trongBong(x, z, g, dai, rong, MdKySaMacNhatQuy.THAN));
			if (phoi >= MdKySaMacNhatQuy.PHOI) {
				phoi = 0;
				bong++;
			}
			if (m == nhip - 1) for (double u : no) if (MdKySaMacNhatQuy.trongGio(x, z, chieu * u)) trung++;
		}
		return new int[] {0, bong, trung};
	}
}
