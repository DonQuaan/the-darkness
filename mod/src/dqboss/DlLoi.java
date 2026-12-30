package dqboss;

import com.google.gson.JsonObject;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.List;

/** "loi" của tệp boss thành kho câu của LoaiBoss: ra mắt, từng lần sang giai đoạn, lúc thua. */
final class DlLoi {
	private DlLoi() {}

	/** Luôn đủ soGd + 1 mục, vì Tran lấy mục theo số thứ tự; mục rỗng thì boss im lặng lúc ấy. */
	static List<List<LoiBoss.Cau>> kho(JsonObject loi, int soGd) {
		List<List<LoiBoss.Cau>> ra = new ArrayList<>();
		ra.add(cau(Json2.dsChu(loi, "ra_mat")));
		for (List<String> x : chia(Json2.dsChu(loi, "doi_pha"), soGd - 1)) ra.add(cau(x));
		ra.add(cau(Json2.dsChu(loi, "thua")));
		return List.copyOf(ra);
	}

	/** Chia ds thành phan nhóm liền nhau, giữ thứ tự viết, nhóm trước nhiều hơn nhóm sau tối đa một. */
	static <T> List<List<T>> chia(List<T> ds, int phan) {
		List<List<T>> ra = new ArrayList<>();
		int tu = 0;
		for (int i = 0; i < phan; i++) {
			int den = tu + ds.size() / phan + (i < ds.size() % phan ? 1 : 0);
			ra.add(List.copyOf(ds.subList(tu, den)));
			tu = den;
		}
		return ra;
	}

	/** Màu chữ nhấn: nửa đường từ màu boss tới trắng, để vẫn nổi trên câu cùng màu. */
	static int nhat(int rgb) {
		return (rgb >> 1 & 0x7F7F7F) + 0x808080;
	}

	private static List<LoiBoss.Cau> cau(List<String> ds) {
		return ds.stream().map(LoiBoss::c).toList();
	}
}
