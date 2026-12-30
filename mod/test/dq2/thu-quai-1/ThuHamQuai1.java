package dq2quai;

import chung.Kiem;
import dq2nen.Kho2;
import java.util.List;

/** Phần tính của bài thử trong game "quai-1": chia lô, đo khoảng cách, nhận lỗi của 2.0; và mọi mã loài bài ấy gọi đều còn trong kho. */
public class ThuHamQuai1 {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		var quai = Kho2.tatCa("quai");
		var lo = Thu2A.chiaLo(List.copyOf(quai.keySet()), 12);
		Kiem.dung("chia lo du moi loai", lo.size() == (quai.size() + 11) / 12 && lo.stream().mapToInt(List::size).sum() == quai.size(), lo.size() + " lo, " + quai.size() + " loai");
		Kiem.dung("khoang cach nho nhat", Thu2A.cachItNhat(List.of(10, 90, 175)) == 80 && Thu2A.cachItNhat(List.of(3)) == Integer.MAX_VALUE, "80");
		Kiem.dung("trung vi", Thu2A.trungVi(List.of(9.0, 1.0, 5.0)) == 5 && Double.isNaN(Thu2A.trungVi(List.of())), "5");
		Kiem.dung("phan le roi len hay xuong mot deu dung", Thu2A.khopRoi(1, 1) && Thu2A.khopRoi(2, 1.2) && Thu2A.khopRoi(1, 1.2) && !Thu2A.khopRoi(3, 1.2) && !Thu2A.khopRoi(0, 1), "");
		Kiem.dung("loi cua 2.0 theo ten log hoac vet goi", Thu2A.cuaMinh("dq2", null) && Thu2A.cuaMinh("Server", new RuntimeException()) && !Thu2A.cuaMinh("carpet", null), "");
		List<String> to = Thu2A.toNhat(quai, 8);
		double be = to.stream().mapToDouble(m -> SoQuai.loai(m).co()).min().orElse(0);
		long hon = quai.keySet().stream().filter(m -> !to.contains(m) && SoQuai.loai(m).co() > be).count();
		Kiem.dung("tam loai to nhat", to.size() == 8 && hon == 0, to);
		List<String> thieu = List.of("q_bai_trieu_cam_coc", "q_bau_troi_tho_kep_may", "q_co_may_x_cao_trom_oc", "q_co_may_nhac_cong", "q_rung_dam_dia_khong_lo", "q_the_end_vo_ma_tach", "q_bien_sau_tha_den",
			"q_bien_sau_sua_den", "q_bai_trieu_co_thu", "q_bau_troi_bay_qua_tin_sam", "q_bien_sau_x_thoi_oc", "q_bai_trieu_x_lao_chai").stream().filter(m -> !quai.containsKey(m)).toList();
		Kiem.dung("moi loai bai goi ten deu co trong kho", thieu.isEmpty(), thieu);
		Kiem.dung("loai thu goi bay goi it nhat hai con: mot con de ha, mot con de het tuoi", SoQuai.loai("q_co_may_nhac_cong").net().stream().anyMatch(n -> n.ma().equals("goi_bay") && n.p().nguyen("so") >= 2), "");
		Kiem.xong();
	}
}
