package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.Arrays;
import java.util.Random;

/** Cao thấp: đúng chỗ né thì yên, sai thì trúng, ở mọi mức tham số; cú nhảy thật lọt cửa sổ; bệ được tính; không nổ một tầng ba đợt liền. */
public class ThuCaoThap {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "cao_thap");
		for (String muc : new String[] {"tu", "mac", "den"}) {
			double cao = so(khai, "cao", muc);
			int dot = (int) so(khai, "dot", muc);
			Kiem.dung(muc + ": tang duoi, dung dat thi trung", MdCaoThap.trung(true, 0, false, cao), cao);
			Kiem.dung(muc + ": tang duoi, ngoi duoi dat van trung", MdCaoThap.trung(true, 0, true, cao), cao);
			Kiem.dung(muc + ": tang duoi, thap hon muc can thi trung", MdCaoThap.trung(true, cao - 0.2, false, cao), cao);
			Kiem.dung(muc + ": tang duoi, du cao thi yen", !MdCaoThap.trung(true, cao, false, cao), cao);
			Kiem.dung(muc + ": tang tren, dung thang thi trung", MdCaoThap.trung(false, 0, false, cao), cao);
			Kiem.dung(muc + ": tang tren, nhay len van trung", MdCaoThap.trung(false, cao, false, cao), cao);
			Kiem.dung(muc + ": tang tren, ngoi thap thi yen", !MdCaoThap.trung(false, 0, true, cao), cao);

			// đứng trên bệ cao đúng mức: nền quanh bệ mới là sàn
			double be = 64 + cao;
			double san = MdCaoThap.sanChuan(be, chung(64));
			Kiem.dung(muc + ": dung tren be thi yen", !MdCaoThap.trung(true, be - san, false, cao), san);

			boolean[] het = MdCaoThap.chonTang(dot, () -> true);
			Kiem.dung(muc + ": du so dot", het.length == dot, het.length);
			Kiem.dung(muc + ": khong ba dot lien mot tang", !baLien(het), Arrays.toString(het));
		}

		// cú nhảy gốc: bấm theo hiệu "nhảy", máy chủ thấy người rời đất trễ 1 tới 9 tick (phản xạ cộng đường truyền) vẫn thoát
		for (String muc : new String[] {"tu", "mac"}) {
			double cao = so(khai, "cao", muc);
			for (int tre = 1; tre <= 9; tre++) {
				int bam = tre - MdCaoThap.NHAC;
				Kiem.dung(muc + ": bam tre " + tre + " tick thi thoat", !MdCaoThap.trung(true, caoNhat(bam), false, cao), caoNhat(bam));
			}
			Kiem.dung(muc + ": nhay qua som thi trung", MdCaoThap.trung(true, caoNhat(-20), false, cao), caoNhat(-20));
			Kiem.dung(muc + ": nhay sau khi no thi trung", MdCaoThap.trung(true, caoNhat(1), false, cao), caoNhat(1));
		}
		double mac = so(khai, "cao", "mac");
		Kiem.dung("be nua khoi khong du", MdCaoThap.trung(true, 0.5, false, mac), mac);

		Kiem.dung("san phang", MdCaoThap.sanChuan(64, chung(64)) == 64, 64);
		Kiem.dung("doc thoai khong thanh be", MdCaoThap.sanChuan(64, new double[] {65, 64.5, 64, 63.5, 63, 63.5, 64, 64.5}) == 64, 64);
		Kiem.dung("mep vuc khong thanh be", MdCaoThap.sanChuan(64, chung(40)) == 64, 64);
		Kiem.dung("be cao bon khoi con tinh", MdCaoThap.sanChuan(68, chung(64)) == 64, 64);
		Kiem.dung("cao qua bon khoi la vuc", MdCaoThap.sanChuan(68.5, chung(64)) == 68.5, 68.5);
		Kiem.dung("nam cho thap la be", MdCaoThap.sanChuan(66, new double[] {64, 64, 64, 64, 64, 66, 66, 66}) == 64, 64);
		Kiem.dung("bon cho thap chua la be", MdCaoThap.sanChuan(66, new double[] {64, 64, 64, 64, 66, 66, 66, 66}) == 66, 66);
		Kiem.dung("cho quanh cao hon thi giu san duoi chan", MdCaoThap.sanChuan(64, chung(66)) == 64, 64);

		Random r = new Random(7);
		int duoi = 0, tren = 0;
		boolean lien = false;
		for (int n = 0; n < 2000; n++) {
			boolean[] tang = MdCaoThap.chonTang(4, r::nextBoolean);
			lien |= baLien(tang);
			for (boolean d : tang) {
				if (d) duoi++;
				else tren++;
			}
		}
		Kiem.dung("boc ngau nhien: khong ba lien", !lien, lien);
		Kiem.dung("boc ngau nhien: du ca hai tang", duoi > 3000 && tren > 3000, duoi + "/" + tren);

		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":9,\"so\":{\"dot\":3,\"cao\":1.1}}").getAsJsonObject(), He.cua("tro"));
		Kiem.dung("luot chieu doc dung", l.p.nguyen("dot") == 3 && l.p.so("cao") == 1.1 && l.bao >= 24, l.bao);
		Kiem.dung("tieng hieu nhay nam trong luc bao", l.bao > MdCaoThap.NHAC, l.bao);
		Kiem.xong();
	}

	private static double so(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static double[] chung(double y) {
		double[] ra = new double[8];
		Arrays.fill(ra, y);
		return ra;
	}

	private static boolean baLien(boolean[] tang) {
		for (int i = 2; i < tang.length; i++) if (tang[i] == tang[i - 1] && tang[i] == tang[i - 2]) return true;
		return false;
	}

	/** Độ cao lớn nhất thấy được trong cửa sổ (tick -5 tới 0, 0 là lúc nổ) khi cú nhảy bắt đầu ở tick bam. */
	private static double caoNhat(int bam) {
		double y = 0, v = 0.42, ra = 0;
		for (int tick = bam + 1; tick <= 0; tick++) {
			y = Math.max(0, y + v);
			v = y == 0 ? 0 : (v - 0.08) * 0.98;
			if (tick > -MdCaoThap.CUA_SO) ra = Math.max(ra, y);
		}
		return ra;
	}
}
