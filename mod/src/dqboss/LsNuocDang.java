package dqboss;

import dq2nen.Chu;
import dq2nen.KhoiTam;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Nước dâng: mực nước ảo (chỉ vẽ bằng hạt, không đặt nước thật) cao thêm mỗi khi boss sang giai đoạn. Chân ở dưới mực thì lội chậm
 * và lửa tắt. Bốn gò đá có bậc leo lên, đỉnh cao hơn mực cao nhất, là chỗ đứng khô: muốn chạy nhanh thì phải chọn gò mà giữ.
 */
final class LsNuocDang implements LuatSan {
	static final int GO = 4, DANG = 40, LAU = 20, NHIP = 10, VE = 8;
	private static final int XANH = 0x3F8CFF;
	/** Không quá chừng này người được vẽ mặt nước quanh mình mỗi lượt. */
	private static final int NGUOI_VE = 6;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Cua(t, p.so("cao"));
	}

	/** Mực nước ảo tính từ sàn: mỗi giai đoạn thêm một phần đều của cao, giai đoạn cuối đủ cao. */
	static double muc(double cao, int gd, int soGd) {
		int so = Math.max(1, soGd);
		return cao * Math.clamp(gd, 1, so) / so;
	}

	/** Mực đang dâng từ cu lên moi, sau tick tick. */
	static double dang(double cu, double moi, int tick) {
		return tick >= DANG ? moi : cu + (moi - cu) * Math.max(0, tick) / DANG;
	}

	static boolean uot(double chan, double san, double muc) {
		return muc > 0 && chan < san + muc - 0.01;
	}

	/** Gò cao mấy khối: luôn nhô hẳn khỏi mực cao nhất. */
	static int caoGo(double cao) {
		return Mth.floor(cao) + 1;
	}

	/**
	 * Gò dựng từ độ cao day thì cao mấy khối: chỗ trũng hơn sàn tâm sân thì đắp bù cho đỉnh vẫn trên mặt nước. 0: trũng quá một khối,
	 * đắp nữa thì tốn khối mà bậc cuối vẫn ngập, chọn chỗ khác.
	 */
	static int caoGo(double cao, double san, double day) {
		double trung = Math.max(0, san - day);
		return trung > 1 ? 0 : caoGo(cao + trung);
	}

	/**
	 * Các cột của một gò, mỗi cột {dx, dz, cao}: đỉnh 2 x 2 ô, kèm bậc một khối chạy theo hướng (hx, hz) để nhảy lên được.
	 */
	static List<int[]> cot(int cao, int hx, int hz) {
		List<int[]> ra = new ArrayList<>();
		for (int a = -1; a < cao; a++) for (int b = 0; b < 2; b++) {
			if (a > 0 && b > 0) continue; // bậc chỉ rộng một ô
			ra.add(new int[] {a * hx - b * hz, a * hz + b * hx, a <= 0 ? cao : cao - a});
		}
		return ra;
	}

	/** Trục gần nhất theo hướng (dx, dz): {±1, 0} hoặc {0, ±1}. */
	static int[] truc(double dx, double dz) {
		return Math.abs(dx) >= Math.abs(dz) ? new int[] {dx < 0 ? -1 : 1, 0} : new int[] {0, dz < 0 ? -1 : 1};
	}

	private static final class Cua implements Dang {
		private final Tran t;
		private final double cao;
		private final BlockState da = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
		private final Set<UUID> daNhac = new HashSet<>();
		/** Tâm các gò đã đắp: thiếu gò nào thì lát nữa đắp tiếp, không chồng lên gò cũ. */
		private final List<Vec3> cacGo = new ArrayList<>();
		private double san = Double.NaN, cu, moi;
		private int dem, len, gd;
		private boolean het;

		Cua(Tran t, double cao) {
			this.t = t;
			this.cao = cao;
			gd = t.gd;
			moi = muc(cao, gd, t.loai.soGd);
		}

		@Override
		public void nhip(int tuoi) {
			if (het || !Ve.nap(t.w, t.nha.x, t.nha.z)) return;
			if (Double.isNaN(san)) san = Ve.san(t.w, t.nha.x, t.nha.y, t.nha.z);
			if (cacGo.size() < GO && dem % 100 == 0)
				LsCayHoi.cho(t, GO, 9, 13, 8, c -> cacGo.size() < GO && cacGo.stream().noneMatch(x -> x.subtract(c).horizontalDistance() < 8) && go(c));
			dem++;
			len++;
			double nuoc = dang(cu, moi, len);
			if (dem % VE == 0) ve(san + nuoc);
			if (dem % NHIP == 0) loi(nuoc);
		}

		@Override
		public void sangGd(int g) {
			if (g <= gd) return;
			cu = dang(cu, moi, len);
			gd = g;
			moi = muc(cao, gd, t.loai.soGd);
			len = 0;
			Ve.am(t.w, t.nha, SoundEvents.AMBIENT_UNDERWATER_ENTER, 3, 0.8);
			Ve.am(t.w, t.nha, SoundEvents.GENERIC_SPLASH, 3, 0.6);
			String loi = cacGo.isEmpty() ? "Nước dâng cao hơn, tìm chỗ cao cho khô chân" : "Nước dâng cao hơn, leo lên gò đá cho khô chân";
			for (ServerPlayer p : t.gan) Chu.nhanh(p, loi, ChatFormatting.AQUA);
		}

		private void loi(double nuoc) {
			for (ServerPlayer p : t.gan) {
				if (!t.trongTran(p) || !uot(p.getY(), san, nuoc)) continue;
				p.clearFire();
				p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, LAU, 0, true, false, true));
				Ve.hat(t.w, ParticleTypes.SPLASH, new Vec3(p.getX(), san + nuoc, p.getZ()), 6, 0.3, 0.05, 0.3, 0);
				if (daNhac.add(p.getUUID())) Chu.nhanh(p, cacGo.isEmpty() ? "Lội nước thì chậm: tìm chỗ cao mà đứng" : "Lội nước thì chậm: leo lên gò đá mà đứng", ChatFormatting.AQUA);
			}
		}

		/** Mặt nước: một đám hạt rộng giữa sân và một đám dày quanh từng người, mỗi đám một gói. */
		private void ve(double y) {
			double r = Math.min(t.banKinh(), 24) * 0.45;
			Ve.hat(t.w, Ve.bui(XANH, 1.3), new Vec3(t.nha.x, y, t.nha.z), 60, r, 0, r, 0);
			for (int i = 0; i < Math.min(NGUOI_VE, t.gan.size()); i++) {
				ServerPlayer p = t.gan.get(i);
				Ve.hat(t.w, Ve.bui(XANH, 1.1), new Vec3(p.getX(), y, p.getZ()), 18, 2.5, 0, 2.5, 0);
			}
		}

		/** Đắp một gò ở chỗ c; vướng người, quái hay không đặt đủ khối thì gỡ lại và thử chỗ khác. */
		private boolean go(Vec3 c) {
			BlockPos o = new BlockPos(Mth.floor(c.x), Mth.ceil(c.y - 1e-4), Mth.floor(c.z));
			int[] h = truc(t.nha.x - c.x, t.nha.z - c.z);
			int caoGo = caoGo(cao, san, o.getY());
			if (caoGo == 0) return false;
			// bậc thấp nhất phải có đất ngay dưới, không thì nhảy không tới (boss dưới nước thì bơi lên được)
			BlockPos bac = o.offset((caoGo - 1) * h[0], 0, (caoGo - 1) * h[1]);
			if (t.loai.kieu != LoaiBoss.Kieu.BOI && !Ve.ran(t.w, bac.getX() + 0.5, bac.getY() - 0.5, bac.getZ() + 0.5)) return false;
			if (!t.w.getEntitiesOfClass(LivingEntity.class, new AABB(o).inflate(caoGo, caoGo, caoGo)).isEmpty()) return false;
			List<BlockPos> dat = new ArrayList<>();
			for (int[] k : cot(caoGo, h[0], h[1])) for (int i = 0; i < k[2]; i++) {
				BlockPos q = o.offset(k[0], i, k[1]);
				if (Ve.ran(t.w, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5)) continue; // địa hình đã lấp sẵn ô này
				if (!KhoiTam.dat(t.w, q, da, LsCayHoi.SONG, t.id)) {
					dat.forEach(x -> KhoiTam.go(t.w, x));
					return false;
				}
				dat.add(q);
			}
			cacGo.add(c);
			Ve.vo(t.w, c, da.getBlock(), 1.2, 0.8);
			return true;
		}

		@Override
		public void don() {
			het = true;
			KhoiTam.go(t.id);
		}
	}
}
