package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;

/** Hiện sau lưng: đứng yên thì dính, chạy vòng hoặc bước khỏi tầm thì thoát, đủ giờ để làm việc đó, ở mọi mức tham số. */
public class ThuHienSauLung {
	/** Khối đi bộ được mỗi tick và số tick dành cho người chơi nhìn ra khói. */
	private static final double DI_BO = 4.317 / 20;
	private static final int PHAN_XA = 10;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "hien_sau_lung");
		LuotChieu goc = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\"}").getAsJsonObject(), He.cua("tro"));

		// chỗ hiện nằm đúng sau lưng, ở mọi hướng nhìn: yaw 0 là nhìn về nam (+z), yaw 90 là nhìn về tây (-x)
		double[] nam = MdHienSauLung.sauLung(10, 20, 0, MdHienSauLung.SAU);
		double[] tay = MdHienSauLung.sauLung(10, 20, 90, MdHienSauLung.SAU);
		Kiem.dung("nhin nam thi khoi o phia bac", Math.abs(nam[0] - 10) < 1e-9 && Math.abs(nam[1] - 17.5) < 1e-9, nam[0] + " " + nam[1]);
		Kiem.dung("nhin tay thi khoi o phia dong", Math.abs(tay[0] - 12.5) < 1e-9 && Math.abs(tay[1] - 20) < 1e-9, tay[0] + " " + tay[1]);

		boolean sau = true;
		for (int yaw = -180; yaw < 180; yaw += 15) {
			double nx = -Math.sin(Math.toRadians(yaw)), nz = Math.cos(Math.toRadians(yaw));
			for (int k = 0; k < MdHienSauLung.SO_CHO_THU; k++) {
				double[] s = MdHienSauLung.sauLung(0, 0, yaw + MdHienSauLung.gocThu(k), MdHienSauLung.SAU);
				sau &= s[0] * nx + s[1] * nz < 0;
			}
		}
		Kiem.dung("moi cho thu deu o phia sau lung", sau, MdHienSauLung.SO_CHO_THU);
		Kiem.dung("cho thu dau tien la thang sau lung", MdHienSauLung.gocThu(0) == 0 && MdHienSauLung.gocThu(1) == -MdHienSauLung.gocThu(2), MdHienSauLung.gocThu(1));

		for (String muc : new String[] {"tu", "mac", "den"}) {
			double tam = khai.getAsJsonObject("so").getAsJsonObject("tam").get(muc).getAsDouble();
			for (int yaw = -180; yaw < 180; yaw += 30) {
				// người đứng ở gốc; boss hiện sau lưng và chém về phía họ
				double[] s = MdHienSauLung.sauLung(0, 0, yaw, MdHienSauLung.SAU);
				double hx = -s[0] / MdHienSauLung.SAU, hz = -s[1] / MdHienSauLung.SAU;
				String y = muc + " yaw " + yaw + ": ";
				Kiem.dung(y + "dung yen thi trung", MdHienSauLung.trung(-s[0], -s[1], hx, hz, tam), tam);
				Kiem.dung(y + "buoc khoi tam thi thoat", !trungGoc(0, tam + 0.4, hx, hz, tam), tam);
				Kiem.dung(y + "lech 50 do trong tam thi trung", trungGoc(50, tam * 0.8, hx, hz, tam) && trungGoc(-50, tam * 0.8, hx, hz, tam), tam);
				Kiem.dung(y + "chay vong qua 70 do thi thoat", !trungGoc(70, 2, hx, hz, tam) && !trungGoc(-70, 2, hx, hz, tam), tam);
				Kiem.dung(y + "ra sau boss thi thoat", !trungGoc(180, 1.5, hx, hz, tam), tam);
				Kiem.dung(y + "dung ngay cho no hien thi trung", MdHienSauLung.trung(0, 0, hx, hz, tam), tam);
			}
			// một mình: từ chỗ đang đứng (cách khói SAU khối) đi vòng quanh khói quá cạnh quạt là thoát, kịp trước khi chém
			double cung = MdHienSauLung.SAU * Math.toRadians(MdHienSauLung.NUA_GOC + 5);
			double lui = tam + 0.4 - MdHienSauLung.SAU;
			double kip = (goc.bao - PHAN_XA) * DI_BO;
			Kiem.dung(muc + ": kip chay vong", cung <= kip, cung + " / " + kip);
			Kiem.dung(muc + ": kip buoc khoi tam", lui <= kip, lui + " / " + kip);
		}

		// sau lưng kẹt hết thì chém từ chân boss: boss bay cao hơn người 7,5 khối vẫn phải dò ra sàn (Ve.san xuống 7 khối)
		double tu = MdHut.doTu(107.5, 100);
		Kiem.dung("ket cho, boss bay cao thi van do toi san", 107.5 - 7 > 100 && tu - 7 <= 100 && tu >= 100, tu);

		Kiem.dung("khoi hien sau 10 tick, chem sau du so tick bao", MdHienSauLung.HIEN == 10 && MdHienSauLung.moiLan(goc.bao) == 10 + goc.bao + MdHienSauLung.NGHI, MdHienSauLung.moiLan(goc.bao));
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":9,\"so\":{\"lan\":9,\"tam\":4}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("luot chieu doc dung, lan ep vao khoang", l.st == 9 && l.p.nguyen("lan") == 4 && l.p.so("tam") == 4 && l.bao >= 24, l.p.nguyen("lan"));
		// mép quạt: tầm lấn 0,25 khối, góc mỗi bên 60 độ, sát chỗ hiện thì hướng nào cũng dính
		Kiem.dung("mep tam con trung, qua mep thi thoat", trungGoc(0, 3.24, 0, 1, 3) && !trungGoc(0, 3.26, 0, 1, 3), 3);
		Kiem.dung("mep goc con trung, qua goc thi thoat", trungGoc(59.5, 2, 0, 1, 3) && trungGoc(-59.5, 2, 0, 1, 3) && !trungGoc(60.5, 2, 0, 1, 3) && !trungGoc(-60.5, 2, 0, 1, 3), 60);
		Kiem.dung("sat cho hien thi dung dau cung trung", trungGoc(180, 0.59, 0, 1, 3) && !trungGoc(180, 0.61, 0, 1, 3), 0.6);
		Kiem.dung("tam nho nhat van voi toi nguoi dung yen", MdHienSauLung.trung(0, MdHienSauLung.SAU, 0, 1, khai.getAsJsonObject("so").getAsJsonObject("tam").get("tu").getAsDouble()), MdHienSauLung.SAU);
		Kiem.xong();
	}

	/** Người đứng cách chỗ boss hiện xa khối, lệch doGoc so với hướng chém. */
	private static boolean trungGoc(double doGoc, double xa, double hx, double hz, double tam) {
		double g = Math.toRadians(doGoc);
		double dx = hx * Math.cos(g) - hz * Math.sin(g), dz = hx * Math.sin(g) + hz * Math.cos(g);
		return MdHienSauLung.trung(dx * xa, dz * xa, hx, hz, tam);
	}
}
