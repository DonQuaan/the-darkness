package dqboss;

import chung.Kiem;
import java.util.List;
import java.util.Set;

/** Phần tính của bài máy thử boss-2: tách đòn của boss khỏi đòn lạ, nhận ra quái của mod, chọn lúc gió còn thổi đủ lâu. */
public final class ThuSoDon {
	public static void main(String[] a) {
		// số của jar 3: đòn boss 18 cộng một nhát lạ 12, trước đây cộng thành 30
		var s = new DlThu2B.SoDon();
		s.ghi(18, true, false);
		s.ghi(12, false, true);
		Kiem.gan("chi cong don cua boss", s.boss, 18, 1e-9);
		Kiem.gan("don la vao so rieng", s.khac, 12, 1e-9);
		Kiem.dung("don la thi phai do lai", s.la == 1, s.la);
		s.xoa();
		s.ghi(0.5, false, false);
		Kiem.dung("mau mat vi san khong phai don la", s.la == 0 && s.boss == 0 && s.khac == 0.5, s.la + " " + s.boss + " " + s.khac);

		Kiem.dung("than boss sot lai la quai cua mod", "dqboss".equals(DlThu2B.theMod(List.of("dqboss"))), DlThu2B.theMod(List.of("dqboss")));
		Kiem.dung("chua vung la quai cua mod", "dq2.chuavung".equals(DlThu2B.theMod(List.of("abc", "dq2.chuavung"))), DlThu2B.theMod(List.of("abc", "dq2.chuavung")));
		Kiem.dung("quai thuong, ke ca con duoc quay hang, khong phai", DlThu2B.theMod(Set.of("dqquai.hang.khoe", "runeforged")) == null && DlThu2B.theMod(Set.of()) == null, "");

		// ngưỡng của bài phải khớp luật thật của vòng bán kính 2,5
		Kiem.dung("2,89 khoi con trong vong", MdChiuChung.trong(DlThu2B.VONG - 0.01, 0, 0, 2.5, false), DlThu2B.VONG);
		Kiem.dung("2,91 khoi la ngoai vong", !MdChiuChung.trong(DlThu2B.VONG + 0.01, 0, 0, 2.5, false), DlThu2B.VONG);

		// đối chiếu với pha thật từng tick: conGio đúng khi và chỉ khi mọi tick trong quãng ấy đều là THOI
		int sai = 0, dung = 0, dungDai = 0;
		for (int dem = 1; dem < 1000; dem++) for (int can : new int[] {45, 90}) {
			boolean moi = true;
			for (int i = 0; i <= can; i++) moi &= LsGioThoi.pha(dem + i, 320) == LsGioThoi.Pha.THOI;
			if (moi) dung++;
			if (moi && can == 90) dungDai++; // quãng dài nhất bài cần: không bao giờ có thì bước đợi gió quá hạn
			if (moi != DlThu2B.conGio(dem, 320, can)) sai++;
		}
		Kiem.dung("quang gio con du khop voi pha that", sai == 0 && dung > dungDai && dungDai > 0, sai + " tick lech, " + dung + " tick du gio, " + dungDai + " tick du ca 90");
		Kiem.xong();
	}
}
