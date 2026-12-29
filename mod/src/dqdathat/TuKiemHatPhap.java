package dqdathat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Câu và ngữ pháp, chỉ có trên server thử: lệnh dq15-tukiem-dathat-phap, kết quả ở log, dòng [Thu]. Chỉ gọi hàm thuần, không đụng thế giới. */
final class TuKiemHatPhap {
	private static final Logger LOG = LoggerFactory.getLogger("dqdathat");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final long SEED = 20260L;
	private static int dat, hong;

	private TuKiemHatPhap() {}

	static void khoiDong() {
		if (!BAT) return;
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-dathat-phap")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null) return 0;
				dat = 0;
				hong = 0;
				try {
					sinhCau();
					docBai();
					ngamVaBe();
				} catch (Exception e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
				}
				LOG.info("[Thu] XONG dathat-phap: {} dat, {} hong", dat, hong);
				c.getSource().sendSuccess(() -> Component.literal("xong, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} dathat-phap: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static int bienDo(int[] c) {
		return Arrays.stream(c).max().getAsInt() - Arrays.stream(c).min().getAsInt();
	}

	private static boolean trongThang(int[] c) {
		return Arrays.stream(c).allMatch(b -> b >= 0 && b <= 10);
	}

	private static long soKhac(IntPredicate khac) {
		return IntStream.range(0, 100).filter(khac).count();
	}

	private static void sinhCau() {
		HoDat[] ho = HoDat.values();
		boolean nhuCu = true;
		for (int k = 0; k < 100; k++) {
			HoDat h = ho[k % ho.length];
			nhuCu &= Arrays.equals(Cau.cauDat(SEED + k, k, -k, h), Cau.cauDat(SEED + k, k, -k, h));
		}
		long seed = soKhac(k -> !Arrays.equals(Cau.cauDat(k, 2, 3, HoDat.RUNG), Cau.cauDat(k + 1000, 2, 3, HoDat.RUNG)));
		long i = soKhac(k -> !Arrays.equals(Cau.cauDat(SEED, k, 3, HoDat.RUNG), Cau.cauDat(SEED, k + 1, 3, HoDat.RUNG)));
		long j = soKhac(k -> !Arrays.equals(Cau.cauDat(SEED, 2, k, HoDat.RUNG), Cau.cauDat(SEED, 2, k + 1, HoDat.RUNG)));
		long h = soKhac(k -> !Arrays.equals(Cau.cauDat(SEED, k, 3, ho[k % ho.length]), Cau.cauDat(SEED, k, 3, ho[(k + 1) % ho.length])));
		kiem("cung seed, o, ho ra cung cau; doi seed, i, j, ho thi khac", nhuCu && seed >= 90 && i >= 90 && j >= 90 && h >= 90, nhuCu + " " + seed + " " + i + " " + j + " " + h);

		int sai = 0;
		for (int k = 0; k < 10_000; k++) {
			int[] c = Cau.cauDat(SEED + k / 100, k % 100 - 50, k / 7 - 700, ho[k % ho.length]);
			int[] m = Cau.mau(c);
			boolean dung = c.length == 5 && trongThang(c) && bienDo(c) <= 5;
			for (int x = 1; x < m.length; x++) dung &= m[x] != 0 || m[x - 1] != 0;
			if (!dung) sai++;
		}
		kiem("10000 cau dat: 5 not, bac 0..10, bien do <= 5, khong hai buoc 0 lien", sai == 0, sai + " cau sai");

		int trung = 0, latSai = 0;
		for (int s = 0; s < 200; s++) {
			List<int[]> ds = new ArrayList<>();
			for (Viec4 v : Viec4.values()) ds.add(Cau.cauViec(s, v));
			for (HoDat x : ho) ds.add(Cau.cauDem(s, x));
			Set<String> mau = new HashSet<>();
			for (int[] c : ds) {
				int[] l = Cau.lat(c);
				mau.add(Arrays.toString(Cau.mau(c)));
				mau.add(Arrays.toString(Cau.mau(l)));
				if (c.length != 4 || !trongThang(c) || bienDo(c) > 5 || !trongThang(l) || !Arrays.equals(Cau.mau(Cau.lat(l)), Cau.mau(c))) latSai++;
			}
			if (mau.size() != 22) trung++;
		}
		kiem("200 seed: 11 mau viec va dem cung 11 ban lat doi mot khac", trung == 0, trung + " seed trung");
		// thêm hai câu sát mép thang: bản lật phải được dịch vào
		for (int[] c : List.of(new int[] {0, 2, 5, 3}, new int[] {10, 8, 5, 7})) {
			int[] l = Cau.lat(c);
			if (!trongThang(l) || !Arrays.equals(Cau.mau(Cau.lat(l)), Cau.mau(c))) latSai++;
		}
		kiem("lat(lat(c)) cung mau voi c; ban lat nam trong 0..10", latSai == 0, latSai + " cau sai");

		kiem("so not game: bac 0 -> 0, bac 10 -> 24", Cau.not(0) == 0 && Cau.not(10) == 24, Cau.not(0) + " " + Cau.not(10));
		String thanh = Cau.thanh(new int[] {0, 5, 10});
		kiem("thanh: moi not mot vach, thap nhat va cao nhat", thanh.length() == 3 && thanh.charAt(0) == '▁' && thanh.charAt(2) == '█', thanh);
	}

	private static NguPhap.Kho kho() {
		Map<Viec4, int[]> viec = new EnumMap<>(Viec4.class);
		for (Viec4 v : Viec4.values()) viec.put(v, Cau.cauViec(SEED, v));
		Map<HoDat, int[]> dem = new EnumMap<>(HoDat.class);
		for (HoDat h : HoDat.values()) dem.put(h, Cau.cauDem(SEED, h));
		return new NguPhap.Kho(Cau.cauDat(SEED, 0, 0, HoDat.DONGCO), viec, dem);
	}

	private static void loi(String ten, List<int[]> bai, NguPhap.Kho kho, String mong) {
		NguPhap.Doc d = NguPhap.doc(bai, kho);
		kiem(ten, mong.equals(d.loi()) && d.viec() == null, d);
	}

	private static void docBai() {
		NguPhap.Kho kho = kho();
		int[] dt = kho.dat(), lang = kho.viec().get(Viec4.LANG), tu = kho.viec().get(Viec4.TU), dem = kho.dem().get(HoDat.RUNG);
		int[] ket = {dt[0]}, lac = {4, 4, 4, 4};

		NguPhap.Doc d = NguPhap.doc(List.of(dt, lang, ket), kho);
		kiem("[Dat, Lang, ket ve]: viec LANG, lap 1, ketVe", d.loi() == null && d.viec() == Viec4.LANG && d.lap() == 1 && d.ketVe() && !d.lat() && d.dem().isEmpty(), d);
		d = NguPhap.doc(List.of(dt, lang, lang, ket), kho);
		kiem("hai cau Lang: lap 2", d.loi() == null && d.lap() == 2, d);
		loi("ba cau viec: loi", List.of(dt, lang, lang, lang, ket), kho, NguPhap.LOI_NHIEU_VIEC);
		loi("Lang + Tu: loi", List.of(dt, lang, tu, ket), kho, NguPhap.LOI_HAI_VIEC);
		loi("thuan + lat cung viec: loi", List.of(dt, lang, Cau.lat(lang), ket), kho, NguPhap.LOI_TRON_LAT);
		d = NguPhap.doc(List.of(dt, Cau.lat(lang), ket), kho);
		kiem("cau viec lat: lat true", d.loi() == null && d.viec() == Viec4.LANG && d.lat(), d);
		loi("khong viec: loi", List.of(dt, dem, ket), kho, NguPhap.LOI_KHONG_VIEC);

		int[] khac = dt;
		for (int j = 1; Arrays.equals(Cau.mau(khac), Cau.mau(dt)); j++) khac = Cau.cauDat(SEED, 0, j, HoDat.DONGCO);
		loi("cau dau la dat o khac: loi", List.of(khac, lang, ket), kho, NguPhap.LOI_SAI_DAT);
		loi("o chua du cau (dat null): loi", List.of(dt, lang, ket), new NguPhap.Kho(null, kho.viec(), kho.dem()), NguPhap.LOI_CHUA_DAT);
		loi("mot cau: sai do dai", List.of(dt), kho, NguPhap.LOI_DO_DAI);
		loi("bay cau: sai do dai", List.of(dt, lang, dem, dem, dem, dem, ket), kho, NguPhap.LOI_DO_DAI);
		loi("33 not: sai do dai", List.of(dt, lang, new int[24]), kho, NguPhap.LOI_DO_DAI);

		NguPhap.Doc khong = NguPhap.doc(List.of(dt, lang), kho);
		NguPhap.Doc lech = NguPhap.doc(List.of(dt, lang, new int[] {(dt[0] + 1) % 11}), kho);
		kiem("khong not ket, hoac not ket khac not dau: ketVe false", khong.loi() == null && !khong.ketVe() && lech.loi() == null && !lech.ketVe(), khong + " " + lech);
		d = NguPhap.doc(List.of(dt, ket, lang), kho);
		kiem("cau 1 not o giua: cau la", d.loi() == null && d.viec() == Viec4.LANG && !d.ketVe(), d);

		Map<Viec4, int[]> thieu = new EnumMap<>(kho.viec());
		thieu.remove(Viec4.LANG);
		loi("cau dung mau nhung khong co trong kho: bi bo qua", List.of(dt, lang, ket), new NguPhap.Kho(dt, thieu, kho.dem()), NguPhap.LOI_KHONG_VIEC);
		NguPhap.Doc goc = NguPhap.doc(List.of(dt, lang, dem, ket), kho);
		d = NguPhap.doc(List.of(dt, lac, lang, lac, dem, ket), kho);
		kiem("cau la xen giua khong doi ket qua", d.equals(goc), d);

		List<int[]> bai = List.of(dt, lang, dem, ket);
		int soDich = 0;
		boolean yHet = true;
		for (int l = -10; l <= 10; l++) {
			List<int[]> moi = l == 0 ? null : Cau.dich(bai, l);
			if (moi == null) continue;
			soDich++;
			yHet &= NguPhap.doc(moi, kho).equals(goc);
		}
		kiem("dich giong ca bai: doc ra y het; ra ngoai thang thi tu choi", soDich > 0 && yHet && Cau.dich(bai, 11) == null, soDich + " lan dich");
	}

	private static void ngamVaBe() {
		NguPhap.Kho kho = kho();
		int[] dt = kho.dat(), lang = kho.viec().get(Viec4.LANG), dem = kho.dem().get(HoDat.RUNG), ket = {dt[0]}, lac = {4, 4, 4, 4};
		Set<String> daCo = Set.of(HoDat.RUNG.ma);
		List<int[]> bai = List.of(dt, lang, dem, ket);
		List<int[]> dich = Cau.dich(bai, 1) != null ? Cau.dich(bai, 1) : Cau.dich(bai, -1);
		boolean moi = NguPhap.tinhNgam(NguPhap.doc(bai, kho), Set.of());
		boolean khong = false;
		for (List<int[]> b : List.of(bai, List.of(dt, lang, dem, lac, ket), dich, List.of(dt, lang, lang, dem, ket))) khong |= NguPhap.tinhNgam(NguPhap.doc(b, kho), daCo);
		for (List<int[]> b : List.of(List.of(dt, lang, ket), List.of(dt, Cau.lat(lang), dem, ket), List.of(dt, lang, dem))) khong |= NguPhap.tinhNgam(NguPhap.doc(b, kho), Set.of());
		kiem("tinhNgam: dem moi true; dem cu, cau la, dich giong, nhac lai, khong dem, lat, bo lung: false", moi && !khong, moi + " " + khong);

		List<int[]> goc = List.of(new int[] {0, 1, 2, 3, 4}, new int[] {5, 6, 7});
		double giong = NguPhap.thuan(goc, goc);
		double be = NguPhap.thuan(goc, Cau.dich(goc, 3));
		double nghich = NguPhap.thuan(List.of(new int[] {0, 0, 0, 0}), List.of(new int[] {1, 1, 1, 1}));
		double nua = NguPhap.thuan(List.of(new int[] {0, 0}), List.of(new int[] {3, 1}));
		kiem("thuan: giong het 0; be quang 4 > 0,5; duoi 50% thuan: 0; dung 50%: 0,5",
			giong == 0 && be > 0.5 && be <= 1 && nghich == 0 && nua == 0.5, giong + " " + be + " " + nghich + " " + nua);

		boolean hopLe = true, ngam = true, hetDem = true;
		for (int s = 0; s < 50; s++) {
			Map<Viec4, int[]> viec = new EnumMap<>(Viec4.class);
			for (Viec4 v : Viec4.values()) viec.put(v, Cau.cauViec(s, v));
			Map<HoDat, int[]> ds = new EnumMap<>(HoDat.class);
			for (HoDat h : HoDat.values()) ds.put(h, Cau.cauDem(s, h));
			NguPhap.Kho k = new NguPhap.Kho(Cau.cauDat(s, s, -s, HoDat.NUI), viec, ds);
			Set<String> het = new HashSet<>();
			for (HoDat h : HoDat.values()) het.add(h.ma);
			for (Viec4 v : Viec4.values()) {
				NguPhap.Doc co = NguPhap.doc(NguPhap.ghepGiup(k, v, Set.of()), k);
				NguPhap.Doc cu = NguPhap.doc(NguPhap.ghepGiup(k, v, het), k);
				hopLe &= co.loi() == null && co.viec() == v && co.ketVe() && cu.loi() == null && cu.viec() == v && cu.ketVe();
				ngam &= NguPhap.tinhNgam(co, Set.of());
				hetDem &= !NguPhap.tinhNgam(cu, het);
			}
		}
		kiem("ghepGiup: luon doc ra khong loi, ket ve; co dem moi thi tinh Ngam; het dem thi hop le, khong tinh", hopLe && ngam && hetDem, hopLe + " " + ngam + " " + hetDem);
	}
}
