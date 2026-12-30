package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;

/** Ba con triều: đứng vành mở thì yên, vành khoá thì trúng đủ, vành còn lại nửa đòn; ai cũng đi bộ kịp tới chỗ yên, kể cả khi bạn vừa quay cống. */
public class ThuTrieuDe {
	/** Đi bộ thường, khối mỗi tick (không chạy nhanh). */
	private static final double DI_BO = 0.2158;

	private static double so(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	/** Quãng ngắn nhất từ cách tâm xa tới một chỗ yên còn trong sân, đi thẳng ra hoặc vào theo bán kính; chạy khỏi sân không tính là né. */
	private static double toiYen(double xa, int m, double[] r) {
		for (double d = 0; d < 40; d += 0.05) if (yen(xa + d, m, r) || yen(xa - d, m, r)) return d;
		return 99;
	}

	private static boolean yen(double xa, int m, double[] r) {
		return xa >= 0 && xa <= r[2] && MdKyBaiTrieuTrieuDe.phan(xa, m, r, false) == 0;
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_bai_trieu_trieu_de");
		int bao = khai.get("bao").getAsInt();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int nhip = (int) so(khai, "nhip", muc);
			for (double than : new double[] {0.5, 2.5}) {
				double[] r = MdKyBaiTrieuTrieuDe.vanh(so(khai, "rong", muc), than);
				String ten = muc + ", nua than " + than + ": ";
				Kiem.dung(ten + "long con cho dung canh boss", r[0] - than >= 2, r[0]);
				double[] giua = {(than + r[0]) / 2, (r[0] + r[1]) / 2, (r[1] + r[2]) / 2};
				for (int m = 0; m < 3; m++) {
					int k = MdKyBaiTrieuTrieuDe.khoa(m), con = 3 - m - k;
					Kiem.dung(ten + "muc " + m + " vanh mo thi yen", MdKyBaiTrieuTrieuDe.phan(giua[m], m, r, false) == 0, giua[m]);
					Kiem.dung(ten + "muc " + m + " vanh khoa thi trung du", MdKyBaiTrieuTrieuDe.phan(giua[k], m, r, false) == 1, giua[k]);
					Kiem.dung(ten + "muc " + m + " vanh con lai nua don", MdKyBaiTrieuTrieuDe.phan(giua[con], m, r, false) == 0.5, giua[con]);
					Kiem.dung(ten + "muc " + m + " chay ra ria van trung", MdKyBaiTrieuTrieuDe.phan(r[2] + 4, m, r, false) > 0, r[2] + 4);
					double lau = 0;
					for (double xa = 0; xa <= r[2]; xa += 0.1) lau = Math.max(lau, toiYen(xa, m, r));
					Kiem.dung(ten + "muc " + m + " di bo kip toi cho yen", lau / DI_BO <= Math.min(bao, nhip), lau / DI_BO + " tick");
					for (int h = -1; h <= 1; h += 2) {
						int m2 = MdKyBaiTrieuTrieuDe.doi(m, h);
						if (m2 == m) continue;
						double doi = 0, tu = m == 0 ? 0 : r[m - 1];
						for (double xa = tu; xa <= r[m]; xa += 0.1) doi = Math.max(doi, toiYen(xa, m2, r));
						Kiem.dung(ten + "ban quay cong " + m + " sang " + m2 + " van kip doi vanh", doi / DI_BO <= MdKyBaiTrieuTrieuDe.KHOA_CONG, doi / DI_BO + " tick");
					}
				}
				Kiem.dung(ten + "dang day trieu cuoi: chi vanh khoa con danh", MdKyBaiTrieuTrieuDe.phan(giua[0], 2, r, true) == 0 && MdKyBaiTrieuTrieuDe.phan(giua[1], 2, r, true) == 1 && MdKyBaiTrieuTrieuDe.phan(r[2] + 4, 2, r, true) == 0, giua[1]);
			}
			for (int b : new int[] {bao, 90}) {
				int tong = MdKyBaiTrieuTrieuDe.lucNo(MdKyBaiTrieuTrieuDe.SO_TRIEU - 1, b, nhip) + MdKyBaiTrieuTrieuDe.DU_AM;
				Kiem.dung(muc + ": dai 8 toi 14 giay khi bao " + b, tong >= 160 && tong <= 280, tong + " tick");
			}
			Kiem.dung(muc + ": moi con trieu co luc quay cong", nhip - MdKyBaiTrieuTrieuDe.KHOA_CONG >= 24, nhip);
		}
		double[] o = {4, 8, 12};
		double xaNhat = o[2] + MdKyBaiTrieuTrieuDe.RIA;
		Kiem.dung("mep vanh mo lech ve phia nguoi choi", MdKyBaiTrieuTrieuDe.phan(3.7, 1, o, false) == 0 && MdKyBaiTrieuTrieuDe.phan(8.3, 1, o, false) == 0 && MdKyBaiTrieuTrieuDe.phan(3.5, 1, o, false) == 1 && MdKyBaiTrieuTrieuDe.phan(8.5, 1, o, false) == 0.5, 0.4);
		Kiem.dung("song chi toi het dai ria", MdKyBaiTrieuTrieuDe.phan(xaNhat, 0, o, false) == 0.5 && MdKyBaiTrieuTrieuDe.phan(xaNhat + 0.01, 0, o, false) == 0, xaNhat);
		Kiem.dung("chua xa lan nao thi khong mat mau", MdKyBaiTrieuTrieuDe.matMau(0) == 0 && MdKyBaiTrieuTrieuDe.matMau(-1) == 0, 0);
		Kiem.dung("can het muc khong xa them, day het muc khong dang them", MdKyBaiTrieuTrieuDe.doi(0, -1) == 0 && MdKyBaiTrieuTrieuDe.doi(2, 1) == 2, 2);
		boolean khac = true, cuoi = true;
		for (int i = 0; i < 6; i++) {
			int[] ke = MdKyBaiTrieuTrieuDe.keHoach(i, i >= 3);
			khac &= ke[0] != ke[1] && ke[1] != ke[2] && ke[1] >= 0 && ke[1] <= 2;
			cuoi &= ke[2] == 1;
		}
		Kiem.dung("con trieu sau luon khac con truoc", khac, 6);
		Kiem.dung("trieu cuoi o giua: xa duoc, dang duoc", cuoi && MdKyBaiTrieuTrieuDe.doi(1, -1) == 0 && MdKyBaiTrieuTrieuDe.doi(1, 1) == 2, 1);
		Kiem.dung("moi vanh bi khoa dung mot muc", MdKyBaiTrieuTrieuDe.khoa(0) + MdKyBaiTrieuTrieuDe.khoa(1) + MdKyBaiTrieuTrieuDe.khoa(2) == 3 && MdKyBaiTrieuTrieuDe.khoa(0) != 0 && MdKyBaiTrieuTrieuDe.khoa(1) != 1 && MdKyBaiTrieuTrieuDe.khoa(2) != 2, "");
		Kiem.dung("mot con trieu quay mot lan, sat song thi ket", MdKyBaiTrieuTrieuDe.quayDuoc(28, false) && !MdKyBaiTrieuTrieuDe.quayDuoc(27, false) && !MdKyBaiTrieuTrieuDe.quayDuoc(50, true), 28);
		Kiem.dung("mac can mat toi da 3 %", MdKyBaiTrieuTrieuDe.matMau(1) == 0.01 && MdKyBaiTrieuTrieuDe.matMau(9) == 0.03, MdKyBaiTrieuTrieuDe.matMau(9));
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Đế\",\"st\":13,\"so\":{\"rong\":9}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("luot chieu doc dung, so qua tay bi ep", l.st == 13 && l.p.so("rong") == 4.5 && l.bao == bao && l.phep, l.p.so("rong"));
		Kiem.xong();
	}
}
