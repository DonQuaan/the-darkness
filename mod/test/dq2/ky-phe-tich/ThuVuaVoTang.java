package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Huyệt Đúng Tên: hai mảnh bia luôn chỉ ra đúng một huyệt, vòng nổ trúng đúng chỗ, và chạy thử cả chiêu với một người đọc bia, đào, dụ boss. */
public class ThuVuaVoTang {
	private static final double CHAY = 0.25, TAY = 2.6;
	/** Số tick ngẩn ra trước khi né, số tick giữa hai nhát đánh đầy lực, số tick đọc một câu bia. */
	private static final int NGAN = 8, NHAT = 13, DOC = 14;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_phe_tich_vua_vo_tang"), so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt();
		bia();
		bien();
		Kiem.dung("riu, huyet sai va dot vo cuoi deu bao tu 24 tick", Math.min(MdKyPheTichVuaVoTang.GIO_RIU, Math.min(MdKyPheTichVuaVoTang.BAO_HUYET, MdKyPheTichVuaVoTang.VO)) >= 24, MdKyPheTichVuaVoTang.GIO_RIU);
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int nhip = (int) lay(so, "nhip", muc), n = (int) lay(so, "so", muc), tong = MdKyPheTichVuaVoTang.tong(bao, n, nhip), nhat = (int) lay(so, "nhat", muc);
			double tam = lay(so, "tam_no", muc), toc = lay(so, "toc", muc);
			Kiem.dung(muc + ": 8 toi 14 giay", tong >= 160 && tong <= 280, tong);
			Kiem.dung(muc + ": trong vong riu thi trung, buoc ra thi yen", MdKyPheTichVuaVoTang.trungVong(tam * 0.9, 0, tam) && !MdKyPheTichVuaVoTang.trungVong(0, tam + 0.1, tam), tam);
			vo(muc, tam);
			Kiem.dung(muc + ": sat boss van chay kip ra khoi vong riu", tam <= (MdKyPheTichVuaVoTang.GIO_RIU - NGAN) * CHAY, tam);
			Kiem.dung(muc + ": boss cham hon nguoi di bo", toc < 0.21, toc);
			int[] biet = {0, 0}, bua = {0, 0}, im = {0, 0};
			for (int k = 0; k < 300; k++) {
				choi(new Random(k), bao, nhip, tong, tam, toc, nhat, 2, biet);
				choi(new Random(k), bao, nhip, tong, tam, toc, nhat, 1, bua);
				choi(new Random(k), bao, nhip, tong, tam, toc, nhat, 0, im);
			}
			Kiem.dung(muc + ": mot minh biet doc bia thi chon duoc it nhat 8 phan 10", biet[0] >= 240, biet[0] + "/300");
			Kiem.dung(muc + ": mot minh vua dao vua ne, trung khong qua 1 phan 20 so luot", biet[1] * 20 <= 300, biet[1]);
			Kiem.dung(muc + ": dao bua kem han doc bia", bua[0] + 45 <= biet[0], bua[0] + " so voi " + biet[0]);
			Kiem.dung(muc + ": dung im thi an don, khong chon duoc", im[0] == 0 && im[1] >= 300, im[1]);
		}
		Kiem.gan("chon som duoc gap doi", MdKyPheTichVuaVoTang.thuong(bao, bao, 270), 2, 1e-9);
		Kiem.gan("chon sat gio duoc mot phan", MdKyPheTichVuaVoTang.thuong(270, bao, 270), 1, 1e-9);
		Kiem.dung("bao dai 90 tick van khong qua 14 giay", MdKyPheTichVuaVoTang.tong(90, 4, 53) <= 280, MdKyPheTichVuaVoTang.tong(90, 4, 53));
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Táng\",\"st\":13,\"so\":{}}").getAsJsonObject(), He.cua("tich"));
		Kiem.dung("tep khai doc duoc, bao tu 30", l.bao >= 30 && l.p.nguyen("nhat") == 2 && !l.phep, l.bao);
		Kiem.dung("chu ky cua dung con", "phe_tich_vua_vo_tang".equals(khai.get("rieng").getAsString()), khai.get("rieng"));
		Kiem.xong();
	}

	private static double lay(JsonObject so, String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static void bia() {
		boolean mot = true;
		for (int dung = 0; dung < 4; dung++) {
			int hop = 0;
			for (int h = 0; h < 4; h++) if (MdKyPheTichVuaVoTang.net(h, 0) == MdKyPheTichVuaVoTang.net(dung, 0) && MdKyPheTichVuaVoTang.net(h, 1) == MdKyPheTichVuaVoTang.net(dung, 1)) hop++;
			mot &= hop == 1;
		}
		Kiem.dung("hai manh bia chi con dung mot huyet", mot, mot);
		Set<String> cau = new HashSet<>();
		boolean ro = true;
		String[][] mau = {{"VÀNG", "XANH"}, {"TRẮNG", "ĐEN"}};
		for (int n = 0; n < 2; n++) for (int g = 0; g < 2; g++) for (int k = 0; k < 3; k++) {
			String s = MdKyPheTichVuaVoTang.loiBia(n, g, k);
			cau.add(s);
			boolean phu = s.contains("Chớ") || s.contains("không nằm") || s.contains("kẻ khác");
			ro &= s.contains(mau[n][phu ? 1 - g : g]) && !s.contains(mau[n][phu ? g : 1 - g]);
		}
		Kiem.dung("moi cau bia mot loi, noi dung mau cua huyet dung hoac loai mau kia", cau.size() == 12 && ro, cau.size());
	}

	/** Số lạ: người đứng trùng chỗ boss, sân vắng, số câu âm, quá giờ, báo trước rất dài. */
	private static void bien() {
		double[] tai = MdKyPheTichVuaVoTang.buoc(0, 0, 0.18), gan = MdKyPheTichVuaVoTang.buoc(1, 0, 0.18), xa = MdKyPheTichVuaVoTang.buoc(-3, 4, 0.2);
		Kiem.dung("boss trung cho nguoi thi dung yen, gan thi khong buoc lo", tai[0] == 0 && tai[1] == 0 && Math.abs(gan[0] - 0.1) < 1e-9 && gan[1] == 0, gan[0]);
		Kiem.dung("boss buoc dung huong, dung toc", Math.abs(xa[0] + 0.12) < 1e-9 && Math.abs(xa[1] - 0.16) < 1e-9, xa[0] + ", " + xa[1]);
		Kiem.dung("nap nang dan theo so nguoi, san vang nhu mot nguoi", MdKyPheTichVuaVoTang.suc(0) == 1 && MdKyPheTichVuaVoTang.suc(1) == 1 && MdKyPheTichVuaVoTang.suc(5) < MdKyPheTichVuaVoTang.suc(2) && MdKyPheTichVuaVoTang.suc(20) > 0, MdKyPheTichVuaVoTang.suc(5));
		Kiem.dung("so cau am van ra cau", !MdKyPheTichVuaVoTang.loiBia(0, 1, -1).isEmpty() && !MdKyPheTichVuaVoTang.loiBia(1, 0, Integer.MIN_VALUE).isEmpty(), MdKyPheTichVuaVoTang.loiBia(0, 1, -1));
		Kiem.dung("chon truoc hay sau gio van trong khoang 1 toi 2", MdKyPheTichVuaVoTang.thuong(0, 36, 270) == 2 && MdKyPheTichVuaVoTang.thuong(999, 36, 270) == 1, MdKyPheTichVuaVoTang.thuong(999, 36, 270));
		Kiem.dung("bao dai qua ca chieu van con mot nhip riu", MdKyPheTichVuaVoTang.soNhip(500, 4, 52) == 1 && MdKyPheTichVuaVoTang.soNhip(36, 0, 52) == 1, MdKyPheTichVuaVoTang.soNhip(500, 4, 52));
		Kiem.dung("het huyet thi dot vo cuoi chi con vong riu", !MdKyPheTichVuaVoTang.trungVo(6, 0, new double[] {0, 0}, 3.4, List.of()) && MdKyPheTichVuaVoTang.trungVo(0, 0, new double[] {0, 0}, 3.4, List.of()), 3.4);
	}

	private static void vo(String muc, double tam) {
		List<double[]> h = List.of(new double[] {6, 0}, new double[] {-6, 0}, new double[] {0, 6}, new double[] {0, -6});
		double[] boss = {0, 0};
		Kiem.dung(muc + ": dot vo cuoi trung canh huyet va canh boss", MdKyPheTichVuaVoTang.trungVo(6, 1, boss, tam, h) && MdKyPheTichVuaVoTang.trungVo(1, 1, boss, tam, h), tam);
		double xa = 0;
		for (double x = -9; x <= 9; x += 0.5) for (double z = -9; z <= 9; z += 0.5) xa = Math.max(xa, toiYen(new double[] {x, z}, boss, tam, h)[2]);
		Kiem.dung(muc + ": dot vo cuoi cho nao cung chay kip ra cho yen", xa <= (MdKyPheTichVuaVoTang.VO - NGAN) * CHAY, xa);
	}

	/** Chỗ yên gần nhất: {x, z, xa}. */
	private static double[] toiYen(double[] o, double[] boss, double tam, List<double[]> h) {
		for (double r = 0; r < 15; r += 0.25) for (int n = 0; n < 48; n++) {
			double x = o[0] + Math.cos(n * Math.PI / 24) * r, z = o[1] + Math.sin(n * Math.PI / 24) * r;
			if (!MdKyPheTichVuaVoTang.trungVo(x, z, boss, tam + 0.2, h)) return new double[] {x, z, r};
		}
		return new double[] {o[0], o[1], 99};
	}

	private static double[] cuc(double g, double xa) {
		return new double[] {Math.cos(g) * xa, Math.sin(g) * xa};
	}

	private static double xa(double[] a, double[] b) {
		return Math.hypot(a[0] - b[0], a[1] - b[1]);
	}

	private static void di(double[] o, double[] toi, double giu) {
		double x = toi[0] - o[0], z = toi[1] - o[1], xa = Math.hypot(x, z), b = Math.min(CHAY, xa - giu);
		if (b <= 0) return;
		o[0] += x / xa * b;
		o[1] += z / xa * b;
	}

	/** kieu: 2 đọc bia rồi mới đào, 1 đào bừa, 0 đứng im. ra: {số lượt chôn được, số lần trúng}. */
	private static void choi(Random rnd, int bao, int nhip, int tong, double tam, double toc, int canNhat, int kieu, int[] ra) {
		double goc0 = rnd.nextDouble() * 7;
		int dung = rnd.nextInt(4), khe = rnd.nextInt(4), cach = 1 + rnd.nextInt(3), het = -1, nhat = 0, tay = 0, dich = -1, doc = 0, nghi = 0;
		List<Integer> ma = new ArrayList<>(List.of(0, 1, 2, 3));
		double[][] h = new double[4][];
		for (int k = 0; k < 4; k++) h[ma.remove(rnd.nextInt(ma.size()))] = cuc(MdKyPheTichVuaVoTang.gocHuyet(goc0, k), MdKyPheTichVuaVoTang.XA_HUYET);
		double[][] bia = {cuc(MdKyPheTichVuaVoTang.gocBia(goc0, khe), MdKyPheTichVuaVoTang.XA_BIA), cuc(MdKyPheTichVuaVoTang.gocBia(goc0, khe + cach), MdKyPheTichVuaVoTang.XA_BIA)};
		double[] boss = {0, 0}, o = cuc(rnd.nextDouble() * 7, 3 + rnd.nextDouble() * 4);
		boolean mo = false;
		boolean[] vo = new boolean[4];
		if (kieu == 0) doc = 2;
		for (int i = 0; i < tong; i++) {
			// người chơi
			int j = i < bao ? -1 : i - bao >= tong - bao - MdKyPheTichVuaVoTang.VO ? nhip : (i - bao) % nhip;
			boolean gio = j >= nhip - MdKyPheTichVuaVoTang.GIO_RIU, cuoi = j == nhip;
			List<double[]> con = new ArrayList<>();
			if (cuoi) for (int k = 0; k < 4; k++) if (!vo[k]) con.add(h[k]);
			if (het >= 0) con.add(h[dich]);
			boolean nguy = (gio || het >= 0) && MdKyPheTichVuaVoTang.trungVo(o[0], o[1], gio ? boss : new double[] {99, 99}, tam + 0.2, con);
			int tu = gio ? cuoi ? i - (tong - MdKyPheTichVuaVoTang.VO) : j - nhip + MdKyPheTichVuaVoTang.GIO_RIU : 99;
			if (kieu > 0 && nguy && tu >= NGAN) {
				double[] y = toiYen(o, gio ? boss : new double[] {99, 99}, tam, con);
				di(o, y, 0);
			} else if (kieu > 0 && i >= NGAN && nghi-- <= 0) {
				double[] cu = o.clone();
				if (kieu == 2 && doc < 2) {
					double[] b = doc == 0 && xa(o, bia[0]) > xa(o, bia[1]) ? bia[1] : bia[0];
					if (doc == 1) b = bia[0] == null ? bia[1] : bia[0];
					di(o, b, MdKyPheTichVuaVoTang.DOC - 0.3);
					if (i >= 4 && xa(o, b) < MdKyPheTichVuaVoTang.DOC) {
						if (b == bia[0]) bia[0] = null;
						else bia[1] = bia[0];
						doc++;
						nghi = DOC;
					}
				} else if (!mo && het < 0) {
					if (dich < 0) {
						dich = dung;
						if (kieu == 1) do dich = rnd.nextInt(4); while (vo[dich]);
					}
					di(o, h[dich], TAY - 0.4);
					if (i >= 14 && xa(o, h[dich]) <= TAY && i >= tay) {
						tay = i + NHAT;
						if (++nhat >= canNhat) {
							nhat = 0;
							if (dich == dung) mo = true;
							else het = i + MdKyPheTichVuaVoTang.BAO_HUYET;
						}
					}
				} else if (mo) { // đứng phía sau huyệt, thẳng hàng với boss
					double k = xa(h[dung], boss);
					if (k > 0.1) di(o, new double[] {h[dung][0] + (h[dung][0] - boss[0]) / k * 2.4, h[dung][1] + (h[dung][1] - boss[1]) / k * 2.4}, 0.1);
				}
				if ((gio && tu >= NGAN || het >= 0) && MdKyPheTichVuaVoTang.trungVo(o[0], o[1], gio ? boss : new double[] {99, 99}, tam + 0.2, con)) o = cu; // không tự bước vào vòng đỏ
			}
			// boss
			if (het == i) {
				if (MdKyPheTichVuaVoTang.trungVong(o[0] - h[dich][0], o[1] - h[dich][1], MdKyPheTichVuaVoTang.NO_HUYET)) ra[1]++;
				vo[dich] = true;
				het = dich = -1;
			}
			if (mo && MdKyPheTichVuaVoTang.sup(boss[0] - h[dung][0], boss[1] - h[dung][1])) {
				ra[0]++;
				return;
			}
			if (i < bao) continue;
			if (!cuoi && MdKyPheTichVuaVoTang.dangBuoc(j, nhip)) {
				double[] b = MdKyPheTichVuaVoTang.buoc(o[0] - boss[0], o[1] - boss[1], toc);
				boss[0] += b[0];
				boss[1] += b[1];
			}
			if (j == nhip - 1 && MdKyPheTichVuaVoTang.trungVong(o[0] - boss[0], o[1] - boss[1], tam)) ra[1]++;
			if (i == tong - 1) {
				con.clear();
				for (int k = 0; k < 4; k++) if (!vo[k]) con.add(h[k]);
				if (MdKyPheTichVuaVoTang.trungVo(o[0], o[1], boss, tam, con)) ra[1]++;
			}
		}
	}
}
