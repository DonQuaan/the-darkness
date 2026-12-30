package dq2vukhi;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import java.util.Collection;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;

/** Đóng Cứng: đủ moi nhát lên một mục tiêu thì nó đứng cứng lau tick; trùm chỉ chậm nhẹ. Lúc đang cứng, nhát đánh không tính dồn. */
public final class DongDongCung implements Dong {
	private static final Set<String> TRUM_GOC = Set.of("wither", "ender_dragon", "warden", "elder_guardian");
	/** Bậc hiệu ứng đủ để quái thường đứng yên và đòn tay không còn sát thương. */
	private static final int CUNG = 9;

	/** Trùm thì không đóng cứng: trùm của mod nhận theo nhãn (quái thường của raid không tính), trùm gốc của game nhận theo mã loài. */
	static boolean laBoss(Collection<String> nhan, String loai) {
		for (String t : nhan) if (t.startsWith("dqboss") || t.startsWith("dqraid.boss") || t.startsWith("dq2.giu")) return true;
		return TRUM_GOC.contains(loai);
	}

	/**
	 * Ghi một nhát vào con số ai: trả số nhát đã dồn (bằng moi là đóng cứng), 0 khi nhát không tính. nho như DongDauAn.ghi, thêm [3] là tick con
	 * ấy hết cứng. Nhát vào con đang cứng vẫn chiếm tick này, để con bị quét lan cùng lúc không giành chỗ rồi mở lại việc đếm sớm.
	 */
	static int dem(double[] nho, int ai, int nay, int moi, int lau) {
		if (nho[0] == ai && nay < nho[3]) {
			nho[2] = nay + 1;
			return 0;
		}
		int nhat = DongDauAn.ghi(nho, ai, nay, moi);
		if (nhat > 0) nho[3] = nhat < moi ? 0 : nay + lau;
		return nhat;
	}

	/** Món còn dòng khác đang đếm trên thanh đồ (Dấu Ấn, Đúng Nhịp) thì Đóng Cứng nhường chữ, không thì dòng này đè mất số đếm kia. */
	static boolean nhuongChu(JsonObject mon) {
		if (mon != null) for (JsonObject x : Json2.ds(mon, "dong")) {
			String ma = Json2.chu(x, "ma", "");
			if (ma.equals("dau_an") || ma.equals("dung_nhip")) return true;
		}
		return false;
	}

	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		ServerPlayer p = d.nguoi();
		if (!(nan.level() instanceof ServerLevel w) || !GayDon.duoc(p, nan)) return;
		int moi = d.p().nguyen("moi"), lau = d.p().nguyen("lau");
		int nhat = dem(d.nho(), nan.getId(), Nhip2.tick(), moi, lau);
		if (nhat == 0) return;
		if (nhat < moi) {
			// nhường chữ thì số nhát hiện bằng hạt dưới chân mục tiêu
			if (nhuongChu(Mon2.duLieu(d.ma()))) w.sendParticles(d.he().hat(), nan.getX(), nan.getY() + 0.1, nan.getZ(), nhat, 0.3, 0.02, 0.3, 0);
			else Chu.nhanh(p, "Đóng Cứng " + nhat + "/" + moi, ChatFormatting.AQUA);
			return;
		}
		DongCuongMau.hien(w, nan, d.he(), 24, 0.8F, 0.5F);
		if (laBoss(nan.entityTags(), EntityType.getKey(nan.getType()).getPath())) {
			boolean cham = nan.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, lau, 0), p);
			Chu.nhanh(p, cham ? "Trùm không đứng cứng, chỉ chậm đi một chút" : "Trùm này không đóng cứng hay làm chậm được", ChatFormatting.GRAY);
			return;
		}
		nan.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, lau, CUNG), p);
		nan.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, lau, CUNG), p);
		Chu.nhanh(p, "Nó cứng lại rồi, đánh đi!", ChatFormatting.AQUA);
		if (nan instanceof Mob m) Nhip2.lap(1, lau, i -> giu(m, w));
	}

	/** Một tick giữ chân: bỏ đường đi, chặn lướt và nhảy, vẫn cho rơi; creeper đang phồng thì xẹp lại. */
	private static boolean giu(Mob m, ServerLevel w) {
		if (!m.isAlive() || m.level() != w) return false;
		m.getNavigation().stop();
		if (m instanceof Creeper c) c.setSwellDir(-1);
		Vec3 v = m.getDeltaMovement();
		m.setDeltaMovement(0, Math.min(v.y, 0), 0);
		return true;
	}
}
