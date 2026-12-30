package dq2vukhi;

import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Nhip2;
import dqchung.Guc;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Dấu Ấn: mỗi nhát đóng một dấu lên mục tiêu, đủ chong dấu thì bùng gốc x he. Đổi mục tiêu hoặc bỏ lâu là mất dấu. */
public final class DongDauAn implements Dong {
	/** Số tick dấu còn giữ khi không đánh thêm. */
	static final int NHO_LAU = 160;

	/**
	 * Ghi một nhát vào mục tiêu số ai lúc tick nay. nho: [0] mục tiêu, [1] số dấu đang có, [2] tick của nhát trước cộng 1 (0 là chưa đánh).
	 * Trả số dấu sau nhát này, bằng can là vừa đủ và đếm về 0. Trả 0 khi nhát không tính: cùng tick với nhát trước (quét lan, tên chùm).
	 */
	static int ghi(double[] nho, int ai, int nay, int can) {
		if (nho[2] == nay + 1) return 0;
		boolean tiep = nho[2] > 0 && nho[0] == ai && nay + 1 - nho[2] <= NHO_LAU;
		int dau = Math.min(can, (tiep ? (int) nho[1] : 0) + 1);
		nho[0] = ai;
		nho[1] = dau >= can ? 0 : dau;
		nho[2] = nay + 1;
		return dau;
	}

	/** Người này còn ra đòn được: còn sống, còn trong game, không đang gục. */
	static boolean raDuoc(ServerPlayer p) {
		return p.isAlive() && !Guc.dangGuc(p);
	}

	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		ServerPlayer p = d.nguoi();
		if (!(nan.level() instanceof ServerLevel w) || !GayDon.duoc(p, nan)) return;
		int can = d.p().nguyen("chong");
		int dau = ghi(d.nho(), nan.getId(), Nhip2.tick(), can);
		if (dau == 0) return;
		He he = d.he();
		Chu.nhanh(p, "Dấu Ấn " + dau + "/" + can, ChatFormatting.GOLD);
		w.sendParticles(he.hat(), nan.getX(), nan.getY() + nan.getBbHeight() + 0.3, nan.getZ(), dau, 0.25, 0.05, 0.25, 0);
		if (dau < can) {
			w.playSound(null, nan.getX(), nan.getY(), nan.getZ(), he.tieng(), SoundSource.PLAYERS, 0.25F, 0.8F + 0.1F * dau);
			return;
		}
		double dame = GayDon.goc(p) * d.p().so("he");
		// bùng ở tick sau, khi nhát đánh đang xử lý đã xong hẳn
		Nhip2.sau(1, () -> {
			if (raDuoc(p) && GayDon.don(p, nan, dame)) DongCuongMau.hien(w, nan, he, 30, 1.0F, 0.6F);
		});
	}
}
