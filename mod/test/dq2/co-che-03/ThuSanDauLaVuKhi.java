package dq2coche;

import chung.Kiem;
import java.util.Set;

/** Sân đấu là vũ khí: khối nào làm đạo cụ gì, và đạo cụ nghỉ đúng hạn. */
public class ThuSanDauLaVuKhi {
	public static void main(String[] a) {
		thu("lua trai dang chay", CcSanDauLaVuKhi.daoCu("campfire", true, false, false), "lua");
		thu("lo cao dang nung", CcSanDauLaVuKhi.daoCu("blast_furnace", true, false, true), "lua");
		thu("lua da tat", CcSanDauLaVuKhi.daoCu("soul_campfire", false, false, true), "");
		thu("den tren cot", CcSanDauLaVuKhi.daoCu("lantern", true, true, false), "den");
		thu("den dat duoi dat", CcSanDauLaVuKhi.daoCu("soul_lantern", true, false, false), "");
		thu("den bien khong phai cot den", CcSanDauLaVuKhi.daoCu("sea_lantern", false, true, false), "");
		thu("khoi ke nuoc", CcSanDauLaVuKhi.daoCu("dirt", false, false, true), "nuoc");
		thu("khoi kho", CcSanDauLaVuKhi.daoCu("stone", false, true, false), "");
		Kiem.dung("chua dung bao gio thi san", CcSanDauLaVuKhi.sanSang(null, 5), 5);
		Kiem.dung("chua het nghi", !CcSanDauLaVuKhi.sanSang(600, 599), 599);
		Kiem.dung("het nghi", CcSanDauLaVuKhi.sanSang(600, 600), 600);
		Kiem.dung("boss du lieu khong bi hat", CcSanDauLaVuKhi.laBoss(Set.of("dqboss", "dqboss.moc_tinh")), "dqboss");
		Kiem.dung("trum raid khong bi hat", CcSanDauLaVuKhi.laBoss(Set.of("dqraid", "dqraid.boss")), "dqraid.boss");
		Kiem.dung("quai thuong thi hat duoc", !CcSanDauLaVuKhi.laBoss(Set.of("dqraid", "dqquai.hang.hungthan")), "hungthan");
		Kiem.xong();
	}

	private static void thu(String y, String thay, String can) {
		Kiem.dung(y, thay.equals(can), thay);
	}
}
