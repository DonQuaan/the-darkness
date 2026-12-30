package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Lốc đuổi: vài cột lốc hiện ra cách người từ 6 khối rồi bám theo người gần nhất, mỗi tick chỉ bẻ lái được một ít.
 * Tâm lốc đâm vào khối đặc ngang ngực thì vỡ, và lốc không với qua vật cản: núp sau tường hay cột là thoát.
 */
final class MdLocDuoi implements MoDun {
	/** Lốc sinh cách mọi người ít nhất chừng này. */
	static final double CACH = 6;
	/** Số độ bẻ lái tối đa mỗi tick. */
	static final double QUAY = 6;
	static final double NGUC = 1.2, CAO = 4;
	/** Trúng rồi thì chừng này tick sau mới trúng lại được, tính chung cho mọi cột. */
	static final int NHIP = 20;
	/** Vận tốc hất lên: đủ thấy mình bị cuốn mà rơi xuống không mất thêm máu. */
	private static final double HAT_LEN = 0.65;
	/** Boss đứng chờ chừng này tick sau khi lốc rời chỗ, rồi đánh tiếp trong lúc lốc còn đuổi. */
	private static final int GIU_BOSS = 10;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int bao = Mau.bao(t, l.bao);
		Dien d = new Dien(t, l, bao);
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				if (i == 0) t.nen(d);
				return !d.tat && i < bao + GIU_BOSS;
			}

			@Override
			public void dut() {
				d.tat = true; // bị cắt lúc còn đang giữ boss thì lốc tan theo, không còn đuổi ai
			}
		};
	}

	private static final class Dien implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, so, lau;
		private final double toc, r;
		private final List<Loc> loc = new ArrayList<>();
		private final Map<UUID, Integer> da = new HashMap<>();
		boolean tat;

		Dien(Tran t, LuotChieu l, int bao) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			so = l.p.nguyen("so");
			lau = l.p.nguyen("lau");
			toc = l.p.so("toc");
			r = l.p.so("ban_kinh");
		}

		@Override
		public boolean tick(int i) {
			if (tat) return false;
			if (i == 0) sinh();
			if (i < bao) baoTruoc(i);
			else if (i < bao + lau) di(i);
			else {
				loc.forEach(this::vo);
				loc.clear();
			}
			// không gán thẳng: đòn vừa gây có thể làm boss cắt chiêu (dut) ngay trong tick này, cờ ấy phải giữ nguyên
			if (loc.isEmpty()) tat = true;
			return !tat;
		}

		private List<ServerPlayer> nguoi() {
			return t.gan.stream().filter(t::trongTran).toList();
		}

		private void sinh() {
			List<ServerPlayer> ai = nguoi();
			if (ai.isEmpty()) return;
			List<double[]> cho = ai.stream().map(p -> new double[] {p.getX(), p.getZ()}).toList();
			Vec3 boss = t.boss.position();
			for (int k = 0; k < so; k++) {
				ServerPlayer p = ai.get(k % ai.size());
				// dồn các cột về phía boss: một bức tường bên đó che được cả đợt
				double goc = huong(boss.x - p.getX(), boss.z - p.getZ()) + (k - (so - 1) / 2.0) * 40;
				double[] o = choSinh(cho, p.getX(), p.getZ(), goc, (x, z) -> datDuoc(x, p.getY(), z));
				if (o == null) continue; // không có chỗ đủ xa thì bớt một cột, không sinh sát người
				loc.add(new Loc(o[0], Ve.san(t.w, o[0], p.getY(), o[1]), o[1], huong(p.getX() - o[0], p.getZ() - o[1])));
			}
		}

		private boolean datDuoc(double x, double y, double z) {
			if (!Ve.nap(t.w, x, z) || Math.hypot(x - t.nha.x, z - t.nha.z) > t.banKinh()) return false;
			Vec3 c = new Vec3(x, Ve.san(t.w, x, y, z), z);
			return Math.abs(c.y - y) < 3 && Ve.dungDuoc(t.w, c);
		}

		private void baoTruoc(int i) {
			for (Loc c : loc) {
				Vec3 v = c.cho();
				if (i == 0) Ve.tranPhap(t, v, r, l.rgb, bao + 1);
				xoay(v, i);
				if (i % 5 != 0) continue;
				Ve.vong(t.w, Ve.bui(l.rgb, 1.4), v, r);
				Ve.duong(t.w, Ve.bui(0xFFFFFF, 1.4), v.add(0, 0.3, 0), v.add(0, CAO, 0), 0.5);
				double g = Math.toRadians(c.goc); // vạch ngắn chỉ hướng lốc sẽ lăn đi
				Ve.duong(t.w, Ve.bui(l.rgb, 1.2), v.add(0, 0.3, 0), v.add(Math.cos(g) * 4, 0.3, Math.sin(g) * 4), 0.5);
			}
			if (!loc.isEmpty() && i % 5 == 0) Ve.am(t.w, loc.getFirst().cho(), SoundEvents.NOTE_BLOCK_BIT, 2, 0.6 + 1.1 * i / bao);
			if (i == 10) for (ServerPlayer p : nguoi()) Chu.nhanh(p, "Lốc sắp đuổi theo, núp sau tường hay cột cho nó vỡ!", ChatFormatting.YELLOW);
		}

		private void di(int i) {
			List<ServerPlayer> ai = nguoi();
			List<double[]> cho = ai.stream().map(p -> new double[] {p.getX(), p.getZ()}).toList();
			t.tqVung();
			int k = 0;
			for (Iterator<Loc> it = loc.iterator(); it.hasNext(); k++) {
				Loc c = it.next();
				Diem tuong = (x, z) -> vatCan(x, c.y, z);
				int m = ganNhat(c.x, c.z, cho);
				if (!c.buoc(m < 0 ? null : cho.get(m), toc, tuong)) {
					vo(c);
					it.remove();
					continue;
				}
				c.y = Ve.san(t.w, c.x, c.y, c.z);
				Vec3 v = c.cho();
				xoay(v, i);
				if (i % 5 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 1.2), v, r); // vòng dưới chân là đúng tầm cuốn
				if ((i + k * 5) % 20 == 0) Ve.am(t.w, v, SoundEvents.BREEZE_WHIRL, 1.5, 0.6);
				for (ServerPlayer p : ai) {
					if (!trung(c, p.getX(), p.getY(), p.getZ(), r, tuong) || !duocTrung(da.get(p.getUUID()), i)) continue;
					da.put(p.getUUID(), i);
					l.trung(t, p);
					if (Tran.hopLe(p)) Tran.day(p, new Vec3(0, HAT_LEN, 0));
				}
			}
		}

		/** Cột đất (x, z) có khối đặc ngang ngực so với chân lốc y. Rào và tường đá cao một khối rưỡi mọc từ ô dưới ngực cũng tính. */
		private boolean vatCan(double x, double y, double z) {
			if (!Ve.nap(t.w, x, z) || Ve.ran(t.w, x, y + NGUC, z)) return true;
			BlockPos o = BlockPos.containing(x, y + NGUC - 1, z);
			VoxelShape h = t.w.getBlockState(o).getCollisionShape(t.w, o);
			return !h.isEmpty() && quaNguc(o.getY() + h.max(Direction.Axis.Y), y);
		}

		/** Thân cột lốc: sáu hạt xoắn từ chân lên tới bốn khối, càng cao càng loe. */
		private void xoay(Vec3 c, int i) {
			for (int k = 0; k < 6; k++) {
				double g = i * 0.5 + k * 1.2, b = 0.3 + k * 0.18, cao = 0.2 + k * (CAO - 0.4) / 5;
				Ve.hat(t.w, k % 2 == 0 ? Ve.bui(l.rgb, 2) : l.he.hat(), c.add(Math.cos(g) * b, cao, Math.sin(g) * b), 1, 0, 0);
			}
		}

		private void vo(Loc c) {
			Vec3 v = c.cho().add(0, NGUC, 0);
			Ve.hat(t.w, ParticleTypes.CLOUD, v, 24, 0.5, 0.15);
			Ve.am(t.w, v, SoundEvents.BREEZE_LAND, 1.5, 0.8);
		}
	}

	// ---------- Phần thuần số ----------
	/** Một câu hỏi về một cột đất: có vật cản ngang ngực không, có đặt lốc được không. */
	interface Diem {
		boolean dung(double x, double z);
	}

	/** Một cột lốc: chỗ đứng và hướng đang lăn (độ, 0 là +x, 90 là +z). */
	static final class Loc {
		double x, y, z, goc;

		Loc(double x, double y, double z, double goc) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.goc = goc;
		}

		Vec3 cho() {
			return new Vec3(x, y, z);
		}

		/** Một tick: bẻ lái về phía moi (null là không còn ai, cứ đi thẳng) rồi lăn toc khối. Trả false khi đâm vào vật cản. */
		boolean buoc(double @Nullable [] moi, double toc, Diem tuong) {
			if (moi != null) goc = quay(goc, huong(moi[0] - x, moi[1] - z));
			double g = Math.toRadians(goc), mx = x + Math.cos(g) * toc, mz = z + Math.sin(g) * toc;
			if (tuong.dung(mx, mz)) return false;
			x = mx;
			z = mz;
			return true;
		}
	}

	/** Đỉnh một khối (độ cao thật) có nhô quá ngực của cột lốc đứng ở độ cao chan không. */
	static boolean quaNguc(double dinh, double chan) {
		return dinh > chan + NGUC;
	}

	static double huong(double dx, double dz) {
		return Math.toDegrees(Math.atan2(dz, dx));
	}

	/** Bẻ từ goc về phía muon theo đường ngắn, tối đa QUAY độ. */
	static double quay(double goc, double muon) {
		return goc + Math.clamp(Math.IEEEremainder(muon - goc, 360), -QUAY, QUAY);
	}

	/** Người (chân lệch dx, dy, dz so với chân lốc) nằm trong tầm cuốn và chạm thân cột. */
	static boolean cham(double dx, double dy, double dz, double r) {
		return Math.hypot(dx, dz) < r && dy > -1.8 && dy < CAO;
	}

	/** Từ tâm lốc tới người không vướng vật cản nào ngang ngực. */
	static boolean thong(double x, double z, double px, double pz, Diem tuong) {
		int n = Math.max(1, (int) Math.ceil(Math.hypot(px - x, pz - z) / 0.2));
		for (int i = 1; i <= n; i++) if (tuong.dung(x + (px - x) * i / n, z + (pz - z) * i / n)) return false;
		return true;
	}

	static boolean trung(Loc c, double px, double py, double pz, double r, Diem tuong) {
		return cham(px - c.x, py - c.y, pz - c.z, r) && thong(c.x, c.z, px, pz, tuong);
	}

	static boolean duocTrung(@Nullable Integer truoc, int nay) {
		return truoc == null || nay - truoc >= NHIP;
	}

	/** Chỉ số người gần (x, z) nhất, -1 nếu không còn ai. */
	static int ganNhat(double x, double z, List<double[]> nguoi) {
		int ra = -1;
		double gan = Double.MAX_VALUE;
		for (int i = 0; i < nguoi.size(); i++) {
			double d = Math.hypot(nguoi.get(i)[0] - x, nguoi.get(i)[1] - z);
			if (d >= gan) continue;
			gan = d;
			ra = i;
		}
		return ra;
	}

	/** Chỗ sinh quanh người ở (px, pz): thử từ hướng goc rồi loe dần ra hai bên, cách mọi người ít nhất CACH. Không có thì null. */
	static double @Nullable [] choSinh(List<double[]> nguoi, double px, double pz, double goc, Diem duoc) {
		for (int k = 0; k < 12; k++) {
			double g = Math.toRadians(goc + (k + 1) / 2 * (k % 2 == 0 ? -30 : 30));
			for (double xa : new double[] {8, 10, CACH + 0.5}) {
				double x = px + Math.cos(g) * xa, z = pz + Math.sin(g) * xa;
				int m = ganNhat(x, z, nguoi);
				if ((m < 0 || Math.hypot(nguoi.get(m)[0] - x, nguoi.get(m)[1] - z) >= CACH) && duoc.dung(x, z)) return new double[] {x, z};
			}
		}
		return null;
	}
}
