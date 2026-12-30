package dq2coche;

import dq2nen.*;
import dqchung.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;

/** Đòn tụ: ngồi giữ cho tới tiếng chuông rồi đánh; kiếm quét vòng, giáo và đinh ba đâm xuyên, rìu và chùy nện đất. */
public final class CcDonTu implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int giu = k.nguyen("giu", 20), hoi = k.nguyen("hoi", 60);
		double gia = k.so("gia", 30), quet = k.so("quet", 0.8), xuyen = k.so("xuyen", 1.2), nen = k.so("nen", 1.0);
		// trạng thái của người chơi: tick bắt đầu ngồi (-1 là chưa), đã tụ xong (1) hay chưa
		k.moiNguoi(10, p -> {
			int[] s = k.nho(p, "tu", () -> new int[] {-1, 0});
			if (!p.isShiftKeyDown() || loai(ma(p)).isEmpty() || Guc.dangGuc(p)) { s[0] = -1; s[1] = 0; }
			else if (s[0] < 0) s[0] = Nhip2.tick();
			else if (s[1] == 0 && du(s[0], Nhip2.tick(), giu) && k.conHoi(p, "don") == 0) {
				if (!CcThanhKhiLuc.con(p, gia)) { k.nhanh(p, "Chưa đủ khí cho đòn tụ.", ChatFormatting.RED); return; } // thiếu khí thì chuông không kêu
				s[1] = 1;
				tieng(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f);
				k.nhanh(p, "Đã tụ xong, đánh ngay!", ChatFormatting.GOLD);
			}
		});
		k.lopDon(d -> {
			ServerPlayer p = d.nguoi();
			String kieu = CcThanhKhiLuc.donTay(d) ? loai(ma(p)) : "";
			int[] s = k.nho(p, "tu", () -> new int[] {-1, 0});
			if (kieu.isEmpty() || s[1] == 0 || !p.isShiftKeyDown()) return 1;
			s[0] = Nhip2.tick(); s[1] = 0;
			if (!k.hoi(p, "don", hoi)) return 1;
			if (!CcThanhKhiLuc.xin(p, gia)) k.nhanh(p, "Không đủ khí cho đòn tụ.", ChatFormatting.RED);
			else k.sau(1, () -> { // ra đòn ở tick sau để không chen vào lúc game đang tính nhát này
				if (p.isRemoved() || !p.isAlive()) return;
				double goc = GayDon.goc(p);
				if (kieu.equals("quet")) {
					for (LivingEntity e : quanh(p, p.getBoundingBox().inflate(3.5, 1, 3.5))) GayDon.don(p, e, goc * quet);
					p.level().sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX(), p.getY() + 1, p.getZ(), 12, 2, 0.1, 2, 0);
					tieng(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f);
				} else if (kieu.equals("xuyen")) xuyenThang(p, goc * xuyen);
				else nenDat(p, d.doi(), goc * nen);
			});
			return 1;
		});
		k.trang("minecraft:iron_sword", (p, man) -> man.them(Khoi.dong("Đang cầm: " + tenDon(loai(ma(p)))))
			.them(Khoi.muc("Ngồi giữ chừng một giây rưỡi, nghe tiếng chuông thì đánh trong lúc vẫn ngồi."))
			.them(Khoi.muc("Kiếm quét quanh mình. Giáo, đinh ba đâm xuyên hàng quái phía trước. Rìu, chùy nện làm chậm cả cụm."))
			.them(Khoi.muc("Mỗi lần cách nhau " + hoi / 20 + " giây, và tốn " + (int) gia + " khí nếu Thanh Khí Lực đang bật; thiếu khí thì chưa tụ được.")), (p, nut) -> {});
	}

	/** Kiểu đòn theo mã vật phẩm: "quet", "xuyen", "nen" hoặc rỗng khi món không tụ được. */
	static String loai(String id) {
		if (id.endsWith("_sword")) return "quet";
		if (id.endsWith("_spear") || id.equals("trident")) return "xuyen";
		return id.endsWith("_axe") || id.equals("mace") ? "nen" : "";
	}

	static boolean du(int tu, int nay, int giu) { return tu >= 0 && nay - tu >= giu; }
	/** Khoảng cách từ diem tới đoạn thẳng dài dai, bắt đầu ở goc theo hướng đơn vị huong. */
	static double cachDoan(Vec3 goc, Vec3 huong, double dai, Vec3 diem) { return diem.distanceTo(goc.add(huong.scale(Math.max(0, Math.min(dai, diem.subtract(goc).dot(huong)))))); }
	static String tenDon(String kieu) { return kieu.equals("quet") ? "đòn quét vòng" : kieu.equals("xuyen") ? "đòn đâm xuyên" : kieu.equals("nen") ? "đòn nện đất" : "món này không tụ được"; }
	private static String ma(ServerPlayer p) { return BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).getPath(); }
	private static void tieng(ServerPlayer p, SoundEvent t, float cao) { p.level().playSound(null, p.getX(), p.getY(), p.getZ(), t, SoundSource.PLAYERS, 0.8f, cao); }
	private static Iterable<LivingEntity> quanh(ServerPlayer p, AABB hop) { return p.level().getEntitiesOfClass(LivingEntity.class, hop, e -> GayDon.duoc(p, e) && p.hasLineOfSight(e)); } // không đánh xuyên tường

	private static void xuyenThang(ServerPlayer p, double st) {
		Vec3 goc = p.getEyePosition(), huong = p.getLookAngle();
		for (LivingEntity e : quanh(p, new AABB(goc, goc.add(huong.scale(6))).inflate(1.5)))
			if (cachDoan(goc, huong, 6, e.getBoundingBox().getCenter()) <= 0.8 + e.getBbWidth() / 2) GayDon.don(p, e, st);
		for (int i = 1; i <= 6; i++) p.level().sendParticles(ParticleTypes.CRIT, goc.x + huong.x * i, goc.y + huong.y * i - 0.3, goc.z + huong.z * i, 4, 0.1, 0.1, 0.1, 0);
		tieng(p, SoundEvents.TRIDENT_RIPTIDE_1.value(), 1.2f);
	}

	private static void nenDat(ServerPlayer p, LivingEntity dich, double st) {
		for (LivingEntity e : quanh(p, dich.getBoundingBox().inflate(3, 1.5, 3)))
			if (GayDon.don(p, e, st)) e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), p);
		p.level().sendParticles(ParticleTypes.POOF, dich.getX(), dich.getY() + 0.2, dich.getZ(), 40, 1.5, 0.1, 1.5, 0.05);
		tieng(p, SoundEvents.MACE_SMASH_GROUND, 1f);
	}
}
