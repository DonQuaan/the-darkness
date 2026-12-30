package dq2coche;

import dq2nen.*;
import dqchung.*;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.phys.Vec3;

/** Đầu đàn: toán quái đông đang nhắm một người có một con cầm đầu, gọi cả bầy vào đánh; hạ nó thì bầy rối và bỏ chạy. */
public final class CcDauDan implements CoChe {
	static final String THE = "dq2.daudan";
	private static final Map<UUID, Integer> ROI = new HashMap<>();
	/** Đầu thẻ của boss, raid, sân đấu, quái giữ chỗ, quái lồng: cơ chế không đụng vào. */
	private static final List<String> RIENG = List.of("dqboss", "dqraid", "dq2raid", "dq2.boss", "dq2.thu", "dq2.tran", "dq2.giu", "dqmay", "dqkhu.", "dqcosu.", "dqquai.xacsong", "quantri.spawner");
	/** Bộ chọn mục tiêu của quái, game để kín; null khi không mở được. */
	static final Field CHON_MUC = chonMuc();

	@Override
	public void mo(KhungCoChe k) {
		int bay = Math.max(2, k.nguyen("bay", 4)), roi = k.nguyen("roi", 8), nghi = k.nguyen("nghi", 120), thuong = k.nguyen("thuong", 3), tran = k.nguyen("tran", 12);
		double tam = tam(k.so("tam", 12));
		k.dongServer(ROI::clear);
		k.moiNguoi(40, p -> {
			if (Guc.dangGuc(p)) return;
			List<Mob> gan = p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(tam), m -> hopLe(m) && !dangRoi(m.getUUID()));
			List<Mob> toan = gan.stream().filter(m -> m.getTarget() == p).toList(); if (toan.isEmpty()) return;
			Mob dau = gan.stream().filter(m -> m.entityTags().contains(THE)).findFirst().orElse(null);
			if (dau == null) {
				if (toan.size() < bay) return;
				dau = Collections.max(toan, Comparator.comparingDouble(m -> m.getMaxHealth()));
				dau.addTag(THE); p.level().playSound(null, dau.getX(), dau.getY(), dau.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.7f, 1.4f);
				k.nhanh(p, "Bầy này có đầu đàn, con đang phát sáng. Hạ nó thì cả bầy bỏ chạy.", ChatFormatting.GOLD);
			}
			dau.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0));
			p.level().sendParticles(ParticleTypes.ANGRY_VILLAGER, dau.getX(), dau.getY() + dau.getBbHeight() + 0.3, dau.getZ(), 2, 0.2, 0.1, 0.2, 0);
			for (Mob m : gan) if (m != dau) {
				if (m.getTarget() == null) m.setTarget(p);
				m.addEffect(new MobEffectInstance(MobEffects.SPEED, 50, 0));
			}
		});
		k.haQuai((p, e, nguon) -> {
			if (!e.entityTags().contains(THE)) return;
			int nay = Nhip2.tick(); ROI.values().removeIf(t -> t <= nay);
			List<Mob> dan = e.level().getEntitiesOfClass(Mob.class, e.getBoundingBox().inflate(tam), m -> m != e && hopLe(m));
			for (Mob m : dan) {
				ROI.put(m.getUUID(), nay + nghi * 20);
				m.removeEffect(MobEffects.SPEED);
				m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, roi * 20, 0));
			}
			e.removeTag(THE); // slime chết thì tách con và chép cả thẻ sang: con tách ra không được thành đầu đàn mới
			thaoChay(k, dan, p, e.position(), roi * 20); HoSo.congSo(p, k.khoa("so"), 1);
			int duoc = k.tranGio(p, "thuong", thuong, tran); if (duoc > 0) k.qua(p, "nl:tro_canh", duoc);
			k.nhanh(p, (dan.isEmpty() ? "Đầu đàn đã ngã." : "Đầu đàn đã ngã, cả bầy rối loạn tháo chạy.") + (duoc > 0 ? "" : " Giờ này đã nhận đủ Tro Canh."), ChatFormatting.GREEN);
		});
		k.trang("minecraft:goat_horn", (p, man) -> {
			man.them(Khoi.dong("Từ " + bay + " con quái cùng nhắm bạn sẽ có một đầu đàn phát sáng. Nó gọi cả bầy vào và làm chúng chạy nhanh hơn."));
			man.them(Khoi.dong("Hạ đầu đàn: bầy bỏ chạy " + roi + " giây và bạn được Tro Canh, tối đa " + tran + " mỗi giờ chơi."));
			man.them(Khoi.dong("Đầu đàn đã hạ: " + HoSo.docSo(p, k.khoa("so"))).mau("gold"));
		}, (p, nut) -> k.moTrang(p));
	}

	/** Bầy tháo chạy lau tick, không nhắm ai suốt lúc ấy. Hết giờ, tắt công tắc giữa chừng hay gặp lỗi thì đều trả lại bộ chọn mục tiêu. */
	private static void thaoChay(KhungCoChe k, List<Mob> dan, ServerPlayer p, Vec3 tu, int lau) {
		if (lau <= 0) return;
		roiBay(dan, p, tu, true);
		Nhip2.lap(1, lau, i -> {
			boolean con = false;
			try {
				if (i + 1 < lau && k.bat()) {
					roiBay(dan, p, tu, i % 10 == 2); // sau ba tick mọi con đều đã dừng việc cận chiến (dừng thì mất đường chạy), khi ấy chỉ đường lại
					con = true;
				}
			} finally {
				if (!con) for (Mob m : dan) khoaNham(boChon(m), false);
			}
			return con;
		});
	}

	/** Xoá mục tiêu của cả bầy; chay thì chỉ đường ra xa chỗ đầu đàn ngã. */
	private static void roiBay(List<Mob> dan, ServerPlayer p, Vec3 tu, boolean chay) {
		for (Mob m : dan) if (m.isAlive()) {
			khoaNham(boChon(m), true); m.setTarget(null); quenMoi(m, p);
			if (!chay) continue;
			double[] d = huong(m.getX(), m.getZ(), 2 * m.getX() - tu.x, 2 * m.getZ() - tu.z, 10);
			m.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new Vec3(d[0], m.getY(), d[1]), 1.25f, 1));
			m.getNavigation().moveTo(d[0], m.getY(), d[1], 1.25);
		}
	}

	/**
	 * Piglin, hoglin, zoglin nhắm bằng não chứ không bằng bộ chọn mục tiêu; ô nhớ mà loài ấy không có thì game bỏ qua. Chỉ xoá mục tiêu thì tick sau não
	 * nhắm lại, đổi qua đổi lại giữa đánh và nghỉ, mỗi lần đổi kêu một tiếng: phải để nó sợ hoặc nguôi theo đúng cách của game, 5 tick một, hết giờ tự thôi.
	 */
	private static void quenMoi(Mob m, ServerPlayer p) {
		var nao = m.getBrain();
		nao.eraseMemory(MemoryModuleType.ATTACK_TARGET);
		if (m instanceof Piglin) nao.setMemoryWithExpiry(MemoryModuleType.AVOID_TARGET, p, 5);
		else if (m instanceof Hoglin) nao.setMemoryWithExpiry(MemoryModuleType.PACIFIED, true, 5);
		else { // piglin hung bạo, zoglin không biết sợ: quên người vừa thấy, chừng một giây sau giác quan mới nhìn lại
			nao.eraseMemory(MemoryModuleType.ANGRY_AT);
			nao.eraseMemory(MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYER);
			nao.eraseMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES);
		}
	}

	/** Khoá thì mọi việc nhắm mục tiêu dừng hẳn. Chỉ setTarget(null) là chưa đủ: việc đang chạy còn nhớ con mồi và đặt lại ngay tick sau. */
	static void khoaNham(GoalSelector chon, boolean khoa) { if (chon != null) chon.setControlFlag(Goal.Flag.TARGET, !khoa); }

	private static GoalSelector boChon(Mob m) {
		try { return CHON_MUC == null ? null : (GoalSelector) CHON_MUC.get(m); } catch (IllegalAccessException e) { return null; }
	}

	private static Field chonMuc() {
		try {
			Field f = Mob.class.getDeclaredField("targetSelector"); f.setAccessible(true);
			return f;
		} catch (ReflectiveOperationException | RuntimeException e) {
			Khoi2.LOG.error("[2.0] dau_dan khong mo duoc bo chon muc tieu cua quai", e);
			return null;
		}
	}

	static boolean dangRoi(UUID ai) { return ROI.getOrDefault(ai, 0) > Nhip2.tick(); } // vừa mất đầu đàn: chưa nhập bầy, chưa vào đội hình
	/** Quái thường đánh nhau được: không phải boss, quái raid, quái có tên, quái trung lập. */
	static boolean hopLe(Mob m) {
		return m.isAlive() && m instanceof net.minecraft.world.entity.monster.Enemy && !(m instanceof NeutralMob) && !m.isNoAi() && tenDuoc(m.hasCustomName(), m.entityTags()) && !m.isPassenger()
			&& m.getMaxHealth() <= 100 && !cuaTran(m.entityTags());
	}

	static boolean cuaTran(Collection<String> the) { return the.stream().anyMatch(t -> RIENG.stream().anyMatch(t::startsWith)); }
	/** Quái có tên là của người đặt hoặc hệ khác; riêng loài 2.0 lúc nào cũng mang tên loài. */
	static boolean tenDuoc(boolean coTen, Collection<String> the) { return !coTen || the.stream().anyMatch(t -> t.startsWith("dq2.quai.")); }
	static double tam(double so) { return Math.max(4, Math.min(16, so)); } // tầm tìm quái, 4 tới 16 khối

	/** Điểm cách (x, z) một đoạn xa, theo hướng về (denX, denZ); hai điểm trùng nhau thì đi về phía đông. */
	static double[] huong(double x, double z, double denX, double denZ, double xa) {
		double dx = denX - x, dz = denZ - z, dai = Math.hypot(dx, dz);
		return dai < 1e-6 ? new double[] {x + xa, z} : new double[] {x + dx / dai * xa, z + dz / dai * xa};
	}
}
