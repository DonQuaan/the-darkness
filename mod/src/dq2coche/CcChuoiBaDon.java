package dq2coche;

import dq2nen.*;
import dqchung.Khoi;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;

/** Chuỗi ba đòn: ba nhát liên tiếp đúng nhịp hồi thì nhát thứ ba mạnh hơn và mang hiệu ứng của món; lỡ nhịp thì về đầu. */
public final class CcChuoiBaDon implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int du = k.nguyen("du", 10);
		double them = k.so("them", 1.25);
		k.lopDon(d -> {
			ServerPlayer p = d.nguoi();
			if (!CcThanhKhiLuc.donTay(d)) return 1; // gai giáp phản đòn không được làm đứt nhịp
			int[] s = k.nho(p, "nhip", () -> new int[] {0, -1000}); // nhát thứ mấy, tick của nhát ấy
			int nay = Nhip2.tick();
			if (nay == s[1]) return 1; // đòn quét trúng thêm con khác trong cùng một nhát
			int truoc = s[0], cach = nay - s[1];
			s[0] = buoc(truoc, cach, Math.round(p.getCurrentItemAttackStrengthDelay()), du);
			s[1] = nay;
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.6f, 0.5f + s[0] * 0.4f);
			if (s[0] == 1 && truoc > 0 && truoc < 3 && cach < 80) k.nhanh(p, "Lỡ nhịp, đếm lại từ đầu.", ChatFormatting.GRAY);
			if (s[0] < 3) return 1;
			String kieu = kieu(p); LivingEntity dich = d.doi();
			k.sau(1, () -> apDung(p, dich, kieu));
			k.nhanh(p, "Đòn thứ ba: " + moTa(kieu) + "!", ChatFormatting.GOLD);
			return them;
		});
		k.trang("minecraft:note_block", (p, man) -> man.them(Khoi.dong("Đang cầm: đòn thứ ba " + moTa(kieu(p))))
			.them(Khoi.muc("Chờ thanh đòn hồi đầy rồi đánh, đúng ba nhát liền. Tiếng chuông cao dần là đang đúng nhịp."))
			.them(Khoi.muc("Đánh vội hoặc chậm quá nửa giây thì đếm lại. Nhát thứ ba đau hơn " + Math.round((them - 1) * 100) + " %.")), (p, nut) -> {});
	}

	/** Nhát thứ mấy của chuỗi: cach tick sau nhát trước, hoi là số tick hồi đòn, du là phần được chậm thêm. */
	static int buoc(int truoc, int cach, int hoi, int du) { return truoc >= 1 && truoc < 3 && cach >= hoi - 1 && cach <= hoi + du ? truoc + 1 : 1; }

	/** Hiệu ứng của món: theo hệ nếu là món có hệ, không thì theo loại vật phẩm. */
	static String hieu(String he, String id) {
		return switch (he) {
			case "tro" -> "chay";
			case "gai" -> "doc";
			case "suong", "loi" -> "cham";
			case "trieu" -> "day";
			case "huyet" -> "hut";
			case "tich" -> "yeu";
			case "quang" -> "sang";
			default -> id.endsWith("_sword") ? "yeu" : id.equals("mace") ? "day" : id.endsWith("_spear") || id.equals("trident") ? "sang" : "cham";
		};
	}

	static String moTa(String kieu) {
		return switch (kieu) {
			case "chay" -> "đốt cháy";
			case "doc" -> "tẩm độc";
			case "day" -> "đẩy lùi";
			case "hut" -> "hồi máu cho bạn";
			case "yeu" -> "làm địch yếu đi";
			case "sang" -> "làm địch phát sáng";
			default -> "làm địch chậm lại";
		};
	}

	private static String kieu(ServerPlayer p) {
		var o = Mon2.duLieu(Mon2.ma(p.getMainHandItem()));
		String he = o != null && o.has("he") ? o.get("he").getAsString() : "";
		return hieu(he, BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).getPath());
	}

	private static void apDung(ServerPlayer p, LivingEntity e, String kieu) {
		if (p.isRemoved() || !(GayDon.duoc(p, e) || kieu.equals("hut") && e.isDeadOrDying() && e instanceof net.minecraft.world.entity.monster.Enemy)) return; // hạ quái vẫn hồi
		boolean trum = e.entityTags().contains("dqboss") || e.entityTags().contains("dqraid.boss"); // trùm không bị đẩy
		switch (kieu) {
			case "chay" -> e.igniteForSeconds(3);
			case "doc" -> e.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0), p);
			case "day" -> { if (!trum) e.push((e.getX() - p.getX()) * 0.3, 0.3, (e.getZ() - p.getZ()) * 0.3); }
			case "hut" -> p.heal(2);
			case "yeu" -> e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0), p);
			case "sang" -> e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0), p);
			default -> e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, trum ? 0 : 1), p);
		}
		p.level().sendParticles(ParticleTypes.ENCHANTED_HIT, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 20, 0.3, 0.4, 0.3, 0.2);
	}
}
