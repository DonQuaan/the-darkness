package dqdathat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Đọc bài, khác nhau cho Ngấm, tỉ lệ thuận, ghép giúp. Hàm thuần. */
final class NguPhap {
	/** Khoá lỗi mà Doc.loi được mang; mỗi khoá có một câu trong chu.json (loiBai). */
	static final String LOI_SAI_DAT = "saiDat", LOI_CHUA_DAT = "chuaBietDat", LOI_KHONG_VIEC = "khongViec", LOI_HAI_VIEC = "haiViec",
		LOI_NHIEU_VIEC = "nhieuViec", LOI_TRON_LAT = "tronLat", LOI_DO_DAI = "doDai", LOI_NHIEU_DEM = "nhieuDem";
	static final List<String> LOI = List.of(LOI_SAI_DAT, LOI_CHUA_DAT, LOI_KHONG_VIEC, LOI_HAI_VIEC, LOI_NHIEU_VIEC, LOI_TRON_LAT, LOI_DO_DAI, LOI_NHIEU_DEM);

	static final int CAU_IT = 2, CAU_NHIEU = 6, NOT_NHIEU = 32, DEM_NHIEU = 3;
	/** Quãng (nốt game, mod 12) nghe thuận. */
	private static final Set<Integer> QUANG_THUAN = Set.of(0, 3, 4, 5, 7, 8, 9);

	/** Câu nhóm đã biết đủ nốt; dat = null nếu ô chưa đủ. */
	record Kho(int @Nullable [] dat, Map<Viec4, int[]> viec, Map<HoDat, int[]> dem) {}

	/** Bài lỗi thì viec = null, lat = false, lap = 0. */
	record Doc(@Nullable Viec4 viec, boolean lat, int lap, Set<HoDat> dem, boolean ketVe, @Nullable String loi) {}

	private NguPhap() {}

	static Doc doc(List<int[]> bai, Kho kho) {
		int soNot = 0;
		for (int[] c : bai) soNot += c.length;
		if (bai.size() < CAU_IT || bai.size() > CAU_NHIEU || soNot > NOT_NHIEU) return hong(LOI_DO_DAI);
		if (kho.dat() == null) return hong(LOI_CHUA_DAT);
		int[] dau = bai.getFirst();
		if (!cungMau(dau, kho.dat())) return hong(LOI_SAI_DAT);

		Set<HoDat> dem = EnumSet.noneOf(HoDat.class);
		Viec4 viec = null;
		boolean haiViec = false, thuan = false, lat = false, ketVe = false;
		int lap = 0, cauDem = 0;
		for (int i = 1; i < bai.size(); i++) {
			int[] c = bai.get(i);
			if (c.length == 1) {
				// câu một nốt chỉ là nốt kết khi đứng cuối
				if (i == bai.size() - 1) ketVe = c[0] == dau[0];
				continue;
			}
			for (var e : kho.viec().entrySet()) {
				boolean xuoi = cungMau(c, e.getValue());
				if (!xuoi && !cungMau(c, Cau.lat(e.getValue()))) continue;
				if (viec != null && viec != e.getKey()) haiViec = true;
				viec = e.getKey();
				thuan |= xuoi;
				lat |= !xuoi;
				lap++;
				break;
			}
			boolean laDem = false;
			for (var e : kho.dem().entrySet()) {
				if (!cungMau(c, e.getValue())) continue;
				dem.add(e.getKey());
				laDem = true;
			}
			if (laDem) cauDem++;
		}
		String loi = lap == 0 ? LOI_KHONG_VIEC : haiViec ? LOI_HAI_VIEC : lap > 2 ? LOI_NHIEU_VIEC : thuan && lat ? LOI_TRON_LAT : cauDem > DEM_NHIEU ? LOI_NHIEU_DEM : null;
		if (loi != null) return new Doc(null, false, 0, dem, ketVe, loi);
		return new Doc(viec, lat, lap, dem, ketVe, null);
	}

	/** Thuận, kết về, không lỗi, có đệm mới. */
	static boolean tinhNgam(Doc d, Set<String> demDaDung) {
		return d.loi() == null && d.viec() != null && !d.lat() && d.ketVe() && d.dem().stream().anyMatch(h -> !demDaDung.contains(h.ma));
	}

	/** 0 nếu không đạt, không thì tỉ lệ 0,5..1. */
	static double thuan(List<int[]> a, List<int[]> b) {
		int[] x = a.stream().flatMapToInt(Arrays::stream).toArray(), y = b.stream().flatMapToInt(Arrays::stream).toArray();
		int cap = Math.min(x.length, y.length), thuan = 0, trung = 0;
		for (int i = 0; i < cap; i++) {
			int quang = Math.abs(Cau.not(x[i]) - Cau.not(y[i])) % 12;
			if (QUANG_THUAN.contains(quang)) thuan++;
			if (quang == 0) trung++;
		}
		return cap > 0 && thuan * 2 >= cap && trung * 2 < cap ? (double) thuan / cap : 0;
	}

	/** [Đất, Việc, một đệm chưa tính nếu có, Kết về]; rỗng nếu kho chưa có câu đất hay câu việc đó. */
	static List<int[]> ghepGiup(Kho kho, Viec4 v, Set<String> demDaDung) {
		int[] dat = kho.dat(), viec = kho.viec().get(v);
		if (dat == null || viec == null) return List.of();
		List<int[]> bai = new ArrayList<>();
		bai.add(dat.clone());
		bai.add(viec.clone());
		for (HoDat h : HoDat.values()) {
			int[] d = kho.dem().get(h);
			if (d == null || demDaDung.contains(h.ma)) continue;
			bai.add(d.clone());
			break;
		}
		bai.add(new int[] {dat[0]});
		return bai;
	}

	private static Doc hong(String loi) {
		return new Doc(null, false, 0, Set.of(), false, loi);
	}

	/** Cùng mẫu bước (dịch giọng được). */
	static boolean cungMau(int[] a, int[] b) {
		return a.length == b.length && Arrays.equals(Cau.mau(a), Cau.mau(b));
	}
}
