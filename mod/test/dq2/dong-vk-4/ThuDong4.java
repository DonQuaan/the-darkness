package dq2vukhi;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dq2nen.loi.ThamSo;
import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.LivingEntity;

public class ThuDong4 {
	public static void main(String[] a) {
		Kiem.moKho();
		khuon();
		noLan();
		phaGiap();
		soiSang();
		theThu();
		vungHe();
		ketLieu();
		Kiem.xong();
	}

	/** Sáu khuôn trỏ đúng lớp, tham số mã đọc đều có, và chỉ hai dòng bấm chuột phải. */
	private static void khuon() {
		Map<String, List<String>> can = Map.of("no_lan", List.of("moi", "he", "ban_kinh"), "pha_giap", List.of("he"), "phan_doi", List.of("he", "tam"),
			"soi_sang", List.of("he", "lau"), "the_thu", List.of("cua", "he", "hoi"), "vung_he", List.of("ban_kinh", "he", "lau", "hoi"));
		Map<String, Dong> lop = Map.of("no_lan", new DongNoLan(), "pha_giap", new DongPhaGiap(), "phan_doi", new DongPhanDoi(),
			"soi_sang", new DongSoiSang(), "the_thu", new DongTheThu(), "vung_he", new DongVungHe());
		can.forEach((ma, ten) -> {
			JsonObject khai = Kho2.mot("dong", ma);
			Dong d = lop.get(ma);
			Kiem.dung("khuôn " + ma + " trỏ đúng lớp", Json2.chu(khai, "lop", "").equals(d.getClass().getName()), Json2.chu(khai, "lop", ""));
			ThamSo p = new ThamSo(khai, new JsonObject(), 0);
			Kiem.dung("khuôn " + ma + " có đủ tham số", ten.stream().allMatch(p::co), ten);
			boolean bam = ma.equals("the_thu") || ma.equals("vung_he");
			Kiem.dung("khuôn " + ma + (bam ? " dùng chuột phải, có hồi" : " không chiếm chuột phải"), ChayDong.coDung(d) == bam && p.co("hoi") == bam, ChayDong.coDung(d));
		});
	}

	/** Game không báo trúng ở đòn kết liễu, nên hai dòng tính theo nhát phải tự nghe thêm lúc hạ quái. */
	private static void ketLieu() {
		for (Class<?> c : List.of(DongNoLan.class, DongPhanDoi.class)) {
			boolean co;
			try {
				co = c.getMethod("ha", Dong.Dung.class, LivingEntity.class).getDeclaringClass() == c;
			} catch (NoSuchMethodException e) {
				co = false;
			}
			Kiem.dung(c.getSimpleName() + " tính cả nhát kết liễu", co, c);
		}
	}

	private static void noLan() {
		double[] nho = new double[4];
		StringBuilder no = new StringBuilder();
		for (int nhat = 1; nhat <= 9; nhat++) no.append(DongNoLan.dem(nho, nhat * 12, 3) ? 'x' : '.');
		Kiem.dung("cứ ba nhát nổ một lần", no.toString().equals("..x..x..x"), no);
		nho = new double[4];
		boolean som = false;
		for (int con = 0; con < 6; con++) som |= DongNoLan.dem(nho, 40, 3);
		Kiem.dung("một nhát quét sáu con chỉ tính một nhát", !som && nho[0] == 1, nho[0]);
		Kiem.dung("tick 0 vẫn đếm được", DongNoLan.dem(new double[4], 0, 1), "");
		double[] gian = new double[4];
		Kiem.dung("chia đòn cách nhau đủ tick mới chia tiếp",
			DongNoLan.nhip(gian, 0, 100, 5) && !DongNoLan.nhip(gian, 0, 104, 5) && DongNoLan.nhip(gian, 0, 105, 5), gian[0]);
		List<Integer> gan = DongNoLan.ganNhat(List.of(9, 4, 12, 1, 7, 3, 20, 2, 15, 6, 8), x -> x, DongNoLan.TRAN_MUC_TIEU);
		Kiem.dung("lấy tối đa tám con, gần trước", gan.equals(List.of(1, 2, 3, 4, 6, 7, 8, 9)), gan);
	}

	private static void phaGiap() {
		Kiem.gan("không giáp thì không thêm", DongPhaGiap.heSo(0, 0.3), 1, 0);
		Kiem.gan("nửa mức giáp được nửa phần thêm", DongPhaGiap.heSo(10, 0.3), 1.15, 1e-9);
		Kiem.gan("giáp vượt mức không thêm nữa", DongPhaGiap.heSo(30, 0.3), 1.3, 1e-9);
		Kiem.gan("giáp âm coi như không", DongPhaGiap.heSo(-4, 0.3), 1, 0);
		Kiem.dung("mức cao nhất vẫn trong khoảng hệ số của dòng", DongPhaGiap.heSo(20, 0.5) <= ChayDong.HE_NHIEU, DongPhaGiap.heSo(20, 0.5));
	}

	private static void soiSang() {
		DongSoiSang.Dau d = DongSoiSang.gop(null, 100, 60, 0.4);
		Kiem.gan("đang soi thì đau hơn", DongSoiSang.heSo(d, 159), 1.4, 1e-9);
		Kiem.gan("hết giờ soi thì thôi", DongSoiSang.heSo(d, 160), 1, 0);
		Kiem.gan("chưa soi thì không đổi", DongSoiSang.heSo(null, 0), 1, 0);
		DongSoiSang.Dau lai = DongSoiSang.gop(d, 130, 60, 0.2);
		Kiem.dung("soi lại gia hạn, giữ mức cao, không cộng dồn", lai.het() == 190 && lai.them() == 0.4, lai);
		DongSoiSang.Dau moi = DongSoiSang.gop(d, 300, 60, 0.2);
		Kiem.dung("dấu cũ đã hết thì lấy mức mới", moi.het() == 360 && moi.them() == 0.2, moi);
		LuatDon l = new LuatDon(true, 10, 100);
		l.nhan(LuatDon.DOI, DongSoiSang.heSo(d, 101));
		Kiem.gan("lớp đội chặn trần 35 %", l.hienTai(), 13.5, 1e-9);
	}

	private static void theThu() {
		Kiem.dung("bấm rồi bị đánh trong cửa thì chặn", DongTheThu.conMo(100, 100 + 12) && DongTheThu.conMo(111, 112), "");
		Kiem.dung("trễ hơn cửa thì không chặn", !DongTheThu.conMo(112, 112), "");
		Kiem.dung("chặn đòn quái", DongTheThu.chanDuoc(false, 8), "");
		Kiem.dung("không chặn đòn người chơi", !DongTheThu.chanDuoc(true, 8), "");
		Kiem.dung("không chặn đòn hết giờ cứu hay lệnh giết", !DongTheThu.chanDuoc(false, Float.MAX_VALUE), "");
		Kiem.dung("không tốn cửa đỡ vào đòn rỗng", !DongTheThu.chanDuoc(false, 0), "");
	}

	private static void vungHe() {
		Kiem.dung("80 tick là tám nhịp", DongVungHe.soNhip(80) == 8, DongVungHe.soNhip(80));
		Kiem.dung("vùng ngắn vẫn gây một nhịp", DongVungHe.soNhip(4) == 1, "");
		Kiem.dung("trong bán kính thì trúng", DongVungHe.trongVung(1.5, 2, 2.5), "");
		Kiem.dung("ngoài góc thì không", !DongVungHe.trongVung(2, 2, 2.5), "");
	}
}
