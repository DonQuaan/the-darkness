package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;

/** Đứng yên: đứng im (cả khi tự chìm dưới nước) thì không trúng, đi, bơi, lặn thì trúng, ở cả ba mức thời gian mắt mở. */
public class ThuDungYen {
	/** Tick đầu tiên (kể từ lúc mắt mở) bị xét là trúng khi mỗi tick dời theo quy luật di; 0 là suốt cửa sổ không trúng. */
	private interface Di {
		/** v: {ngang, doc} của tick trước, sửa tại chỗ thành vận tốc tick này. */
		void buoc(double[] v);
	}

	private static int trung(int kiem, boolean nuoc, double ngang0, double doc0, Di di) {
		double[] v = {ngang0, doc0};
		double ngang = 0, doc = 0;
		for (int i = 1; i <= kiem; i++) {
			di.buoc(v);
			ngang += v[0];
			doc += v[1];
			if (i > MdDungYen.AN_HAN && MdDungYen.nhuc(Math.abs(ngang), doc, nuoc, i)) return i;
		}
		return 0;
	}

	public static void main(String[] a) {
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "dung_yen");
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int kiem = khai.getAsJsonObject("so").getAsJsonObject("kiem").get(muc).getAsInt();
			Kiem.dung(muc + ": dung im tren can thi yen", trung(kiem, false, 0, 0, v -> {}) == 0, kiem);
			// buông phím đúng lúc mắt mở: trớn đi bộ trên đất tắt dần theo ma sát
			Kiem.dung(muc + ": buong phim luc mat mo thi yen", trung(kiem, false, 0.2158, 0, v -> v[0] *= 0.546) == 0, kiem);
			Kiem.dung(muc + ": cu di bo thi trung", trung(kiem, false, 0.2158, 0, v -> {}) > 0, trung(kiem, false, 0.2158, 0, v -> {}));
			Kiem.dung(muc + ": di ron ren thi trung", trung(kiem, false, 0.065, 0, v -> {}) > 0, trung(kiem, false, 0.065, 0, v -> {}));
			// dưới nước: mỗi tick vận tốc dọc còn 0,8 rồi bị kéo xuống 0,005; ngồi để lặn thêm 0,04, nhảy để nổi thêm 0,04
			Di chim = v -> v[1] = v[1] * 0.8 - 0.005;
			Kiem.dung(muc + ": tha tay tu chim thi yen", trung(kiem, true, 0, 0, chim) == 0, kiem);
			Kiem.dung(muc + ": dang chim deu thi van yen", trung(kiem, true, 0, -0.025, chim) == 0, kiem);
			Kiem.dung(muc + ": lan xuong thi trung", trung(kiem, true, 0, 0, v -> v[1] = v[1] * 0.8 - 0.045) > 0, trung(kiem, true, 0, 0, v -> v[1] = v[1] * 0.8 - 0.045));
			Kiem.dung(muc + ": noi len thi trung", trung(kiem, true, 0, 0, v -> v[1] = v[1] * 0.8 + 0.035) > 0, trung(kiem, true, 0, 0, v -> v[1] = v[1] * 0.8 + 0.035));
			Kiem.dung(muc + ": boi ngang thi trung", trung(kiem, true, 0.1, 0, chim) > 0, trung(kiem, true, 0.1, 0, chim));
		}
		Kiem.dung("tren can rot xuong la nhuc nhich", MdDungYen.nhuc(0, -1.0, false, 10), -1.0);
		Kiem.dung("duoi nuoc chim 1 khoi sau 10 tick thi yen", !MdDungYen.nhuc(0, -1.0, true, 10), -1.0);
		Kiem.xong();
	}
}
