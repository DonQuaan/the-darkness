package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Hiện sau lưng: boss biến mất trong khói, một lát sau vệt khói nổi lên sau lưng người bị nhắm, hết báo thì boss hiện ở đó và chém quạt
 * 120 độ. Chỗ hiện và hướng chém khoá ngay lúc có khói, nên chạy vòng ra sau nó hoặc bước khỏi tầm là thoát.
 */
final class MdHienSauLung implements MoDun {
	/** Số tick từ lúc biến mất tới lúc khói hiện. */
	static final int HIEN = 10;
	/** Boss đứng lộ thân giữa hai lượt cho người chơi đánh trả. */
	static final int NGHI = 10;
	/** Khói hiện cách lưng người bị nhắm chừng này khối. */
	static final double SAU = 2.5;
	/** Cạnh quạt lệch hai bên chừng này độ: cả quạt 120 độ. */
	static final double NUA_GOC = 60;
	/** Số chỗ thử khi ngay sau lưng là tường hay vực. */
	static final int SO_CHO_THU = 15;
	/** Lấn thêm ở đầu quạt, để người đứng yên đúng mép vẫn dính. */
	private static final double LE = 0.25;
	/** Đứng ngay trên chỗ boss hiện ra thì hướng nào cũng dính. */
	private static final double SAT = 0.6;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		double tam = l.p.so("tam");
		int lan = l.p.nguyen("lan");
		int bao = Mau.bao(t, l.bao);
		int moiLan = moiLan(bao);
		return new Chieu.Dien() {
			private final List<Entity> vet = new ArrayList<>();
			private final Set<UUID> daThay = new HashSet<>(); // chỉ người thấy khói từ đầu mới ăn nhát chém ấy
			private Vec3 cho, huong;

			@Override
			public boolean tick(int i) {
				int k = i % moiLan;
				if (k == 0) return bienMat();
				if (k < HIEN) return true;
				if (k == HIEN) return khoa();
				if (k < HIEN + bao) {
					bao(k - HIEN);
					return true;
				}
				if (k == HIEN + bao) {
					chem();
					return i / moiLan < lan - 1;
				}
				return true;
			}

			private boolean bienMat() {
				if (t.boss == null || t.muc == null) return thoi();
				Vec3 a = t.boss.position();
				Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, a.add(0, 1, 0), 30, 0.5, 0.8, 0.5, 0.02);
				Ve.am(t.w, a, SoundEvents.ILLUSIONER_MIRROR_MOVE, 2, 0.8);
				t.an(true);
				return true;
			}

			/** Chốt chỗ hiện và hướng chém theo chỗ đứng, hướng nhìn của người bị nhắm lúc này. */
			private boolean khoa() {
				ServerPlayer nham = t.muc;
				if (t.boss == null || nham == null) return thoi();
				Vec3 p = nham.position();
				cho = null;
				for (int k = 0; k < SO_CHO_THU && cho == null; k++) {
					double[] s = sauLung(p.x, p.z, nham.getYRot() + gocThu(k), SAU);
					Vec3 x = Mau.nen(t, new Vec3(s[0], p.y, s[1]));
					// phải có sàn, đủ chỗ cho thân boss, và không nằm bên kia tường so với người bị nhắm
					if (Math.abs(x.y - p.y) < 2.5 && Ve.dungDuoc(t.w, x) && t.trong(x) && thongThoang(x, p)) cho = x;
				}
				// phía sau kẹt hết: chém từ chỗ boss vừa đứng, vẫn báo đủ như thường
				boolean ket = cho == null;
				if (ket) cho = MdHut.chanBoss(t);
				huong = Mau.huong(cho, p);
				daThay.clear();
				for (ServerPlayer q : t.gan) daThay.add(q.getUUID());
				Ve.duong(t.w, ParticleTypes.SMOKE, t.boss.position().add(0, 1, 0), cho.add(0, 1, 0), 0.8);
				for (double lech : new double[] {-NUA_GOC, 0, NUA_GOC}) {
					vet.add(t.vatBao(Ve.dai(t.w, cho, Ve.yaw(Mau.xoayNgang(huong, lech)), tam, lech == 0 ? 0.7 : 0.35, l.rgb), bao + 2));
				}
				Ve.am(t.w, cho, SoundEvents.WARDEN_SNIFF, 2.5, 1);
				Chu.nhanh(nham, ket ? "Nó sắp chém từ đám khói! Chạy vòng ra sau" : "Khói sau lưng bạn! Chạy vòng qua nó", ChatFormatting.RED);
				bao(0);
				return true;
			}

			/** Từ chỗ đứng a nhìn tới được người đứng ở b, tính ngang ngực. */
			private boolean thongThoang(Vec3 a, Vec3 b) {
				return t.w.clip(new ClipContext(a.add(0, 1, 0), b.add(0, 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t.boss)).getType() == HitResult.Type.MISS;
			}

			private void bao(int k) {
				if (k % 4 == 0) {
					Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, cho.add(0, 1.1, 0), 10, 0.25, 0.8, 0.25, 0.01);
					for (double lech = -NUA_GOC; lech <= NUA_GOC; lech += 12) {
						Ve.hat(t.w, Ve.bui(l.rgb, 1.5), cho.add(Mau.xoayNgang(huong, lech).scale(tam)).add(0, 0.2, 0), 1, 0, 0);
					}
				}
				if (k % 6 == 0) Ve.am(t.w, cho, SoundEvents.NOTE_BLOCK_BIT, 1, 0.6 + 1.1 * k / bao);
				if (k == bao / 2) Ve.am(t.w, cho, SoundEvents.WARDEN_SNIFF, 2.5, 1.3);
			}

			private void chem() {
				don();
				if (t.boss == null) return;
				t.dich(cho);
				t.an(false);
				t.nhinVe(cho.add(huong));
				t.vungTay();
				Ve.am(t.w, cho, SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.7);
				Ve.am(t.w, cho, l.he.tieng(), 1.4, 0.8);
				for (double lech = -NUA_GOC; lech <= NUA_GOC; lech += 30) {
					Ve.hat(t.w, ParticleTypes.SWEEP_ATTACK, cho.add(Mau.xoayNgang(huong, lech).scale(tam * 0.7)).add(0, 1.1, 0), 1, 0, 0);
				}
				for (ServerPlayer p : t.trong(cho, tam + 0.5)) {
					if (daThay.contains(p.getUUID()) && trung(p.getX() - cho.x, p.getZ() - cho.z, huong.x, huong.z, tam)) l.trung(t, p);
				}
			}

			private boolean thoi() {
				dut();
				return false;
			}

			private void don() {
				vet.forEach(t::boVat);
				vet.clear();
			}

			@Override
			public void dut() {
				don();
				t.an(false);
			}
		};
	}

	/** Độ dài một lượt: ẩn, khói báo đủ bao tick, chém rồi đứng lộ thân. */
	static int moiLan(int bao) {
		return HIEN + bao + NGHI;
	}

	/** Chỗ {x, z} cách người đứng ở (x, z) một đoạn xa về phía sau lưng; yaw là hướng nhìn theo độ của game. */
	static double[] sauLung(double x, double z, double yaw, double xa) {
		double g = Math.toRadians(yaw);
		return new double[] {x + Math.sin(g) * xa, z - Math.cos(g) * xa};
	}

	/** Góc lệch của lần thử thứ k: 0, 12, -12, 24, -24... chưa tới 90 nên chỗ thử luôn còn ở phía sau. */
	static double gocThu(int k) {
		return (k + 1) / 2 * (k % 2 == 1 ? 12 : -12);
	}

	/** (dx, dz): chỗ người đứng so với chỗ boss hiện; (hx, hz): hướng chém, dài 1. */
	static boolean trung(double dx, double dz, double hx, double hz, double tam) {
		double xa = Math.hypot(dx, dz);
		if (xa < SAT) return true;
		return xa <= tam + LE && (dx * hx + dz * hz) / xa >= Math.cos(Math.toRadians(NUA_GOC));
	}
}
