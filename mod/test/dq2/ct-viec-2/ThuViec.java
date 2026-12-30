package dq2congtrinh;

import chung.Kiem;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.phys.Vec3;

/** Phần thuần của bốn kiểu việc di_tich, hiem, lang, bia. */
public class ThuViec {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		den();
		vong();
		lang();
		bia();
		Object goi = dq2nen.Khoi2.dung(Json2.dsChu(Kho2.mot("dangky", "ct-viec-2"), "lop").getFirst());
		Kiem.dung("tep dang ky tro toi lop Goi2", goi instanceof dq2nen.Goi2, goi.getClass().getName());
		Kiem.xong();
	}

	private static void den() {
		boolean coDinh = true, hoanVi = true;
		Set<String> khac = new HashSet<>();
		for (int k = 0; k < 200; k++) {
			String khoa = "d01_1@" + k * 37 + ",64," + -k;
			int n = 4 + k % 3;
			int[] t = ViecDiTich.thuTu(khoa, n);
			coDinh &= Arrays.equals(t, ViecDiTich.thuTu(khoa, n));
			hoanVi &= Arrays.equals(Arrays.stream(t).sorted().toArray(), java.util.stream.IntStream.range(0, n).toArray());
			if (n == 4) khac.add(Arrays.toString(t));
		}
		Kiem.dung("thu tu den co dinh theo khoa", coDinh, coDinh);
		Kiem.dung("thu tu la hoan vi du moi ngon", hoanVi, hoanVi);
		Kiem.dung("khoa khac thi thu tu khac", khac.size() >= 12, khac.size());

		ViecDiTich.DayDen m = ViecDiTich.DayDen.theoMoc(5);
		boolean theoTep = true;
		for (int i = 0; i < 5; i++) theoTep &= m.bam(i) == (i < 4 ? ViecDiTich.Bam.DUNG : ViecDiTich.Bam.XONG);
		Kiem.dung("thap theo dung thu tu moc trong tep", theoTep && m.xong(), m.sang);
		Set<String> dau = new HashSet<>();
		boolean khacTen = true;
		for (int k = 0; k < 60; k++) {
			String[] ten = ViecDiTich.tenDen("d01_1@" + k * 37, 5);
			dau.add(ten[0]);
			khacTen &= Set.copyOf(List.of(ten)).size() == 5 && Arrays.equals(ten, ViecDiTich.tenDen("d01_1@" + k * 37, 5));
		}
		Kiem.dung("ten den khong trung, co dinh theo khoa", khacTen, khacTen);
		Kiem.dung("ngon dau khong phai luc nao cung mot ten", dau.size() == ViecDiTich.TEN.length, dau);

		ViecDiTich.DayDen d = new ViecDiTich.DayDen(new int[] {2, 0, 3, 1});
		Kiem.dung("bam dung ngon dau", d.bam(2) == ViecDiTich.Bam.DUNG && d.sang == 1, d.sang);
		Kiem.dung("bam lai ngon dang sang khong bi phat", d.bam(2) == ViecDiTich.Bam.DA_SANG && d.sang == 1, d.sang);
		Kiem.dung("sai thi tat het", d.bam(3) == ViecDiTich.Bam.SAI && d.sang == 0, d.sang);
		d.bam(2);
		d.bam(0);
		d.bam(3);
		Kiem.dung("thu lai duoc va xong", d.bam(1) == ViecDiTich.Bam.XONG && d.xong(), d.sang);

		Kiem.dung("chi duong dong bac", ViecDiTich.chiDuong(5, 0, -3).equals("5 bước về phía đông, 3 bước về phía bắc"), ViecDiTich.chiDuong(5, 0, -3));
		Kiem.dung("chi duong tay, nam, cao", ViecDiTich.chiDuong(-2, 1, 4).equals("2 bước về phía tây, 4 bước về phía nam, cao hơn 1 bậc"), ViecDiTich.chiDuong(-2, 1, 4));

		List<Vec3> bu = ViecDiTich.bu(List.of(new Vec3(3, 0, 0)), Vec3.ZERO, 4, 6);
		Kiem.dung("thieu moc thi rai them, khong trung", bu.size() == 4 && new LinkedHashSet<>(bu).size() == 4, bu);
		List<Vec3> nhieu = new ArrayList<>();
		for (int i = 0; i < 9; i++) nhieu.add(new Vec3(i, 0, 0));
		Kiem.dung("thua moc thi cat con 6", ViecDiTich.bu(nhieu, Vec3.ZERO, 4, 6).equals(nhieu.subList(0, 6)), 6);
	}

	private static void vong() {
		int da = 0;
		for (int i = 0; i < 100; i++) da = ViecHiem.giu(da, true);
		Kiem.dung("trong vong thi dem", da == 100, da);
		for (int i = 0; i < 500; i++) da = ViecHiem.giu(da, false);
		Kiem.dung("ra ngoai thi dung so, khong ve 0", da == 100, da);
		for (int i = 0; i < 79; i++) da = ViecHiem.giu(da, true);
		Kiem.dung("chua du 90 giay", da < ViecHiem.NHIP_GIU && ViecHiem.giay(ViecHiem.NHIP_GIU - da) == 1, da);
		da = ViecHiem.giu(ViecHiem.giu(da, true), true);
		Kiem.dung("du 90 giay va khong vuot", da == ViecHiem.NHIP_GIU && da * 10 == 90 * 20, da);
		Kiem.dung("thoat co 60 giay", ViecHiem.NHIP_THOAT * 10 == 60 * 20, ViecHiem.NHIP_THOAT);
		Kiem.dung("noi duong ra dai thi duoc them gio", ViecHiem.nhipThoat(com.google.gson.JsonParser.parseString("{\"giay_thoat\":105}").getAsJsonObject()) == 210
			&& ViecHiem.nhipThoat(new com.google.gson.JsonObject()) == ViecHiem.NHIP_THOAT, "");
		List<String> lech = new ArrayList<>();
		for (var e : Kho2.tatCa("congtrinh").entrySet()) if (Json2.chu(e.getValue(), "kieu", "").equals("hiem")) {
			String v = Json2.chu(e.getValue(), "viec", "").toLowerCase(java.util.Locale.ROOT);
			boolean noi60 = v.contains("sáu mươi giây") || v.contains("60 giây") || v.contains("một phút");
			// nơi nào cũng có thể ra một trong hai kiểu, nên lời việc phải nói cả vòng sáng lẫn ấn, và chỉ hứa 60 giây khi đúng là 60
			if (!v.contains("ấn") || !v.contains("vòng") && !v.contains("chỗ") || noi60 && e.getValue().has("giay_thoat")) lech.add(e.getKey());
		}
		Kiem.dung("loi viec kieu hiem noi du hai cach choi, dung so giay", lech.isEmpty(), lech);
		Kiem.dung("mep vong sang", ViecHiem.trongVong(4, 0, 0) && !ViecHiem.trongVong(3, 0, 3) && !ViecHiem.trongVong(0, 4, 0), ViecHiem.BAN_KINH);

		int thoat = 0;
		for (int k = 0; k < 100; k++) if (ViecHiem.bienTheThoat("n01_1@" + k)) thoat++;
		Kiem.dung("hai bien the theo chan le cua khoa", thoat == 50, thoat);
		List<Vec3> ung = List.of(new Vec3(1, 0, 0), new Vec3(20, 0, 0), new Vec3(9, 0, 0));
		Kiem.dung("an nam xa cua nhat", ViecHiem.trongCung(ung, List.of(Vec3.ZERO), Vec3.ZERO) == 1, ViecHiem.trongCung(ung, List.of(Vec3.ZERO), Vec3.ZERO));
		Kiem.dung("hai cua: xa ca hai", ViecHiem.trongCung(ung, List.of(Vec3.ZERO, new Vec3(20, 0, 0)), Vec3.ZERO) == 2, "giua");
		Kiem.dung("khong co cua thi gan tam", ViecHiem.trongCung(ung, List.of(), new Vec3(8, 0, 0)) == 2, "tam");

		List<Vec3> an = ViecHiem.choAn(List.of(new Vec3(1, 2, 1)), List.of(new Vec3(30, 1, 7)), Vec3.ZERO);
		Kiem.dung("an dat tren noc ruong, khong lot trong ruong", an.equals(List.of(new Vec3(1, 2, 1), new Vec3(30, 2, 7))), an);
		Kiem.dung("khong co moc thi an o tam", ViecHiem.choAn(List.of(), List.of(), new Vec3(4, 1, 4)).equals(List.of(new Vec3(4, 1, 4))), "tam");
	}

	private static void lang() {
		var bang = Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc");
		List<String> ma = new ArrayList<>(bang.keySet());
		double[][] doi = new double[ma.size()][ma.size()];
		boolean hopLe = true;
		for (ViecLang.TiGia g : ViecLang.DOI) {
			hopLe &= bang.has(g.tu()) && bang.has(g.ra()) && !g.tu().equals(g.ra()) && g.soTu() > 0 && g.soRa() > 0;
			hopLe &= !List.of(g.tu(), g.ra()).contains("vat_chung") && !List.of(g.tu(), g.ra()).contains("dau_dia_chi");
			if (hopLe) {
				int i = ma.indexOf(g.tu()), j = ma.indexOf(g.ra());
				doi[i][j] = Math.max(doi[i][j], (double) g.soRa() / g.soTu());
			}
		}
		Kiem.dung("ti gia chi dung nguyen lieu co trong bang, khong dung vat chung", hopLe, ViecLang.DOI.size());
		// tỉ lệ lớn nhất giữa mọi cặp qua mọi đường đổi; một vòng sinh lời sẽ hiện ra ở đường chéo
		for (int k = 0; k < ma.size(); k++)
			for (int i = 0; i < ma.size(); i++)
				for (int j = 0; j < ma.size(); j++) doi[i][j] = Math.max(doi[i][j], doi[i][k] * doi[k][j]);
		double vong = 0;
		for (int i = 0; i < ma.size(); i++) vong = Math.max(vong, doi[i][i]);
		Kiem.dung("doi vong nao cung lo", vong > 0 && vong < 1, vong);
		int manh = ma.indexOf("manh_thien_dang"), sap = ma.indexOf("sap_rang_dong");
		boolean muaBoss = false;
		for (int i = 0; i < ma.size(); i++) muaBoss |= i != sap && (doi[i][sap] > 0 || i != manh && doi[i][manh] > 0);
		Kiem.dung("khong doi len duoc do cua boss", !muaBoss, muaBoss);

		Kiem.dung("cung ngay thi giu so luot", ViecLang.daDoi(7, 12, 7) == 12, ViecLang.daDoi(7, 12, 7));
		Kiem.dung("sang ngay moi dem lai", ViecLang.daDoi(7, ViecLang.TRAN_NGAY, 8) == 0, ViecLang.daDoi(7, ViecLang.TRAN_NGAY, 8));
		String h = ViecLang.huong(1, 0) + "," + ViecLang.huong(0, 1) + "," + ViecLang.huong(-1, 0) + "," + ViecLang.huong(0, -1) + "," + ViecLang.huong(5, -5);
		Kiem.dung("huong tin don", h.equals("đông,nam,tây,bắc,đông bắc"), h);
	}

	private static void bia() {
		List<String> c = ViecBia.tachCau("Khán đài từng kín người. Cát lấp dần! Ai còn đó?  Không ai…", 6);
		Kiem.dung("chia su thanh tung cau", c.size() == 4 && c.get(1).equals("Cát lấp dần!"), c);
		List<String> d = ViecBia.tachCau("A. B. C. D.", 3);
		Kiem.dung("qua nhieu cau thi don vao tam cuoi", d.equals(List.of("A.", "B.", "C. D.")), d);
		Kiem.dung("su rong thi khong co cau", ViecBia.tachCau("   ", 6).isEmpty(), "rong");
		Kiem.dung("so lon khong bi cat", ViecBia.tachCau("Đào sâu 2.5 thước.", 6).size() == 1, ViecBia.tachCau("Đào sâu 2.5 thước.", 6));
		Kiem.dung("khong chia qua so moc co that", ViecBia.soBia(1) == 1 && ViecBia.soBia(3) == 3 && ViecBia.soBia(9) == 6 && ViecBia.soBia(0) == 6, ViecBia.soBia(1));
		List<String> mot = ViecBia.tachCau("A. B. C.", ViecBia.soBia(1));
		Kiem.dung("mot moc thi ca chuyen tren mot bia", mot.equals(List.of("A. B. C.")), mot);
	}
}
