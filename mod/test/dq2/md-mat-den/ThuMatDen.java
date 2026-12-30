package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;

/** Mất đèn: đứng trong vùng còn sáng thì yên, ngoài vùng thì trúng, một người chạy kịp giữa các ngọn, ở mọi mức tham số. */
public class ThuMatDen {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "mat_den");
		JsonObject so = khai.getAsJsonObject("so");
		for (String mucSo : new String[] {"tu", "mac", "den"}) {
			for (String mucR : new String[] {"tu", "mac", "den"}) {
				for (String mucLau : new String[] {"tu", "mac", "den"}) {
					thu("so " + mucSo + ", ban_kinh " + mucR + ", lau " + mucLau,
							so.getAsJsonObject("so").get(mucSo).getAsInt(),
							so.getAsJsonObject("ban_kinh").get(mucR).getAsDouble(),
							so.getAsJsonObject("lau").get(mucLau).getAsInt());
				}
			}
		}
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":9,\"so\":{\"so\":4,\"ban_kinh\":4,\"lau\":120}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("luot chieu doc dung", l.st == 9 && l.p.nguyen("so") == 4 && l.p.so("ban_kinh") == 4 && l.p.nguyen("lau") == 120 && l.bao >= MdMatDen.NHAY, l.bao);
		Kiem.xong();
	}

	private static void thu(String muc, int so, double r, int lau) {
		boolean kheNhau = true, giuaDenYen = true, cuoiYen = true, xaTrung = true, tatDungLuc = true, nhayDung = true, chiaDeu = true;
		for (int chieu = -1; chieu <= 1; chieu += 2) {
			double[][] den = MdMatDen.choDen(so, 37, chieu);
			double[] cuoi = den[so - 1];
			for (int i = 0; i < so; i++) {
				double[] sau = den[(i + 1) % so];
				// một người: ngọn kề cách dưới 8 khối, chạy nước rút (0,28 khối mỗi tick) kịp trong lúc nhấp nháy
				double xa = Math.hypot(den[i][0] - sau[0], den[i][1] - sau[1]);
				kheNhau &= xa < 8 && xa <= MdMatDen.NHAY * 0.28;
				int tat = MdMatDen.tatLuc(i, so, lau);
				giuaDenYen &= !MdMatDen.trung(den[i][0], den[i][1], den, r, lau, tat - 1) && !MdMatDen.trung(den[i][0], den[i][1], den, r, lau, -1);
				chiaDeu &= Math.abs(tat - (double) lau * (i + 1) / so) < 1;
				// mép ngoài của ngọn thứ i: chỉ ngọn đó soi tới, nó tắt là trúng
				double dai = Math.hypot(den[i][0], den[i][1]);
				double mx = den[i][0] * (1 + (r - 0.1) / dai), mz = den[i][1] * (1 + (r - 0.1) / dai);
				tatDungLuc &= !MdMatDen.trung(mx, mz, den, r, lau, tat - 1);
				if (i < so - 1) tatDungLuc &= MdMatDen.trung(mx, mz, den, r, lau, tat);
			}
			for (int k = -40; k < lau; k++) {
				cuoiYen &= !MdMatDen.trung(cuoi[0], cuoi[1], den, r, lau, k);
				xaTrung &= MdMatDen.trung(40, 40, den, r, lau, k);
			}
		}
		for (int i = 0; i < so; i++) {
			int doi = 0, dau = -1000;
			boolean truoc = false;
			for (int k = -60; k < MdMatDen.tatLuc(i, so, lau); k++) {
				boolean toi = MdMatDen.chop(i, so, lau, k);
				if (toi) nhayDung &= i < so - 1 && MdMatDen.tatLuc(i, so, lau) - k <= MdMatDen.NHAY;
				if (toi && !truoc) {
					nhayDung &= k - dau >= 7; // dưới ba lần chớp mỗi giây
					dau = k;
					doi++;
				}
				truoc = toi;
			}
			nhayDung &= i == so - 1 ? doi == 0 : doi >= 2;
		}
		Kiem.dung(muc + ": den ke nhau chay kip", kheNhau, so);
		Kiem.dung(muc + ": dung giua den con sang thi yen", giuaDenYen, r);
		Kiem.dung(muc + ": dung o ngon cuoi thi yen suot chieu", cuoiYen, lau);
		Kiem.dung(muc + ": ngoai moi vung thi trung", xaTrung, r);
		Kiem.dung(muc + ": mep den trung ngay khi den tat", tatDungLuc, r);
		Kiem.dung(muc + ": tat chia deu, ngon cuoi toi het", chiaDeu && MdMatDen.tatLuc(so - 1, so, lau) == lau, lau);
		Kiem.dung(muc + ": nhap nhay cham truoc khi tat", nhayDung, so);
		Kiem.dung(muc + ": duoi 40 vat", so * 4 < 40, so * 4);
		Kiem.dung(muc + ": di bo tu giua vong toi ngon cuoi khong trung nhip nao", diToiNgonCuoi(so, r, lau), lau);
	}

	/** Một người đi bộ (0,215 khối mỗi tick) từ giữa vòng, đi suốt lúc báo ngắn nhất, rồi bị bóng tối xét mỗi 20 tick. */
	private static boolean diToiNgonCuoi(int so, double r, int lau) {
		boolean yen = true;
		for (int chieu = -1; chieu <= 1; chieu += 2) {
			double[][] den = MdMatDen.choDen(so, 37, chieu);
			double[] dich = den[so - 1];
			double xa = Math.hypot(dich[0], dich[1]);
			for (int k = -40; k < lau; k++) {
				double di = Math.min(xa, (k + 40) * 0.215) / xa;
				if (k >= 0 && k % MdMatDen.NHIP == 0) yen &= !MdMatDen.trung(dich[0] * di, dich[1] * di, den, r, lau, k);
			}
		}
		return yen;
	}
}
