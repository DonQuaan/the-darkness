package dq2vai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.List;
import java.util.UUID;

/** Tiễn Thủ: Nhịp Thở cộng và mất, điểm yếu, đòn của từng chiêu, khống chế boss, mũi dội; tệp dữ liệu khớp với mã. */
public class ThuTienThu {
	public static void main(String[] a) {
		nhipTho();
		chumTen();
		soDon();
		phanBiet();
		Kiem.moGame();
		Kiem.moKho();
		duLieu();
		Kiem.xong();
	}

	private static void nhipTho() {
		Kiem.gan("chua co nac", VaiTienThu.heNhip(0), 1, 1e-9);
		Kiem.gan("moi nac 3 %", VaiTienThu.heNhip(2), 1.06, 1e-9);
		Kiem.gan("tran 15 %", VaiTienThu.heNhip(9), 1.15, 1e-9);
		Kiem.gan("so am coi nhu 0", VaiTienThu.heNhip(-3), 1, 1e-9);

		VaiTienThu.ChuoiTen c = new VaiTienThu.ChuoiTen();
		for (int i = 0; i < 7; i++) {
			UUID t = UUID.randomUUID();
			c.ban(t, i * 20);
			Kiem.dung("phat " + i + " trung duoc tinh", c.trung(t), c.chuoi());
			c.bo(t);
		}
		Kiem.dung("chuoi dung o 5", c.chuoi() == 5, c.chuoi());
		UUID hut = UUID.randomUUID();
		c.ban(hut, 200);
		int mat = c.catDat(hut);
		Kiem.dung("mot mui cam dat mat ca chuoi", mat == 5 && c.chuoi() == 0, mat);
		Kiem.dung("so khong giu mui cu", c.dangBay() == 0, c.dangBay());
		Kiem.dung("mui la khong ro thi khong tinh", !c.trung(hut) && c.catDat(hut) == 0, c.chuoi());
	}

	private static void chumTen() {
		VaiTienThu.ChuoiTen c = new VaiTienThu.ChuoiTen();
		UUID a = UUID.randomUUID(), b = UUID.randomUUID(), d = UUID.randomUUID();
		c.ban(a, 5);
		c.ban(b, 5);
		c.ban(d, 5);
		Kiem.dung("chum ba mui trung mot", c.trung(a) && c.chuoi() == 1, c.chuoi());
		Kiem.dung("chum ay khong cong lan hai", !c.trung(b) && c.chuoi() == 1, c.chuoi());
		Kiem.dung("mui con lai cam dat khong phat", c.catDat(d) == 0 && c.chuoi() == 1, c.chuoi());
		c.bo(a);
		c.bo(b);
		UUID e = UUID.randomUUID(), f = UUID.randomUUID();
		c.ban(e, 40);
		c.ban(f, 40);
		Kiem.dung("mui dau cua chum cam dat thi cho mui sau", c.catDat(e) == 0 && c.chuoi() == 1, c.chuoi());
		Kiem.dung("ca chum hut moi mat", c.catDat(f) == 1 && c.chuoi() == 0, c.chuoi());
		UUID g = UUID.randomUUID(), h = UUID.randomUUID();
		c.ban(g, 80);
		c.trung(g);
		c.bo(g);
		c.ban(h, 100);
		c.bo(h);
		Kiem.dung("mui bien mat khong ro ly do khong phat", c.chuoi() == 1 && c.dangBay() == 0, c.chuoi());
		UUID i = UUID.randomUUID(), j = UUID.randomUUID();
		c.ban(i, 120);
		c.ban(j, 120);
		c.bo(i);
		Kiem.dung("mot mui cua chum bien mat, mui kia cam dat van mat chuoi", c.catDat(j) == 1 && c.chuoi() == 0, c.chuoi());
		UUID k = UUID.randomUUID();
		c.ban(k, 140);
		Kiem.dung("chua co chuoi thi hut khong mat gi", c.catDat(k) == 0 && c.chuoi() == 0 && c.dangBay() == 0, c.chuoi());
	}

	private static void soDon() {
		Kiem.dung("dau tinh tu 70 % chieu cao", VaiTienThu.diemYeu(65.4, 64, 2) && !VaiTienThu.diemYeu(65.3, 64, 2), "");
		Kiem.dung("vat khong chieu cao thi khong co dau", !VaiTienThu.diemYeu(64, 64, 0), "");
		Kiem.gan("Mui Xuyen 190 %", VaiTienThu.heXuyen(false), 1.9, 1e-9);
		Kiem.gan("trung dau them 40 %", VaiTienThu.heXuyen(true), 2.66, 1e-9);
		Kiem.gan("Mua No tong 540 %", VaiTienThu.SO_MUI_NO * VaiTienThu.HE_NO, 5.4, 1e-9);
		Kiem.dung("Mua No keo dung 3 giay", VaiTienThu.SO_MUI_NO * VaiTienThu.CACH_NO == 60, "");
		for (int bac : new int[] {5, 7}) Kiem.gan("Sao Mai yeu bac " + bac, VaiTienThu.soMuiSao(bac) * VaiTienThu.heMuiSao(bac), 2.1, 1e-9);
		for (int bac : new int[] {8, 12}) Kiem.gan("Sao Mai du bac " + bac, VaiTienThu.soMuiSao(bac) * VaiTienThu.heMuiSao(bac), 3.5, 1e-9);
		Kiem.dung("ban du 10 mui, vung 8", VaiTienThu.soMuiSao(8) == 10 && VaiTienThu.banKinhSao(8) == 8, "");
		Kiem.dung("ban yeu hep va it mui hon", VaiTienThu.soMuiSao(7) == 6 && VaiTienThu.banKinhSao(7) == 5, "");
	}

	private static void phanBiet() {
		Kiem.dung("quai thuong cham du 3 giay", VaiTienThu.khongChe(VaiTienThu.GHIM, false) == 60, "");
		Kiem.dung("boss chi mot phan tu", VaiTienThu.khongChe(VaiTienThu.GHIM, true) == 15, "");
		Kiem.dung("the boss", VaiTienThu.laBoss(List.of("dqboss")) && VaiTienThu.laBoss(List.of("dqraid.boss")), "");
		Kiem.dung("linh cua boss khong phai boss", !VaiTienThu.laBoss(List.of("dqboss", "dqboss.linh")) && !VaiTienThu.laBoss(List.of("abc")), "");
		Kiem.dung("hung than va con dang giu cung tinh la boss", VaiTienThu.laBoss(List.of("dqquai.hang.hungthan")) && VaiTienThu.laBoss(List.of("dq2.giu")), "");
		Kiem.dung("tinh nhue va quai khong the thi khong", !VaiTienThu.laBoss(List.of("dqquai.hang.tinhnhue")) && !VaiTienThu.laBoss(List.of()), "");
		Kiem.dung("ten doi nguoc la da doi vao nguoi", VaiTienThu.doiHuong(1.5, 0.2, -0.3, -0.04), "");
		Kiem.dung("ten roi theo trong luc khong tinh la doi", !VaiTienThu.doiHuong(1.5, 0.2, 1.2, 0.16) && !VaiTienThu.doiHuong(1.5, 0.2, 0, 0), "");
	}

	private static void duLieu() {
		JsonObject o = Kho2.mot("vai", VaiTienThu.MA);
		Kiem.dung("co tep vai", o != null, "");
		Kiem.dung("khong con nhap", !o.has("nhap"), "");
		Kiem.dung("lop dung duoc", DqVai.moLop(VaiTienThu.MA, o) instanceof VaiTienThu, Json2.chu(o, "lop", ""));
		Kiem.gan("gay", Json2.so(o, "gay", 0), 1.16, 1e-9);
		Kiem.gan("chiu", Json2.so(o, "chiu", 0), 1.02, 1e-9);
		Kiem.gan("cong cho ban", Json2.so(o, "ban_cong", 0), 0.03, 1e-9);
		Kiem.gan("song cho ban", Json2.so(o, "ban_song", 0), 0.01, 1e-9);
		JsonObject x = ChieuVai.chieu(o, "a"), y = ChieuVai.chieu(o, "b");
		Kiem.dung("nhanh a la Mui Xuyen 10 giay", Json2.chu(x, "ma", "").equals(VaiTienThu.MUI_XUYEN) && Json2.nguyen(x, "hoi", 0) == 200, x);
		Kiem.dung("nhanh b la Mua No 14 giay", Json2.chu(y, "ma", "").equals(VaiTienThu.MUA_NO) && Json2.nguyen(y, "hoi", 0) == 280, y);
		double danh = SoVai.diem(o, "danh"), bi = SoVai.diem(o, "bi_danh");
		Kiem.dung("vach trong khoang", danh >= 1 && danh <= 3 && bi >= 1 && bi <= 6, danh + " / " + bi);
		Kiem.dung("trung dau duoc 5 diem", danh + VaiTienThu.DIEM_DAU == 5, danh + VaiTienThu.DIEM_DAU);
		Kiem.dung("du huong dan", Json2.ds(o, "loi_dung").size() >= 3 && o.getAsJsonArray("meo").size() >= 3, "");
	}
}
