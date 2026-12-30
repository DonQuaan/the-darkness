package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.function.IntFunction;

/**
 * Lặn rồi trồi: chạy vòng hay chạy thẳng ra xa thì yên, đứng yên thì trúng, vệt đất ngoặt có hạn, ở mọi mức tham số;
 * tham số JSON vào đúng lượt chiêu. Đường đi của vệt đất chạy bằng đúng hàm buoc của chiêu.
 */
public class ThuLanTroi {
	/** Chạy nước rút, khối mỗi tick. */
	private static final double CHAY = 0.2806;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "lan_troi");
		for (String muc : new String[] {"tu", "mac", "den"}) {
			double r = so(khai, "ban_kinh", muc);
			int duoi = MdLanTroi.tickDuoi((int) so(khai, "dan", muc), khai.get("bao").getAsInt());
			Kiem.dung(muc + ": dung giua vong thi trung", MdLanTroi.trung(0, 0, r), r);
			Kiem.dung(muc + ": sat mep trong thi trung", MdLanTroi.trung(r - 0.05, 0, r), r);
			Kiem.dung(muc + ": buoc ra khoi vong thi yen", !MdLanTroi.trung(r + 0.05, 0, r) && !MdLanTroi.trung(0, -r - 0.05, r), r);
			Kiem.dung(muc + ": bao truoc du dai", duoi + MdLanTroi.KHOA >= khai.get("bao").getAsInt(), duoi + MdLanTroi.KHOA);

			int dungTrung = 0;
			for (double xa : new double[] {2, 3, 5}) if (MdLanTroi.trung(cach(t -> new double[] {0, 0}, xa, duoi), 0, r)) dungTrung++;
			Kiem.dung(muc + ": dung yen thi vet toi noi va trung", dungTrung == 3, dungTrung + "/3");

			double ganNhatVong = 99, ganNhatThang = 99;
			for (int pha = 0; pha < 16; pha++) {
				double g = Math.PI * pha / 8;
				for (double xa : new double[] {3, 5, 8}) {
					for (int chieu : new int[] {1, -1}) ganNhatVong = Math.min(ganNhatVong, cach(vong(6, g, chieu), xa, duoi));
				}
			}
			for (int goc = -2; goc <= 2; goc++) {
				double g = Math.PI * goc / 8; // vệt đất xuất phát phía sau, người chạy ra xa nó
				for (double xa : new double[] {3, 5}) ganNhatThang = Math.min(ganNhatThang, cach(t -> new double[] {CHAY * t * Math.cos(g), CHAY * t * Math.sin(g)}, xa, duoi));
			}
			Kiem.dung(muc + ": chay vong rong thi yen", !MdLanTroi.trung(ganNhatVong, 0, r), ganNhatVong + " > " + r);
			Kiem.dung(muc + ": chay nuoc rut ra xa thi yen", !MdLanTroi.trung(ganNhatThang, 0, r), ganNhatThang + " > " + r);

			// đúng cách né đã dặn: chạy vòng (cả vòng hẹp), thấy khoá thì chậm 5 tick rồi mới chạy thẳng ra khỏi vòng
			double ganNhatRa = 99;
			for (double banKinhVong : new double[] {4, 5, 6, 8, 12}) {
				for (int pha = 0; pha < 32; pha++) {
					for (double xa : new double[] {2, 3, 5, 8}) {
						for (int chieu : new int[] {1, -1}) ganNhatRa = Math.min(ganNhatRa, buocRa(vong(banKinhVong, Math.PI * pha / 16, chieu), xa, duoi, 5));
					}
				}
			}
			Kiem.dung(muc + ": chay vong roi buoc ra thi yen", !MdLanTroi.trung(ganNhatRa, 0, r), ganNhatRa + " > " + r);
		}

		// người quay ngoắt ra sau lưng vệt đất: nó chỉ xoay được QUAY độ và phải chậm lại
		double[] b = MdLanTroi.buoc(new double[] {0, 0, 1, 0}, -8, 0.001);
		double xoay = Math.toDegrees(Math.abs(Math.atan2(b[3], b[2])));
		double di = Math.hypot(b[0], b[1]);
		Kiem.gan("ngoat gap: xoay co han", xoay, MdLanTroi.QUAY, 1e-6);
		Kiem.gan("ngoat gap: di cham", di, MdLanTroi.TOC * MdLanTroi.CHAM, 1e-6);
		double[] thang = MdLanTroi.buoc(new double[] {0, 0, 1, 0}, 8, 0);
		Kiem.gan("chay thang: dung toc", thang[0], MdLanTroi.TOC, 1e-9);
		double[] sat = MdLanTroi.buoc(new double[] {0, 0, 1, 0}, 0.1, 0.1);
		Kiem.dung("sat nguoi: khong vuot qua", sat[0] == 0.1 && sat[1] == 0.1, sat[0] + "," + sat[1]);
		// người đứng yên lệch một bên: vệt đất có thể lượn sát chân họ nhưng không được lượn rộng tới mức vòng khoá trượt
		double xaNhat = 0;
		for (int huong = 0; huong < 16; huong++) {
			for (double xa : new double[] {0.5, 1, 2, 3, 5}) {
				double tx = xa * Math.cos(Math.PI * huong / 8), tz = xa * Math.sin(Math.PI * huong / 8);
				double[] v = {0, 0, 1, 0};
				for (int i = 1; i <= 200; i++) {
					v = MdLanTroi.buoc(v, tx, tz);
					if (i >= 60) xaNhat = Math.max(xaNhat, Math.hypot(v[0] - tx, v[1] - tz));
				}
			}
		}
		Kiem.dung("nguoi dung yen thi vet khong luon ra ngoai vong nho nhat", xaNhat < so(khai, "ban_kinh", "tu"), xaNhat);
		Kiem.dung("khoa vong dung 14 tick", MdLanTroi.KHOA == 14, MdLanTroi.KHOA);
		Kiem.dung("bao dai thi duoi lau hon", MdLanTroi.tickDuoi(20, 60) == 46 && MdLanTroi.tickDuoi(30, 30) == 30, MdLanTroi.tickDuoi(20, 60));
		Kiem.dung("so 0 hay am van du bao", MdLanTroi.tickDuoi(0, 24) + MdLanTroi.KHOA == 24 && MdLanTroi.tickDuoi(-5, 0) + MdLanTroi.KHOA >= 0, MdLanTroi.tickDuoi(0, 24));
		Kiem.dung("moi luot gom duoi, khoa va nghi", MdLanTroi.moiLan(30) == 30 + MdLanTroi.KHOA + MdLanTroi.NGHI && MdLanTroi.NGHI > 0, MdLanTroi.moiLan(30));
		// người đứng trùng khít chỗ vệt đất: không chia 0, giữ hướng cũ
		double[] trungCho = MdLanTroi.buoc(new double[] {2, 3, 0, 1}, 2, 3);
		Kiem.dung("trung cho: dung yen, giu huong", trungCho[0] == 2 && trungCho[1] == 3 && trungCho[2] == 0 && trungCho[3] == 1, trungCho[0] + "," + trungCho[1]);

		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":9,\"so\":{\"lan\":3,\"ban_kinh\":9,\"dan\":36}}").getAsJsonObject(), He.cua("tro"));
		Kiem.dung("luot chieu doc dung", l.st == 9 && l.p.nguyen("lan") == 3 && l.p.nguyen("dan") == 36 && l.bao >= 24, l.bao);
		Kiem.dung("ban kinh bi ep vao khoang", l.p.so("ban_kinh") == so(khai, "ban_kinh", "den"), l.p.so("ban_kinh"));
		Kiem.xong();
	}

	private static double so(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	/** Đường chạy vòng tròn bán kính r, bắt đầu ở góc g; người ở gốc toạ độ lúc t = 0. */
	private static IntFunction<double[]> vong(double r, double g, int chieu) {
		return t -> {
			double q = g + chieu * CHAY * t / r;
			return new double[] {r * (Math.cos(q) - Math.cos(g)), r * (Math.sin(q) - Math.sin(g))};
		};
	}

	/** Như cach() nhưng lúc vòng khoá, người chạy tiếp tre tick rồi mới quay thẳng ra xa tâm vòng. */
	private static double buocRa(IntFunction<double[]> duong, double xa, int duoi, int tre) {
		double[] v = {-xa, 0, 1, 0};
		for (int t = 1; t <= duoi; t++) {
			double[] p = duong.apply(t);
			v = MdLanTroi.buoc(v, p[0], p[1]);
		}
		double[] p = duong.apply(duoi + tre);
		return Math.hypot(p[0] - v[0], p[1] - v[1]) + CHAY * (MdLanTroi.KHOA - tre);
	}

	/** Vệt đất xuất phát cách người xa khối, đuổi duoi tick rồi khoá; người chạy tiếp KHOA tick. Trả khoảng cách tới tâm vòng lúc trồi. */
	private static double cach(IntFunction<double[]> duong, double xa, int duoi) {
		double[] v = {-xa, 0, 1, 0};
		for (int t = 1; t <= duoi; t++) {
			double[] p = duong.apply(t);
			v = MdLanTroi.buoc(v, p[0], p[1]);
		}
		double[] p = duong.apply(duoi + MdLanTroi.KHOA);
		return Math.hypot(p[0] - v[0], p[1] - v[1]);
	}
}
