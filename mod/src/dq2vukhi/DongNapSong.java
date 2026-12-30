package dq2vukhi;

import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.Nhip2;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Nạp Sóng: mỗi nhát đánh trúng nạp một nấc, đủ "can" nấc thì chuột phải phóng một làn sóng bay thẳng, tường chặn lại. */
public final class DongNapSong implements Dong {
	private static final double BUOC = 1.5, RONG = 1.5;

	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		themNac(d);
	}

	/** Đòn kết liễu không báo qua trung; con bị chính làn sóng hạ thì không nạp lại. */
	@Override
	public void ha(Dung d, LivingEntity nan) {
		if (!GayDon.dang()) themNac(d);
	}

	/** nho[0]: số nấc đang có; nho[1]: tick nạp gần nhất cộng 1. */
	private static void themNac(Dung d) {
		int can = d.p().nguyen("can");
		if (d.nho()[0] >= can || !nhatMoi(d.nho(), Nhip2.tick())) return;
		int nay = nap(d.nho()[0], can);
		d.nho()[0] = nay;
		if (nay < can) {
			Chu.nhanh(d.nguoi(), "Nạp sóng " + nay + "/" + can, ChatFormatting.AQUA);
			return;
		}
		Chu.nhanh(d.nguoi(), "Sóng đã đầy, chuột phải để phóng", ChatFormatting.GOLD);
		DongLaoChem.tieng(d.nguoi().level(), d.nguoi().position(), d, 1.8F);
		DongLaoChem.hat(d.nguoi().level(), d.he().hat(), DongLaoChem.giua(d.nguoi()), 20, 0.5);
	}

	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		int can = d.p().nguyen("can");
		if (d.nho()[0] < can) {
			Chu.nhanh(p, "Sóng chưa đầy, đánh trúng thêm " + (can - (int) d.nho()[0]) + " nhát", ChatFormatting.GRAY);
			return false;
		}
		d.nho()[0] = 0;
		ServerLevel w = p.level();
		Vec3 huong = p.getLookAngle(), goc = p.getEyePosition().add(0, -0.4, 0);
		double dai = Math.min(d.p().so("dai"), DongLaoChem.TAM_QUET);
		Vec3 chan = DongLaoChem.chamKhoi(p, goc, goc.add(huong.scale(dai)));
		double xa = chan == null ? dai : chan.distanceTo(goc);
		int buoc = Math.max(1, (int) Math.ceil(xa / BUOC));
		double dame = GayDon.goc(p) * d.p().so("he");
		// đứng ngang, vuông góc với hướng bay, để làn sóng có bề rộng nhìn thấy được
		Vec3 ben = DongLaoChem.huongNgang(huong, p.getYRot()).yRot((float) (Math.PI / 2));
		Set<UUID> daTrung = new HashSet<>();
		DongLaoChem.tieng(w, goc, d, 0.7F);
		Nhip2.lap(1, buoc, i -> {
			if (!DongLaoChem.conDuoc(p, w)) return false;
			Vec3 truoc = goc.add(huong.scale(Math.min(xa, i * BUOC))), nay = goc.add(huong.scale(Math.min(xa, (i + 1) * BUOC)));
			for (int k = -2; k <= 2; k++) DongLaoChem.hat(w, d.he().hat(), nay.add(ben.scale(k * 0.55)), 3, 0.1);
			DongLaoChem.hat(w, ParticleTypes.SWEEP_ATTACK, nay, 1, 0.1);
			for (LivingEntity e : DongLaoChem.quanh(p, truoc, nay, RONG, p::hasLineOfSight)) {
				if (daTrung.size() >= DongLaoChem.TOI_DA) break;
				if (daTrung.add(e.getUUID()) && GayDon.don(p, e, dame)) DongLaoChem.hat(w, d.he().hat(), DongLaoChem.giua(e), 10, 0.3);
			}
			return true;
		});
		return true;
	}

	/** Đòn quét trúng nhiều con trong cùng một tick chỉ là một nhát. */
	static boolean nhatMoi(double[] nho, int tick) {
		if (nho[1] == tick + 1) return false;
		nho[1] = tick + 1;
		return true;
	}

	/** Thêm một nấc, không quá "can"; số lạ coi như chưa có nấc nào. */
	static int nap(double dangCo, int can) {
		return Math.min(can, (dangCo > 0 ? (int) dangCo : 0) + 1);
	}
}
