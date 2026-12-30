package dqboss;

import dq2nen.Chu;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Quay mặt: một con mắt lớn mở dần trên đầu boss. Mắt mở rồi thì ai còn hướng mặt về phía nó là trúng và bị chậm.
 * Né bằng cách nhìn đi chỗ khác (quay lưng, cúi xuống) hoặc nấp sau khối đặc. Kính không che được.
 */
final class MdQuayMat implements MoDun {
	/** Mắt đang mở thì cứ chừng này tick xét một lần. */
	static final int NHIP = 5;
	/** Bị mắt bắt gặp thì chậm chừng này tick. */
	static final int CHOANG = 40;
	/** Mắt treo cao hơn đỉnh đầu boss chừng này khối. */
	private static final double CAO = 1.2;
	/** Bề ngang và độ hé của con mắt ở từng nấc, nấc cuối là mở hẳn. */
	private static final double[] CO = {1.2, 1.6, 2.0, 2.4, 3.2};
	private static final double[] HE_MI = {0.08, 0.2, 0.38, 0.6, 1};

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		double goc = l.p.so("goc");
		int lau = l.p.nguyen("lau");
		int bao = Mau.bao(t, l.bao);
		return new Chieu.Dien() {
			private final Set<UUID> daThay = new HashSet<>(); // chỉ người thấy mắt mở dần từ đầu mới bị xét
			private final Set<UUID> da = new HashSet<>();
			private @Nullable Entity mat;
			private int nacCu = -1;

			@Override
			public boolean tick(int i) {
				if (t.boss == null || i >= bao + lau) {
					if (t.boss != null) for (ServerPlayer p : t.gan) if (daThay.contains(p.getUUID()) && !da.contains(p.getUUID())) Chu.nhanh(p, "Mắt nhắm rồi, quay lại được.", ChatFormatting.GRAY);
					dut();
					return false;
				}
				Vec3 c = choMat(t);
				if (i == 0) for (ServerPlayer p : t.gan) {
					daThay.add(p.getUUID());
					Chu.nhanh(p, "QUAY MẶT ĐI! Mắt nó sắp mở", ChatFormatting.RED);
				}
				veMat(c, nac(i, bao), i);
				if (i < bao) {
					if (i % 4 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 1.5), c, 2.6 - 0.8 * i / bao);
					if (i % 5 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1.5, 0.5 + 1.2 * i / bao);
					return true;
				}
				if (i == bao) {
					t.vungTay();
					Ve.am(t.w, c, SoundEvents.ELDER_GUARDIAN_CURSE, 2, 1.2);
					Ve.hat(t.w, l.he.hat(), c, 30, 0.9, 0.05);
					for (ServerPlayer p : t.gan) Chu.nhanh(p, "QUAY MẶT ĐI! Mắt đang mở", ChatFormatting.RED);
				}
				if (i % 5 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 1.8), c, 1.9);
				if (xet(i - bao, lau)) bat(c);
				return true;
			}

			/** Xét một lượt: ai còn thấy mắt ở trước mặt thì trúng, mỗi người một lần. */
			private void bat(Vec3 c) {
				t.tqVung();
				for (ServerPlayer p : List.copyOf(t.gan)) {
					if (!daThay.contains(p.getUUID()) || da.contains(p.getUUID()) || !t.trongTran(p)) continue;
					Vec3 tu = p.getEyePosition();
					if (!trung(p.getLookAngle(), c.subtract(tu), goc) || chan(t, tu, c, p) != null) continue;
					da.add(p.getUUID());
					Chu.nhanh(p, "Bạn chưa quay mặt đủ xa khỏi mắt nó.", ChatFormatting.RED);
					float truoc = p.getHealth() + p.getAbsorptionAmount();
					l.trung(t, p);
					// trung() không trả kết quả: máu và máu vàng không hụt nghĩa là đòn không ăn (khiên đỡ, đang miễn đòn) nên không kèm choáng
					if (p.isAlive() && p.getHealth() + p.getAbsorptionAmount() < truoc) p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, CHOANG, 1));
				}
			}

			/** Mỗi nấc thay một vật mới cho mắt hé thêm; giữa hai nấc chỉ dời theo boss. */
			private void veMat(Vec3 c, int nac, int i) {
				if (nac != nacCu) {
					Entity moi = t.vatBao(Ve.tao(t.w, EntityTypes.ITEM_DISPLAY, snbt(CO[nac], HE_MI[nac]), c, 0), bao + lau - i + 2);
					go();
					mat = moi;
					nacCu = nac;
				} else if (mat != null) mat.setPos(c.x, c.y, c.z);
			}

			private void go() {
				if (mat != null) t.boVat(mat);
				mat = null;
			}

			@Override
			public void dut() {
				go();
			}
		};
	}

	/** Chỗ treo mắt: trên đỉnh đầu; trần thấp thì hạ xuống dưới trần để mắt không lẫn vào đá. */
	private static Vec3 choMat(Tran t) {
		Vec3 cao = t.dinh().add(0, CAO, 0);
		BlockHitResult tran = chan(t, t.bung(), cao, t.boss);
		return tran == null ? cao : tran.getLocation().add(0, -0.3, 0);
	}

	/** Khối đặc đầu tiên nằm giữa hai điểm (kính trong suốt không tính); không có thì null. */
	private static @Nullable BlockHitResult chan(Tran t, Vec3 a, Vec3 b, Entity ai) {
		if (!Ve.nap(t.w, b.x, b.z)) return null;
		BlockHitResult h = t.w.clip(new ClipContext(a, b, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, ai));
		return h.getType() == HitResult.Type.MISS ? null : h;
	}

	/** Mắt là vật phẩm trưng bày luôn quay về phía người nhìn, bóp dẹt theo chiều đứng khi còn đang hé. */
	static String snbt(double co, double he) {
		return "{item:{id:\"minecraft:ender_eye\",count:1},billboard:\"center\",transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
			+ "translation:[0f,0f,0f],scale:" + Ve.so(co, co * he, co) + "},brightness:{sky:15,block:15},view_range:2f,teleport_duration:2,Tags:[\"" + DqBoss.VAT + "\"]}";
	}

	/** nhin: hướng người đang nhìn; toiMat: từ mắt người tới mắt boss. Lệch nhau dưới goc độ là nhìn trúng mắt. */
	static boolean trung(Vec3 nhin, Vec3 toiMat, double goc) {
		double dai = nhin.length() * toiMat.length();
		return dai > 1e-6 && nhin.dot(toiMat) / dai > Math.cos(Math.toRadians(goc));
	}

	/** k: số tick từ lúc mắt mở; mắt mở lau tick, cứ NHIP tick xét một lần kể từ lúc mở. */
	static boolean xet(int k, int lau) {
		return k >= 0 && k < lau && k % NHIP == 0;
	}

	/** Nấc hé của mắt ở tick i: tăng dần trong lúc báo, mở hẳn đúng lúc hết báo. */
	static int nac(int i, int bao) {
		int cuoi = CO.length - 1;
		return i >= bao ? cuoi : i * cuoi / bao;
	}
}
