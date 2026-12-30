package dqboss;

import dq2nen.Chu;
import dq2nen.KhoiTam;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Hai tầng: bốn mảng sàn cao quanh tâm, dưới đất có bệ sáng hất người lên. Lên cao để tạm tách khỏi boss đi dưới đất, bị
 * dồn thì nhảy xuống. Vòng nổ tính từ mặt đất vẫn với tới sàn cao 3 khối trở xuống. Cú nhảy từ bệ không làm mất máu khi rơi.
 */
final class LsHaiTang implements LuatSan {
	static final int SAN = 4, NGHI = 20;
	static final double XA = 8, VONG_BE = 0.7;
	/** Tâm người phải cách tâm sàn chừng này (theo một trục) thì cả thân mới ra ngoài mép, bật lên không cộc đầu. */
	static final double THOAT_MEP = 1.8;
	/** Nhảy cao hơn mặt sàn chừng này cho lọt qua mép. */
	static final double DU = 0.35;
	private static final int THU_LAI = 100, RO_TOI_DA = 60, BOC_LAI = 20;
	private static final int XANH = 0x7FE7FF;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Cua(t, p.nguyen("cao"), p.nguyen("be"));
	}

	/** Ô giữa của bốn mảng sàn tính từ ô tâm sân, góc đầu dau (radian), cách tâm xa. */
	static int[][] choSan(double dau, double xa) {
		int[][] ra = new int[SAN][];
		for (int i = 0; i < SAN; i++) {
			double g = dau + Math.PI * 2 * i / SAN;
			ra[i] = new int[] {(int) Math.round(Math.cos(g) * xa), (int) Math.round(Math.sin(g) * xa)};
		}
		return ra;
	}

	/** Thân rộng rong đi lọt giữa mọi cặp mảng sàn. Mảng rộng 3 ô nên quãng trống theo trục xa hơn là quãng giữa hai ô giữa trừ 3. */
	static boolean chuaLoi(int[][] san, double rong) {
		for (int i = 0; i < san.length; i++) for (int j = 0; j < i; j++)
			if (Math.max(Math.abs(san[i][0] - san[j][0]), Math.abs(san[i][1] - san[j][1])) - 3 < LsCotSup.loiDi(rong)) return false;
		return true;
	}

	/**
	 * Như choSan với góc bốc từ r. Thân cao quá chỗ hổng cao - 1 khối dưới sàn thì không chui qua được: góc nào khép mất lối giữa hai mảng
	 * thì bốc lại, tối đa BOC_LAI lần. Chiều cao xét theo bộ tìm đường của game như bề ngang.
	 */
	static int[][] chonSan(RandomSource r, double xa, int cao, double rong, double caoThan) {
		int[][] san = choSan(r.nextDouble() * Math.PI * 2, xa);
		for (int lan = 0; lan < BOC_LAI && LsCotSup.loiDi(caoThan) > cao - 1 && !chuaLoi(san, rong); lan++) san = choSan(r.nextDouble() * Math.PI * 2, xa);
		return san;
	}

	/** Bệ thứ i phục vụ mảng sàn nào: hai mảng đối nhau trước, rồi tới hai mảng còn lại. */
	static int sanCuaBe(int i) {
		int[] thuTu = {0, 2, 1, 3};
		return thuTu[Math.floorMod(i, SAN)];
	}

	/**
	 * Ô đặt bệ tính từ ô giữa của mảng sàn (cùng hệ với choSan). lan 0: phía quay vào tâm sân; lan 1: cạnh bên.
	 * Là ô liền ngoài mép sàn theo trục x hoặc z.
	 */
	static int[] oBe(int[] san, int lan) {
		int hx, hz;
		if (Math.abs(san[0]) >= Math.abs(san[1])) {
			hx = -Integer.signum(san[0]);
			hz = 0;
		} else {
			hx = 0;
			hz = -Integer.signum(san[1]);
		}
		if (lan % 2 == 1) {
			int x = -hz;
			hz = hx;
			hx = x;
		}
		return new int[] {hx * 2, hz * 2};
	}

	/** Độ cao đạt được khi bật lên với vận tốc dọc v (mỗi tick rơi thêm 0,08 rồi còn 98 %). */
	static double doCao(double v) {
		double y = 0;
		while (v > 0) {
			y += v;
			v = (v - 0.08) * 0.98;
		}
		return y;
	}

	/** Vận tốc dọc nhỏ nhất để nhảy tới độ cao cao. */
	static double vanTocDoc(double cao) {
		if (cao <= 0) return 0;
		double duoi = 0, tren = 4;
		for (int i = 0; i < 40; i++) {
			double giua = (duoi + tren) / 2;
			if (doCao(giua) < cao) duoi = giua;
			else tren = giua;
		}
		return tren;
	}

	/** dx, dz: người so với tâm bệ; sx, sz: người so với tâm mảng sàn của bệ. */
	static boolean trongBe(double dx, double dz, double sx, double sz) {
		return Math.hypot(dx, dz) <= VONG_BE && Math.max(Math.abs(sx), Math.abs(sz)) >= THOAT_MEP;
	}

	static boolean hetNghi(Integer truoc, int nay) {
		return truoc == null || nay - truoc >= NGHI;
	}

	private record Be(Vec3 c, Vec3 san, double v) {}

	private static final class Cua implements Dang {
		private final Tran t;
		private final int cao, soBe;
		private final BlockState da = Blocks.POLISHED_ANDESITE.defaultBlockState();
		private final int[][] san;
		private final List<Integer> cho = new ArrayList<>();
		private final List<Be> be = new ArrayList<>();
		/** Lần bật gần nhất của từng người, để nghỉ giữa hai lần. */
		private final Map<UUID, Integer> nghi = new HashMap<>();
		/** Người đang bay vì bệ: còn giữ cho rơi không đau. */
		private final Map<UUID, Integer> bay = new HashMap<>();
		private final Set<UUID> daNhac = new HashSet<>();
		private int dem;
		private boolean het;

		Cua(Tran t, int cao, int soBe) {
			this.t = t;
			this.cao = cao;
			this.soBe = soBe;
			san = chonSan(t.rnd, Math.min(XA, t.banKinh() - 4), cao, LsCotSup.rongDi(t), t.loai.than.getDimensions().height() * t.loai.co);
			for (int i = 0; i < SAN; i++) cho.add(i);
		}

		@Override
		public void nhip(int tuoi) {
			if (het) return;
			if (!cho.isEmpty() && dem % THU_LAI == 0) cho.removeIf(this::dung);
			dem++;
			for (int i = 0; i < be.size(); i++) if ((dem + i * 3) % 10 == 0) veBe(be.get(i));
			for (ServerPlayer p : t.gan) {
				giuRoi(p);
				if (!t.trongTran(p) || dqchung.Guc.dangGuc(p) || p.isPassenger() || p.isFallFlying() || p.getAbilities().flying) continue;
				if (!hetNghi(nghi.get(p.getUUID()), dem)) continue;
				for (Be b : be) {
					double dy = p.getY() - b.c.y;
					if (dy < -0.3 || dy > 0.5 || !trongBe(p.getX() - b.c.x, p.getZ() - b.c.z, p.getX() - b.san.x, p.getZ() - b.san.z)) continue;
					hat(p, b);
					break;
				}
			}
		}

		private void hat(ServerPlayer p, Be b) {
			Vec3 v = p.getKnownMovement();
			double d = Math.hypot(v.x, v.z), giu = d > 0.3 ? 0.3 / d : 1; // giữ đà đang đi để đáp lên sàn
			Tran.day(p, new Vec3(v.x * giu, b.v, v.z * giu));
			p.resetFallDistance();
			nghi.put(p.getUUID(), dem);
			bay.put(p.getUUID(), dem);
			Ve.am(t.w, b.c, SoundEvents.BREEZE_JUMP, 1.4, 1.1);
			Ve.hat(t.w, ParticleTypes.POOF, b.c.add(0, 0.2, 0), 8, 0.3, 0.05);
			if (daNhac.add(p.getUUID())) Chu.nhanh(p, "Bệ sáng hất bạn lên, giữ phím đi về phía sàn cao", ChatFormatting.AQUA);
		}

		private void giuRoi(ServerPlayer p) {
			Integer luc = bay.get(p.getUUID());
			if (luc == null) return;
			if (dem - luc > RO_TOI_DA || dem - luc > 5 && p.onGround()) bay.remove(p.getUUID());
			else p.resetFallDistance();
		}

		private void veBe(Be b) {
			Ve.vong(t.w, Ve.bui(XANH, 1.2), b.c, 0.5);
			Ve.hat(t.w, ParticleTypes.END_ROD, b.c.add(0, 0.5, 0), 2, 0.15, 0.4, 0.15, 0.02);
		}

		/** Dựng mảng sàn thứ k cùng các bệ của nó; false: đang vướng, lát nữa thử lại. */
		private boolean dung(int k) {
			BlockPos tam = BlockPos.containing(t.nha);
			int x = tam.getX() + san[k][0], z = tam.getZ() + san[k][1];
			Vec3 chan = matSan(x, z);
			if (chan == null) return false;
			int y = Mth.ceil(chan.y - 1e-4) + cao - 1;
			BlockPos giua = new BlockPos(x, y, z);
			for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (!Ve.nap(t.w, x + dx, z + dz)) return false;
			if (Ve.ran(t.w, x + 0.5, y + 1.5, z + 0.5) || Ve.ran(t.w, x + 0.5, y + 2.5, z + 0.5)) return false;
			if (!t.w.getEntitiesOfClass(LivingEntity.class, new AABB(giua).inflate(1.3, 0.3, 1.3)).isEmpty()) return false;
			List<BlockPos> daDat = new ArrayList<>();
			for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
				BlockPos o = giua.offset(dx, 0, dz);
				if (KhoiTam.dat(t.w, o, da, LsCayHoi.SONG, t.id)) daDat.add(o);
				else if (!Ve.ran(t.w, o.getX() + 0.5, o.getY() + 0.5, o.getZ() + 0.5)) {
					for (BlockPos g : daDat) KhoiTam.go(t.w, g);
					return false;
				}
			}
			Vec3 tamSan = new Vec3(x + 0.5, y + 1, z + 0.5);
			Ve.vo(t.w, tamSan, da.getBlock(), 1.2, 0.8);
			for (int i = 0; i < soBe; i++) if (sanCuaBe(i) == k) themBe(x, z, oBe(san[k], i / SAN), tamSan);
			return true;
		}

		private void themBe(int x, int z, int[] lech, Vec3 tamSan) {
			Vec3 c = matSan(x + lech[0], z + lech[1]);
			if (c == null) return;
			double can = tamSan.y - c.y;
			if (can < 0.5 || can > cao + 2) return; // đất chênh quá thì bệ này vô dụng
			be.add(new Be(c, tamSan, vanTocDoc(can + DU)));
		}

		/** Chỗ đứng ở cột (x, z) quanh độ cao tâm sân; null: không đứng được. */
		private Vec3 matSan(int x, int z) {
			if (!Ve.nap(t.w, x, z)) return null;
			Vec3 tho = new Vec3(x + 0.5, t.nha.y, z + 0.5);
			Vec3 c = Ve.tren(t.w, tho);
			if (!Ve.dungDuoc(t.w, c)) {
				if (t.loai.kieu != LoaiBoss.Kieu.BOI || Ve.ran(t.w, tho.x, tho.y + 0.5, tho.z)) return null;
				c = tho;
			}
			return Math.abs(c.y - t.nha.y) > 5 ? null : c;
		}

		@Override
		public void don() {
			het = true;
			cho.clear();
			be.clear();
			nghi.clear();
			bay.clear();
			KhoiTam.go(t.id);
		}
	}
}
