package dq2coche;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;

/** Chợ ký gửi: treo món đang cầm kèm giá ngọc lục bảo, người khác mua được cả khi chủ vắng, tiền nằm trong sổ tới khi chủ rút. */
public final class CcChoNguoiChoiKyGui implements CoChe {
	private record Treo(String chu, String ten, int gia, JsonElement mon) {}

	@Override
	public void mo(KhungCoChe k) {
		int toiDa = k.nguyen("toi_da_treo", 6), treoGio = k.nguyen("treo_gio", 12), giaToiDa = k.nguyen("gia_toi_da", 640);
		k.vao(p -> { if (du(k, p) > 0) Chu.chat(p, "Chợ ký gửi: hàng của bạn đã bán, còn " + du(k, p) + " ngọc lục bảo chờ rút trong Sổ Thắp Đêm.", ChatFormatting.GREEN); });
		k.trang("minecraft:barrel", (p, man) -> ve(k, p, man, toiDa), (p, nut) -> {
			if (Guc.dangGuc(p)) return;
			int[] gia = k.nho(p, "gia", () -> new int[] {4});
			switch (nut) {
				case "g:-10", "g:-1", "g:1", "g:10" -> gia[0] = CcGiaThuMuaTheoCung.chinhSo(gia[0], Integer.parseInt(nut.substring(2)), giaToiDa);
				case "treo" -> treo(k, p, gia[0], toiDa, treoGio);
				case "rut" -> rut(k, p);
				case "tiep" -> { int[] tu = k.nho(p, "trang", () -> new int[1]); tu[0] = CcGiaThuMuaTheoCung.trangSau(tu[0], 23, CcGiaThuMuaTheoCung.muc(k, "treo").size()); }
				default -> lay(k, p, nut.substring(nut.indexOf(':') + 1));
			}
			k.moTrang(p);
		});
	}

	private static void ve(KhungCoChe k, ServerPlayer p, Man man, int toiDa) {
		int gia = k.nho(p, "gia", () -> new int[] {4})[0], du = du(k, p); JsonObject ds = CcGiaThuMuaTheoCung.muc(k, "treo");
		man.them(Khoi.dong("Trong sổ: " + du + " ngọc. Bạn đang treo " + CcGiaThuMuaTheoCung.cuaAi(ds, p.getStringUUID()) + "/" + toiDa + " món. Giá cho món sắp treo: " + gia + " ngọc."));
		if (du > 0) man.them(Khoi.the("Tiền bán hàng").nut("rut", "Rút " + du + " ngọc"));
		man.them(Khoi.the("Treo món đang cầm").nut("g:-10", "-10").nut("g:-1", "-1").nut("g:1", "+1").nut("g:10", "+10").nut("treo", "Treo giá " + gia));
		if (ds.size() > 23) man.them(Khoi.the("Chợ còn món khác").nut("tiep", "Xem tiếp"));
		for (String id : CcGiaThuMuaTheoCung.xep(ds, p.getStringUUID(), k.nho(p, "trang", () -> new int[1])[0], 23)) {
			JsonObject t = ds.getAsJsonObject(id);
			ItemStack s = doc(p, t.get("mon"));
			if (s.isEmpty()) continue; // món của thứ đã gỡ khỏi máy chủ: giữ trong sổ, không bày
			boolean minh = Json2.chu(t, "chu", "").equals(p.getStringUUID());
			man.them(Khoi.muc(s.getCount() + " x " + Mon2.ten(s) + moTa(s) + ", giá " + Json2.nguyen(t, "gia", 1) + " ngọc, của " + Json2.chu(t, "ten", "?")).mon(BuiltInRegistries.ITEM.getKey(s.getItem()).toString()).nut((minh ? "go:" : "mua:") + id, minh ? "Gỡ về" : "Mua"));
		}
	}

	private static void treo(KhungCoChe k, ServerPlayer p, int gia, int toiDa, int treoGio) {
		ItemStack tay = p.getMainHandItem(); JsonObject ds = CcGiaThuMuaTheoCung.muc(k, "treo");
		var ma = ItemStack.CODEC.encodeStart(p.registryAccess().createSerializationContext(JsonOps.INSTANCE), tay).result();
		if (tay.isEmpty() || ma.isEmpty() || doc(p, ma.get()).isEmpty() || CcGiaThuMuaTheoCung.cuaAi(ds, p.getStringUUID()) >= toiDa || k.tranGio(p, "treo", 1, treoGio) == 0) k.nhanh(p, "Chưa treo được: cầm món cần bán, treo tối đa " + toiDa + " món và " + treoGio + " lượt mỗi giờ chơi.", ChatFormatting.YELLOW);
		else {
			ds.add(CcGiaThuMuaTheoCung.soMoi(k), new Gson().toJsonTree(new Treo(p.getStringUUID(), p.getGameProfile().name(), gia, ma.get())));
			tay.setCount(0); k.ghi();
		}
	}

	/** Chủ thì gỡ món về, người khác thì trả đủ ngọc rồi nhận. */
	private static void lay(KhungCoChe k, ServerPlayer p, String id) {
		JsonObject ds = CcGiaThuMuaTheoCung.muc(k, "treo"), so = CcGiaThuMuaTheoCung.muc(k, "du"), t = ds.getAsJsonObject(id);
		ItemStack s = t == null ? ItemStack.EMPTY : doc(p, t.get("mon")); if (s.isEmpty()) return;
		String chu = Json2.chu(t, "chu", ""), ten = s.getCount() + " x " + Mon2.ten(s);
		int gia = chu.equals(p.getStringUUID()) ? 0 : Json2.nguyen(t, "gia", 1);
		if (p.getInventory().getFreeSlot() < 0 || CcGiaThuMuaTheoCung.dem(p, Items.EMERALD) < gia) {
			k.nhanh(p, gia == 0 ? "Chừa một ô túi trống rồi hãy gỡ món về." : "Cần một ô túi trống và đủ " + gia + " ngọc lục bảo.", ChatFormatting.YELLOW);
			return;
		}
		ds.remove(id); CcGiaThuMuaTheoCung.rut(p, Items.EMERALD, gia);
		if (gia > 0) so.addProperty(chu, Json2.nguyen(so, chu, 0) + gia); k.ghi(); p.getInventory().add(s);
		ServerPlayer ban = gia > 0 ? p.level().getServer().getPlayerList().getPlayer(UUID.fromString(chu)) : null;
		if (ban != null) Chu.chat(ban, p.getGameProfile().name() + " đã mua " + ten + " của bạn, " + gia + " ngọc vào sổ chợ.", ChatFormatting.GREEN);
	}

	/** Người mua cần thấy ngoài tên: phù phép, độ bền còn lại, có đựng đồ hay không. */
	private static String moTa(ItemStack s) {
		StringBuilder b = new StringBuilder();
		for (ItemEnchantments e : List.of(s.getEnchantments(), s.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY))) for (var x : e.entrySet()) b.append(", ").append(tenPhep(x.getKey(), x.getIntValue()));
		if (s.isDamaged()) b.append(", độ bền còn ").append((s.getMaxDamage() - s.getDamageValue()) * 100L / s.getMaxDamage()).append('%');
		if (s.has(DataComponents.CONTAINER) && s.get(DataComponents.CONTAINER).nonEmptyItemCopyStream().findAny().isPresent()) b.append(", đang đựng đồ");
		return b.isEmpty() ? "" : " (" + b.substring(2) + ")";
	}
	/** Máy chủ chỉ có tên tiếng Anh cho phép của game, nên tra bảng tên tiếng Việt; phép lạ thì giữ tên cũ. */
	private static String tenPhep(net.minecraft.core.Holder<Enchantment> h, int cap) {
		String khoa = h.unwrapKey().map(x -> "enchantment." + x.identifier().getNamespace() + "." + x.identifier().getPath()).orElse("");
		return ghepPhep(Kho2.mot("bang", "ten_mon"), khoa, cap, h.value().getMaxLevel(), Enchantment.getFullname(h, cap).getString());
	}
	/** Tên trong mục "muc" của bảng kèm cấp bằng số (phép chỉ có một cấp thì không ghi số); bảng không có khoá này thì trả cu. */
	static String ghepPhep(JsonObject bang, String khoa, int cap, int toiDa, String cu) {
		String ten = bang != null && bang.get("muc") instanceof JsonObject m ? Json2.chu(m, khoa, "") : "";
		return ten.isEmpty() ? cu : toiDa <= 1 && cap <= 1 ? ten : ten + " " + cap;
	}
	private static void rut(KhungCoChe k, ServerPlayer p) { int du = du(k, p); CcGiaThuMuaTheoCung.muc(k, "du").remove(p.getStringUUID()); k.ghi(); k.qua(p, "minecraft:emerald", du); }
	private static int du(KhungCoChe k, ServerPlayer p) { return Json2.nguyen(CcGiaThuMuaTheoCung.muc(k, "du"), p.getStringUUID(), 0); }
	private static ItemStack doc(ServerPlayer p, JsonElement x) { return ItemStack.CODEC.parse(p.registryAccess().createSerializationContext(JsonOps.INSTANCE), x).result().orElse(ItemStack.EMPTY); }
}
