package dq2quai;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Nhip2;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Nổ khi chết: xác nhấp nháy nhanh dần trong vòng đỏ rồi nổ. Hạ xong thì lùi ra ngoài vòng, hoặc nấp sau tường. Không phá khối. */
public final class NetNoKhiChet implements Net {
	private static final int DO = 0xFF5252;
	private static final int TRANG = 0xFFFFFF;
	/** Khoảng cách giữa hai lần vẽ. */
	private static final int BUOC = 2;

	@Override
	public void nhip(Con c, int nay) {}

	@Override
	public void chet(Con c, DamageSource s) {
		Mob m = c.m;
		if (!(m.level() instanceof ServerLevel w) || SoQuai.coChu(m)) return;
		Vec3 o = m.position();
		double r = c.p.so("ban_kinh"), st = DqQuai2.phanCon(m, c.p.so("st"));
		int cho = c.p.nguyen("cho");
		NetNhayCao.am(w, o, SoundEvents.CREEPER_PRIMED, 1.5f, 1);
		for (ServerPlayer p : w.players())
			if (NetNhayCao.duocDanh(p) && p.position().distanceTo(o) <= r + 2) Chu.nhanh(p, "Xác nó sắp nổ, lùi ra khỏi vòng!", ChatFormatting.RED);
		Nhip2.lap(BUOC, cho / BUOC - 1, i -> {
			int t = (i + 1) * BUOC;
			boolean sang = chopSang(t, cho);
			NetNhayCao.vong(w, new DustParticleOptions(sang ? TRANG : DO, 1.3f), o, r);
			if (sang) {
				NetNhayCao.hat(w, ParticleTypes.FLAME, o.add(0, 0.6, 0), 10, 0.3, 0.02);
				NetNhayCao.am(w, o, SoundEvents.NOTE_BLOCK_HAT.value(), 1, 0.8f + 1.2f * t / cho);
			}
			return true;
		});
		Nhip2.sau(cho, () -> no(w, m, o, r, st));
	}

	private static void no(ServerLevel w, Mob m, Vec3 o, double r, double st) {
		if (!Bat.co("nd.quai")) return;
		NetNhayCao.hat(w, ParticleTypes.EXPLOSION_EMITTER, o.add(0, 0.5, 0), 1, 0, 0);
		NetNhayCao.am(w, o, SoundEvents.GENERIC_EXPLODE.value(), 2, 1);
		Vec3 tu = o.add(0, 0.6, 0);
		for (ServerPlayer p : List.copyOf(w.players())) {
			if (!NetNhayCao.duocDanh(p)) continue;
			double dau = dauNo(st, p.position().distanceTo(o), r);
			if (dau <= 0 || w.clip(new ClipContext(tu, p.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) continue;
			DqQuai2.gay(m, p, dau);
		}
	}

	// ---------- Phép tính ----------
	/** Sát thương cách tâm kc: đủ st ở giữa, còn một nửa ở mép, ngoài vòng thì không. */
	static double dauNo(double st, double kc, double r) {
		return kc > r || r <= 0 ? 0 : st * (1 - 0.5 * Math.max(0, kc) / r);
	}

	/** Ở tick t trong cho tick chờ, lần vẽ này có chớp sáng không: nửa đầu thưa, càng gần nổ càng dày. */
	static boolean chopSang(int t, int cho) {
		int cach = t * 2 < cho ? 8 : t * 4 < cho * 3 ? 4 : 2;
		return t % cach == 0;
	}
}
