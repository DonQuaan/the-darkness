package dq2vukhi;

import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.LopDon;
import dq2nen.Nhip2;
import dq2nen.loi.LuatDon;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/**
 * Đánh trúng là soi mục tiêu: nó sáng viền và mọi người chơi đánh nó đau hơn cho tới khi hết soi.
 * Dấu soi nằm trên mục tiêu chứ không trên người cầm, nên phần cộng cho cả đội đi qua lớp ĐỘI của LopDon (trần do LuatDon giữ).
 */
public final class DongSoiSang implements Dong {
	/** Soi tới tick het, đánh đau thêm them. */
	record Dau(int het, double them) {}

	private static final Map<UUID, Dau> SOI = new HashMap<>();
	private static boolean daMoc;

	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		ServerPlayer p = d.nguoi();
		if (!GayDon.duoc(p, nan)) return;
		moc();
		int nay = Nhip2.tick(), lau = d.p().nguyen("lau");
		SOI.values().removeIf(x -> x.het() <= nay);
		Dau cu = SOI.get(nan.getUUID());
		SOI.put(nan.getUUID(), gop(cu, nay, lau, d.p().so("he")));
		nan.addEffect(new MobEffectInstance(MobEffects.GLOWING, lau, 0, false, false), p);
		if (cu != null) return;
		ServerLevel w = p.level();
		He he = d.he();
		w.sendParticles(he.hat(), nan.getX(), nan.getY(1.1), nan.getZ(), 12, 0.3, 0.2, 0.3, 0.02);
		w.playSound(null, nan.getX(), nan.getY(), nan.getZ(), he.tieng(), SoundSource.PLAYERS, 0.7f, 1.5f);
	}

	/** Gắn lớp sát thương ở lần soi đầu tiên; đối tượng dòng dựng lại cũng không gắn lần hai. */
	private static void moc() {
		if (daMoc) return;
		daMoc = true;
		LopDon.them("dong.soi_sang", LuatDon.DOI, x -> x.nguoiDanh() ? heSo(SOI.get(x.doi().getUUID()), Nhip2.tick()) : 1);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> SOI.clear());
	}

	/** Soi lại thì gia hạn, giữ mức cao hơn trong hai lần (không cộng dồn); dấu đã hết thì bỏ. */
	static Dau gop(@Nullable Dau cu, int nay, int lau, double them) {
		if (cu == null || cu.het() <= nay) return new Dau(nay + lau, them);
		return new Dau(Math.max(cu.het(), nay + lau), Math.max(cu.them(), them));
	}

	static double heSo(@Nullable Dau x, int nay) {
		return x == null || x.het() <= nay ? 1 : 1 + x.them();
	}
}
