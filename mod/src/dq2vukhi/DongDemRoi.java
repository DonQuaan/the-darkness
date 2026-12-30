package dq2vukhi;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.He;
import dq2nen.Khoi2;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dqchung.Guc;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

/** Đệm Rơi: đang cầm mà ngã đau thì không mất máu, mỗi lần hồi đỡ được một cú. Hồi dùng chung bảng của ChayDong nên thoát ra vào lại vẫn tính. */
public final class DongDemRoi implements Dong {
	/** Cú ngã nhẹ hơn mức này thì để nguyên, khỏi phí lượt đỡ. */
	static final float NGUONG = 3;
	/** Móc sát thương của game chỉ đăng ký một lần, khi có người cầm món lần đầu. */
	private static boolean daNghe;

	/** Cú ngã này có được đỡ không; được thì tính hồi luôn. Cú nhẹ mà đủ chết vẫn đỡ. */
	static boolean dem(UUID ai, String dong, float st, float mau, int hoi, int nay) {
		if (!(st >= NGUONG || st >= mau && st > 0)) return false;
		String khoa = ChayDong.khoaHoi(ai, dong);
		if (ChayDong.HOI.con(khoa, nay) > 0) return false;
		ChayDong.HOI.dung(khoa, nay, hoi);
		return true;
	}

	@Override
	public void cam(Dung d) {
		if (daNghe) return;
		daNghe = true;
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(this::choQua);
	}

	private boolean choQua(LivingEntity e, DamageSource s, float st) {
		// ngọc ender cũng nằm trong nhóm ngã của game, nhưng ném ngọc không được ăn mất lượt đỡ
		if (!(e instanceof ServerPlayer p) || !s.is(DamageTypeTags.IS_FALL) || s.is(DamageTypes.ENDER_PEARL)) return true;
		try {
			return !coDo(p, st);
		} catch (RuntimeException loi) {
			Khoi2.LOG.error("[2.0] dem roi loi", loi);
			return true;
		}
	}

	private boolean coDo(ServerPlayer p, float st) {
		if (p.isSpectator() || Guc.dangGuc(p)) return false;
		// tra lại món đang cầm ngay lúc ngã: cất món đi hay tắt công tắc là hết được đỡ
		ChayDong.Mon m = ChayDong.mon(Mon2.ma(p.getMainHandItem()));
		if (m == null || !Bat.co(m.congCu() ? "nd.congcu" : "nd.vukhi")) return false;
		for (ChayDong.DongCam c : m.dong()) {
			if (c.dong != this) continue;
			if (!dem(p.getUUID(), c.ma, st, p.getHealth(), c.hoi, Nhip2.tick())) return false;
			He he = m.he();
			p.level().sendParticles(he.hat(), p.getX(), p.getY() + 0.1, p.getZ(), 30, 0.7, 0.1, 0.7, 0.03);
			p.level().playSound(null, p.blockPosition(), he.tieng(), SoundSource.PLAYERS, 1, 0.7f);
			Chu.nhanh(p, c.ten + " đỡ cú ngã này. Đợi " + ChayDong.giay(c.hoi) + " giây mới đỡ tiếp.", ChatFormatting.AQUA);
			return true;
		}
		return false;
	}
}
