package dq2vukhi;

import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Khoi2;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.loi.LuatDon;
import dqchung.Guc;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Chuột phải mở một cửa đỡ dài "cua" tick. Đòn của quái tới trong lúc đó bị chặn hẳn, và kẻ đánh bị trả một đòn.
 * Móc biDanh chỉ chạy sau khi máu đã mất, nên việc chặn nghe ở ALLOW_DAMAGE. Một lần bấm chặn đúng một đòn.
 */
public final class DongTheThu implements Dong {
	/** Cửa đỡ đang mở: hết ở tick het, của món mã ma, đòn trả dame theo hệ he. */
	private record The(int het, String ma, double dame, He he) {}

	/** Kẻ đánh xa hơn chừng này thì chặn được nhưng không trả đòn tới. */
	private static final double TAM_TRA = 16;
	private static final Map<UUID, The> MO = new HashMap<>();
	private static boolean daMoc;

	@Override
	public boolean dung(Dung d) {
		moc();
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		He he = d.he();
		int cua = d.p().nguyen("cua");
		The the = new The(Nhip2.tick() + cua, d.ma(), GayDon.goc(p) * d.p().so("he"), he);
		MO.put(p.getUUID(), the);
		// hết cửa mà chưa chặn được gì thì nói ra, để người chơi biết mình bấm sớm
		Nhip2.sau(cua, () -> {
			if (MO.remove(p.getUUID(), the) && p.isAlive() && !p.isRemoved()) Chu.nhanh(p, "Đỡ hụt. Bấm sát lúc đòn tới hơn.", ChatFormatting.GRAY);
		});
		w.sendParticles(he.hat(), p.getX(), p.getY(0.6), p.getZ(), 10, 0.4, 0.4, 0.4, 0.01);
		w.playSound(null, p.getX(), p.getY(), p.getZ(), he.tieng(), SoundSource.PLAYERS, 0.5f, 1.4f);
		return true;
	}

	private static void moc() {
		if (daMoc) return;
		daMoc = true;
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, s, st) -> {
			try {
				return !(e instanceof ServerPlayer p) || !chan(p, s, st);
			} catch (RuntimeException ex) {
				Khoi2.LOG.error("[2.0] dong the_thu loi khi chan don", ex);
				return true;
			}
		});
		Nhip2.RA.add(p -> MO.remove(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> MO.clear());
	}

	/** true khi đòn này bị chặn. */
	private static boolean chan(ServerPlayer p, DamageSource s, float st) {
		The t = MO.get(p.getUUID());
		if (t == null) return false;
		if (!conMo(Nhip2.tick(), t.het())) {
			MO.remove(p.getUUID());
			return false;
		}
		if (!(s.getEntity() instanceof LivingEntity ke) || !chanDuoc(ke instanceof Player, st)) return false;
		if (!p.isAlive() || Guc.dangGuc(p) || !Mon2.ma(p.getMainHandItem()).equals(t.ma())) return false;
		MO.remove(p.getUUID());
		ServerLevel w = p.level();
		w.sendParticles(ParticleTypes.CRIT, p.getX(), p.getY(0.6), p.getZ(), 14, 0.4, 0.4, 0.4, 0.2);
		w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1f, 1f);
		Chu.nhanh(p, "Chặn được!", ChatFormatting.GOLD);
		if (ke.level() == w && ke.distanceToSqr(p) <= TAM_TRA * TAM_TRA) Nhip2.sau(1, () -> {
			if (!DongNoLan.conDo(p, w) || !DongNoLan.danhPhu(p, ke, t.dame())) return;
			w.sendParticles(t.he().hat(), ke.getX(), ke.getY(0.6), ke.getZ(), 12, 0.3, 0.3, 0.3, 0.08);
			w.playSound(null, ke.getX(), ke.getY(), ke.getZ(), t.he().tieng(), SoundSource.PLAYERS, 1f, 0.8f);
		});
		return true;
	}

	/** Cửa mở cho các tick trước het. */
	static boolean conMo(int nay, int het) {
		return nay < het;
	}

	/** Không chặn đòn của người chơi, số không dương, và số khổng lồ của lệnh hay hết giờ cứu. */
	static boolean chanDuoc(boolean tuNguoiChoi, float st) {
		return !tuNguoiChoi && LuatDon.hopLe(st);
	}
}
