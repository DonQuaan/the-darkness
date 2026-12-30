package dq2coche;

import chung.Kiem;
import dq2coche.CcLienTramBaChua.LuatLienTram;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Liên trảm: bốc ba chúa sức tăng dần, bốc phước, thưởng dồn, hệ số phước. */
public class ThuLienTram {
	public static void main(String[] a) {
		Kiem.moKho();
		Map<String, String> kho = new LinkedHashMap<>();
		Kho2.tatCa("boss").forEach((ma, o) -> kho.put(ma, Json2.chu(o, "hang", "")));
		int sai = 0;
		Set<List<String>> khac = new HashSet<>();
		for (long i = 0; i < 300; i++) {
			List<String> ds = LuatLienTram.baChua(kho, i);
			if (ds.size() != 3 || !"BAS".equals(kho.get(ds.get(0)) + kho.get(ds.get(1)) + kho.get(ds.get(2)))) sai++;
			if (!ds.equals(LuatLienTram.baChua(kho, i))) sai++;
			khac.add(ds);
		}
		Kiem.dung("luon mot B, mot A, mot S va on dinh theo hat", sai == 0, sai);
		Kiem.dung("bo ba doi theo luot", khac.size() > 250, khac.size());
		List<String> thieu = LuatLienTram.baChua(Map.of("x", "B", "y", "B", "z", "A", "t", "B"), 4);
		Kiem.dung("thieu hang S thi bu con khac, van khong trung", new HashSet<>(thieu).size() == 3 && thieu.getLast().equals("z"), thieu);
		Kiem.dung("duoi ba con thi rong", LuatLienTram.baChua(Map.of("x", "B", "y", "S"), 1).isEmpty(), "");
		int trung = 0;
		for (long i = 0; i < 200; i++) {
			List<String> p = LuatLienTram.chonBa(LuatLienTram.PHUOC.keySet(), List.of("giao", "hut"), i);
			if (new HashSet<>(p).size() != 3 || p.contains("giao") || p.contains("hut") || !p.equals(LuatLienTram.chonBa(LuatLienTram.PHUOC.keySet(), List.of("giao", "hut"), i))) trung++;
		}
		Kiem.dung("ba phuoc khac nhau, khong lap cai da co, mo lai khong doi", trung == 0, trung);
		Kiem.gan("thuong chua thu nhat", LuatLienTram.heThuong(1, 1.5), 1, 0);
		Kiem.gan("thuong chua thu ba", LuatLienTram.heThuong(3, 1.5), 2.25, 1e-9);
		Kiem.gan("hai phuoc danh nhan voi nhau", LuatLienTram.heSo(List.of("giao", "sat"), true, false, false, true, false), 1.38, 1e-9);
		Kiem.gan("lieu mang chi an khi duoi nua mau", LuatLienTram.heSo(List.of("lieu"), true, false, true, true, true), 1, 0);
		Kiem.gan("khien va dung vung khi chiu don", LuatLienTram.heSo(List.of("khien", "vung", "giao"), false, true, true, true, true), 0.595, 1e-9);
		Kiem.gan("so thu sai khong lam thuong tut duoi goc", LuatLienTram.heThuong(0, 1.5), 1, 0);
		Kiem.dung("con duoi ba phuoc thi dua het phan con lai", LuatLienTram.chonBa(List.of("a", "b"), List.of("b"), 1).equals(List.of("a")) && LuatLienTram.chonBa(List.of("a"), List.of("a"), 1).isEmpty(), "");
		Kiem.dung("kho rong thi khong co chuoi", LuatLienTram.baChua(Map.of(), 1).isEmpty(), "");
		int trong = 0;
		for (String x : LuatLienTram.PHUOC.keySet()) if (!x.equals("hut") && LuatLienTram.heSo(List.of(x), true, true, true, true, true) == 1 && LuatLienTram.heSo(List.of(x), false, true, true, true, true) == 1) trong++;
		Kiem.dung("phuoc nao cung co tac dung", trong == 0, trong);
		Kiem.xong();
	}
}
