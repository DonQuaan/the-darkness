package dq2coche;

import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.GayDon;
import dq2nen.KhungCoChe;
import dqchung.Guc;
import dqchung.Khoi;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Tay phụ có chức năng: ngồi và bấm chuột phải vào khoảng không thì đèn, sách, ống tên, tù và ở tay trái làm một việc riêng. */
public final class CcTayPhuCoChucNang implements CoChe {
	private static final String[][] VIEC = {
		{"den", "Đèn", "quái quanh bạn 12 khối sáng viền lên, nhìn thấy cả sau tường"},
		{"sach", "Sách", "đọc khẩu quyết, gỡ một hiệu ứng xấu đang dính"},
		{"ten", "Ống tên (mũi tên thường)", "phóng tay một mũi vào con quái đang nhìn, tốn một mũi"},
		{"tu_va", "Tù và", "hiệu quân, bạn đứng trong 12 khối chạy nhanh hơn"}};

	/** Loại đồ tay phụ theo mã vật phẩm; rỗng khi không có chức năng. */
	static String loai(String ma) {
		return switch (ma) {
			case "minecraft:lantern", "minecraft:soul_lantern" -> "den";
			case "minecraft:book", "minecraft:enchanted_book" -> "sach";
			case "minecraft:arrow" -> "ten"; // tên phát quang, tên tẩm thuốc phóng tay thì mất hiệu ứng nên không nhận
			case "minecraft:goat_horn" -> "tu_va";
			default -> "";
		};
	}

	/** Đích có nằm trong nón ngắm không: cos góc giữa hướng nhìn (độ dài 1) và đường tới đích từ cos trở lên. */
	static boolean trongNon(Vec3 nhin, Vec3 toi, double cos) {
		return toi.lengthSqr() > 1.0E-6 && nhin.dot(toi.normalize()) >= cos;
	}

	private static String loai(ItemStack s) {
		return s.isEmpty() ? "" : loai(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
	}

	@Override
	public void mo(KhungCoChe k) {
		k.dungMon((p, tay, mon) -> {
			String l = tay == InteractionHand.OFF_HAND ? loai(mon) : "";
			if (l.isEmpty() || !p.isShiftKeyDown() || Guc.dangGuc(p)) return InteractionResult.PASS;
			int cho = k.conHoi(p, l);
			if (cho > 0) {
				for (String[] v : VIEC) if (v[0].equals(l)) Chu.nhanh(p, v[1] + ": đợi " + (cho + 19) / 20 + " giây nữa.", ChatFormatting.GRAY);
				return InteractionResult.PASS;
			}
			if (!lam(k, p, l, mon)) return InteractionResult.PASS;
			k.hoi(p, l, Math.max(20, k.nguyen("hoi_" + l, 600)));
			return InteractionResult.SUCCESS;
		});
		k.moiNguoi(60, p -> {
			String l = loai(p.getOffhandItem());
			if (l.isEmpty()) return;
			boolean[] da = k.nho(p, "da_nhac_" + l, () -> new boolean[1]);
			if (da[0]) return;
			da[0] = true;
			// mỗi loại chỉ nhắc một lần, nên gửi thẳng để nhịp 5 giây của khung không nuốt mất
			for (String[] v : VIEC) if (v[0].equals(l)) Chu.nhanh(p, v[1] + " ở tay trái: ngồi, bấm chuột phải vào khoảng không.", ChatFormatting.AQUA);
		});
		k.trang("minecraft:lantern", (p, man) -> {
			man.them(Khoi.dong("Giữ một trong các món này ở tay trái, ngồi xuống rồi bấm chuột phải vào khoảng không."));
			for (String[] v : VIEC) {
				int cho = k.conHoi(p, v[0]);
				man.them(Khoi.muc(v[1] + ": " + v[2] + (cho > 0 ? " (còn " + (cho + 19) / 20 + " giây)" : " (sẵn sàng)")).mau(cho > 0 ? "gray" : "green"));
			}
		}, (p, nut) -> k.moTrang(p));
	}

	/** true khi đã làm được việc (mới tính hồi). */
	private static boolean lam(KhungCoChe k, ServerPlayer p, String l, ItemStack mon) {
		var w = p.level();
		if (l.equals("den")) {
			var ds = w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(12), q -> GayDon.duoc(p, q));
			ds.forEach(q -> q.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160), p));
			Chu.nhanh(p, ds.isEmpty() ? "Đèn soi: quanh đây yên." : "Đèn soi ra " + ds.size() + " con quái.", ChatFormatting.YELLOW);
		} else if (l.equals("sach")) {
			var xau = p.getActiveEffects().stream().filter(h -> h.getEffect().value().getCategory() == MobEffectCategory.HARMFUL).findFirst().orElse(null);
			if (xau == null) {
				Chu.nhanh(p, "Sách: bạn không dính hiệu ứng xấu nào.", ChatFormatting.GRAY);
				return false;
			}
			p.removeEffect(xau.getEffect());
			Chu.nhanh(p, "Khẩu quyết gỡ được một hiệu ứng xấu.", ChatFormatting.GREEN);
		} else if (l.equals("ten")) {
			Vec3 mat = p.getEyePosition(), nhin = p.getLookAngle();
			LivingEntity dich = w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(14),
					q -> GayDon.duoc(p, q) && p.hasLineOfSight(q) && trongNon(nhin, q.getBoundingBox().getCenter().subtract(mat), 0.95))
				.stream().min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
			if (dich == null || !GayDon.don(p, dich, k.so("st_ten", 5))) {
				Chu.nhanh(p, "Ống tên: chưa nhắm trúng con nào trong 14 khối.", ChatFormatting.GRAY);
				return false;
			}
			mon.consume(1, p);
			w.playSound(null, dich.getX(), dich.getY(), dich.getZ(), SoundEvents.ARROW_HIT, SoundSource.PLAYERS, 1.0F, 1.0F);
			Chu.nhanh(p, "Mũi tên tay găm vào " + dich.getName().getString() + ".", ChatFormatting.WHITE);
		} else {
			w.players().stream().filter(b -> b.isAlive() && !b.isSpectator() && b.distanceToSqr(p) <= 144)
				.forEach(b -> b.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 0)));
			w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 2.0F, 1.0F);
			Chu.nhanh(p, "Hiệu quân! Cả nhóm chạy nhanh hơn trong 10 giây.", ChatFormatting.GOLD);
		}
		return true;
	}
}
