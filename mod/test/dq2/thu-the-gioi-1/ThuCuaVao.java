package dq2congtrinh;

import chung.Kiem;
import dq2nen.Kho2;
import dq2nen.Vung;
import java.util.Arrays;

/** Phần thuần của bài the-gioi-1: hướng cửa, kiểu đất, đất vùi, đường đi bộ vào cửa, đọc câu trả lời của locate. */
public class ThuCuaVao {
	/** Đất bằng cao y (ô dưới y là sàn) theo cột c. */
	interface Cot {
		int cao(int c);
	}

	static Thu2A.O dat(Cot k) {
		return (a, y, c) -> y < k.cao(c) ? CongMien.SAN : CongMien.TRONG;
	}

	public static void main(String[] z) {
		Kiem.moGame();
		Kiem.moKho();
		boolean dung = true;
		for (int q = 0; q < 4; q++) {
			double[] m = KieuViec.doi(5, 9, 11, 20, q), n = KieuViec.doi(5, 10, 11, 20, q);
			int[] h = Thu2A.huongNam(q);
			dung &= n[0] - m[0] == h[0] && n[1] - m[1] == h[1];
		}
		Kiem.dung("huong nam khop cach khuon quay", dung, "");
		Kiem.dung("kieu dat", Thu2A.loaiDat(new int[] {70, 72, 73}, 0).equals("phang") && Thu2A.loaiDat(new int[] {70, 78}, 0).equals("doc") && Thu2A.loaiDat(new int[] {70, 75}, 0).equals("thoai")
			&& Thu2A.loaiDat(new int[] {70, 70}, 1).equals("bo nuoc") && Thu2A.loaiDat(new int[] {70, 70}, 2).equals("nuoc"), "");
		Kiem.dung("dat bang: khong vui khong ho, di vao duoc", Arrays.equals(Thu2A.vuiHo(dat(c -> 64), 64), new int[] {0, 0}) && Thu2A.diVao(dat(c -> 64), 64), "");
		Kiem.dung("dat cao hon cua 1: vui ca chin cot, van di xuong duoc", Thu2A.vuiHo(dat(c -> c > 0 ? 65 : 64), 64)[0] == 9 && Thu2A.diVao(dat(c -> c > 0 ? 65 : 64), 64), "");
		Kiem.dung("vach thap 2 truoc cua: ho chan, khong leo len duoc", Thu2A.vuiHo(dat(c -> c > 0 ? 62 : 64), 64)[1] == 9 && !Thu2A.diVao(dat(c -> c > 0 ? 62 : 64), 64), "");
		Kiem.dung("doc bac thang thi leo duoc", Thu2A.diVao(dat(c -> 64 - Math.max(0, c)), 64), "");
		Kiem.dung("roi 3 duoc, roi 4 khong", Thu2A.diVao(dat(c -> c > 0 ? 67 : 64), 64) && !Thu2A.diVao(dat(c -> c > 0 ? 68 : 64), 64), "");
		Kiem.dung("tuong kin thi khong vao duoc", !Thu2A.diVao((a, y, c) -> y < 64 || c == 0 && y < 80 ? CongMien.SAN : CongMien.TRONG, 64), "");
		Kiem.dung("tuong co mot cua o giua thi vao duoc", Thu2A.diVao((a, y, c) -> y < 64 || c == 0 && y < 80 && !(a == 0 && y < 66) ? CongMien.SAN : CongMien.TRONG, 64), "");
		Kiem.dung("cua thap mot khoi thi nguoi khong lot", !Thu2A.diVao((a, y, c) -> y < 64 || c == 0 && y < 80 && !(a == 0 && y < 65) ? CongMien.SAN : CongMien.TRONG, 64), "");
		Kiem.dung("nuoc sau truoc cua thi boi vao duoc", Thu2A.diVao((a, y, c) -> c > 0 ? y < 55 ? CongMien.SAN : y < 64 ? CongMien.NUOC : CongMien.TRONG : y < 64 ? CongMien.SAN : CongMien.TRONG, 64), "");
		Kiem.dung("dung nham chan loi", !Thu2A.diVao((a, y, c) -> c == 2 && y < 64 && y > 58 ? CongMien.NGUY : c == 2 && y >= 64 ? CongMien.NGUY : y < 64 ? CongMien.SAN : CongMien.TRONG, 64), "");
		Kiem.dung("doc toa do locate", Arrays.equals(Thu2A.docToaDo("The nearest thapdem:o01_1 is at [-1204, ~, 560] (1330 blocks away)"), new int[] {-1204, 560}) && Thu2A.docToaDo("Could not find") == null, "");
		var tat = Kho2.tatCa("congtrinh");
		StringBuilder thieu = new StringBuilder();
		int it = 99;
		for (String v : Vung.TAT) {
			int n = (int) DiaChi.theoVung(tat).get(v).stream().filter(m -> Thu2A.cuaNam(tat.get(m))).count();
			it = Math.min(it, n);
			if (n == 0) thieu.append(v).append(' ');
		}
		Kiem.dung("vung nao cung co cong trinh co cua nam", thieu.isEmpty(), "it nhat " + it);
		Kiem.xong();
	}
}
