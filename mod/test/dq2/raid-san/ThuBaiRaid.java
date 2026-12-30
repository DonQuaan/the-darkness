package dq2raid;

import chung.Kiem;
import dq2nen.Kho2;
import dq2uyhiep.CongThuc;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

/** Phần tính toán của ba bài thử raid: chỗ đứng để đánh so với giáp mặt trước, và sổ câu kiểm không cho câu nào mất im lặng. */
public class ThuBaiRaid {
	private static Method giap, cos, he;

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kho2.nap(Path.of(System.getProperty("dq2.res")));
		Class<?> gt = Class.forName("dq2quai.NetGiapTruoc"), yl = Class.forName("dq2quai.NetYeuLung");
		giap = ham(gt, "phiaTruoc", float.class, double.class, double.class, double.class);
		cos = ham(yl, "cosHuong", float.class, double.class, double.class);
		he = ham(yl, "heSoHuong", double.class, double.class, double.class);
		choDung();
		bang();
		so();
		canh33();
		Kiem.xong();
	}

	private static Method ham(Class<?> lop, String ten, Class<?>... kieu) throws Exception {
		Method m = lop.getDeclaredMethod(ten, kieu);
		m.setAccessible(true);
		return m;
	}

	/** Phần sát thương Xác Giáp Hà chịu khi người đánh đứng ở cho: giáp trước 0,2 (90 độ), mặt trước 0,05, lưng 1,8, kẹp trong [0,05; 2,2] như SoQuai.chiu. */
	private static double chiu(Vec3 quai, float yaw, Vec3 cho) throws Exception {
		double dx = cho.x - quai.x, dz = cho.z - quai.z;
		double truoc = (boolean) giap.invoke(null, yaw, dx, dz, 90.0) ? 0.2 : 1;
		return Math.clamp(truoc * (double) he.invoke(null, cos.invoke(null, yaw, dx, dz), 0.05, 1.8), 0.05, 2.2);
	}

	private static void choDung() throws Exception {
		Vec3 quai = new Vec3(3.5, 65, -7.5), giua = new Vec3(0.5, 65, 0.5);
		int cuMat = 0;
		double lung = 9, hongThap = 9, hongCao = 0, xaLech = 0;
		for (int y = -180; y < 180; y++) {
			if (0.2 * chiu(quai, y, quai.add(1.5, 0, 0)) < 0.0101) cuMat++;
			lung = Math.min(lung, chiu(quai, y, Thu2A.sauLung(quai, y, 1.5)));
			Vec3 h = Thu2C.choHong(quai, y, giua);
			double c = chiu(quai, y, h);
			hongThap = Math.min(hongThap, c);
			hongCao = Math.max(hongCao, c);
			xaLech = Math.max(xaLech, Math.abs(h.distanceTo(quai) - giua.distanceTo(quai)));
		}
		Kiem.dung("cho dung cu (+x 1,5) co huong than lam nhat tay khong khong bao gio ha noi 0,01 mau", cuMat > 60 && cuMat < 180, cuMat + "/360 huong");
		Kiem.dung("dung sau lung thi huong than nao cung an dam", lung == 1.8, lung);
		Kiem.dung("danh ngang hong thi huong than nao cung dung so sat thuong, cach nhu cu", hongThap == 1 && hongCao == 1 && xaLech < 1e-9, hongThap + " toi " + hongCao + ", lech xa " + xaLech);
		Kiem.dung("dung trung cho con quai van ra mot cho danh duoc", chiu(quai, 30, Thu2C.choHong(quai, 30, quai)) == 1, Thu2C.choHong(quai, 30, quai));
	}

	/** Cảnh của 4A-33: máu riêng gấp 10 mốc thủ thì đòn giáp không đỡ cũng đau thêm đủ để chạm trần, còn máu thường mặc giáp thì không. */
	private static void canh33() {
		CongThuc.So s = CongThuc.So.doc(Kho2.mot("bang", "uyhiep"));
		double mu = s.mu(90), mau = 10 * s.mocThu();
		double thuong = s.t(s.doBen(mau, CongThuc.giamDo(true, 0, 0, 0, 0, s.donThu()))), phep = s.t(s.doBen(mau, CongThuc.giamDo(false, 0, 0, 0, 0, s.donThu())));
		double mat = 0.5 * CongThuc.dau(phep, mu);
		Kiem.dung("mau rieng gap 10 moc thu: hai dinh do ben bang nhau, chieu phep an nua mau cham tran 85 %", Math.abs(thuong - 10) < 1e-9 && Math.abs(phep - 10) < 1e-9
			&& s.tran(true) == 0.85 && mat > 2 * s.tran(true), phep + " moc, chua chan thi lay " + mat + " thanh mau");
		double giap = CongThuc.dau(s.t(s.doBen(20, CongThuc.giamDo(false, 20, 12, 0, 0, s.donThu()))), mu);
		Kiem.dung("canh cu dung sai cho: du netherite ma mau 20 thi don giap khong do khong dau them", giap == 1, giap);
	}

	private static void bang() {
		int[] can = {48, 75, 66};
		List<Map<String, List<String>>> ds = List.of(CauThu.RAID1, CauThu.RAID2, CauThu.RAID3);
		for (int i = 0; i < 3; i++) {
			List<String> cau = ds.get(i).values().stream().flatMap(List::stream).toList();
			Kiem.dung("bang raid-" + (i + 1) + " du cau, khong lap, khong nhom rong", cau.size() == can[i] && cau.stream().distinct().count() == can[i] && ds.get(i).values().stream().noneMatch(List::isEmpty), cau.size());
			Kiem.dung("bang raid-" + (i + 1) + " khong chua chu ma bo chay dung de dem", cau.stream().noneMatch(c -> c.contains("HONG") || c.contains("DAT") || c.contains("TONG")), "");
		}
	}

	private static void so() {
		List<String> in = new ArrayList<>();
		CauThu c = new CauThu("bai", CauThu.doc("# mot\ncau a\ntrum * nga\n# hai\ncau b\ncau c\n"), in::add);
		c.cham("cau a");
		c.bo("mot", "qua 200 tick");
		Kiem.dung("nhom dung giua chung thi in dung cau chua cham", in.equals(List.of("[Thu] CHUA CHAY bai: trum * nga [vi qua 200 tick]")), in);
		c.bo("mot", "lan nua");
		Kiem.dung("cau da bao thi khong bao lai", in.size() == 1, in);
		in.clear();
		c.cham("cau b");
		c.cham("cau la");
		Kiem.dung("cau khong co trong bang thi nhac", in.size() == 1 && in.getFirst().contains("cau la"), in);
		in.clear();
		c.ket();
		Kiem.dung("cuoi bai bao cau sot va chot so", in.size() == 2 && in.getFirst().contains("cau c") && in.getLast().endsWith("bang co 4 cau, da cham 2, chua chay 2"), in);
		CauThu d = new CauThu("bai", CauThu.doc("# mot\ntrum * nga\n"), in::add);
		in.clear();
		d.cham("trum sa_mac_linh_gieng nga");
		d.ket();
		Kiem.dung("phan doi theo luot chay van khop", in.equals(List.of("[Thu] GHI bai: bang co 1 cau, da cham 1, chua chay 0")), in);
	}
}
