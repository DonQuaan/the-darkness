package dq2vukhi;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.Json2;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Phần tính của bốn dòng công cụ và việc khuôn, lớp trong dữ liệu thật khớp nhau; không cần người chơi. */
public class ThuDongCc3 {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		mocMinh();
		nungTay();
		soiQuai();
		thuanThu();
		duLieuThat();
		Kiem.xong();
	}

	static void mocMinh() {
		Vec3 mat = new Vec3(0, 1.62, 0), cham = new Vec3(10, 1.62, 0);
		Kiem.gan("đích lùi khỏi mặt khối", DongMocMinh.diemDen(mat, cham).x, 10 - DongMocMinh.CHUA, 1e-9);
		Kiem.dung("điểm móc sát mắt thì đứng yên", DongMocMinh.diemDen(mat, new Vec3(0.2, 1.62, 0)).equals(mat), "");
		Kiem.dung("số tick theo quãng, ít nhất một", DongMocMinh.soBuoc(14) == 10 && DongMocMinh.soBuoc(14.1) == 11 && DongMocMinh.soBuoc(0) == 1, DongMocMinh.soBuoc(14.1));
		for (Vec3 den : new Vec3[] {new Vec3(30, 0, 0), new Vec3(0, 20, 0), new Vec3(-7, -4, 9)}) {
			Vec3 tu = new Vec3(1, 2, 3), dich = tu.add(den), v = DongMocMinh.moiNhip(tu, dich);
			int buoc = DongMocMinh.soBuoc(den.length());
			Kiem.dung("kéo đều tới đúng đích, mỗi tick không quá trần: " + den, v.length() <= DongMocMinh.TOC + 1e-9 && tu.add(v.scale(buoc)).distanceTo(dich) < 1e-6, v.length());
		}
		Vec3 buocDeu = new Vec3(1.2, 0.3, -0.4), tong = Vec3.ZERO;
		for (int i = 0; i < 10; i++) tong = tong.add(DongMocMinh.vanTocNhip(buocDeu, i, 10));
		Vec3 nhun = DongMocMinh.vanTocNhip(buocDeu, 10, 10);
		Kiem.dung("đủ số nhịp đi đều rồi mới nhún lên", tong.distanceTo(buocDeu.scale(10)) < 1e-9 && nhun.y > 0 && nhun.horizontalDistance() < buocDeu.horizontalDistance(), tong);
		boolean[] tha = {false};
		Kiem.dung("ngồi sẵn lúc bấm thì chưa buông", !DongMocMinh.buong(tha, true) && !DongMocMinh.buong(tha, true), "");
		Kiem.dung("đứng dậy rồi ngồi lại là buông", !DongMocMinh.buong(tha, false) && DongMocMinh.buong(tha, true), "");
		boolean[] dung = {true};
		Kiem.dung("đang đứng mà ngồi xuống là buông ngay", DongMocMinh.buong(dung, true), "");
	}

	static void nungTay() {
		double[] n = new double[4];
		int tong = 0;
		for (int i = 0; i < 100; i++) tong += DongNungTay.chia(n, 1, 0.5);
		Kiem.dung("đào từng viên, một nửa được nung", tong == 50, tong);
		n = new double[4];
		tong = 0;
		for (int i = 0; i < 100; i++) tong += DongNungTay.chia(n, 3, 0.2);
		Kiem.dung("phần lẻ cộng dồn đúng tỉ lệ", tong == 60, tong);
		n = new double[4];
		Kiem.dung("trượt một lần thì lần sau chắc ra", DongNungTay.chia(n, 1, 0.5) == 0 && DongNungTay.chia(n, 1, 0.5) == 1, n[0]);
		Kiem.dung("đủ phần thì nung hết, không quá số món", DongNungTay.chia(n, 7, 1) == 7 && DongNungTay.chia(n, 4, 3) == 4, "");
		Kiem.dung("số lạ không nung", DongNungTay.chia(n, 0, 0.5) == 0 && DongNungTay.chia(n, 5, 0) == 0 && DongNungTay.chia(n, 5, Double.NaN) == 0, "");
		Kiem.dung("sắt, vàng, đồng thô và mảnh cổ đại nung đúng món", DongNungTay.thanh(Items.RAW_IRON) == Items.IRON_INGOT && DongNungTay.thanh(Items.RAW_GOLD) == Items.GOLD_INGOT
			&& DongNungTay.thanh(Items.RAW_COPPER) == Items.COPPER_INGOT && DongNungTay.thanh(Items.ANCIENT_DEBRIS) == Items.NETHERITE_SCRAP, "");
		Kiem.dung("khối quặng Lụa Chạm và món khác giữ nguyên", DongNungTay.thanh(Items.IRON_ORE) == null && DongNungTay.thanh(Items.DIAMOND) == null && DongNungTay.thanh(Items.IRON_INGOT) == null, "");
	}

	static void soiQuai() {
		Kiem.gan("số trong tầm giữ nguyên", DongSoiQuai.banKinh(12), 12, 1e-9);
		Kiem.gan("không quét quá tầm chung", DongSoiQuai.banKinh(40), DongLaoChem.TAM_QUET, 1e-9);
		Kiem.gan("số âm thành không", DongSoiQuai.banKinh(-3), 0, 1e-9);
	}

	static void thuanThu() {
		Kiem.dung("con của hệ khác thì không dỗ", DongThuanThu.theGiu(Set.of("dq2.thu")) && DongThuanThu.theGiu(Set.of("x", "dqboss")) && DongThuanThu.theGiu(Set.of("dqmay.lon")), "");
		Kiem.dung("thú thường thì dỗ được", !DongThuanThu.theGiu(Set.of()) && !DongThuanThu.theGiu(Set.of("chuong_nha")), "");
		Kiem.dung("câu báo nói đủ hai việc", DongThuanThu.loiBao(2, 3).contains("2 con thú của bạn") && DongThuanThu.loiBao(2, 3).contains("3 con thú hoang"), DongThuanThu.loiBao(2, 3));
		Kiem.dung("chỉ một việc thì không thừa dấu phẩy", !DongThuanThu.loiBao(1, 0).contains(",") && DongThuanThu.loiBao(0, 4).startsWith("4 con"), DongThuanThu.loiBao(0, 4));
		Kiem.dung("thôi theo sau đúng 30 giây", DongThuanThu.NHIP * DongThuanThu.LAN == 600, "");
		Kiem.dung("câu báo nói thú hoang theo bao lâu", DongThuanThu.loiBao(0, 1).contains("30 giây"), DongThuanThu.loiBao(0, 1));
		Kiem.dung("từ chối đúng lý do", DongThuanThu.loiTuChoi(false, true).startsWith("Không có") && DongThuanThu.loiTuChoi(false, false).startsWith("Không có")
			&& DongThuanThu.loiTuChoi(true, true).contains("chật") && DongThuanThu.loiTuChoi(true, false).contains("xuống đất"), "");
	}

	static void duLieuThat() throws Exception {
		Kiem.moKho();
		JsonObject bk = Kho2.mot("dong", "soi_quai").getAsJsonObject("so").getAsJsonObject("ban_kinh");
		Kiem.dung("khuôn không cho khai xa hơn tầm quét thật", bk.get("den").getAsDouble() <= DongLaoChem.TAM_QUET && bk.get("mac").getAsDouble() <= DongLaoChem.TAM_QUET, bk);
		String[][] khuon = {{"moc_minh", "DongMocMinh"}, {"nung_tay", "DongNungTay"}, {"soi_quai", "DongSoiQuai"}, {"thuan_thu", "DongThuanThu"}};
		for (String[] k : khuon) {
			JsonObject khai = Kho2.mot("dong", k[0]);
			Dong d = (Dong) Khoi2.dung(Json2.chu(khai, "lop", ""));
			ChayDong.DongCam c = new ChayDong.DongCam(khai, new JsonObject(), d, 0);
			boolean chuDong = !k[0].equals("nung_tay");
			Kiem.dung(k[0] + ": khuôn trỏ đúng lớp, tham số mặc định dựng được", d.getClass().getSimpleName().equals(k[1]), c.ten);
			Kiem.dung(k[0] + (chuDong ? ": chiếm chuột phải và có hồi" : ": bị động, không chiếm chuột phải"), c.bam == chuDong && ChayDong.coDung(d) == chuDong && c.hoi > 0 == chuDong, c.hoi);
		}
		Kiem.dung("nung tay chạy khi phá khối", DongNungTay.class.getMethod("phaKhoi", Dong.Dung.class, BlockPos.class, BlockState.class).getDeclaringClass() == DongNungTay.class, "");
		JsonObject moc = Kho2.mot("dong", "moc_minh");
		Kiem.dung("hồi dài hơn lượt kéo dài nhất", new ChayDong.DongCam(moc, khoang(moc, "hoi", "tu"), new DongMocMinh(), 0).hoi > DongMocMinh.soBuoc(khoang(moc, "tam", "den").get("tam").getAsDouble()), "");
	}

	/** Bộ "so" đặt một tham số ở biên "tu" hoặc "den" của khuôn. */
	static JsonObject khoang(JsonObject khai, String ten, String bien) {
		JsonObject o = new JsonObject();
		o.add(ten, khai.getAsJsonObject("so").getAsJsonObject(ten).get(bien));
		return o;
	}
}
