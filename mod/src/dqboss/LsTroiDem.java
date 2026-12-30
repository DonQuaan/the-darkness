package dqboss;

import dq2nen.Chu;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Trời đổ đêm: tới nhịp thì sân tối lại một lúc (không đổi giờ thế giới), đèn sân bật lên và boss đi nhanh hơn. Có người đứng cạnh
 * đèn thì thân boss hiện viền sáng, nên đội phải cử người giữ đèn.
 */
final class LsTroiDem implements LuatSan {
	static final int BAO = 40, MU = 60, SO_DEN = 6, NHIP = 10;
	static final double NHANH = 1.15, CANH_DEN = 3;
	private static final int TOI = 0x0B0B1A, VANG = 0xFFD977;
	/** Đánh dấu viền sáng do luật này bật: cờ sáng lưu theo thân boss, server tắt giữa đêm thì lần sau còn biết đường tắt. */
	private static final String THE_VIEN = "dqls.vien";
	/** Một tick đi quá chừng này là dịch chuyển chứ không phải bay. */
	private static final double NHAY = 1.5;

	enum Pha { NGAY, BAO_DEM, DEM, BAO_SANG }

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Cua(t, p.nguyen("nhip"), p.nguyen("lau"));
	}

	/** Mỗi vòng nhip tick: ngày trước, lau tick cuối là đêm; 40 tick trước mỗi lần đổi là lúc báo. */
	static Pha pha(int dem, int nhip, int lau) {
		int k = Math.floorMod(dem, nhip), toi = nhip - lau;
		if (k >= nhip - BAO) return Pha.BAO_SANG;
		return k >= toi ? Pha.DEM : k >= toi - BAO ? Pha.BAO_DEM : Pha.NGAY;
	}

	static boolean laDem(Pha p) {
		return p == Pha.DEM || p == Pha.BAO_SANG;
	}

	/**
	 * Tốc độ gốc phải nhớ để trả lại. Số hiện tại vẫn là số mình đã đặt (daDat) thì gốc cũ còn đúng; khác đi là chỗ khác vừa đặt lại,
	 * lấy số hiện tại làm gốc.
	 */
	static double gocToc(double nay, double gocCu, double daDat) {
		return Math.abs(nay - daDat) < 1e-9 ? gocCu : nay;
	}

	/** Phần đẩy thêm cho quãng thân vừa đi từ truoc tới nay; đứng yên hay vừa dịch chuyển thì không đẩy. */
	static Vec3 them(Vec3 truoc, Vec3 nay) {
		Vec3 v = nay.subtract(truoc);
		return v.lengthSqr() > NHAY * NHAY ? Vec3.ZERO : v.scale(NHANH - 1);
	}

	private static final class Cua implements Dang {
		private final Tran t;
		private final int nhip, lau;
		private final List<Vec3> den = new ArrayList<>();
		private final List<Entity> vat = new ArrayList<>();
		private Pha truoc = Pha.NGAY;
		private int dem;
		private @Nullable Mob nhanh, sang;
		/** Chỗ thân boss bay hay bơi ở tick trước, sau khi đã đẩy thêm; null: chưa đo. */
		private @Nullable Vec3 choCu;
		private double goc, daDat;

		Cua(Tran t, int nhip, int lau) {
			this.t = t;
			this.nhip = nhip;
			this.lau = lau;
			if (t.boss != null && t.boss.entityTags().contains(THE_VIEN)) {
				sang = t.boss;
				tatVien();
			}
		}

		@Override
		public void nhip(int tuoi) {
			if (den.isEmpty() && dem % 100 == 0) {
				den.addAll(LsCayHoi.cho(t, SO_DEN, 8, 12, 5, x -> true));
				if (!den.isEmpty()) veDen(laDem(truoc));
			}
			Pha nay = pha(++dem, nhip, lau);
			if (nay != truoc) {
				doi(truoc, nay);
				truoc = nay;
			}
			boolean toi = laDem(nay);
			if (toi) luotThem();
			else choCu = null;
			if (dem % NHIP != 0) return;
			if (dem % 40 == 0 && vat.stream().anyMatch(e -> LsCayHoi.mat(t, e))) veDen(toi);
			if (!toi) return;
			tangToc();
			vien();
			veToi();
		}

		private void doi(Pha cu, Pha nay) {
			if (nay == Pha.BAO_DEM) bao("Trời sắp tối, nhớ chỗ mấy ngọn đèn", ChatFormatting.GOLD, SoundEvents.BELL_BLOCK, 0.7);
			if (nay == Pha.BAO_SANG) bao("Trời sắp sáng lại", ChatFormatting.YELLOW, SoundEvents.BELL_BLOCK, 1.3);
			if (laDem(nay) == laDem(cu)) return;
			veDen(laDem(nay));
			if (!laDem(nay)) {
				traLai();
				Ve.am(t.w, t.nha, SoundEvents.BEACON_ACTIVATE, 3, 1.2);
				return;
			}
			String loi = den.isEmpty() ? "Đêm xuống, boss nhanh hơn" : "Đêm xuống, boss nhanh hơn: đứng cạnh đèn thì thấy rõ nó";
			bao(loi, ChatFormatting.LIGHT_PURPLE, SoundEvents.BEACON_DEACTIVATE, 0.7);
			for (ServerPlayer p : t.gan) if (t.trongTran(p)) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, MU, 0, true, false, true));
			tangToc();
		}

		private void bao(String chu, ChatFormatting mau, net.minecraft.sounds.SoundEvent tieng, double cao) {
			Ve.am(t.w, t.nha, tieng, 3, cao);
			for (ServerPlayer p : t.gan) Chu.nhanh(p, chu, mau);
		}

		private void tangToc() {
			Mob b = t.boss;
			if (b == null) return;
			var a = b.getAttribute(Attributes.MOVEMENT_SPEED);
			if (a == null) return;
			if (b == nhanh && Math.abs(a.getBaseValue() - daDat) < 1e-9) return; // vẫn đang nhanh
			nhanh = b;
			goc = a.getBaseValue();
			daDat = goc * NHANH;
			Tran.dat(b, Attributes.MOVEMENT_SPEED, daDat);
		}

		/** Boss bay và boss bơi tự dời thân, tốc chạy không tác dụng với chúng: đẩy thêm 15 % quãng vừa đi. Đang choáng thì để nó rơi. */
		private void luotThem() {
			Mob b = t.boss;
			if (b == null || t.loai.kieu == LoaiBoss.Kieu.BO || t.choang > 0) {
				choCu = null;
				return;
			}
			if (choCu != null) b.move(MoverType.SELF, them(choCu, b.position()));
			choCu = b.position();
		}

		private void traLai() {
			Mob b = nhanh;
			nhanh = null;
			if (b != null) {
				var a = b.getAttribute(Attributes.MOVEMENT_SPEED);
				if (a != null) Tran.dat(b, Attributes.MOVEMENT_SPEED, gocToc(a.getBaseValue(), goc, daDat));
			}
			tatVien();
		}

		/** Viền sáng chỉ bật khi có người giữ đèn; thân đã sáng sẵn (boss raid) thì không đụng. */
		private void vien() {
			Mob b = t.boss;
			boolean giu = b != null && !b.isInvisible() && t.gan.stream().anyMatch(p -> t.trongTran(p) && den.stream().anyMatch(c -> LsCayHoi.gan(p, c, CANH_DEN, 0)));
			if (!giu) tatVien();
			else if (!b.hasGlowingTag()) {
				b.setGlowingTag(true);
				b.addTag(THE_VIEN);
				sang = b;
			}
		}

		private void tatVien() {
			if (sang != null) {
				sang.setGlowingTag(false);
				sang.removeTag(THE_VIEN);
			}
			sang = null;
		}

		/** Bức màn tối ở rìa sân và quầng sáng quanh từng đèn. */
		private void veToi() {
			double r = t.banKinh();
			for (int i = 0; i < 24; i++) {
				double g = Math.PI * 2 * i / 24;
				Ve.hat(t.w, Ve.bui(TOI, 4), t.nha.add(Math.cos(g) * r, 2, Math.sin(g) * r), 8, 2.5, 1.5, 2.5, 0);
			}
			for (Vec3 c : den) {
				Ve.hat(t.w, ParticleTypes.END_ROD, c.add(0, 1.9, 0), 2, 0.2, 0.01);
				Ve.vong(t.w, Ve.bui(VANG, 1), c, CANH_DEN);
			}
		}

		private void veDen(boolean bat) {
			xoaDen();
			for (Vec3 c : den) {
				vat.add(t.vat(Ve.khoi(t.w, "stone_brick_wall", c, 1), LsCayHoi.SONG));
				vat.add(t.vat(Ve.khoi(t.w, bat ? "shroomlight" : "redstone_lamp", c.add(0, 1, 0), 0.7), LsCayHoi.SONG));
			}
		}

		private void xoaDen() {
			vat.forEach(t::boVat);
			vat.clear();
		}

		@Override
		public void don() {
			traLai();
			xoaDen();
			den.clear();
		}
	}
}
