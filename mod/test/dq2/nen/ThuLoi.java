import chung.Kiem;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.loi.HoiChieu;
import dq2nen.loi.LuatDon;
import dq2nen.loi.ThamSo;
import dq2nen.loi.TuiRut;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

/** Lõi thuần của dq2nen: luật nhân sát thương, hồi chiêu, túi rút, tham số, đọc kho. */
public class ThuLoi {
	public static void main(String[] a) {
		LuatDon d = new LuatDon(true, 10, 100);
		d.nhan(LuatDon.BAC, 1.42);
		d.nhan(LuatDon.CO_CHE, 1.2);
		d.nhan(LuatDon.CO_CHE, 1.3);
		Kiem.gan("co che gop bi ep 1,35", d.xong(), 10 * 1.42 * 1.35, 1e-9);
		d.nhan(LuatDon.DOI, 1.9);
		Kiem.gan("doi bi ep 1,35", d.xong(), 10 * 1.42 * 1.35 * 1.35, 1e-9);
		d.nhan(LuatDon.VAI, Double.NaN);
		Kiem.dung("NaN bi bo", Double.isFinite(d.xong()), d.xong());
		LuatDon c = new LuatDon(false, 5, 20);
		c.nhan(LuatDon.UY_HIEP, 10);
		c.nhan(LuatDon.NEN, 0.6);
		Kiem.gan("nen: mot don toi da 60 % mau", c.xong(), 12, 1e-9);
		LuatDon n = new LuatDon(false, 18, 20);
		n.nhan(LuatDon.NEN, 0.6);
		Kiem.gan("don von da nang thi khong nhe di", n.xong(), 18, 1e-9);
		Kiem.dung("so khong lo giu nguyen", !LuatDon.hopLe(Float.MAX_VALUE) && !LuatDon.hopLe(Double.NaN), "");
		HoiChieu h = new HoiChieu();
		Kiem.dung("hoi chieu", h.dung("x", 100, 40) && !h.dung("x", 139, 40) && h.dung("x", 140, 40), h.con("x", 150));
		h.bot("x", 150, 20);
		Kiem.dung("bot hoi", h.con("x", 150) == 10, h.con("x", 150));
		TuiRut<Integer> t = new TuiRut<>(List.of(1, 2, 3, 4));
		Random r = new Random(5);
		int truoc = 0, trung = 0;
		for (int v = 0; v < 200; v++) {
			HashSet<Integer> vong = new HashSet<>();
			for (int i = 0; i < 4; i++) {
				int x = t.rut(r);
				if (x == truoc) trung++;
				truoc = x;
				vong.add(x);
			}
			if (vong.size() != 4) trung += 100;
		}
		Kiem.dung("tui rut du vong, khong lap lien", trung == 0, trung);
		Kiem.moKho();
		Kiem.dung("doc duoc kho", Kho2.tatCa("modun").size() >= 40 && Kho2.tatCa("net").size() == 24, Kho2.cacLoai());
		ThamSo p = new ThamSo(Kho2.mot("modun", "vong_no"), JsonParser.parseString("{\"ban_kinh\":99}").getAsJsonObject(), 0);
		Kiem.dung("tham so bi ep khoang", p.so("ban_kinh") == 5 && p.nguyen("xa") == 7, p.so("ban_kinh"));
		Kiem.nem("tham so la bi tu choi", () -> new ThamSo(Kho2.mot("modun", "vong_no"), JsonParser.parseString("{\"la\":1}").getAsJsonObject(), 0));
		Kiem.xong();
	}
}
