package dqboss;

import dq2nen.Chu;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Đèn giữ sáng: đứng trong quầng đèn thì chịu đòn nhẹ hơn. Mỗi lần boss sang giai đoạn, ngọn gần boss nhất tắt hẳn: chỗ trú ít dần về cuối trận. */
final class LsDenGiuSang implements LuatSan {
	static final int NHIP = 20, LAU = 30;
	private static final int VANG = 0xFFD977;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Cua(t, p.nguyen("so"), p.so("ban_kinh"));
	}

	/** Ngọn đèn còn sáng gần boss nhất; -1: tắt hết rồi. */
	static int chonTat(double[] xa, boolean[] sang) {
		int ra = -1;
		for (int i = 0; i < xa.length; i++) if (sang[i] && (ra < 0 || xa[i] < xa[ra])) ra = i;
		return ra;
	}

	/** Số đèn đã tắt sẵn khi luật dựng giữa trận (boss vừa nạp lại, sân vừa đổi luật): theo giai đoạn đang đánh, nhưng luôn chừa một ngọn. */
	static int tatSan(int so, int gd) {
		return Math.clamp(gd - 1, 0, Math.max(0, so - 1));
	}

	private static final class Den {
		final Vec3 c;
		boolean sang = true;
		final List<Entity> vat = new ArrayList<>();

		Den(Vec3 c) {
			this.c = c;
		}
	}

	private static final class Cua implements Dang {
		private final Tran t;
		private final int so;
		private final double r;
		private final List<Den> ds = new ArrayList<>();
		private final Set<UUID> daNhac = new HashSet<>();
		private int dem, gd;

		Cua(Tran t, int so, double r) {
			this.t = t;
			this.so = so;
			this.r = r;
			gd = t.gd;
		}

		@Override
		public void nhip(int tuoi) {
			if (ds.isEmpty() && dem % 100 == 0) {
				List<Vec3> cs = LsCayHoi.cho(t, so, 7, 10, r + 1.5, x -> true);
				int tat = tatSan(cs.size(), gd); // theo số đèn đặt được thật: sân chật thiếu chỗ thì vẫn chừa một ngọn
				for (Vec3 c : cs) {
					Den d = new Den(c);
					d.sang = ds.size() >= tat;
					ds.add(d);
					ve(d);
				}
			}
			dem++;
			for (int i = 0; i < ds.size(); i++) {
				Den d = ds.get(i);
				if (dem % 40 == 20 && d.vat.stream().anyMatch(e -> LsCayHoi.mat(t, e))) ve(d);
				if (d.sang && (dem + i * 3) % NHIP == 0) Ve.vong(t.w, Ve.bui(VANG, 1.2), d.c, r); // rải lệch để không dồn gói hạt vào một tick
			}
			if (dem % NHIP != 0) return;
			for (ServerPlayer p : t.gan) {
				if (!t.trongTran(p) || ds.stream().noneMatch(d -> d.sang && LsCayHoi.gan(p, d.c, r, 0))) continue;
				p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, LAU, 0, true, false, true));
				if (daNhac.add(p.getUUID())) Chu.nhanh(p, "Trong quầng đèn bạn chịu đòn nhẹ hơn", ChatFormatting.YELLOW);
			}
		}

		private void ve(Den d) {
			xoa(d);
			d.vat.add(t.vat(Ve.khoi(t.w, "stone_brick_wall", d.c, 1), LsCayHoi.SONG));
			d.vat.add(t.vat(Ve.khoi(t.w, d.sang ? "shroomlight" : "redstone_lamp", d.c.add(0, 1, 0), 0.7), LsCayHoi.SONG));
		}

		private void xoa(Den d) {
			d.vat.forEach(t::boVat);
			d.vat.clear();
		}

		@Override
		public void sangGd(int moi) {
			if (moi <= gd) return;
			gd = moi;
			Vec3 b = t.boss == null ? t.nha : t.boss.position();
			double[] xa = new double[ds.size()];
			boolean[] sang = new boolean[ds.size()];
			for (int i = 0; i < xa.length; i++) {
				xa[i] = ds.get(i).c.distanceTo(b);
				sang[i] = ds.get(i).sang;
			}
			int k = chonTat(xa, sang);
			if (k < 0) return;
			Den d = ds.get(k);
			d.sang = false;
			ve(d);
			Ve.am(t.w, d.c, SoundEvents.FIRE_EXTINGUISH, 1.6, 0.8);
			Ve.am(t.w, d.c, SoundEvents.BEACON_DEACTIVATE, 2, 1);
			Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, d.c.add(0, 1.4, 0), 18, 0.3, 0.02);
			long con = ds.stream().filter(x -> x.sang).count();
			for (ServerPlayer p : t.gan) Chu.nhanh(p, con > 0 ? "Một ngọn đèn vừa tắt, còn " + con + " ngọn sáng" : "Đèn đã tắt hết, không còn chỗ trú", ChatFormatting.GOLD);
		}

		@Override
		public void don() {
			ds.forEach(this::xoa);
			ds.clear();
		}
	}
}
