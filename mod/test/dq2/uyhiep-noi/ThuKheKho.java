package dq2uyhiep;

import chung.Kiem;
import dq2nen.Kho2;
import dq2nen.loi.LuatDon;
import dqchung.Man;
import java.util.List;

/** Khế khó, tầng độ sâu, lọc đòn và chữ trên trang Uy Hiếp, chạy ngoài game. */
public class ThuKheKho {
	public static void main(String[] a) {
		Kiem.moKho();
		CongThuc.So so = CongThuc.So.doc(Kho2.mot("bang", "uyhiep"));
		Kiem.dung("bang/uyhiep doc duoc", so != CongThuc.So.TRUNG_TINH, so.mocCong());
		khe();
		tatKheVaHoi();
		doSau();
		locDon(so);
		chiSo();
		gopLop(so);
		trang(so);
		Kiem.xong();
	}

	private static void khe() {
		Kiem.gan("khe nac 0 khong doi dau", KheKho.dauKhe(0), 1, 1e-9);
		Kiem.gan("khe nac 3: dau +45 %", KheKho.dauKhe(3), 1.45, 1e-9);
		Kiem.gan("khe nac 3: dai +60 %", KheKho.daiKhe(3), 1.60, 1e-9);
		Kiem.gan("khe nac 5: nguyen lieu +60 %", KheKho.nguyenLieuKhe(5), 1.60, 1e-9);
		Kiem.dung("nac la bi ep vao 0..5", KheKho.nac(-3) == 0 && KheKho.nac(99) == 5 && KheKho.nac(Long.MIN_VALUE) == 0, KheKho.nac(99));
		Kiem.dung("599 tick chua doi duoc, 600 thi duoc", !KheKho.doiDuoc(599) && KheKho.doiDuoc(600) && KheKho.doiDuoc(Integer.MAX_VALUE), KheKho.YEN_DE_DOI);
		Kiem.dung("ma nut hop le", KheKho.nacTuNut("khe:0") == 0 && KheKho.nacTuNut("khe:5") == 5, KheKho.nacTuNut("khe:5"));
		Kiem.dung("ma nut la bi bo", KheKho.nacTuNut("khe:6") == -1 && KheKho.nacTuNut("khe:-1") == -1 && KheKho.nacTuNut("khe:05") == -1 && KheKho.nacTuNut("so2.ve") == -1, -1);
	}

	private static void tatKheVaHoi() {
		Kiem.dung("may chu tat khe thi nac dung la 0, so trong ho so khong bi ep", KheKho.nacDung(false, 5) == 0 && KheKho.nacDung(true, 5) == 5 && KheKho.nacDung(true, 99) == 5, KheKho.nacDung(false, 5));
		Kiem.dung("chua doi lan nao thi nang duoc ngay", KheKho.choNang(0, 0) == 0 && KheKho.choNang(0, 500) == 0, KheKho.choNang(0, 500));
		Kiem.dung("vua doi thi cho du 12000 tick choi", KheKho.choNang(5000, 5000) == 12000 && KheKho.choNang(5000, 16999) == 1, KheKho.choNang(5000, 16999));
		Kiem.dung("du 10 phut choi thi het cho", KheKho.choNang(5000, 17000) == 0 && KheKho.choNang(5000, Long.MAX_VALUE) == 0, KheKho.choNang(5000, 17000));
		Kiem.dung("gio choi bi dat lai thi khong bat cho", KheKho.choNang(900_000, 100) == 0, KheKho.choNang(900_000, 100));
		Kiem.dung("cau bao lam tron len phut", KheKho.chuCho(1).startsWith("Còn 1 phút chơi") && KheKho.chuCho(1201).startsWith("Còn 2 phút chơi") && KheKho.chuCho(12000).startsWith("Còn 10 phút chơi"), KheKho.chuCho(1201));
	}

	private static void doSau() {
		Kiem.dung("y >= 0 la tang 0", KheKho.tang(0) == 0 && KheKho.tang(64) == 0 && KheKho.tang(Integer.MAX_VALUE) == 0, KheKho.tang(0));
		Kiem.dung("moi 16 khoi mot tang", KheKho.tang(-1) == 1 && KheKho.tang(-16) == 1 && KheKho.tang(-17) == 2 && KheKho.tang(-49) == 4 && KheKho.tang(-64) == 4, KheKho.tang(-64));
		Kiem.gan("tang 1: dau +4 %", KheKho.dauSau(1), 1.04, 1e-9);
		Kiem.gan("tang 1: nguyen lieu +6 %", KheKho.nguyenLieuSau(1), 1.06, 1e-9);
		Kiem.gan("day the gioi: dau +16 %", KheKho.dauSau(KheKho.tang(-64)), 1.16, 1e-9);
		Kiem.gan("day the gioi: nguyen lieu +24 %", KheKho.nguyenLieuSau(KheKho.tang(-64)), 1.24, 1e-9);
		Kiem.dung("rat sau van tran 24 %", KheKho.dauSau(100) == 1.24 && KheKho.nguyenLieuSau(100) == 1.24, KheKho.dauSau(100));
		Kiem.gan("khe va do sau nhan voi nhau", KheKho.heNguyenLieu(5, 4), 1.6 * 1.24, 1e-9);
		Kiem.gan("khong khe, tren mat dat", KheKho.heNguyenLieu(0, 0), 1, 1e-9);
	}

	private static void locDon(CongThuc.So so) {
		Kiem.dung("quai thu dich", KheKho.laQuai(true, List.of()), true);
		Kiem.dung("boss va quai 2.0 dung than hien van la quai", KheKho.laQuai(false, List.of("dqboss")) && KheKho.laQuai(false, List.of("dq2.quai.soi_tro")) && KheKho.laQuai(false, List.of("dqraid")), true);
		Kiem.dung("thu hien thuong thi khong", !KheKho.laQuai(false, List.of()) && !KheKho.laQuai(false, List.of("abc")), false);
		Kiem.dung("quai long khong dong", !KheKho.laQuai(true, List.of("quantri.spawner")) && !KheKho.laQuai(false, List.of("dqboss", "quantri.spawner")), false);
		Kiem.dung("Xac Song giu luat cu", !KheKho.laQuai(true, List.of("dqquai.xacsong")), false);
		Kiem.dung("may khong phai quai", !KheKho.laQuai(true, List.of("dqmay.tay")), false);
		Kiem.gan("nguoi danh: chia dai", KheKho.heDon(true, true, 20, so.mauBoQua(), 2, 3), 0.5, 1e-9);
		Kiem.gan("nguoi bi danh: nhan dau", KheKho.heDon(false, true, 20, so.mauBoQua(), 2, 3), 3, 1e-9);
		Kiem.gan("con con 2 mau khong bi chia", KheKho.heDon(true, true, 2, so.mauBoQua(), 2, 3), 1, 1e-9);
		Kiem.gan("con mau thap van danh dau nhu thuong", KheKho.heDon(false, true, 1, so.mauBoQua(), 2, 3), 3, 1e-9);
		Kiem.gan("khong phai quai", KheKho.heDon(true, false, 20, so.mauBoQua(), 2, 3), 1, 1e-9);
		Kiem.dung("chieu phep hay chieu vat ly cua than boss la chieu bao truoc", KheKho.baoTruoc(true, List.of("dqboss", "dqboss.moc_tinh")), true);
		Kiem.dung("quai phu, don phan gai va quai thuong thi khong", !KheKho.baoTruoc(true, List.of("dqboss.linh")) && !KheKho.baoTruoc(false, List.of("dqboss")) && !KheKho.baoTruoc(true, List.of()), false);
		Kiem.gan("nhat chem thuong cua boss van tran 60 %", KheKho.tranNen(false, true, KheKho.baoTruoc(true, List.of("dqboss", "dqboss.moc_tinh", "dq2.chem")), so), 0.60, 1e-9);
		Kiem.gan("chieu vat ly cua boss tran 85 %", KheKho.tranNen(false, true, KheKho.baoTruoc(true, List.of("dqboss", "dqboss.moc_tinh")), so), 0.85, 1e-9);
		Kiem.gan("tran don thuong", KheKho.tranNen(false, true, false, so), 0.60, 1e-9);
		Kiem.gan("tran chieu bao truoc", KheKho.tranNen(false, true, true, so), 0.85, 1e-9);
		Kiem.dung("nguoi danh, hoac khong phai quai: khong tran", Double.isInfinite(KheKho.tranNen(true, true, false, so)) && Double.isInfinite(KheKho.tranNen(false, false, false, so)), "vo cuc");
	}

	private static void chiSo() {
		Kiem.gan("cong thang, roi nhan theo goc, roi nhan theo tong", KheKho.gop(20, 4, 0.5, 2), 72, 1e-9);
		Kiem.dung("mau dong doi cho, phuoc raid va hieu ung khong vao do ben", KheKho.mauTam("the-darkness", "trao_te_luc_nhan") && KheKho.mauTam("the-darkness", "raid2_phuoc_mau")
			&& KheKho.mauTam("minecraft", "effect.health_boost"), true);
		Kiem.dung("mau thuong ngu ngon khong lam quai dau hon", KheKho.mauTam("the-darkness", "ngu_ngon"), true);
		Kiem.dung("mau cua rieng minh van tinh", !KheKho.mauTam("quantri", "boss/tim") && !KheKho.mauTam("minecraft", "armor.chestplate") && !KheKho.mauTam("the-darkness", "khu/tim"), true);
		double kiem = KheKho.satGiay(KheKho.gop(1, 7, 0, 1), 0, KheKho.gop(4, -2.4, 0, 1));
		Kiem.gan("kiem netherite tren giay bang moc cong", kiem, 12.8, 1e-9);
		Kiem.gan("Sac Ben V cong 3", KheKho.satGiay(8, 5, 1.6), 17.6, 1e-9);
		Kiem.gan("qua nhanh cung chi tinh 2 nhat moi giay", KheKho.satGiay(5, 0, 20), 10, 1e-9);
		Kiem.gan("so am ra 0", KheKho.satGiay(-5, 0, 1.6), 0, 1e-9);
	}

	private static void gopLop(CongThuc.So so) {
		// một đòn 8 lên người 20 máu, quái đau gấp 3, khế nấc 5, tầng 4: phần cộng thêm dừng ở 60 % máu
		LuatDon l = new LuatDon(false, 8, 20);
		l.nhan(LuatDon.UY_HIEP, KheKho.heDon(false, true, 20, so.mauBoQua(), 1, 3));
		l.nhan(LuatDon.KHE, KheKho.heDon(false, true, 20, so.mauBoQua(), KheKho.daiKhe(5), KheKho.dauKhe(5) * KheKho.dauSau(4)));
		l.nhan(LuatDon.NEN, KheKho.tranNen(false, true, false, so));
		Kiem.gan("don thuong khong lay qua 12 tren 20 mau", l.xong(), 12, 1e-9);
		LuatDon n = new LuatDon(false, 8, 20);
		n.nhan(LuatDon.NEN, KheKho.tranNen(false, false, false, so));
		Kiem.gan("khong phai quai thi lop nen im", n.xong(), 8, 1e-9);
		LuatDon d = new LuatDon(true, 30, 100);
		d.nhan(LuatDon.UY_HIEP, KheKho.heDon(true, true, 100, so.mauBoQua(), 1.5, 1));
		d.nhan(LuatDon.KHE, KheKho.heDon(true, true, 100, so.mauBoQua(), KheKho.daiKhe(5), 1));
		Kiem.gan("don cua nguoi: chia dai roi chia khe", d.xong(), 10, 1e-9);
	}

	private static String chuTrang(TrangUyHiep.Xem x) {
		Man m = new Man("so2.uyhiep", "Uy Hiếp");
		TrangUyHiep.ve(m, x);
		return m.json();
	}

	private static void trang(CongThuc.So so) {
		String moc = chuTrang(new TrangUyHiep.Xem(so, 12.8, 75.8, 0.7, 0, 0, Integer.MAX_VALUE, true, 0));
		Kiem.dung("nguoi moc duoc 100 diem", moc.contains("Uy Hiếp của bạn: 100"), "100");
		Kiem.dung("trang noi manh len van nhanh hon", moc.contains("mạnh lên vẫn hạ nhanh hơn"), true);
		Kiem.dung("trang co uoc tinh ha xac song", moc.contains("xác sống thường: khoảng 1,6 giây"), "1,6");
		Kiem.dung("yen roi thi nut nac 1 bam duoc", moc.contains("{\"id\":\"khe:1\",\"chu\":\"Nấc 1\"}"), true);
		Kiem.dung("nac dang chon bi tat", moc.contains("{\"id\":\"khe:0\",\"chu\":\"Nấc 0\",\"tat\":true}"), true);
		String dang = chuTrang(new TrangUyHiep.Xem(so, 25.6, 75.8, 0.7, 2, 3, 100, true, 0));
		Kiem.dung("dang giao chien thi moi nut tat", dang.contains("{\"id\":\"khe:1\",\"chu\":\"Nấc 1\",\"tat\":true}") && dang.contains("còn 25 giây"), "25 giay");
		Kiem.dung("trang noi tang sau", dang.contains("tầng sâu 3: quái đau thêm 12 %, nguyên liệu nhiều thêm 18 %"), "tang 3");
		String trong = chuTrang(new TrangUyHiep.Xem(so, 0, 0, 0.28, 0, 0, Integer.MAX_VALUE, true, 0));
		Kiem.dung("chua do thi khong in vo cuc", trong.contains("Chưa đo được") && !trong.contains("Infinity") && !trong.contains("NaN"), "chua do");
		Kiem.dung("moi mo thi noi quai con theo sat dan trong 90 ngay", trong.contains("Uy Hiếp mới mở") && trong.contains("Trong khoảng 90 ngày game đầu") && !moc.contains("Uy Hiếp mới mở"), "mu 0,28");
		String hoi = chuTrang(new TrangUyHiep.Xem(so, 12.8, 75.8, 0.7, 2, 0, Integer.MAX_VALUE, true, 3000));
		Kiem.dung("con hoi thi bao so phut", hoi.contains("Còn 3 phút chơi nữa mới nâng khế được"), "3 phut");
		Kiem.dung("con hoi: nac cao hon mo di", hoi.contains("{\"id\":\"khe:3\",\"chu\":\"Nấc 3\",\"tat\":true}") && hoi.contains("{\"id\":\"khe:5\",\"chu\":\"Nấc 5\",\"tat\":true}"), "nac 3, 5");
		Kiem.dung("con hoi: nac thap hon van bam duoc", hoi.contains("{\"id\":\"khe:0\",\"chu\":\"Nấc 0\"}") && hoi.contains("{\"id\":\"khe:1\",\"chu\":\"Nấc 1\"}"), "nac 0, 1");
		Kiem.dung("het hoi thi khong bao phut va nac cao bam duoc", !dang.contains("phút chơi nữa") && moc.contains("{\"id\":\"khe:5\",\"chu\":\"Nấc 5\"}"), "cho 0");
		Kiem.dung("dang o nac cao nhat thi khong bao hoi", !chuTrang(new TrangUyHiep.Xem(so, 12.8, 75.8, 0.7, 5, 0, Integer.MAX_VALUE, true, 3000)).contains("phút chơi nữa"), "nac 5");
		String tat = chuTrang(new TrangUyHiep.Xem(so, 12.8, 75.8, 0.7, 0, 3, 100, false, 3000));
		Kiem.dung("tat khe: noi ro dang tat", tat.contains("Khế khó đang tắt trên máy chủ này"), "tat");
		Kiem.dung("tat khe: khong nut, khong hai dong khe, khong bao cho", !tat.contains("khe:") && !tat.contains("Khế khó: nấc") && !tat.contains("Mỗi nấc") && !tat.contains("mới đổi được khế") && !tat.contains("phút chơi nữa"), "tat");
		Kiem.dung("tat khe: tang sau van con", tat.contains("tầng sâu 3"), "tang 3");
		// mạnh gấp đôi phải hạ nhanh hơn ở mọi mức, kể cả mức mốc
		boolean nhanhHon = true;
		for (double st = 0.5; st < 2000; st *= 1.3) nhanhHon &= CongThuc.giayHa(20, 2 * st, so, 0.7) < CongThuc.giayHa(20, st, so, 0.7);
		Kiem.dung("gap doi suc danh luon ha nhanh hon", nhanhHon, nhanhHon);
	}
}
