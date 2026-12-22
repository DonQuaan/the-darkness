package quantri;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import quantri.GiapHenXui.Dong;
import quantri.GiapHenXui.Loai;

/** Áp hiệu lực của giáp đang mặc bằng attribute modifier trên người chơi, không ghi vào món đồ. Riêng máu tối đa được lưu cùng người chơi, vì game cắt máu theo mức tối đa ngay lúc nạp. */
final class HieuUngGiap {
	private static final EquipmentSlot[] O_GIAP = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final double MAU_THAP_NHAT = 8;
	private static final int DAI_HIEU_UNG = 300;
	private static final int NGHI_KHANG_LUA = 45 * 20;

	private static final class RiengTung {
		double hoiDo;
		long khangLuaLai;
	}

	private static final Map<UUID, RiengTung> rieng = new HashMap<>();

	private HieuUngGiap() {}

	private static Map<Loai, Double> tong(ServerPlayer p) {
		Map<Loai, Double> t = new EnumMap<>(Loai.class);
		for (EquipmentSlot o : O_GIAP) {
			var mon = p.getItemBySlot(o);
			if (mon.isEmpty()) continue;
			GiapHenXui.quayDongAn(mon);
			for (Dong d : GiapHenXui.doc(mon)) t.merge(d.loai(), d.gia(), Double::sum);
		}
		t.replaceAll(Loai::ep);
		return t;
	}

	static Identifier maThuocTinh(Loai l) {
		return Identifier.fromNamespaceAndPath("quantri", "giap/" + l.name().toLowerCase(Locale.ROOT));
	}

	/** Gọi khi đổi trang bị và mỗi giây. */
	static Map<Loai, Double> capNhat(ServerPlayer p) {
		var t = tong(p);
		for (Loai l : Loai.values()) {
			var a = l.thuocTinh == null ? null : p.getAttribute(l.thuocTinh);
			if (a == null) continue;
			Identifier id = maThuocTinh(l);
			var cu = a.getModifier(id);
			double v = t.getOrDefault(l, 0.0);
			if (l == Loai.MAU && v < 0) {
				double conLai = a.getValue() - (cu == null ? 0 : cu.amount());
				v = Math.min(0, Math.max(v, MAU_THAP_NHAT - conLai));
			}
			if (v == 0) {
				if (cu != null) a.removeModifier(id);
			} else if (cu == null || Math.abs(cu.amount() - v) > 1e-6) {
				var moi = new AttributeModifier(id, v, l.phep);
				if (l == Loai.MAU) a.addOrReplacePermanentModifier(moi);
				else a.addOrUpdateTransientModifier(moi);
			}
		}
		hieuUngNen(p, MobEffects.NIGHT_VISION, t.containsKey(Loai.DEM));
		hieuUngNen(p, MobEffects.GLOWING, t.containsKey(Loai.SANG));
		if (!t.containsKey(Loai.LUA)) hieuUngNen(p, MobEffects.FIRE_RESISTANCE, false);
		return t;
	}

	static void moiGiay(ServerPlayer p) {
		if (p.isDeadOrDying() || p.isSpectator()) return;
		var t = capNhat(p);
		var r = rieng.computeIfAbsent(p.getUUID(), k -> new RiengTung());
		double hoi = t.getOrDefault(Loai.HOI, 0.0);
		r.hoiDo = hoi == 0 || p.getHealth() >= p.getMaxHealth() ? 0 : r.hoiDo + hoi / 60;
		if (r.hoiDo >= 1) {
			r.hoiDo -= 1;
			p.heal(1);
		}
		double doi = t.getOrDefault(Loai.DOI, 0.0);
		if (doi > 0) p.causeFoodExhaustion((float) (doi * 4 / 600)); // 4 điểm mệt = 1 độ no
		double lua = t.getOrDefault(Loai.LUA, 0.0);
		long gio = p.level().getGameTime();
		if (lua > 0 && p.isOnFire() && !p.hasEffect(MobEffects.FIRE_RESISTANCE) && gio >= r.khangLuaLai) {
			r.khangLuaLai = gio + NGHI_KHANG_LUA;
			p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, (int) (lua * 20), 0, true, false, false));
		}
	}

	/** Giữ hiệu ứng nền khi còn mặc, gỡ ngay khi cởi; không đụng hiệu ứng từ thuốc hay đèn hiệu. */
	private static void hieuUngNen(ServerPlayer p, Holder<MobEffect> h, boolean bat) {
		var e = p.getEffect(h);
		boolean cuaMinh = e != null && e.isAmbient() && !e.isVisible() && !e.isInfiniteDuration() && e.getDuration() <= DAI_HIEU_UNG;
		if (bat && (e == null || cuaMinh && e.getDuration() < DAI_HIEU_UNG - 60)) {
			p.addEffect(new MobEffectInstance(h, DAI_HIEU_UNG, 0, true, false, false));
		} else if (!bat && cuaMinh) {
			p.removeEffect(h);
		}
	}
}
