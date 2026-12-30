package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.CoChe;
import dq2nen.Kho2;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;

/** Phần thuần của bốn cơ chế: mài lưỡi, lời nguyền, đầu đàn, đội hình; và bốn tệp dữ liệu trỏ đúng lớp. */
public class ThuCoChe05 {
	public static void main(String[] a) throws ReflectiveOperationException {
		Kiem.moKho();
		for (String ma : List.of("mai_luoi_truoc_tran", "vu_khi_mang_loi_nguyen", "dau_dan", "doi_hinh_quai")) {
			JsonObject o = Kho2.mot("coche", ma);
			Kiem.dung(ma + ": het nhap, co so", o != null && !o.has("nhap") && !o.getAsJsonObject("so").isEmpty(), o == null ? "thieu" : o.get("so"));
			Object lop = Class.forName(o.get("lop").getAsString()).getDeclaredConstructor().newInstance();
			Kiem.dung(ma + ": lop cai CoChe", lop instanceof CoChe, lop.getClass().getName());
		}
		maiLuoi();
		loiNguyen();
		dauDan();
		doiHinh();
		Kiem.xong();
	}

	private static void maiLuoi() {
		Kiem.dung("mai: ngoai tran, luoi cun thi mai duoc", CcMaiLuoiTruocTran.vuong(100, 100, 0, 12) == null && CcMaiLuoiTruocTran.vuong(Integer.MAX_VALUE, 100, 11, 12) == null, "");
		Kiem.dung("mai: vua danh nhau thi khong", CcMaiLuoiTruocTran.vuong(99, 100, 0, 12) != null, CcMaiLuoiTruocTran.vuong(99, 100, 0, 12));
		Kiem.dung("mai: con du don thi khong phi luot", CcMaiLuoiTruocTran.vuong(500, 100, 12, 12) != null, CcMaiLuoiTruocTran.vuong(500, 100, 12, 12));
		Kiem.dung("mai: ba kieu", CcMaiLuoiTruocTran.KIEU.size() == 3, CcMaiLuoiTruocTran.KIEU);
	}

	private static void loiNguyen() {
		int[] s = {0, 0};
		for (int i = 0; i < 29; i++) s = CcVuKhiMangLoiNguyen.tien(s[0], s[1], false, 30, 10);
		Kiem.dung("nguyen: 29 con van o buoc 1", s[0] == 0 && s[1] == 29, s[0] + "/" + s[1]);
		s = CcVuKhiMangLoiNguyen.tien(s[0], s[1], false, 30, 10);
		Kiem.dung("nguyen: con thu 30 sang buoc dem, dem lai tu 0", s[0] == 1 && s[1] == 0, s[0] + "/" + s[1]);
		s = CcVuKhiMangLoiNguyen.tien(s[0], s[1], false, 30, 10);
		Kiem.dung("nguyen: ban ngay khong tinh buoc dem", s[0] == 1 && s[1] == 0, s[0] + "/" + s[1]);
		for (int i = 0; i < 10; i++) s = CcVuKhiMangLoiNguyen.tien(s[0], s[1], true, 30, 10);
		Kiem.dung("nguyen: 10 con ban dem thi sach", s[0] == CcVuKhiMangLoiNguyen.SACH && s[1] == 0, s[0] + "/" + s[1]);
		s = CcVuKhiMangLoiNguyen.tien(s[0], s[1], true, 30, 10);
		Kiem.dung("nguyen: sach roi thi dung", s[0] == CcVuKhiMangLoiNguyen.SACH && s[1] == 0, s[0] + "/" + s[1]);
		Kiem.gan("nguyen: mon thuong khong doi", CcVuKhiMangLoiNguyen.he("", 0, 1.2, 1.12), 1, 0);
		Kiem.gan("nguyen: dang nguyen manh hon", CcVuKhiMangLoiNguyen.he("khien", 1, 1.2, 1.12), 1.2, 0);
		Kiem.gan("nguyen: sach van giu suc", CcVuKhiMangLoiNguyen.he("mau", CcVuKhiMangLoiNguyen.SACH, 1.2, 1.12), 1.12, 0);
		Kiem.dung("nguyen: trang noi dung tien do", CcVuKhiMangLoiNguyen.viec(1, 4, 30, 10).contains("4/10"), CcVuKhiMangLoiNguyen.viec(1, 4, 30, 10));
	}

	private static void dauDan() {
		Kiem.dung("dan: bo qua quai cua boss va raid", CcDauDan.cuaTran(List.of("dqboss.thu")) && CcDauDan.cuaTran(List.of("x", "dqraid")), "");
		Kiem.dung("dan: quai thuong va quai 2.0 thi nhan", !CcDauDan.cuaTran(List.of("dq2.quai.ma", "dqquai.hang.tinhanh", CcDauDan.THE)), "");
		for (String the : List.of("dq2raid", "dq2.boss", "dq2.giu.honthu", "dqkhu.quai", "dqmay.sach", "quantri.spawner"))
			Kiem.dung("dan: bo qua the " + the, CcDauDan.cuaTran(List.of("dq2.quai.ma", the)), the);
		Kiem.dung("dan: quai 2.0 co ten loai van nhan", CcDauDan.tenDuoc(true, List.of("dq2.quai.ma")) && CcDauDan.tenDuoc(false, List.of()), "");
		Kiem.dung("dan: quai duoc dat ten thi bo qua", !CcDauDan.tenDuoc(true, List.of()) && !CcDauDan.tenDuoc(true, List.of("dq2.daudan")), "");
		Kiem.gan("dan: tam ep toi da 16", CcDauDan.tam(40), 16, 0);
		Kiem.gan("dan: tam toi thieu 4", CcDauDan.tam(-1), 4, 0);
		double[] ra = CcDauDan.huong(3, 0, 6, 0, 10);
		Kiem.dung("dan: chay ra xa cho dau dan nga", Math.abs(ra[0] - 13) < 1e-9 && Math.abs(ra[1]) < 1e-9, ra[0] + "," + ra[1]);
		double[] trung = CcDauDan.huong(2, 5, 2, 5, 10);
		Kiem.dung("dan: trung diem van co huong, khong NaN", trung[0] == 12 && trung[1] == 5, trung[0] + "," + trung[1]);
		khoaNham();
	}

	/** Việc nhắm của game: đang chạy thì mỗi tick đặt lại mục tiêu, dừng thì quên. */
	private static final class Nham extends Goal {
		private final Object[] muc;

		Nham(Object[] muc) {
			this.muc = muc;
			setFlags(EnumSet.of(Goal.Flag.TARGET));
		}

		@Override
		public boolean canUse() {
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			muc[0] = "nguoi";
			return true;
		}

		@Override
		public void start() {
			muc[0] = "nguoi";
		}

		@Override
		public void stop() {
			muc[0] = null;
		}
	}

	private static void khoaNham() {
		Kiem.dung("dan: mo duoc bo chon muc tieu cua quai", CcDauDan.CHON_MUC != null && CcDauDan.CHON_MUC.getType() == GoalSelector.class, CcDauDan.CHON_MUC);
		Object[] muc = {null};
		var chon = new GoalSelector();
		chon.addGoal(1, new Nham(muc));
		chon.tick();
		muc[0] = null;
		chon.tick();
		Kiem.dung("dan: chi xoa muc tieu thi viec nham dat lai ngay", muc[0] != null, muc[0]);
		CcDauDan.khoaNham(chon, true);
		muc[0] = null;
		int nham = 0;
		for (int i = 0; i < 80; i++) {
			chon.tick();
			if (muc[0] != null) nham++;
		}
		Kiem.dung("dan: khoa thi suot 80 nhip khong nham lai", nham == 0, nham);
		CcDauDan.khoaNham(chon, false);
		chon.tick();
		Kiem.dung("dan: mo khoa thi nham lai nhu thuong", muc[0] != null, muc[0]);
	}

	private static void doiHinh() {
		int che = CcDoiHinhQuai.CHE, ban = CcDoiHinhQuai.BAN, vong = CcDoiHinhQuai.VONG;
		int[] v = CcDoiHinhQuai.chiaVai(List.of(false, true, false, false), List.of(20d, 20d, 40d, 16d));
		Kiem.dung("hinh: bo xuong ban, hai con day mau chan, con yeu vong", v[1] == ban && v[2] == che && v[0] == che && v[3] == vong, java.util.Arrays.toString(v));
		int[] w = CcDoiHinhQuai.chiaVai(List.of(false, false, false), List.of(20d, 20d, 20d));
		Kiem.dung("hinh: khong co dua ban van co chan va vong", w[0] == che && w[1] == che && w[2] == vong, java.util.Arrays.toString(w));
		int[] x = CcDoiHinhQuai.chiaVai(List.of(true, true, true), List.of(20d, 20d, 20d));
		Kiem.dung("hinh: toan cung thu thi ban ca", x[0] == ban && x[1] == ban && x[2] == ban, java.util.Arrays.toString(x));
		Kiem.dung("hinh: vai chan con han moi tinh", CcDoiHinhQuai.conChan(new int[] {che, 101}, 100) && !CcDoiHinhQuai.conChan(new int[] {che, 100}, 100), "");
		Kiem.dung("hinh: khong vai hoac vai khac thi khong phai chan", !CcDoiHinhQuai.conChan(null, 0) && !CcDoiHinhQuai.conChan(new int[] {vong, 9}, 0), "");
		Kiem.dung("hinh: toan rong khong loi", CcDoiHinhQuai.chiaVai(List.of(), List.of()).length == 0, "");
	}
}
