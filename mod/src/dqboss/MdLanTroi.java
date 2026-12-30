package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Lặn rồi trồi: boss chìm xuống đất, một ụ đất đuổi theo người bị nhắm, khựng lại thành vòng rồi boss trồi lên giữa vòng.
 * Né: chạy vòng cho ụ đất ngoặt không kịp, thấy vòng khoá thì bước ra. Vệt đất ngoặt có hạn và chậm lại khi ngoặt gấp.
 */
final class MdLanTroi implements MoDun {
	/** Tốc của vệt đất khi chạy thẳng, khối mỗi tick. */
	static final double TOC = 0.28;
	/** Mỗi tick vệt đất đổi hướng tối đa chừng này độ. */
	static final double QUAY = 6;
	/** Phần tốc còn giữ được khi đang ngoặt gấp. */
	static final double CHAM = 0.3;
	/** Số tick vòng đứng yên trước khi boss trồi lên. */
	static final int KHOA = 14;
	/** Boss đứng lộ thân giữa hai lượt cho người chơi đánh trả. */
	static final int NGHI = 14;
	private static final double HAT_LEN = 0.6;
	/** Ụ đất: mỗi dòng là lệch x, lệch z, cỡ khối. */
	private static final double[][] U_DAT = {{0, 0, 0.9}, {0.55, 0.3, 0.45}, {-0.45, -0.4, 0.5}};

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int lan = l.p.nguyen("lan");
		double r = l.p.so("ban_kinh");
		int bao = Mau.bao(t, l.bao);
		int duoi = tickDuoi(l.p.nguyen("dan"), bao);
		int moiLan = moiLan(duoi);
		return new Chieu.Dien() {
			private final List<Entity> u = new ArrayList<>();
			private @Nullable ServerPlayer nguoi;
			/** Chỗ vệt đất đang ở; khi vòng đã khoá thì là tâm vòng. */
			private Vec3 cho = Vec3.ZERO;
			/** Chỗ gần nhất trên đường đi mà thân boss đứng được: boss trồi lên ở đây. */
			private @Nullable Vec3 than;
			private double hx, hz;

			@Override
			public boolean tick(int i) {
				if (t.boss == null) return thoi();
				int k = i % moiLan;
				if (k == 0) return chui();
				if (k <= duoi) {
					bam(k);
					if (k == duoi) khoa();
					return true;
				}
				if (k < duoi + KHOA) {
					baoVong(k - duoi);
					return true;
				}
				if (k == duoi + KHOA) {
					troi();
					return i / moiLan < lan - 1;
				}
				return true;
			}

			private boolean chui() {
				nguoi = t.muc != null && t.trongTran(t.muc) ? t.muc : t.gan.stream().filter(t::trongTran).findFirst().orElse(null);
				if (nguoi == null) return thoi();
				Vec3 a = t.boss.position();
				cho = Mau.nen(t, a);
				than = dungThan(cho) ? cho : null;
				Vec3 h = Mau.huong(cho, nguoi.position());
				hx = h.x;
				hz = h.z;
				t.an(true);
				for (double[] d : U_DAT) u.add(t.vatBao(Ve.khoi(t.w, "coarse_dirt", cho.add(d[0], 0, d[1]), d[2]), duoi + KHOA + 2));
				Ve.hat(t.w, dat(cho), cho.add(0, 0.4, 0), 40, 0.7, 0.3, 0.7, 0.15);
				Ve.am(t.w, a, SoundEvents.WARDEN_DIG, 1.5, 1.4);
				Chu.nhanh(nguoi, "Đất đang bám theo bạn, chạy vòng!", ChatFormatting.RED);
				return true;
			}

			/** Một bước đuổi. Người bị nhắm đã rời trận thì ụ đất đứng tại chỗ. */
			private void bam(int k) {
				if (nguoi != null && t.trongTran(nguoi)) di(nguoi.position());
				if (k % 4 == 0 && dungThan(cho)) than = cho;
				for (int n = 0; n < u.size(); n++) u.get(n).setPos(cho.x + U_DAT[n][0], cho.y, cho.z + U_DAT[n][1]);
				if (k % 2 == 0) Ve.hat(t.w, dat(cho), cho.add(0, 0.2, 0), 14, 0.5, 0.15, 0.5, 0.1);
				if (k % 4 == 0) {
					Ve.vong(t.w, Ve.bui(l.rgb, 1.6), cho, 1.2);
					Ve.hat(t.w, Ve.bui(l.rgb, 1.8), cho.add(0, 1.6, 0), 4, 0.1, 0.5, 0.1, 0);
				}
				if (k % 6 == 0) Ve.vo(t.w, cho, Blocks.GRAVEL, 1.5, 0.6);
			}

			private void di(Vec3 toi) {
				double[] b = buoc(new double[] {cho.x, cho.z, hx, hz}, toi.x, toi.z);
				hx = b[2];
				hz = b[3];
				// gặp vách cao thì trượt dọc theo nó
				if (!sang(b[0], b[1]) && !sang(b[0], cho.z)) sang(cho.x, b[1]);
			}

			private boolean sang(double x, double z) {
				Vec3 m = Mau.nen(t, new Vec3(x, cho.y, z));
				if (Math.abs(m.y - cho.y) > 2.5 || Ve.ran(t.w, m.x, m.y + 0.6, m.z)) return false;
				cho = m;
				return true;
			}

			/** Có sàn đỡ và đủ chỗ cho cả thân boss: ụ đất bay qua vực hay dung nham thì boss không trồi ở đó. */
			private boolean dungThan(Vec3 c) {
				return Ve.dungDuoc(t.w, c) && t.trong(c);
			}

			private void khoa() {
				if (dungThan(cho)) than = cho;
				Ve.tranPhap(t, cho, r, l.rgb, KHOA + 1);
				Ve.am(t.w, cho, SoundEvents.NOTE_BLOCK_BELL, 2, 1.6);
				for (ServerPlayer p : t.trong(cho, r + 1)) Chu.nhanh(p, "Đất khựng lại, bước ra khỏi vòng!", ChatFormatting.RED);
				baoVong(0);
			}

			/** b: số tick vòng đã khoá. */
			private void baoVong(int b) {
				if (b % 3 == 0) {
					Ve.vong(t.w, Ve.bui(l.rgb, 1.7), cho, r);
					Ve.vong(t.w, Ve.bui(l.rgb, 1.3), cho, r * (1 - 0.75 * b / KHOA));
					Ve.hat(t.w, dat(cho), cho.add(0, 0.2, 0), 10, r * 0.35, 0.1, r * 0.35, 0.1);
				}
				if (b % 4 == 0) Ve.am(t.w, cho, SoundEvents.NOTE_BLOCK_BIT, 1.2, 0.8 + 1.0 * b / KHOA);
			}

			private void troi() {
				don();
				// vòng khoá sát vách không vừa thân thì boss trồi ở chỗ đứng được gần nhất trên đường đã đi, không nằm lại chỗ cũ
				if (than != null) t.dich(than);
				t.an(false);
				t.vungTay();
				Ve.hat(t.w, dat(cho), cho.add(0, 0.6, 0), 60, r * 0.4, 0.6, r * 0.4, 0.2);
				Ve.hat(t.w, ParticleTypes.EXPLOSION, cho.add(0, 0.5, 0), 3, r * 0.35, 0.02);
				Ve.am(t.w, cho, SoundEvents.WARDEN_EMERGE, 1.5, 1.6);
				Ve.am(t.w, cho, l.he.tieng(), 1.4, 0.8);
				// sát thương để cuối cùng: gai giáp có thể hạ boss ngay trong đòn
				for (ServerPlayer p : t.trong(cho, r + 0.5)) {
					if (!trung(p.getX() - cho.x, p.getZ() - cho.z, r)) continue;
					l.trung(t, p);
					Tran.day(p, new Vec3(0, HAT_LEN, 0));
				}
			}

			private ParticleOptions dat(Vec3 c) {
				BlockState s = Ve.nap(t.w, c.x, c.z) ? t.w.getBlockState(BlockPos.containing(c.x, c.y - 0.2, c.z)) : Blocks.DIRT.defaultBlockState();
				return new BlockParticleOption(ParticleTypes.BLOCK, s.isAir() ? Blocks.DIRT.defaultBlockState() : s);
			}

			private boolean thoi() {
				dut();
				return false;
			}

			private void don() {
				u.forEach(t::boVat);
				u.clear();
			}

			@Override
			public void dut() {
				don();
				t.an(false);
			}
		};
	}

	/** Số tick đuổi: đủ "dan", và cộng với phần khoá vòng thì không ngắn hơn thời gian báo trước. */
	static int tickDuoi(int dan, int bao) {
		return Math.max(dan, bao - KHOA);
	}

	/** Độ dài một lượt: đuổi, khoá vòng rồi đứng lộ thân. */
	static int moiLan(int duoi) {
		return duoi + KHOA + NGHI;
	}

	/**
	 * Một tick của vệt đất. v = {x, z, hx, hz}: chỗ đang ở và hướng đang đi (dài 1); (tx, tz): chỗ người bị nhắm.
	 * Trả bộ v mới. Hướng chỉ xoay tối đa QUAY độ, còn lệch nhiều thì đi chậm.
	 */
	static double[] buoc(double[] v, double tx, double tz) {
		double dx = tx - v[0], dz = tz - v[1];
		if (Math.hypot(dx, dz) <= TOC) return new double[] {tx, tz, v[2], v[3]};
		double lech = Math.atan2(v[2] * dz - v[3] * dx, v[2] * dx + v[3] * dz);
		double xoay = Math.clamp(lech, -Math.toRadians(QUAY), Math.toRadians(QUAY));
		double cos = Math.cos(xoay), sin = Math.sin(xoay);
		double hx = v[2] * cos - v[3] * sin, hz = v[2] * sin + v[3] * cos;
		double toc = TOC * Math.max(CHAM, Math.cos(lech - xoay));
		return new double[] {v[0] + hx * toc, v[1] + hz * toc, hx, hz};
	}

	/** dx, dz: lệch ngang so với tâm vòng đã khoá. Đứng trong vòng đã vẽ thì trúng. */
	static boolean trung(double dx, double dz, double r) {
		return Math.hypot(dx, dz) <= r;
	}
}
