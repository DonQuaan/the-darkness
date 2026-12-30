package dq2quai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.util.List;

/** Bốn nết sợ sáng, tàng hình, theo đàn, yếu sau lưng: dựng được từ tệp khai, tham số khớp, và các hàm tính. */
public class ThuNet6 {
	public static void main(String[] a) throws Exception {
		Kiem.moKho();
		khai("so_sang", NetSoSang.class, "muc", "chiu");
		khai("tang_hinh", NetTangHinh.class, "lau", "nhip");
		khai("theo_dan", NetTheoDan.class, "ban_kinh", "gay");
		khai("yeu_lung", NetYeuLung.class, "chiu", "lung");
		soSang();
		tangHinh();
		theoDan();
		yeuLung();
		Kiem.xong();
	}

	/** Tệp khai trỏ đúng lớp, và mọi tham số mã đọc đều có trong khuôn. */
	private static void khai(String ma, Class<?> lop, String... so) throws ReflectiveOperationException {
		JsonObject o = Kho2.mot("net", ma);
		Object n = Khoi2.dung(Json2.chu(o, "lop", ""));
		ThamSo p = new ThamSo(o, new JsonObject(), 0);
		boolean du = true;
		for (String ten : so) du &= p.co(ten);
		Kiem.dung("nết " + ma + " dựng được, đủ tham số", lop.isInstance(n) && n instanceof Net && du, n.getClass().getName() + " " + List.of(so));
	}

	private static void soSang() {
		Kiem.dung("sáng đúng bằng mức đã tính là sáng", NetSoSang.biSang(10, 10) && NetSoSang.biSang(15, 10) && !NetSoSang.biSang(9, 10), "");
		double[] xa = {4, 25, 100, 9};
		Kiem.dung("có ô tối thì lấy ô tối xa người nhất", NetSoSang.chonCho(new int[] {3, 8, 9, 14}, xa, 15, 10) == 2, "");
		Kiem.dung("ô tối gần vẫn hơn ô sáng ở xa", NetSoSang.chonCho(new int[] {9, 11, 12, 14}, xa, 15, 10) == 0, "");
		Kiem.dung("toàn ô sáng thì lấy ô tối nhất, bằng nhau lấy ô xa", NetSoSang.chonCho(new int[] {12, 11, 11, 13}, xa, 15, 10) == 2, "");
		Kiem.dung("không ô nào tối hơn chỗ đứng thì đứng yên", NetSoSang.chonCho(new int[] {15, 15, -1, 15}, xa, 15, 10) == -1, "");
		Kiem.dung("ô không đứng được bị bỏ", NetSoSang.chonCho(new int[] {-1, -1, -1, 2}, xa, 15, 10) == 3, "");
		Kiem.dung("không có ô nào để thử thì đứng yên", NetSoSang.chonCho(new int[0], new double[0], 15, 10) == -1, "");
	}

	private static void tangHinh() {
		Kiem.gan("chu kỳ dài thì đúng chu kỳ", NetTangHinh.lanSau(1000, 200, 60), 1200, 0);
		Kiem.gan("mờ lâu hơn chu kỳ cho phép thì lùi lần sau", NetTangHinh.lanSau(1000, 120, 100), 1152, 0);
		boolean du = true;
		for (int nhip = 120; nhip <= 320; nhip += 10)
			for (int lau = 30; lau <= 100; lau += 5) du &= NetTangHinh.lanSau(0, nhip, lau) - NetTangHinh.BAO - lau >= NetTangHinh.HIEN_TOI_THIEU;
		Kiem.dung("mọi số trong khoảng đều chừa đủ lúc nhìn thấy", du, "");
		Kiem.dung("khựng báo trước đủ 12 tick", NetTangHinh.BAO >= 12, NetTangHinh.BAO);
	}

	private static void theoDan() {
		Kiem.dung("đàn tính tối đa năm con", NetTheoDan.soDan(0) == 0 && NetTheoDan.soDan(3) == 3 && NetTheoDan.soDan(5) == 5 && NetTheoDan.soDan(40) == 5, "");
		Kiem.gan("một mình không cộng gì", NetTheoDan.themDanh(7, 0.06, 0), 0, 0);
		Kiem.gan("ba đồng loại, đánh 7, mỗi con 6 %", NetTheoDan.themDanh(7, 0.06, 3), 1.26, 1e-9);
		Kiem.gan("đàn đông mấy cũng chỉ như năm con", NetTheoDan.themDanh(10, 0.1, 30), 5, 1e-9);
		Kiem.gan("số âm coi như không có ai", NetTheoDan.themDanh(10, 0.1, -3), 0, 0);
		Kiem.dung("đòn chạm vừa gây ở tick này thì bù", NetTheoDan.canBu(500, 500, 2, 3f), "");
		Kiem.dung("vật ném, cú giậm sau đòn chạm không được bù", !NetTheoDan.canBu(480, 500, 2, 3f), "");
		Kiem.dung("chưa chạm lần nào thì không bù", !NetTheoDan.canBu(Integer.MIN_VALUE / 2, 0, 2, 3f), "");
		Kiem.dung("không có đàn hoặc đòn không mất máu thì không bù", !NetTheoDan.canBu(500, 500, 0, 3f) && !NetTheoDan.canBu(500, 500, 2, 0f), "");
	}

	private static void yeuLung() {
		Kiem.gan("nhìn +z, người ở +z là trước mặt", NetYeuLung.cosHuong(0, 0, 3), 1, 1e-9);
		Kiem.gan("người ở -z là sau lưng", NetYeuLung.cosHuong(0, 0, -3), -1, 1e-9);
		Kiem.gan("người ở bên hông", NetYeuLung.cosHuong(0, 3, 0), 0, 1e-9);
		Kiem.gan("yaw 90 nhìn về -x", NetYeuLung.cosHuong(90, -2, 0), 1, 1e-6);
		Kiem.gan("yaw âm, quá một vòng vẫn đúng", NetYeuLung.cosHuong(-270, -2, 0), 1, 1e-6);
		Kiem.gan("đứng trùng chỗ thì coi như ngang hông", NetYeuLung.cosHuong(0, 0, 0), 0, 0);
		Kiem.gan("trước mặt lấy số giáp", NetYeuLung.heSoHuong(NetYeuLung.cosHuong(0, 1, 2), 0.2, 1.6), 0.2, 0);
		Kiem.gan("ngang hông như thường", NetYeuLung.heSoHuong(NetYeuLung.cosHuong(0, 3, -0.5), 0.2, 1.6), 1, 0);
		Kiem.gan("sau lưng lấy số yếu", NetYeuLung.heSoHuong(NetYeuLung.cosHuong(0, 1, -2), 0.2, 1.6), 1.6, 0);
		Kiem.dung("đúng ngay mép hai bên vẫn tính là hông", NetYeuLung.heSoHuong(0.25, 0.2, 1.6) == 1 && NetYeuLung.heSoHuong(-0.5, 0.2, 1.6) == 1, "");
	}
}
