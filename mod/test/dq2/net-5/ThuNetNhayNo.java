package dq2quai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.util.List;

/** Bốn nết nhảy cao, nổ khi chết, phân thân, rình sau lưng: phần tính, và lớp khai trong dữ liệu dựng được với đủ tham số. */
public class ThuNetNhayNo {
	public static void main(String[] a) throws ReflectiveOperationException {
		Kiem.moKho();
		duLieu();
		nhay();
		no();
		tach();
		rinh();
		Kiem.xong();
	}

	private static void duLieu() throws ReflectiveOperationException {
		String[][] can = {{"nhay_cao", "NetNhayCao", "luc", "nhip", "ban_kinh"}, {"no_khi_chet", "NetNoKhiChet", "ban_kinh", "st", "cho"},
			{"phan_than", "NetPhanThan", "so", "mau"}, {"rinh_sau", "NetRinhSau", "gay", "tam"}};
		for (String[] x : can) {
			JsonObject khai = Kho2.mot("net", x[0]);
			Kiem.dung(x[0] + " khai lop", khai != null && Json2.chu(khai, "lop", "").equals("dq2quai." + x[1]), khai);
			if (khai == null) continue;
			Object o = Class.forName(Json2.chu(khai, "lop", "")).getConstructor().newInstance();
			Kiem.dung(x[0] + " la mot net", o instanceof Net, o.getClass().getSimpleName());
			ThamSo p = new ThamSo(khai, new JsonObject(), 0);
			boolean du = true;
			for (int i = 2; i < x.length; i++) du &= p.co(x[i]);
			Kiem.dung(x[0] + " du tham so", du, List.of(x));
		}
		// mọi loài mang một trong bốn nết đều chỉ đặt tham số có khai
		int so = 0, sai = 0;
		for (var e : Kho2.tatCa("quai").entrySet()) for (JsonObject n : Json2.ds(e.getValue(), "net")) {
			String ma = Json2.chu(n, "ma", "");
			if (!List.of("nhay_cao", "no_khi_chet", "phan_than", "rinh_sau").contains(ma)) continue;
			so++;
			try {
				new ThamSo(Kho2.mot("net", ma), n.has("so") ? n.getAsJsonObject("so") : new JsonObject(), 0);
			} catch (RuntimeException x) {
				sai++;
			}
		}
		Kiem.dung("loai dung bon net co tham so hop le", so > 0 && sai == 0, so + " lan dung, " + sai + " sai");
	}

	private static void nhay() {
		Kiem.dung("bat manh hon thi bay lau hon", NetNhayCao.tickBay(1.2) > NetNhayCao.tickBay(0.5), NetNhayCao.tickBay(0.5) + " va " + NetNhayCao.tickBay(1.2));
		Kiem.dung("thoi gian bay co tran", NetNhayCao.tickBay(1.2) < NetNhayCao.BAY_TOI_DA, NetNhayCao.tickBay(1.2));
		for (double luc : new double[] {0.5, 0.8, 1.2}) {
			// đi lại đúng cách game tính chuyển động ngang: tick đầu cản 0,546, sau đó 0,91
			double v = NetNhayCao.vanTocNgang(6, luc), x = 0;
			for (int t = 0; t < NetNhayCao.tickBay(luc); t++) {
				x += v;
				v *= t == 0 ? 0.546 : 0.91;
			}
			Kiem.gan("roi cach 6 khoi voi luc " + luc, x, 6, 0.01);
		}
		// người đứng xa nhất mà con quái còn dám nhảy thì cú nhảy phải tới nơi, không bị trần vận tốc cắt ngắn
		for (double luc = 0.5; luc <= 1.2001; luc += 0.1) {
			double xa = NetNhayCao.tamNhay(luc), v = NetNhayCao.vanTocNgang(xa, luc), x = 0;
			for (int t = 0; t < NetNhayCao.tickBay(luc); t++) {
				x += v;
				v *= t == 0 ? 0.546 : 0.91;
			}
			Kiem.gan("nhay toi noi o tam xa nhat, luc " + Math.round(luc * 10) / 10.0, x, xa, 0.01);
			Kiem.dung("tam nhay dang ke va khong qua XA", xa >= 8 && xa <= NetNhayCao.XA, xa);
		}
		Kiem.dung("bat thap nhat van bay du lau de xet cham dat", NetNhayCao.tickBay(0.5) >= 5, NetNhayCao.tickBay(0.5));
		Kiem.gan("dung ngay canh thi khong lao ngang", NetNhayCao.vanTocNgang(0, 0.8), 0, 0);
		Kiem.gan("van toc ngang co tran", NetNhayCao.vanTocNgang(100, 0.5), NetNhayCao.NGANG_TOI_DA, 0);
		Kiem.dung("trong vong", NetNhayCao.trongVong(1.5, 0, 1.5, 2.5), "1.5,1.5");
		Kiem.dung("ngoai vong", !NetNhayCao.trongVong(2, 0, 2, 2.5), "2,2");
		Kiem.dung("tren cao thi khong trung", !NetNhayCao.trongVong(0, 3, 0, 2.5), "cao 3");
	}

	private static void no() {
		Kiem.gan("sat thuong o tam", NetNoKhiChet.dauNo(8, 0, 3), 8, 1.0e-9);
		Kiem.gan("sat thuong o mep", NetNoKhiChet.dauNo(8, 3, 3), 4, 1.0e-9);
		Kiem.gan("ngoai vong khong trung", NetNoKhiChet.dauNo(8, 3.01, 3), 0, 0);
		for (int cho : new int[] {20, 24, 40}) {
			int dau = 0, cuoi = 0;
			for (int t = 2; t < cho; t += 2) if (NetNoKhiChet.chopSang(t, cho)) {
				if (t * 2 < cho) dau++;
				else cuoi++;
			}
			Kiem.dung("cho " + cho + ": cang gan no chop cang day", cuoi > dau, dau + " roi " + cuoi);
		}
	}

	private static void tach() {
		Kiem.dung("con hon nua mau thi chua tach", !NetPhanThan.toiNguong(15.5f, 30), 15.5);
		Kiem.dung("dung nua mau thi tach", NetPhanThan.toiNguong(15, 30), 15);
		Kiem.dung("chet roi thi khong tach", !NetPhanThan.toiNguong(0, 30), 0);
		Kiem.dung("so con theo tham so", NetPhanThan.soTach(2, 30) == 2, NetPhanThan.soTach(2, 30));
		Kiem.dung("so con khong qua suat", NetPhanThan.soTach(3, 1) == 1 && NetPhanThan.soTach(3, 0) == 0 && NetPhanThan.soTach(3, -2) == 0, "suat 1, 0, -2");
		double[] a = NetPhanThan.choDung(0, 2), b = NetPhanThan.choDung(1, 2);
		Kiem.gan("hai con dung doi nhau", Math.hypot(a[0] - b[0], a[1] - b[1]), 2.4, 1.0e-9);
	}

	private static void rinh() {
		// yaw 0 là nhìn về phía +z
		Kiem.dung("truoc mat thi khong phai sau lung", !NetRinhSau.sauLung(0, 0, 4), "yaw 0, +z");
		Kiem.dung("sau gay", NetRinhSau.sauLung(0, 0, -4), "yaw 0, -z");
		Kiem.dung("ngang vai thi chua tinh", !NetRinhSau.sauLung(0, 4, 0), "yaw 0, +x");
		// yaw 90 là nhìn về phía -x
		Kiem.dung("yaw 90: -x la truoc mat", !NetRinhSau.sauLung(90, -4, 0), "-x");
		Kiem.dung("yaw 90: +x la sau lung", NetRinhSau.sauLung(90, 4, 0), "+x");
		Kiem.dung("yaw quay nhieu vong van dung", NetRinhSau.sauLung(720, 0, -4), 720);
		Kiem.dung("lech 99 do chua phai sau lung", !NetRinhSau.sauLung(0, Math.sin(Math.toRadians(99)), Math.cos(Math.toRadians(99))), 99);
		Kiem.dung("lech 101 do la sau lung", NetRinhSau.sauLung(0, Math.sin(Math.toRadians(101)), Math.cos(Math.toRadians(101))), 101);
		Kiem.dung("trung cho dung thi khong tinh", !NetRinhSau.sauLung(0, 0, 0), "0,0");
		Kiem.gan("don vo sau lung", NetRinhSau.dauSauLung(5, 0.8), 9, 1.0e-9);
		Kiem.gan("gay am khong giam don", NetRinhSau.dauSauLung(5, -1), 5, 0);
	}
}
