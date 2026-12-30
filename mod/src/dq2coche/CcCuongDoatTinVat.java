package dq2coche;

import dq2nen.*;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Cưỡng đoạt tín vật: đánh dồn cho boss choáng, giật tín vật rồi chạy tới bệ trước khi bóng đuổi chạm tới. */
public final class CcCuongDoatTinVat implements CoChe {
	private static final String DA_MAT = "dq2.damattinvat";

	private static final class The {
		int don, cuoi, choangHet, nghiDen;
		boolean dangGiu;
	}

	private static final Map<UUID, The> BOSS = new HashMap<>();
	private KhungCoChe k;

	@Override
	public void mo(KhungCoChe k) {
		this.k = k;
		k.danhTrung((p, e, s, st) -> { if (st > 0 && e.isAlive() && e.entityTags().contains("dqboss") && !e.entityTags().contains(DA_MAT) && !CcKyUcTranDanh.laBongTap(e)) danh(p, e); }); // bóng tập gọi lại mãi được nên không có tín vật
		k.moiNhip(1200, s -> BOSS.values().removeIf(t -> Nhip2.tick() - t.cuoi > 6000));
		k.trang("minecraft:totem_of_undying", (p, man) -> man.them(Khoi.dong("Đánh dồn boss cho nó choáng, đánh thêm một đòn để giật tín vật, rồi chạy nước rút tới cột sáng. Đi bộ là bị bóng đuổi kịp."))
				.them(Khoi.dong("Số tín vật bạn đã đưa về bệ: " + HoSo.docSo(p, k.khoa("giat")))), (p, n) -> {});
		k.dongServer(BOSS::clear);
	}

	private void danh(ServerPlayer p, LivingEntity e) {
		The t = BOSS.computeIfAbsent(e.getUUID(), id -> new The());
		int nay = Nhip2.tick(), can = k.nguyen("can", 12), lau = k.nguyen("choang", 80);
		if (t.dangGiu || nay < t.nghiDen) return;
		if (nay < t.choangHet) { giat(p, e, t); return; }
		t.don = giu(t.don, nay - t.cuoi, k.nguyen("quang", 60));
		t.cuoi = nay;
		if (t.don < can) { k.nhanh(p, "Thế giữ tín vật " + t.don + "/" + can, ChatFormatting.GRAY); return; }
		t.don = 0;
		t.choangHet = nay + lau;
		e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, lau, 5));
		e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, lau, 0));
		p.level().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 2, 1.2f);
		p.level().sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + e.getBbHeight(), e.getZ(), 40, 0.5, 0.3, 0.5, 0.1);
		for (ServerPlayer q : p.level().players()) if (q.distanceTo(e) <= 32) Chu.nhanh(q, "Boss lảo đảo! Đánh thêm một đòn để giật tín vật.", ChatFormatting.GOLD);
	}

	private void giat(ServerPlayer p, LivingEntity boss, The t) {
		// bệ ưu tiên đặt phía xa boss, để đường chạy không đâm ngược vào nó
		Vec3 be = timBe(p.level(), p.position(), k.so("xa_be", 24), Math.atan2(p.getZ() - boss.getZ(), p.getX() - boss.getX()));
		if (be == null) { k.nhanh(p, "Chỗ này chật quá, chưa dựng được bệ.", ChatFormatting.YELLOW); return; }
		t.dangGiu = true;
		t.choangHet = 0;
		p.addEffect(new MobEffectInstance(MobEffects.GLOWING, k.nguyen("han", 400), 0));
		Chu.chat(p, "Bạn đang giữ tín vật! Chạy nước rút tới cột sáng trước khi bóng đuổi chạm tới.", ChatFormatting.GOLD);
		chay(p.getUUID(), boss, t, p.level(), be, bongDau(p.position(), be), 0);
	}

	private void chay(UUID ai, LivingEntity boss, The t, ServerLevel w, Vec3 be, Vec3 bong, int tuoi) {
		k.sau(2, () -> {
			ServerPlayer p = w.getServer().getPlayerList().getPlayer(ai);
			if (p == null || !p.isAlive() || p.level() != w || p.isSpectator() || Guc.dangGuc(p) || tuoi > k.nguyen("han", 400)) { mat(p, t, "Tín vật trở về tay boss."); return; }
			if (p.position().distanceTo(be) <= 2.5) { ve(p, boss, t, w, be); return; }
			boolean duoiDuoc = tuoi >= k.nguyen("cho", 20);
			Vec3 moi = duoiDuoc ? duoi(bong, p.position(), k.so("toc_bong", 0.3) * 2) : bong;
			if (duoiDuoc && moi.distanceTo(p.position()) < 1.2) { mat(p, t, "Bóng đuổi kịp, tín vật bị giành lại."); return; }
			w.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, moi.x, moi.y + 1, moi.z, 6, 0.15, 0.4, 0.15, 0);
			w.sendParticles(p, ParticleTypes.END_ROD, true, true, be.x, be.y + 3, be.z, 8, 0.1, 2, 0.1, 0);
			if (tuoi % 20 == 0) {
				Chu.nhanh(p, "Bệ còn " + (int) p.position().distanceTo(be) + " khối", ChatFormatting.GOLD);
				w.playSound(null, moi.x, moi.y, moi.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2, 1);
			}
			chay(ai, boss, t, w, be, moi, tuoi + 2);
		});
	}

	private void mat(ServerPlayer p, The t, String loi) {
		t.dangGiu = false;
		t.nghiDen = Nhip2.tick() + k.nguyen("nghi", 600);
		if (p == null) return;
		p.removeEffect(MobEffects.GLOWING);
		Chu.chat(p, loi, ChatFormatting.RED);
	}

	private void ve(ServerPlayer giu, LivingEntity boss, The t, ServerLevel w, Vec3 be) {
		t.dangGiu = false;
		boss.addTag(DA_MAT); // mỗi con chỉ mất tín vật một lần, kể cả sau khi mở lại server
		giu.removeEffect(MobEffects.GLOWING);
		HoSo.congSo(giu, k.khoa("giat"), 1);
		w.playSound(null, be.x, be.y, be.z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1, 1);
		for (ServerPlayer q : w.players()) {
			if (q != giu && (q.position().distanceTo(be) > 40 || !q.isAlive() || q.isSpectator() || Guc.dangGuc(q))) continue;
			int so = k.tranGio(q, "thuong", k.nguyen("thuong", 2), k.nguyen("tran_gio", 6));
			if (so > 0) k.qua(q, "nl:than_hon", so);
			else Chu.chat(q, "Giờ này bạn đã nhận đủ thưởng tín vật.", ChatFormatting.GRAY);
		}
	}

	/** Bệ cách chỗ đứng xa khối, trên nền đặc và đủ hai ô trống; thử tám hướng, không có thì null. */
	private static Vec3 timBe(ServerLevel w, Vec3 tu, double xa, double goc) {
		for (int h = 0; h < 8; h++) for (int cao = 3; cao >= -3; cao--) {
			BlockPos o = BlockPos.containing(tu.x + Math.cos(goc + lechBe(h)) * xa, tu.y + cao, tu.z + Math.sin(goc + lechBe(h)) * xa);
			if (w.isLoaded(o) && trong(w, o) && trong(w, o.above()) && !trong(w, o.below()) && w.getFluidState(o).isEmpty()) return Vec3.atBottomCenterOf(o);
		}
		return null;
	}

	private static boolean trong(ServerLevel w, BlockPos o) { return w.getBlockState(o).getCollisionShape(w, o).isEmpty(); }

	/** Góc lệch của lần thử bệ thứ h (0..7): thẳng trước, rồi toả dần sang hai bên, cuối cùng mới quay ngược. */
	static double lechBe(int h) { return (h % 2 == 0 ? -1 : 1) * ((h + 1) / 2) * Math.PI / 4; }

	/** Bóng xuất phát ba khối sau lưng người cầm, tính theo đường tới bệ. */
	static Vec3 bongDau(Vec3 nguoi, Vec3 be) { return nguoi.add(nguoi.subtract(be).multiply(1, 0, 1).normalize().scale(3)); }

	/** Số đòn dồn: đòn cách đòn trước quá quang tick thì đếm lại từ đầu. */
	static int giu(int don, int cach, int quang) { return cach > quang ? 1 : don + 1; }

	/** Bóng đuổi tiến một bước thẳng tới đích, không vượt quá đích. */
	static Vec3 duoi(Vec3 bong, Vec3 dich, double buoc) {
		Vec3 d = dich.subtract(bong);
		double xa = d.length();
		return xa <= buoc ? dich : bong.add(d.scale(buoc / xa));
	}
}
