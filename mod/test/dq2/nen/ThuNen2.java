import chung.Kiem;
import dq2congtrinh.KieuViec;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Vung;
import dq2nen.loi.TranGio;

public class ThuNen2 {
	public static void main(String[] a) {
		Kiem.dung("miền thì lấy mã quần xã", Vung.theo("thapdem:mien", "thapdem:co_may", 70, true, false).equals("co_may"), "");
		Kiem.dung("sa mạc trên mặt đất", Vung.theo("minecraft:overworld", "minecraft:desert", 70, true, false).equals("sa_mac"), "");
		Kiem.dung("hang dưới sa mạc là lòng đất", Vung.theo("minecraft:overworld", "minecraft:desert", 10, false, false).equals("long_dat"), "");
		Kiem.dung("đồng bằng đêm là nghĩa địa", Vung.theo("minecraft:overworld", "minecraft:plains", 70, true, true).equals("nghia_dia"), "");
		Kiem.dung("đỉnh núi cao là bầu trời", Vung.theo("minecraft:overworld", "minecraft:frozen_peaks", 180, true, false).equals("bau_troi"), "");
		Kiem.dung("biển băng vẫn là biển sâu", Vung.theo("minecraft:overworld", "minecraft:frozen_ocean", 62, true, false).equals("bien_sau"), "");
		Kiem.dung("trượt 5 lần thì lần 6 chắc chắn", !Mon2.trung(0.9, 0.25, 4, 6) && Mon2.trung(0.9, 0.25, 5, 6), "");
		String dai = "xui.congtrinh.mot_ma_rat_dai_de_vuot_qua_bon_muoi_tam_ky_tu";
		Kiem.dung("khoá dài cắt còn 48 ký tự, đúng khuôn hồ sơ", Mon2.khoa(dai).matches("[a-z0-9_.]{1,48}"), Mon2.khoa(dai));
		long v = TranGio.moi(0, 3, TranGio.duoc(0, 3, 8, 10));
		Kiem.dung("còn 2 trong giờ này", TranGio.duoc(v, 3, 8, 10) == 2, TranGio.duoc(v, 3, 8, 10));
		Kiem.dung("sang giờ sau thì đầy lại", TranGio.duoc(v, 4, 8, 10) == 8, TranGio.duoc(v, 4, 8, 10));
		Kiem.dung("giờ 0 của người mới chưa nhận gì", TranGio.duoc(0, 0, 5, 10) == 5, TranGio.duoc(0, 0, 5, 10));
		Kiem.dung("phần lẻ thành xác suất", NguyenLieu.lamTron(1.2, 0.1) == 2 && NguyenLieu.lamTron(1.2, 0.5) == 1 && NguyenLieu.lamTron(0, 0) == 0, "");
		boolean dung = true;
		for (int q = 0; q < 4; q++) {
			double[] d = KieuViec.doi(0, 0, 10, 6, q), e = KieuViec.doi(9, 5, 10, 6, q);
			int rongX = q % 2 == 0 ? 10 : 6, rongZ = q % 2 == 0 ? 6 : 10;
			dung &= d[0] >= 0 && d[0] < rongX && d[1] >= 0 && d[1] < rongZ && Math.abs(d[0] - e[0]) == rongX - 1 && Math.abs(d[1] - e[1]) == rongZ - 1;
		}
		Kiem.dung("quay mốc bốn hướng vẫn nằm trong hộp", dung, "");
		Kiem.xong();
	}
}
