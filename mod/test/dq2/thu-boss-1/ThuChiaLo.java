package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.Difficulty;

/** Phần tính của bài boss-1: chia lô phủ đủ mọi boss, máu phải mất theo độ khó, và khuôn nào cũng có chiêu thật để đem ra cắt. */
public class ThuChiaLo {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		Kiem.dung("150 con thi 15 lo, them mot con thi 16", DlThu2A.soLo(150, 10) == 15 && DlThu2A.soLo(151, 10) == 16, DlThu2A.soLo(150, 10));
		List<String> ds = List.copyOf(Kho2.tatCa("boss").keySet()), gop = new ArrayList<>();
		for (int i = 1; i <= DlThu2A.soLo(ds.size(), 10); i++) gop.addAll(DlThu2A.lo(ds, i, 10));
		Kiem.dung("cac lo noi lai dung bang danh sach boss", gop.equals(ds), gop.size());
		Kiem.gan("do kho de", DlThu2A.mauMong(10, Difficulty.EASY, 20), 6, 0.01);
		Kiem.gan("do kho kho", DlThu2A.mauMong(10, Difficulty.HARD, 20), 15, 0.01);
		Kiem.gan("khong mat qua mau dang co", DlThu2A.mauMong(30, Difficulty.NORMAL, 20), 20, 0.01);

		List<String> thieu = new ArrayList<>(), ngat = new ArrayList<>();
		for (var e : Kho2.tatCa("modun").entrySet()) {
			DlThu2A.ChonKhuon x = DlThu2A.chonKhuon(e.getKey(), Kho2.tatCa("boss"));
			if (x == null) {
				thieu.add(e.getKey() + " khong boss nao dung");
				continue;
			}
			JsonObject o = Kho2.mot("boss", x.boss()).deepCopy();
			o.addProperty("ma", "thu1_" + x.boss());
			o.remove("cach_pha");
			o.remove("luat_san");
			LoaiBoss l = DlNap.dung(o);
			String ten = Json2.chu(x.chieu(), "ten", "");
			Chieu c = l.chieu.stream().filter(y -> y.ten().equals(ten)).findFirst().orElse(null);
			if (c == null || !l.laDuLieu()) thieu.add(e.getKey() + " mat chieu cua " + x.boss());
			else if (Json2.co(e.getValue(), "ngat", false) && c.ngat() <= 6) ngat.add(e.getKey() + " " + c.ngat());
		}
		Kiem.dung("khuon nao cung co chieu that de cat", thieu.isEmpty(), Kho2.tatCa("modun").size() + " khuon, thieu " + thieu);
		Kiem.dung("khuon ngat duoc thi quang bao du dai de bai ngat o tick 6", ngat.isEmpty(), ngat);
		Kiem.xong();
	}
}
