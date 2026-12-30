package dqboss;

import chung.Kiem;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Thân rộng phải ra được khỏi vòng cột, tường của chính luật sân nó. Dựng lại phép chọn chỗ trên sân phẳng rồi loang như bộ tìm đường của game. */
public class ThuThanRong {
	private static final int LAN = 400;

	/** Vòng cột như LsCayHoi.cho gọi LsCotSup.dat trên sân phẳng; loc false là cách cũ, không chừa lối. */
	private static List<BlockPos> vongCot(Random r, int so, double rong, boolean loc) {
		double nx = r.nextDouble(), nz = r.nextDouble(), dau = r.nextDouble() * Math.PI * 2;
		List<double[]> tam = new ArrayList<>();
		List<BlockPos> ra = new ArrayList<>();
		for (int i = 0; i < so; i++) for (int thu = 0; thu < LsCayHoi.THU; thu++) {
			double g = LsCayHoi.goc(i, so, dau, thu), d = LsCayHoi.xa(7.5, 8.5, i, thu), x = nx + Math.cos(g) * d, z = nz + Math.sin(g) * d;
			BlockPos o = new BlockPos(Mth.floor(x), 0, Mth.floor(z));
			if (tam.stream().anyMatch(c -> Math.hypot(c[0] - x, c[1] - z) < 4) || loc && !LsCotSup.conLoi(o, ra, rong)) continue;
			tam.add(new double[] {x, z});
			ra.add(o);
			break;
		}
		return ra;
	}

	/** Khe hẹp nhất giữa hai cột kề nhau quanh vòng. */
	private static int khe(List<BlockPos> ds) {
		int k = 99;
		for (int i = 0; i < ds.size(); i++) for (int j = 0; j < i; j++) k = Math.min(k, LsCotSup.khe(ds.get(i), ds.get(j)));
		return k;
	}

	/** Hộp can x can ô đi từng ô từ tâm có ra khỏi bán kính 16 không. */
	private static boolean ra(Set<BlockPos> chan, int can) {
		BlockPos dau = new BlockPos(-(can / 2), 0, -(can / 2));
		Set<BlockPos> da = new HashSet<>(Set.of(dau));
		ArrayDeque<BlockPos> hang = new ArrayDeque<>(da);
		while (!hang.isEmpty()) {
			BlockPos o = hang.poll();
			if (Math.max(Math.abs(o.getX()), Math.abs(o.getZ())) >= 16) return true;
			for (BlockPos n : List.of(o.east(), o.west(), o.north(), o.south())) {
				boolean trong = true;
				for (int x = 0; x < can && trong; x++) for (int z = 0; z < can && trong; z++) trong = !chan.contains(n.offset(x, 0, z));
				if (trong && da.add(n)) hang.add(n);
			}
		}
		return false;
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		Kiem.dung("lau thuyen 7,02 can 8 o trong, con 4 cot", LsCotSup.loiDi(7.02) == 8 && LsCotSup.soCot(7.02, 6) == 4, LsCotSup.soCot(7.02, 6));
		Kiem.dung("boss nho va boss bay giu nguyen so cot", LsCotSup.soCot(0, 6) == 6 && LsCotSup.soCot(2.4, 6) == 6 && LsCotSup.soCot(3.08, 6) == 6, "");
		Kiem.dung("khe tinh theo truc xa hon", LsCotSup.khe(new BlockPos(0, 0, 0), new BlockPos(6, 5, -5)) == 5, "");

		int soCotSup = 0, soGoc = 0;
		for (var e : Kho2.tatCa("boss").entrySet()) {
			LoaiBoss l = DlNap.dung(e.getValue());
			double rong = l.kieu == LoaiBoss.Kieu.BAY ? 0 : l.than.getDimensions().width() * l.co;
			int can = LsCotSup.loiDi(rong);
			for (var s : Json2.ds(e.getValue(), "luat_san")) {
				String ma = Json2.chu(s, "ma", "");
				int so = s.has("so") ? Json2.nguyen(s.getAsJsonObject("so"), "so", 0) : 0;
				if (ma.equals("cot_sup")) {
					soCotSup++;
					Random r = new Random(1), r2 = new Random(1);
					int n = LsCotSup.soCot(rong, so), it = 99, kheSau = 99, kheTruoc = 99, kin = 0, kinTruoc = 0;
					for (int i = 0; i < LAN; i++) {
						List<BlockPos> c = vongCot(r, n, rong, true), cu = vongCot(r2, so, rong, false);
						it = Math.min(it, c.size());
						kheSau = Math.min(kheSau, khe(c));
						kheTruoc = Math.min(kheTruoc, khe(cu));
						if (!ra(new HashSet<>(c), can)) kin++;
						if (rong >= 4 && !ra(new HashSet<>(cu), can)) kinTruoc++;
					}
					String thay = String.format("rong %.2f can %d; truoc %d cot khe %d nhot kin %d/%d; sau %d cot (it nhat %d) khe %d nhot kin %d/%d", rong, can, so, kheTruoc, kinTruoc, LAN, n, it, kheSau, kin, LAN);
					if (rong < 4 && kin == 0 && kheSau >= can && it >= n) continue;
					Kiem.dung("cot_sup " + e.getKey(), kin == 0 && kheSau >= can && it >= Math.min(3, so), thay);
				} else if (ma.equals("goc_khuat")) {
					soGoc++;
					int it = 99, kheTruoc = 99, kheSau = 99, kin = 0;
					for (long h = 0; h < 60; h++) {
						List<LsGocKhuat.Tuong> ds = LsGocKhuat.boTri(h * 0x9E3779B97F4A7C15L, so, LsGocKhuat.XA, rong), cu = LsGocKhuat.boTri(h * 0x9E3779B97F4A7C15L, so, LsGocKhuat.XA);
						it = Math.min(it, ds.size());
						kheSau = Math.min(kheSau, kheTuong(ds));
						kheTruoc = Math.min(kheTruoc, kheTuong(cu));
						Set<BlockPos> chan = new HashSet<>();
						for (LsGocKhuat.Tuong t : ds) for (int i = 0; i < LsGocKhuat.RONG; i++) chan.add(new BlockPos(t.o(i)[0], 0, t.o(i)[1]));
						if (!ra(chan, can)) kin++;
						if (rong < 3 && !ds.equals(cu)) kin = 999; // boss nhỏ: chỗ đặt tường phải y như trước
					}
					if (rong < 4 && kin == 0 && kheSau >= can && it >= so - 1) continue;
					Kiem.dung("goc_khuat " + e.getKey(), kin == 0 && kheSau >= can && it >= so - 1, String.format("rong %.2f can %d; %d tuong (it nhat %d); khe ngang truoc %d, sau %d; nhot kin %d/60", rong, can, so, it, kheTruoc, kheSau, kin));
				}
			}
		}
		Kiem.dung("da xet moi boss co cot sup, goc khuat", soCotSup >= 28 && soGoc >= 33, soCotSup + ", " + soGoc);

		// ---------- Dụ tường đếm khối của luật sân ----------
		List<BlockPos> bon = List.of(new BlockPos(8, 64, 0), new BlockPos(0, 64, 8), new BlockPos(-8, 65, 0), new BlockPos(0, 64, -8));
		Kiem.dung("bon cot rong mot khoi la bon vat chan, khong dung them", CpDuTuong.demVat(bon) == 4 && !CpDuTuong.thieuTuong(CpDuTuong.demVat(bon)), CpDuTuong.demVat(bon));
		Kiem.dung("mot buc tuong ba khoi la mot vat", CpDuTuong.demVat(List.of(new BlockPos(5, 64, 0), new BlockPos(5, 64, 1), new BlockPos(5, 65, 2), new BlockPos(6, 64, 3))) == 1, "");
		Kiem.dung("khong co khoi nao thi khong", CpDuTuong.demVat(List.of()) == 0, "");
		Kiem.dung("cot cheo cua du tuong tu no khong nhot than 7,02", ra(new HashSet<>(cheo()), 8) && khe(cheo()) >= 8, khe(cheo()));
		int duoc = 0;
		for (BlockPos o : cheo()) if (LsCotSup.conLoi(o, bon, 7.02)) duoc++;
		Kiem.dung("san con du bon cot thi khong goc cheo nao chen vao duoc", duoc == 0, duoc);
		duoc = 0;
		for (BlockPos o : cheo()) if (LsCotSup.conLoi(o, bon.subList(0, 1), 7.02)) duoc++;
		Kiem.dung("cot san do con mot thi du tuong dung bu duoc", duoc >= 2, duoc);
		for (String ma : List.of("nether_tuong_bazan", "nui_bang_son_duong", "san_chuong_ky_thu")) sanTreo(ma);
		Kiem.xong();
	}

	/** Sân hai tầng không có khối nào trên đất: góc nào còn ô trống nhìn thẳng được từ giữa sân đều phải có cột, boss lao thẳng tới được, và cả sàn lẫn cột không nhốt nó. */
	private static void sanTreo(String ma) {
		LoaiBoss l = DlNap.dung(Kho2.mot("boss", ma));
		double rong = l.than.getDimensions().width() * l.co;
		Random r = new Random(7);
		int it = 99, goc = 0, co = 0, kin = 0, sat = 0;
		for (int lan = 0; lan < LAN; lan++) {
			List<BlockPos> daCo = new ArrayList<>();
			for (int[] s : LsHaiTang.choSan(r.nextDouble() * Math.PI * 2, LsHaiTang.XA)) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) daCo.add(new BlockPos(s[0] + x, 0, s[1] + z));
			List<BlockPos> san = List.copyOf(daCo);
			Vec3 tam = new Vec3(r.nextDouble(), 0, r.nextDouble());
			int n = 0;
			boolean[] trong = new boolean[4];
			for (int i = 0; i < 4; i++) for (double lech : new double[] {0, -1, 1, -2, -3}) {
				double g = Math.PI / 4 + Math.PI / 2 * i, xa = CpDuTuong.CACH_COT + lech;
				BlockPos o = new BlockPos(Mth.floor(tam.x + Math.cos(g) * xa), 0, Mth.floor(tam.z + Math.sin(g) * xa));
				if (san.contains(o)) continue;
				trong[i] |= !khuat(san, tam, o);
				if (!CpDuTuong.choDuoc(o, daCo, rong, true, tam)) continue;
				if (!CpDuTuong.choDuoc(o, daCo, rong, false, tam)) sat++;
				daCo.add(o);
				n++;
				break;
			}
			it = Math.min(it, n);
			co += n;
			for (boolean x : trong) if (x) goc++;
			if (!ra(new HashSet<>(daCo), LsCotSup.loiDi(rong))) kin++;
		}
		Kiem.dung("hai_tang va du_tuong " + ma + ": du cot de huc, khong nhot", it >= 2 && co == goc && kin == 0, "rong " + rong + ", " + co + " cot tren " + goc + " goc co o trong khong khuat sau san, it nhat " + it + " cot, nhot kin " + kin + "/" + LAN + ", " + sat + " cot dung sat mot san");
	}

	/** Tia mảnh từ giữa sân tới ô o có bị mảng sàn chắn không: cột khuất sau sàn thì boss không bao giờ húc trúng. */
	private static boolean khuat(List<BlockPos> san, Vec3 tam, BlockPos o) {
		for (int i = 0; i < 200; i++) {
			double k = i / 200.0;
			if (san.contains(new BlockPos(Mth.floor(tam.x + (o.getX() + 0.5 - tam.x) * k), 0, Mth.floor(tam.z + (o.getZ() + 0.5 - tam.z) * k)))) return true;
		}
		return false;
	}

	private static List<BlockPos> cheo() {
		List<BlockPos> ra = new ArrayList<>();
		for (int i = 0; i < 4; i++) ra.add(new BlockPos(Mth.floor(0.5 + Math.cos(Math.PI / 4 + Math.PI / 2 * i) * CpDuTuong.CACH_COT), 0, Mth.floor(0.5 + Math.sin(Math.PI / 4 + Math.PI / 2 * i) * CpDuTuong.CACH_COT)));
		return ra;
	}

	/** Khe ngang hẹp nhất giữa hai bức tường bất kỳ. */
	private static int kheTuong(List<LsGocKhuat.Tuong> ds) {
		int k = 99;
		for (int i = 0; i < ds.size(); i++) for (int j = 0; j < i; j++) k = Math.min(k, khe(ds.get(i), ds.get(j)));
		return k;
	}

	private static int khe(LsGocKhuat.Tuong a, LsGocKhuat.Tuong b) {
		int k = 99;
		for (int u = 0; u < LsGocKhuat.RONG; u++) for (int v = 0; v < LsGocKhuat.RONG; v++)
			k = Math.min(k, LsCotSup.khe(new BlockPos(a.o(u)[0], 0, a.o(u)[1]), new BlockPos(b.o(v)[0], 0, b.o(v)[1])));
		return k;
	}
}
