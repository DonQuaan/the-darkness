package dq2coche;

import dq2nen.CoChe;
import dq2nen.GayDon;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import org.jspecify.annotations.Nullable;

/** Phản ứng nguyên tố: con quái đang ướt, buốt hay cháy mà ăn đúng nguyên tố thứ hai thì nổ, lan sang cả bầy đứng gần. */
public final class CcPhanUngNguyenTo implements CoChe {
	/** chinh, lan: hệ số sức đòn lên con trúng và lên bầy quanh nó. */
	record PhanUng(int so, String ten, double chinh, double lan, String hat, String cach) {}

	static final List<PhanUng> TAT = List.of(
		new PhanUng(0, "Dẫn điện", 0.6, 0.8, "electric_spark", "Quái đang ướt (dưới nước, dưới mưa, vừa trúng đinh ba) rồi đánh bằng vũ khí đồng hay đồ hệ Lôi. Lan mạnh nhất."),
		new PhanUng(1, "Vỡ băng", 1.6, 0.4, "snowflake", "Quái đang buốt hoặc bị làm chậm rồi nện bằng rìu, chuỳ. Đau nhất lên một con."),
		new PhanUng(2, "Bốc hơi", 0.7, 0.5, "cloud", "Lửa gặp nước hay gặp buốt, theo chiều nào cũng được. Cả bầy bị yếu tay 4 giây."),
		new PhanUng(3, "Nổ than", 0.8, 0.7, "lava", "Quái đang cháy rồi nện bằng rìu, chuỳ. Hất văng những con đứng quanh."));
	private static final Map<UUID, Dau> DAU = new HashMap<>();

	private record Dau(String ma, int het, int nghi) {}

	/** Phản ứng khi con đang mang nguyên tố mang trúng thêm nguyên tố toi; null khi hai thứ không ăn nhau. */
	static @Nullable PhanUng tra(String mang, String toi) {
		return switch (mang + "+" + toi) {
			case "uot+set", "set+uot" -> TAT.get(0);
			case "buot+nen" -> TAT.get(1);
			case "uot+chay", "chay+uot", "buot+chay", "chay+buot" -> TAT.get(2);
			case "chay+nen" -> TAT.get(3);
			default -> null;
		};
	}

	/** Nguyên tố của một món: hệ của món 2.0 trước, rồi lửa, rồi loại món. Rỗng là đòn thường. */
	static String theoMon(String mon, String he, boolean lua) {
		String h = switch (he) { case "tro" -> "chay"; case "suong" -> "buot"; case "trieu" -> "uot"; case "loi" -> "set"; case "tich" -> "nen"; default -> ""; };
		if (!h.isEmpty()) return h;
		return lua ? "chay" : mon.startsWith("copper_") ? "set" : mon.equals("trident") ? "uot" : mon.equals("mace") || mon.endsWith("_axe") ? "nen" : "";
	}

	static String nguyenTo(ServerPlayer p, DamageSource s) {
		var d = s.getDirectEntity();
		if (d == null || !CcDoChuan.tuTay(p, s)) return "";
		ItemStack m = s.getWeaponItem();
		if (m == null) return ""; // bình thuốc ném, thuốc nổ: không phải đòn của món đang cầm
		var o = Mon2.duLieu(Mon2.ma(m));
		boolean lua = d != p && d.isOnFire() && !(d instanceof ThrownTrident) || m.getEnchantments().keySet().stream().anyMatch(x -> x.is(Enchantments.FIRE_ASPECT));
		return theoMon(BuiltInRegistries.ITEM.getKey(m.getItem()).getPath(), o == null ? "" : Json2.chu(o, "he", ""), lua);
	}

	/** Những nguyên tố con này đang mang, xét từ dấu của đòn trước tới trạng thái thật của nó. */
	private static List<String> mang(LivingEntity e, int nay) {
		List<String> ra = new ArrayList<>();
		Dau d = DAU.get(e.getUUID());
		if (d != null && nay < d.het) ra.add(d.ma);
		if (e.isInWaterOrRain()) ra.add("uot");
		if (e.hasEffect(MobEffects.SLOWNESS) || e.getTicksFrozen() > 0 || CcSoTrangThai.vach(e, 2) >= 50) ra.add("buot");
		if (e.isOnFire() || CcSoTrangThai.vach(e, 1) >= 50) ra.add("chay");
		return ra;
	}

	@Override
	public void mo(KhungCoChe k) {
		k.dongServer(DAU::clear);
		k.moiNhip(200, s -> DAU.values().removeIf(d -> Nhip2.tick() > Math.max(d.het, d.nghi)));
		k.danhTrung((p, e, nguon, st) -> {
			String toi = nguyenTo(p, nguon);
			if (st <= 0 || toi.isEmpty() || !GayDon.duoc(p, e)) return;
			int nay = Nhip2.tick();
			Dau d = DAU.get(e.getUUID());
			if (d != null && nay < d.nghi) return;
			PhanUng u = mang(e, nay).stream().map(m -> tra(m, toi)).filter(x -> x != null).findFirst().orElse(null);
			if (u != null && !k.hoi(p, "no", k.nguyen("hoi", 20))) return; // đang hồi: giữ nguyên dấu để đòn sau còn nổ được
			if (u == null) {
				DAU.put(e.getUUID(), new Dau(toi, nay + k.nguyen("giu", 100), 0));
				return;
			}
			DAU.put(e.getUUID(), new Dau("", 0, nay + k.nguyen("nghi", 60)));
			double goc = CcVachTheThu.gocDon(GayDon.goc(p), st) * CcDoChuan.heQuen(k, p);
			k.sau(1, () -> no(k, p, e, u, goc));
		});
		k.trang("minecraft:brewing_stand", (p, man) -> {
			man.them(Khoi.dong("Đánh nguyên tố thứ hai lên con đang mang nguyên tố thứ nhất thì nổ phản ứng, lan ra bầy đứng gần. Mang sẵn hai món khác nết trên thanh đồ rồi đổi tay."));
			long thay = HoSo.docSo(p, k.khoa("thay"));
			for (PhanUng u : TAT) man.them(Khoi.muc(u.ten + ((thay >> u.so & 1) == 1 ? " (đã nổ được)" : " (chưa nổ lần nào, lần đầu có quà)") + ": " + u.cach).mau((thay >> u.so & 1) == 1 ? "green" : "white"));
			CcDoChuan.veQuen(k, p, man);
		}, (p, nut) -> {});
	}

	private static void no(KhungCoChe k, ServerPlayer p, LivingEntity e, PhanUng u, double goc) {
		if (!(e.level() instanceof ServerLevel w) || p.level() != w) return;
		double r = Math.min(8, k.so("ban_kinh", 4));
		List<LivingEntity> bay = w.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(r), x -> x != e && GayDon.duoc(p, x)); // hộp tối đa 8 khối
		if (bay.size() > k.nguyen("toi_da", 6)) bay = bay.subList(0, k.nguyen("toi_da", 6));
		CcVachTheThu.hieu(e, u.hat, 40, u.so == 0 ? "entity.lightning_bolt.impact" : u.so == 1 ? "block.glass.break" : u.so == 2 ? "block.fire.extinguish" : "entity.generic.explode", 1.2);
		GayDon.don(p, e, goc * u.chinh);
		if (u.so == 1) e.removeEffect(MobEffects.SLOWNESS);
		if (u.so == 2) e.clearFire();
		for (LivingEntity x : bay) {
			CcVachTheThu.hieu(x, u.hat, 10, "entity.player.attack.sweep", 1.4);
			GayDon.don(p, x, goc * u.lan);
			if (CcVachTheThu.laBoss(x)) continue;
			if (u.so == 2) CcVachTheThu.lam(x, MobEffects.WEAKNESS, 80, 0);
			if (u.so == 3) CcDoChuan.day(x, e.position(), 0.6);
		}
		k.nhanh(p, u.ten + (bay.isEmpty() ? "! Lần sau dụ cả bầy đứng gần nhau." : "! Lan sang " + bay.size() + " con."), ChatFormatting.AQUA);
		CcDoChuan.ghiCong(k, p, e);
		long thay = HoSo.docSo(p, k.khoa("thay"));
		if ((thay >> u.so & 1) == 1) return;
		HoSo.ghiSo(p, k.khoa("thay"), thay | 1L << u.so);
		k.qua(p, "nl:tro_canh", k.nguyen("qua_dau", 5));
	}
}
