package dq2coche;

import chung.Kiem;
import dq2coche.CcLichTuanTruyNa.LuatTruyNa;
import dq2nen.Kho2;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/** Lịch truy nã: bốc ba tên không lặp trong một vòng, giữ tờ làm dở, luật lạ, mức thưởng. */
public class ThuTruyNa {
	public static void main(String[] a) {
		List<String> kho = IntStream.range(0, 162).mapToObj(i -> "b" + i).toList();
		Set<String> gap = new HashSet<>();
		for (long t = 54; t < 108; t++) gap.addAll(LuatTruyNa.bocBa(kho, t));
		Kiem.dung("mot vong 54 tuan gap du 162 boss, khong ai lap", gap.size() == 162, gap.size());
		Kiem.dung("cung tuan thi cung ba ten", LuatTruyNa.bocBa(kho, 9).equals(LuatTruyNa.bocBa(kho, 9)) && LuatTruyNa.bocBa(kho, 9).size() == 3, LuatTruyNa.bocBa(kho, 9));
		Kiem.dung("kho nho hoac rong khong vang", LuatTruyNa.bocBa(List.of("x", "y"), 5).size() == 2 && LuatTruyNa.bocBa(List.of(), 5).isEmpty(), "");
		Kiem.dung("chua co to thi theo tuan nay", LuatTruyNa.tuanGiu(0, 0, 12) == 12, "");
		Kiem.dung("lam do thi giu to cu du vang bao lau", LuatTruyNa.tuanGiu(6, 0b101, 400) == 5, LuatTruyNa.tuanGiu(6, 0b101, 400));
		Kiem.dung("xong ca ba hoac chua ha ai thi sang to moi", LuatTruyNa.tuanGiu(6, 7, 12) == 12 && LuatTruyNa.tuanGiu(6, 0, 12) == 12, "");
		Kiem.gan("luat danh, lam dung", LuatTruyNa.heSo(true, true, true, 0.2, 0.08), 1.2, 1e-9);
		Kiem.gan("luat danh, lam sai", LuatTruyNa.heSo(true, true, false, 0.2, 0.08), 0.92, 1e-9);
		Kiem.gan("luat chiu, lam dung", LuatTruyNa.heSo(false, false, true, 0.2, 0.08), 0.8, 1e-9);
		Kiem.gan("luat chiu khong dung don minh danh", LuatTruyNa.heSo(false, true, true, 0.2, 0.08), 1, 0);
		Set<String> luat = new HashSet<>();
		for (long t = -3; t < 3; t++) luat.add(LuatTruyNa.luat(t).y());
		Kiem.dung("sau tuan lien nhau la sau luat, tuan am khong vang", luat.size() == 6, luat.size());
		Kiem.moKho();
		int sai = 0;
		for (String ma : Kho2.tatCa("boss").keySet()) {
			var q = LuatTruyNa.thuong(ma);
			if (q.isEmpty() || q.values().stream().anyMatch(v -> v <= 0) || !Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc").keySet().containsAll(q.keySet())) sai++;
		}
		Kiem.dung("boss du lieu nao cung co thuong hop le", sai == 0, sai);
		Kiem.xong();
	}
}
