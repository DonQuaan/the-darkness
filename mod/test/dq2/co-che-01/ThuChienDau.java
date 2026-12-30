package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.He;
import dq2nen.Kho2;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Bốn cơ chế chiến đấu: phần tính, số trong tệp dữ liệu và chỗ mã đọc số ấy. */
public class ThuChienDau {
	private static double so(String ma, String ten) {
		return Kho2.mot("coche", ma).getAsJsonObject("so").get(ten).getAsDouble();
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		soTrangThai();
		phanUng();
		theThu();
		doChuan();
		bien();
		duLieu();
		Kiem.xong();
	}

	/** Đánh n đòn cách nhau cach tick, trả số đòn tới lúc đầy vạch; -1 khi sau 200 đòn vẫn chưa đầy. */
	private static int soDonDay(double st, double mau, int cach, boolean khac) {
		double v = 0;
		for (int i = 1; i <= 200; i++) {
			v = Math.min(100, CcSoTrangThai.con(v, cach, (int) so("so_trang_thai", "giu"), so("so_trang_thai", "tut")) + CcSoTrangThai.nap(st, mau, khac));
			if (v >= 100) return i;
		}
		return -1;
	}

	private static void soTrangThai() {
		int thuong = soDonDay(8, 40, 13, false), boss = soDonDay(8, 2000, 13, false), tam = soDonDay(8, 40, 13, true), cham = soDonDay(8, 2000, 200, false);
		Kiem.dung("quai 40 mau: day vach trong 4 toi 7 don", thuong >= 4 && thuong <= 7, thuong);
		Kiem.dung("boss: van day duoc, khong qua 13 don", boss > thuong && boss <= 13, boss);
		Kiem.dung("tam khac net thi cham hon", tam > thuong, tam);
		Kiem.dung("danh roi rac 10 giay mot don thi khong bao gio day", cham == -1, cham);
		Kiem.dung("trong 6 giay khong tut, qua thi tut, khong am", CcSoTrangThai.con(100, 120, 120, 15) == 100 && CcSoTrangThai.con(100, 160, 120, 15) == 70 && CcSoTrangThai.con(100, 9999, 120, 15) == 0, "");
		double he = so("so_trang_thai", "he"), them = so("so_trang_thai", "them"), mot = CcSoTrangThai.bung(he, 1, them);
		Kiem.dung("bung hai vach mot luot loi hon hai lan bung le", CcSoTrangThai.bung(he, 2, them) > 2 * mot && CcSoTrangThai.bung(he, 0, them) == 0, CcSoTrangThai.bung(he, 2, them));
		Kiem.gan("bung ca bon vach van trong tam mot don lon", CcSoTrangThai.bung(he, 4, them), 9.84, 0.01);
		Kiem.dung("nguyen to ra dung vach", CcSoTrangThai.loai("") == 0 && CcSoTrangThai.loai("chay") == 1 && CcSoTrangThai.loai("uot") == 2 && CcSoTrangThai.loai("set") == 3, "");
	}

	private static String ten(String mang, String toi) {
		var u = CcPhanUngNguyenTo.tra(mang, toi);
		return u == null ? "" : u.ten();
	}

	private static void phanUng() {
		Kiem.dung("uot roi set la Dan dien", ten("uot", "set").equals("Dẫn điện") && ten("set", "uot").equals("Dẫn điện"), ten("uot", "set"));
		Kiem.dung("buot roi nen la Vo bang, nen roi buot thi khong", ten("buot", "nen").equals("Vỡ băng") && ten("nen", "buot").isEmpty(), ten("buot", "nen"));
		Kiem.dung("lua gap nuoc, gap buot la Boc hoi", ten("chay", "uot").equals("Bốc hơi") && ten("buot", "chay").equals("Bốc hơi"), ten("chay", "uot"));
		Kiem.dung("chay roi nen la No than", ten("chay", "nen").equals("Nổ than"), ten("chay", "nen"));
		boolean trung = false;
		for (String n : new String[] {"uot", "set", "buot", "nen", "chay", ""}) trung |= !ten(n, n).isEmpty() || !ten("", n).isEmpty() || !ten(n, "").isEmpty();
		Kiem.dung("mot nguyen to lap lai hoac don thuong thi khong no", !trung, trung);
		for (int i = 0; i < CcPhanUngNguyenTo.TAT.size(); i++) {
			var u = CcPhanUngNguyenTo.TAT.get(i);
			Kiem.dung(u.ten() + ": so thu tu khop o trong so tay, hat co that", u.so() == i && He.hat(u.hat()) != net.minecraft.core.particles.ParticleTypes.SMOKE, u.hat());
		}
		Kiem.dung("mon goc", CcPhanUngNguyenTo.theoMon("copper_sword", "", false).equals("set") && CcPhanUngNguyenTo.theoMon("iron_axe", "", false).equals("nen")
			&& CcPhanUngNguyenTo.theoMon("trident", "", false).equals("uot") && CcPhanUngNguyenTo.theoMon("iron_sword", "", true).equals("chay"), "");
		Kiem.dung("cuoc va kiem thuong khong mang nguyen to", CcPhanUngNguyenTo.theoMon("iron_pickaxe", "", false).isEmpty() && CcPhanUngNguyenTo.theoMon("iron_sword", "", false).isEmpty(), "");
		Kiem.dung("he cua mon 2.0 thang loai mon", CcPhanUngNguyenTo.theoMon("copper_axe", "suong", true).equals("buot"), CcPhanUngNguyenTo.theoMon("copper_axe", "suong", true));
	}

	private static void theThu() {
		Kiem.dung("so nac theo mau, co san va tran", CcVachTheThu.can(60, 0) == 4 && CcVachTheThu.can(300, 0) == 8 && CcVachTheThu.can(90000, 0) == 12, CcVachTheThu.can(300, 0));
		Kiem.dung("moi lan vo thi dai hon, toi da gap doi", CcVachTheThu.can(60, 1) == 5 && CcVachTheThu.can(60, 4) == 8 && CcVachTheThu.can(60, 50) == 8, CcVachTheThu.can(60, 50));
		Kiem.dung("nghi 4 giay moi hoi, moi giay mot nac", CcVachTheThu.hoi(3, 80, 80) == 3 && CcVachTheThu.hoi(3, 120, 80) == 1 && CcVachTheThu.hoi(3, 900, 80) == 0, "");
		double he = so("vach_the_thu", "he"), phan = so("vach_the_thu", "phan_mat");
		Kiem.gan("ket lieu khi muc tieu con day mau", CcVachTheThu.ketLieu(10, he, 0, phan), 30, 0.001);
		Kiem.gan("phan cong theo mau da mat co tran", CcVachTheThu.ketLieu(10, he, 1e6, phan), 45, 0.001);
		Kiem.dung("bam loan khong thanh don nang", !CcVachTheThu.duLuc(true, 2, 10) && CcVachTheThu.duLuc(true, 9, 10) && !CcVachTheThu.duLuc(false, 15, 10), "");
		Kiem.gan("cung: lay theo don that", CcVachTheThu.gocDon(1, 10), 7, 0.001);
		Kiem.gan("chuy tu troi: khong qua hai lan so tren mon", CcVachTheThu.gocDon(6, 400), 12, 0.001);
	}

	private static void doChuan() {
		int cua = (int) so("do_chuan", "cua"), nghi = (int) so("do_chuan", "nghi");
		Kiem.dung("cua so dung 0,3 giay", cua == 6 && CcDoChuan.chuan(6, cua, 100, nghi) && !CcDoChuan.chuan(7, cua, 100, nghi) && !CcDoChuan.chuan(-1, cua, 100, nghi), cua);
		int an = 0;
		for (int t = 0; t < 200; t++) if (CcDoChuan.chuan(t % 7, cua, 7, nghi)) an++;
		Kiem.dung("bam khien lien tuc moi 7 tick thi khong lan nao chuan", an == 0, an);
		Kiem.dung("phai quay mat ve phia don", CcDoChuan.truocMat(0, 1, 0.3, 2) && !CcDoChuan.truocMat(0, 1, 0.3, -2) && !CcDoChuan.truocMat(0, 1, 0, 0), "");
		Kiem.gan("phan mot nua suc danh", CcDoChuan.phan(10, so("do_chuan", "phan"), 7, so("do_chuan", "tran_phan")), 5, 0.001);
		Kiem.gan("quai qua manh: luc phan co tran", CcDoChuan.phan(900, so("do_chuan", "phan"), 7, so("do_chuan", "tran_phan")), 21, 0.001);
		Kiem.dung("bac quen tay", CcDoChuan.bac(0) == 0 && CcDoChuan.bac(29) == 0 && CcDoChuan.bac(30) == 1 && CcDoChuan.bac(299) == 2 && CcDoChuan.bac(1_000_000) == 3, CcDoChuan.bac(300));
		Kiem.dung("ba nac The nam duoi tran 1,35 cua lop co che", 1 + 3 * so("do_chuan", "moi_the") <= 1.35, 1 + 3 * so("do_chuan", "moi_the"));
	}

	/** Ca biên: số 0, số âm, số khổng lồ, thẻ gần giống nhau. */
	private static void bien() {
		Kiem.dung("mau toi da bang 0 van ra so huu han trong khoang", CcSoTrangThai.nap(5, 0, false) == 34 && CcSoTrangThai.nap(0, 0, false) == 8 && CcSoTrangThai.nap(1e9, 20, false) == 34, CcSoTrangThai.nap(5, 0, false));
		Kiem.dung("dong ho lui (mo lai server) thi vach khong tang", CcSoTrangThai.con(50, -500, 120, 15) == 50 && CcVachTheThu.hoi(2, -500, 80) == 2, CcSoTrangThai.con(50, -500, 120, 15));
		Kiem.dung("bung so vach am thi khong ra don", CcSoTrangThai.bung(1.2, -1, 0.35) == 0, CcSoTrangThai.bung(1.2, -1, 0.35));
		Kiem.dung("mau 0 va so lan vo am tran van co san 4 nac", CcVachTheThu.can(0, 0) == 4, CcVachTheThu.can(0, 0));
		Kiem.gan("ket lieu: mau da mat am khong lam yeu don", CcVachTheThu.ketLieu(10, 3, -50, 0.15), 30, 0.001);
		Kiem.gan("don 0: van lay so ghi tren mon", CcVachTheThu.gocDon(6, 0), 6, 0.001);
		Kiem.dung("dich danh am hay bang 0 thi khong phan", CcDoChuan.phan(-3, 0.5, 7, 3) == 0 && CcDoChuan.phan(0, 0.5, 7, 3) == 0, CcDoChuan.phan(-3, 0.5, 7, 3));
		Kiem.dung("chua gio khien lan nao thi khong chuan", !CcDoChuan.chuan(9999, 6, 10000, 15) && CcDoChuan.bac(-5) == 0, CcDoChuan.bac(-5));
		Kiem.dung("than boss va trum raid la boss", CcVachTheThu.laBoss(List.of("dqboss", "dqboss.bang_vuong")) && CcVachTheThu.laBoss(List.of("dqraid.boss")), "");
		Kiem.dung("linh va vat cua tran khong phai boss", !CcVachTheThu.laBoss(List.of("dqboss.linh")) && !CcVachTheThu.laBoss(List.of("dqboss.mamhoi", "dqraid")) && !CcVachTheThu.laBoss(List.of()), "");
	}

	/** Mỗi số trong tệp phải được mã đọc, và mặc định trong mã phải bằng số trong tệp, để sửa JSON là đổi được thật. */
	private static void duLieu() throws Exception {
		Path goc = Path.of(System.getProperty("dq2.res")).resolve("../../src").normalize();
		StringBuilder tat = new StringBuilder();
		for (String l : new String[] {"CcSoTrangThai", "CcPhanUngNguyenTo", "CcVachTheThu", "CcDoChuan"}) tat.append(Files.readString(goc.resolve("dq2coche/" + l + ".java")));
		String chung = Files.readString(goc.resolve("dq2coche/CcDoChuan.java"));
		for (var m : Map.of("so_trang_thai", "CcSoTrangThai", "phan_ung_nguyen_to", "CcPhanUngNguyenTo", "vach_the_thu", "CcVachTheThu", "do_chuan", "CcDoChuan").entrySet()) {
			JsonObject o = Kho2.mot("coche", m.getKey());
			String ma = Files.readString(goc.resolve("dq2coche/" + m.getValue() + ".java")), sai = "";
			Kiem.dung(m.getKey() + ": het nhap, dung lop", !o.has("nhap") && o.get("lop").getAsString().equals("dq2coche." + m.getValue()), o.get("lop"));
			for (var s : o.getAsJsonObject("so").entrySet()) {
				var tim = Pattern.compile("k\\.(?:so|nguyen)\\(\"" + s.getKey() + "\", ([0-9.]+)\\)");
				var x = tim.matcher(ma);
				boolean thay = x.find();
				if (!thay) thay = (x = tim.matcher(chung)).find();
				if (!thay || Double.parseDouble(x.group(1)) != s.getValue().getAsDouble()) sai += " " + s.getKey();
			}
			Kiem.dung(m.getKey() + ": moi so trong tep deu duoc ma dung", sai.isEmpty(), sai);
		}
		// mã hạt lạ thì He.hat lặng lẽ trả khói
		String hatLa = "";
		for (String h : CcSoTrangThai.HAT) if (He.hat(h) == net.minecraft.core.particles.ParticleTypes.SMOKE) hatLa += " " + h;
		var th = Pattern.compile("hieu\\([^\"\n;]+, \"([a-z_]+)\"").matcher(tat);
		int soHat = 0;
		while (th.find()) {
			soHat++;
			if (He.hat(th.group(1)) == net.minecraft.core.particles.ParticleTypes.SMOKE) hatLa += " " + th.group(1);
		}
		Kiem.dung("moi ma hat deu co that", soHat >= 4 && hatLa.isEmpty(), soHat + " ma trong hieu(...)," + hatLa);
		// mã tiếng lạ thì He.tieng lặng lẽ trả tiếng mặc định, nên phải soát từng mã
		String la = "";
		var t = Pattern.compile("\"((?:block|entity|item)\\.[a-z_.]+)\"").matcher(tat);
		int n = 0;
		while (t.find()) {
			n++;
			if (He.tieng(t.group(1)) == net.minecraft.sounds.SoundEvents.FIRECHARGE_USE) la += " " + t.group(1);
		}
		Kiem.dung("moi ma tieng deu co that", n >= 10 && la.isEmpty(), n + " ma," + la);
	}
}
