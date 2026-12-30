package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;

/** Lửa nước: đứng đúng bệ thì yên, đứng sai thì trúng, ở mọi mức tham số; hai đợt liền khác màu; một người luôn kịp đổi bệ. */
public class ThuLuaNuoc {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "lua_nuoc");
		JsonObject so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int soBe = so.getAsJsonObject("so").get(muc).getAsInt();
			int dot = so.getAsJsonObject("dot").get(muc).getAsInt();
			mau(muc, dot);
			for (double goc : new double[] {0, 17, 45, 91}) {
				sanDat(muc + " goc " + (int) goc, soBe, goc, bao);
				noi(muc + " goc " + (int) goc, soBe, goc);
			}
		}
		beMotCai();
		chu();
		bao(bao);
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":9,\"so\":{\"dot\":9,\"so\":1}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("tham so bi ep vao khoang", l.p.nguyen("dot") == 4 && l.p.nguyen("so") == 2 && l.st == 9 && l.bao >= 24, l.bao);
		Kiem.xong();
	}

	private static void mau(String muc, int dot) {
		for (boolean dau : new boolean[] {true, false}) {
			boolean khac = MdLuaNuoc.mauNen(0, dau) == dau;
			for (int i = 1; i < dot; i++) khac &= MdLuaNuoc.mauNen(i, dau) != MdLuaNuoc.mauNen(i - 1, dau);
			Kiem.dung(muc + ": hai dot lien khac mau", khac, dot + " dot, dau " + dau);
		}
	}

	private static double[][] dung(int soBe, double goc, double nuaBoss) {
		double[][] lech = MdLuaNuoc.raiBe(soBe, MdLuaNuoc.banKinhRai(soBe, nuaBoss), goc);
		double[][] be = new double[lech.length][];
		for (int i = 0; i < be.length; i++) be[i] = new double[] {lech[i][0], 64, lech[i][1]};
		return be;
	}

	private static void sanDat(String y, int soBe, double goc, int bao) {
		double[][] be = dung(soBe, goc, 0.7);
		Kiem.dung(y + ": du so be moi mau", be.length == 2 * soBe, be.length);
		boolean dungThiYen = true, saiThiTrung = true, tachNhau = true, kipDoi = true;
		for (int i = 0; i < be.length; i++) {
			double x = be[i][0], z = be[i][2];
			for (boolean nenDo : new boolean[] {true, false}) {
				boolean phai = MdLuaNuoc.laDo(i) != nenDo;
				// giữa bệ, mép bệ, và đang nhảy trên bệ
				for (double[] p : new double[][] {{0, 0, 0}, {1.3, 0, -1.3}, {0, 1.25, 0}}) {
					boolean trung = MdLuaNuoc.trung(x + p[0], 64 + p[1], z + p[2], be, nenDo, false);
					if (phai) dungThiYen &= !trung;
					else if (p[0] == 0) saiThiTrung &= trung;
				}
				// đang đứng ở bệ nào cũng kịp tới một bệ đúng trong thời gian báo gốc
				kipDoi &= MdLuaNuoc.tickCan(MdLuaNuoc.canDi(x, 64, z, be, nenDo, false), false) <= bao;
			}
			for (int j = 0; j < i; j++) tachNhau &= MdLuaNuoc.tach(x - be[j][0], 0, z - be[j][2], false);
		}
		Kiem.dung(y + ": dung be thi yen", dungThiYen, soBe);
		Kiem.dung(y + ": sai be thi trung", saiThiTrung, soBe);
		Kiem.dung(y + ": hai be khong de len nhau", tachNhau, soBe);
		Kiem.dung(y + ": doi be kip trong " + bao + " tick", kipDoi, soBe);
		for (boolean nenDo : new boolean[] {true, false}) {
			Kiem.dung(y + ": dung sat boss thi trung", MdLuaNuoc.trung(0, 64, 0, be, nenDo, false), nenDo);
			// đứng ở chỗ boss, kể cả đang lội nước: số tick báo thật của đợt đủ để tới bệ đúng
			for (boolean uot : new boolean[] {false, true}) {
				int can = MdLuaNuoc.tickCan(MdLuaNuoc.canDi(0, 64, 0, be, nenDo, false), uot);
				Kiem.dung(y + ": mot minh tu cho boss van kip", can <= MdLuaNuoc.baoDot(bao, can), can);
			}
		}
	}

	private static void noi(String y, int soBe, double goc) {
		double[][] be = dung(soBe, goc, 0.7);
		boolean dungThiYen = true, saiThiTrung = true, lechCaoThiTrung = true, tachNhau = true;
		for (int i = 0; i < be.length; i++) {
			double x = be[i][0], z = be[i][2];
			for (boolean nenDo : new boolean[] {true, false}) {
				if (MdLuaNuoc.laDo(i) != nenDo) {
					dungThiYen &= !MdLuaNuoc.trung(x, 65.5, z, be, nenDo, true); // cách tâm bệ 1,5 khối theo chiều đứng
					lechCaoThiTrung &= MdLuaNuoc.trung(x, 66.5, z, be, nenDo, true) && MdLuaNuoc.trung(x, 61.5, z, be, nenDo, true);
				} else saiThiTrung &= MdLuaNuoc.trung(x, 64, z, be, nenDo, true);
			}
			for (int j = 0; j < i; j++) tachNhau &= MdLuaNuoc.tach(x - be[j][0], 0, z - be[j][2], true);
		}
		Kiem.dung(y + " (boi): dung be thi yen", dungThiYen, soBe);
		Kiem.dung(y + " (boi): sai mau thi trung", saiThiTrung, soBe);
		Kiem.dung(y + " (boi): boi lech do cao thi trung", lechCaoThiTrung, soBe);
		Kiem.dung(y + " (boi): hai be khong chong nhau", tachNhau, soBe);
	}

	private static void beMotCai() {
		double[][] be = {{0, 64, 0}, {8, 64, 0}}; // bệ 0 đỏ, bệ 1 xanh
		Kiem.dung("nen do: be do trung, be xanh yen", MdLuaNuoc.trung(0, 64, 0, be, true, false) && !MdLuaNuoc.trung(8, 64, 0, be, true, false), "do");
		Kiem.dung("nen bang: be xanh trung, be do yen", MdLuaNuoc.trung(8, 64, 0, be, false, false) && !MdLuaNuoc.trung(0, 64, 0, be, false, false), "bang");
		Kiem.dung("lo lung cao tren be thi trung", MdLuaNuoc.trung(8, 67, 0, be, true, false), 3);
		Kiem.dung("canh mep be thi trung", MdLuaNuoc.trung(8 + 1.6, 64, 0, be, true, false), 1.6);
		Kiem.gan("quang toi mep be xanh", MdLuaNuoc.canDi(0, 64, 0, be, true, false), 8 - MdLuaNuoc.NUA, 1e-9);
	}

	/** Chữ báo nói đúng màu bệ cần tới, boss bơi thì bảo bơi. */
	private static void chu() {
		for (boolean cau : new boolean[] {false, true}) {
			String doRuc = MdLuaNuoc.loiBao(true, cau), bang = MdLuaNuoc.loiBao(false, cau);
			Kiem.dung("nen do chi sang be xanh", doRuc.contains("XANH") && !doRuc.contains("ĐỎ!"), doRuc);
			Kiem.dung("nen bang chi sang be do", bang.contains("ĐỎ") && !bang.contains("XANH"), bang);
			Kiem.dung("boi thi bao boi", doRuc.contains("bơi") == cau && bang.contains("bơi") == cau, doRuc);
		}
	}

	private static void bao(int bao) {
		Kiem.dung("dung gan thi giu so bao goc", MdLuaNuoc.baoDot(bao, MdLuaNuoc.tickCan(1, false)) == bao, bao);
		int xa = MdLuaNuoc.baoDot(bao, MdLuaNuoc.tickCan(12, false));
		Kiem.dung("dung xa thi bao lau hon va van du di", xa > bao && (xa - 10) * 0.216 >= 12, xa);
		Kiem.dung("loi nuoc can lau hon di bo", MdLuaNuoc.tickCan(6, true) > MdLuaNuoc.tickCan(6, false), MdLuaNuoc.tickCan(6, true));
		Kiem.dung("bao co tran", MdLuaNuoc.baoDot(bao, 100000) == bao + MdLuaNuoc.BAO_THEM, bao + MdLuaNuoc.BAO_THEM);
	}
}
