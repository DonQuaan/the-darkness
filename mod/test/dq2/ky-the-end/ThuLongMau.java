package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;

/** Bốn Sợi Neo: trên đảo còn neo thì yên, chỗ khác thì trúng; một mình đi bộ luôn kịp; mỗi đợt chỉ giữ được một đảo và không bao giờ hết chỗ đứng. */
public class ThuLongMau {
	/** Đi bộ và chạy nhanh, khối mỗi tick; tầm với tới mắt xích; tick hồi một nhát kiếm. */
	private static final double DI = 0.2158, CHAY = 0.2806, TAM = 2.5, HOI = 12.5;
	private static JsonObject so;

	private static double so(String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}

	/** Đi bộ thẳng từ a tới b trên trục qua tâm sân, gió thổi từ tâm ra: số tick tới nơi. Vận tốc mô phỏng như game: ma sát rồi cộng sức bước. */
	private static int diGio(double a, double b, double buoc) {
		double x = a, v = 0, suc = buoc * (1 - MdKyTheEndLongMau.MA_SAT);
		for (int u = 0; u < 400; u++) {
			if (x >= b) return u;
			double truoc = x;
			v = v * MdKyTheEndLongMau.MA_SAT + suc;
			x += v;
			if (u >= MdKyTheEndLongMau.GIO_CHO && u % MdKyTheEndLongMau.GIO_CACH == 0) v = (x - truoc) + (x < 0 ? -1 : 1) * MdKyTheEndLongMau.GIO / MdKyTheEndLongMau.MA_SAT; // lượt sau nhân ma sát
		}
		return 400;
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_the_end_long_mau");
		so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int nhip = (int) so("nhip", muc), sap = (int) so("sap", muc);
			double xa = so("xa", muc), r = so("ban_kinh", muc), mau = so("mau", muc);
			double[][] cho = {{0, xa}, {-xa, 0}, {0, -xa}, {xa, 0}};
			boolean[] con = {true, false, false, true};
			// trời sập
			Kiem.dung(muc + ": dung tren dao con neo thi yen", MdKyTheEndLongMau.dao(0, xa, cho, con, r) == 0 && MdKyTheEndLongMau.dao(xa - r, 0, cho, con, r) == 3, r);
			Kiem.dung(muc + ": dao da sap, giua san, ngoai xa deu trung", MdKyTheEndLongMau.dao(-xa, 0, cho, con, r) == -1 && MdKyTheEndLongMau.dao(0, 0, cho, con, r) == -1 && MdKyTheEndLongMau.dao(0, xa + r + 1, cho, con, r) == -1, xa);
			// đảo rơi
			Kiem.dung(muc + ": dung tren dao dang roi thi trung, buoc ra khoi vong do thi yen", MdKyTheEndLongMau.rot(0, 0, r) && MdKyTheEndLongMau.rot(r - 0.4, 0, r) && !MdKyTheEndLongMau.rot(r, 0, r), r);
			Kiem.dung(muc + ": bon dao khong chong nhau, giua san khong thuoc dao nao", xa * Math.sqrt(2) > 2 * r + 0.6 && xa > r + 0.3, xa * Math.sqrt(2));
			Kiem.dung(muc + ": nghe nhac roi moi di bo van kip khoi dao", r / DI <= MdKyTheEndLongMau.GIUC, r / DI);

			// một mình: từ đảo vừa giữ sang đảo kề bên, chém đủ nhát, vẫn trong một đợt
			double sang = (xa * Math.sqrt(2) - TAM) / DI + (Math.ceil(mau) - 1) * HOI;
			Kiem.dung(muc + ": mot minh di bo cuu duoc dao cua dot ke tiep", sang <= nhip, sang + " tick, dot " + nhip);
			// trời sập: từ giữa đảo xa nhất (đã rơi) đi bộ ngược gió qua tâm sân sang đảo đối diện
			int gio = diGio(-xa, xa - r, DI);
			Kiem.dung(muc + ": nguoc gio di bo van kip len dao xa nhat", gio <= sap, gio + " tick, co " + sap);
			double dat = MdKyTheEndLongMau.troi() * (sap - MdKyTheEndLongMau.GIO_CHO);
			Kiem.dung(muc + ": dung im o nua ngoai dao thi bi thoi roi, di nguoc gio thi giu duoc cho", dat + 1.4 > r + 0.3 && MdKyTheEndLongMau.troi() < DI * 0.5, dat);

			int tong = MdKyTheEndLongMau.tong(bao, nhip, sap);
			Kiem.dung(muc + ": dai 8 toi 14 giay", tong >= 160 && tong <= 280, tong / 20.0);
		}
		// tham số ghép xấu nhất vẫn chạy kịp
		int xau = diGio(-so("xa", "den"), so("xa", "den") - so("ban_kinh", "tu"), CHAY);
		Kiem.dung("ghep so xau nhat, chay nhanh van kip len dao", xau <= so("sap", "tu"), xau);

		// luật giữ đảo
		boolean dung = true, mot = true;
		for (int cuu = -1; cuu < 2; cuu++) for (int c = 0; c < 2; c++) {
			boolean[] k = MdKyTheEndLongMau.ketDot(true, true, cuu, c == 1);
			mot &= !(k[0] && k[1]);
			dung &= cuu < 0 ? (k[0] || k[1]) == (c == 1) : k[cuu] && !k[1 - cuu];
		}
		Kiem.dung("moi dot giu nhieu nhat mot dao, dung dao da cuu", mot && dung, "6 truong hop");
		Kiem.dung("thieu cho dat dao van khong giu dao ma", !MdKyTheEndLongMau.ketDot(false, true, -1, true)[0] && MdKyTheEndLongMau.ketDot(false, true, -1, true)[1] && !MdKyTheEndLongMau.ketDot(true, false, -1, false)[0], "1 dao");
		// chơi đủ mọi cách hai đợt: luôn còn ít nhất một đảo lúc trời sập, và nhiều nhất hai
		boolean du = true;
		for (int x = -1; x < 2; x++) for (int y = -1; y < 2; y++) {
			boolean[] p = MdKyTheEndLongMau.ketDot(true, true, x, false), q = MdKyTheEndLongMau.ketDot(true, true, y, !p[0] && !p[1]);
			int n = (p[0] ? 1 : 0) + (p[1] ? 1 : 0) + (q[0] ? 1 : 0) + (q[1] ? 1 : 0);
			du &= n >= 1 && n <= 2;
		}
		Kiem.dung("luc troi sap luon con mot hoac hai dao", du, "9 cach choi");

		Kiem.dung("hong mo thi no dau gap doi", MdKyTheEndLongMau.heSoNo(MdKyTheEndLongMau.HONG_MO) == 2 && MdKyTheEndLongMau.heSoNo(MdKyTheEndLongMau.HONG_MO + 1) == 1, MdKyTheEndLongMau.HONG_MO);
		double cao = MdKyTheEndLongMau.caoBat(MdKyTheEndLongMau.BAT);
		Kiem.dung("cot nhay dua nguoi cam kiem toi tam rong", cao + 1.62 + 3 >= MdKyTheEndLongMau.TREO + 1 && cao < 8, cao);
		Kiem.dung("dong nguoi thi tung nhat nhe di nhung ca doi van nhanh hon", MdKyTheEndLongMau.suc(1) == 1 && MdKyTheEndLongMau.suc(4) < 1 && 4 * MdKyTheEndLongMau.suc(4) > 1, MdKyTheEndLongMau.suc(4));
		// boss mất máu: không chết, không tăng ngược, không lọt dưới ngưỡng giai đoạn
		Kiem.dung("boss mat dung phan mau", Math.abs(MdKyTheEndLongMau.mauCon(1000, 1200, 0.01, 1) - 988) < 1e-3, 988);
		Kiem.dung("boss khong chet vi no hay xich", MdKyTheEndLongMau.mauCon(5, 1200, 0.01, 1) == 1 && MdKyTheEndLongMau.mauCon(5, 1200, 0.01, 0) == 1, 1);
		Kiem.dung("khong tut duoi nguong giai doan, dang duoi nguong thi khong tang nguoc", MdKyTheEndLongMau.mauCon(605, 1200, 0.01, 600) == 600 && MdKyTheEndLongMau.mauCon(590, 1200, 0.01, 600) == 590 && MdKyTheEndLongMau.mauCon(0.5f, 1200, 0.01, 1) == 0.5f, 600);
		Kiem.dung("khong con dao nao thi khong ai dung tren dao, suc khong vo khi san vang", MdKyTheEndLongMau.dao(0, 0, new double[4][2], new boolean[4], 3) == -1 && MdKyTheEndLongMau.suc(0) == 1, -1);
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Rỗng\",\"st\":13}").getAsJsonObject(), He.cua("tich"));
		boolean co = true;
		for (String k : new String[] {"nhip", "sap", "xa", "ban_kinh", "mau", "mau_boss"}) co &= l.p.co(k);
		Kiem.dung("tep khai du moi tham so chieu can", co && l.st == 13 && l.bao >= 30, l.bao);
		Kiem.xong();
	}
}
