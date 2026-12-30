package dq2coche;

import dq2nen.CoChe;
import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.KhungCoChe;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dqchung.Khoi;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;

/** Vạch Thế Thủ: quái tinh nhuệ và boss có thêm vạch thế; đòn nặng bào vạch, vỡ thế thì một đòn nặng kế tiếp là đòn kết liễu. */
public final class CcVachTheThu implements CoChe {
	private static final Map<UUID, The> THE = new HashMap<>();
	private static KhungCoChe khung;

	private static final class The { double vach; int luc, voToi, lanVo; double can = 1; String ten = ""; }

	/** Số nấc phải bào mới vỡ thế: 4 tới 12 theo máu, mỗi lần đã vỡ thì dai thêm một phần tư (tối đa gấp đôi). */
	static double can(double mauToiDa, int lanVo) { return Math.clamp(3 + mauToiDa / 60, 4, 12) * (1 + 0.25 * Math.min(4, lanVo)); }

	/** Vạch còn lại sau dt tick không bị bào: nghỉ quá giu tick thì mỗi giây hồi một nấc. */
	static double hoi(double vach, int dt, int giu) { return Math.max(0, vach - Math.max(0, dt - giu) / 20.0); }

	/** Đòn kết liễu: gấp he lần sức đòn, cộng một phần máu đã mất của mục tiêu nhưng phần cộng không quá một nửa phần chính. */
	static double ketLieu(double goc, double he, double mauDaMat, double phan) { return goc * he + Math.min(goc * he / 2, Math.max(0, mauDaMat) * phan); }

	/** Sức một đòn để tính chiêu: số ghi trên món, hoặc 7 phần 10 đòn thật (cung, nỏ), có trần để một cú chuỳ từ trời không nhân lên vô hạn. */
	static double gocDon(double goc, double st) { return Math.max(goc, Math.min(st * 0.7, Math.max(goc * 2, 10))); }

	/** Đòn tay đủ lực (không phải bấm loạn) khi đang rơi. */
	static boolean duLuc(boolean dieuKien, double st, double goc) { return dieuKien && st >= goc * 0.6; }

	/** Nhảy chém đủ lực, tên kéo căng, hoặc phóng đinh ba. */
	static boolean nhay(ServerPlayer p, DamageSource s, double st) {
		if (s.getDirectEntity() instanceof AbstractArrow a) return a.isCritArrow() || a instanceof ThrownTrident;
		return s.getDirectEntity() == p && duLuc(p.fallDistance > 0 && !p.onGround(), st, GayDon.goc(p));
	}

	/** Chỉ thân boss mang đúng thẻ "dqboss" (trùm raid "dqraid.boss"); lính gọi ra và vật của trận là "dqboss.<gì đó>" thì vẫn là quái thường. */
	static boolean laBoss(Collection<String> the) { return the.contains("dqboss") || the.contains("dqraid.boss"); }

	static boolean laBoss(LivingEntity e) { return laBoss(e.entityTags()); }

	private static boolean tinhNhue(KhungCoChe k, LivingEntity e) {
		if (laBoss(e) || e.getMaxHealth() >= k.so("mau_tu", 60) || e.entityTags().stream().anyMatch(t -> t.startsWith("dqquai.hang.tinhnhue") || t.startsWith("dqquai.hang.hungthan"))) return true;
		var o = Kho2.mot("quai", Noi.quai.ma(e));
		return o != null && Json2.chu(o, "loai", "").equals("tinh_anh");
	}

	/** Hạt và tiếng tại một con quái; dùng chung cho cả nhóm cơ chế chiến đấu này. */
	static void hieu(LivingEntity e, String hat, int so, String tieng, double cao) {
		if (!(e.level() instanceof ServerLevel w)) return;
		w.sendParticles(He.hat(hat), e.getX(), e.getY(0.6), e.getZ(), so, e.getBbWidth() * 0.4, e.getBbHeight() * 0.25, e.getBbWidth() * 0.4, 0.05);
		w.playSound(null, e.getX(), e.getY(), e.getZ(), He.tieng(tieng), SoundSource.PLAYERS, 0.8F, (float) cao);
	}

	static void lam(LivingEntity e, Holder<MobEffect> gi, int tick, int bac) { e.addEffect(new MobEffectInstance(gi, tick, bac)); }

	/** Bào thêm nac nấc thế; cơ chế Đỡ chuẩn cũng gọi. Không làm gì khi công tắc tắt hoặc con này không phải tinh nhuệ. */
	static void bao(ServerPlayer p, LivingEntity e, double nac) {
		KhungCoChe k = khung;
		if (k == null || !k.bat() || !e.isAlive() || !GayDon.duoc(p, e) || !tinhNhue(k, e)) return;
		int nay = Nhip2.tick();
		The t = THE.computeIfAbsent(e.getUUID(), x -> new The());
		k.nho(p, "doi", () -> new The[1])[0] = t;
		t.ten = e.getName().getString();
		t.can = can(e.getMaxHealth(), t.lanVo);
		if (nay < t.voToi) return;
		t.vach = hoi(t.vach, nay - t.luc, k.nguyen("giu", 80)) + nac;
		t.luc = nay;
		if (nac >= 1) hieu(e, "crit", 4 + (int) (12 * t.vach / t.can), "item.shield.block", 0.6 + 0.8 * Math.min(1, t.vach / t.can));
		if (t.vach < t.can) return;
		t.vach = 0;
		t.lanVo++;
		t.voToi = nay + k.nguyen("mo", 100);
		hieu(e, "enchanted_hit", 40, "item.shield.break", 0.7);
		lam(e, MobEffects.GLOWING, k.nguyen("mo", 100), 0);
		if (!laBoss(e)) lam(e, MobEffects.SLOWNESS, k.nguyen("mo", 100), 3);
		k.nhanh(p, t.ten + " vỡ thế! Nhảy chém ngay để kết liễu.", ChatFormatting.GOLD);
	}

	@Override
	public void mo(KhungCoChe k) {
		khung = k;
		k.dongServer(THE::clear);
		k.moiNhip(200, s -> THE.values().removeIf(t -> Nhip2.tick() - t.luc > 1200));
		k.danhTrung((p, e, nguon, st) -> {
			if (st <= 0 || !CcDoChuan.tuTay(p, nguon) || !GayDon.duoc(p, e)) return;
			boolean nang = nhay(p, nguon, st) || duLuc(nguon.getDirectEntity() == p && CcPhanUngNguyenTo.nguyenTo(p, nguon).equals("nen"), st, GayDon.goc(p) * 1.4);
			The t = THE.get(e.getUUID());
			if (t == null || Nhip2.tick() >= t.voToi || !nang) {
				bao(p, e, nang ? 1 : k.so("nhe", 0.2));
				return;
			}
			t.voToi = 0;
			double don = ketLieu(gocDon(GayDon.goc(p), st), k.so("he", 3) * CcDoChuan.heQuen(k, p), laBoss(e) ? 0 : e.getMaxHealth() - e.getHealth(), k.so("phan_mat", 0.15));
			e.removeEffect(MobEffects.GLOWING);
			hieu(e, "sweep_attack", 12, "entity.player.attack.crit", 0.6);
			k.sau(1, () -> GayDon.don(p, e, don));
			k.nhanh(p, "Kết liễu!", ChatFormatting.RED);
			CcDoChuan.ghiCong(k, p, e);
		});
		k.trang("minecraft:anvil", (p, man) -> {
			man.them(Khoi.dong("Boss, quái tinh nhuệ và con nào từ " + k.nguyen("mau_tu", 60) + " máu trở lên đều có vạch thế. Nhảy chém, bắn tên kéo căng, vung rìu hay chuỳ đủ lực thì bào trọn một nấc; đòn thường chỉ bào một phần nhỏ."));
			man.them(Khoi.dong("Vỡ thế thì nó sáng viền " + k.nguyen("mo", 100) / 20 + " giây. Đòn nặng đầu tiên trong lúc đó là đòn kết liễu. Mỗi lần vỡ, nó giữ thế dai hơn."));
			The t = k.nho(p, "doi", () -> new The[1])[0];
			if (t != null) man.them(Khoi.thanh("Đã bào thế của " + t.ten, Nhip2.tick() < t.voToi ? 1 : hoi(t.vach, Nhip2.tick() - t.luc, k.nguyen("giu", 80)) / t.can).mau("gold").mon("minecraft:shield"));
			CcDoChuan.veQuen(k, p, man);
		}, (p, nut) -> {});
	}
}
