package dqlib;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;

/**
 * Lệnh console dqlib-tukiem: mọi id trong dqlib-kiem.json phải có trong registry, thư viện hàm hay dữ liệu loot đang chạy;
 * tệp đè lên game gốc còn phải đúng nội dung của jar (gói khác đè lại thì HONG).
 * Kết quả ở log theo dạng tools/maythu/tu_kiem.py đọc được: mỗi nhóm một dòng [Thu] DAT/HONG, cuối là dòng TONG.
 */
final class TuKiem {
	private static final int IN_TOI_DA = 10;

	private TuKiem() {}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		d.register(Commands.literal("dqlib-tukiem").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
			if (c.getSource().getEntity() != null) return 0;
			chay(c.getSource().getServer());
			c.getSource().sendSuccess(() -> Component.literal("da kiem, xem log [Thu]"), false);
			return 1;
		}));
	}

	private static void chay(MinecraftServer s) {
		JsonObject ds = DarknessLib.danhSach();
		int dat = 0;
		int hong = 0;
		for (var nhom : ds.getAsJsonObject("nhom").entrySet()) {
			Predicate<Identifier> co = cachTim(s, nhom.getKey());
			List<String> thieu = new ArrayList<>();
			JsonArray ids = nhom.getValue().getAsJsonArray();
			for (JsonElement e : ids) if (co == null || !co.test(Identifier.parse(e.getAsString()))) thieu.add(e.getAsString());
			if (in(nhom.getKey(), ids.size(), thieu, co == null)) dat++;
			else hong++;
		}
		for (var loai : ds.getAsJsonObject("tag").entrySet()) {
			List<String> thieu = new ArrayList<>();
			int tong = 0;
			for (var tag : loai.getValue().getAsJsonObject().entrySet()) {
				List<String> thanhVien = thanhVien(s, loai.getKey(), Identifier.parse(tag.getKey()));
				tong++;
				if (thanhVien == null) thieu.add("#" + tag.getKey());
				for (JsonElement e : tag.getValue().getAsJsonArray()) {
					tong++;
					if (thanhVien == null || !thanhVien.contains(e.getAsString())) thieu.add(tag.getKey() + " > " + e.getAsString());
				}
			}
			if (in("tag " + loai.getKey(), tong, thieu, false)) dat++;
			else hong++;
		}
		List<String> khac = new ArrayList<>();
		var de = ds.getAsJsonObject("de");
		for (var tep : de.entrySet())
			if (!tep.getValue().getAsString().equals(dangNap(s, tep.getKey()))) khac.add(tep.getKey());
		if (in("noi dung de len game goc", de.size(), khac, false)) dat++;
		else hong++;
		if (mocSuaLoot()) dat++;
		else hong++;
		DarknessLib.LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
	}

	/**
	 * Móc sửa bảng rơi: HONG khi công tắc bật mà móc chưa chạy lần nào, hoặc lần nạp cuối có bảng quay về bản gốc hay lỗi.
	 * Quay về bản gốc giữ cho server lên, nhưng bảng đó vẫn rơi sai, nên không tính là DAT; id nằm ở dòng tổng kết.
	 */
	private static boolean mocSuaLoot() {
		SuaLoot.Lan l = SuaLoot.lanCuoi();
		boolean ok = !SuaLoot.BAT || SuaLoot.daChay() && (l == null || l.veGoc().isEmpty() && l.hongCa().isEmpty() && l.loi() == 0);
		DarknessLib.LOG.info("[Thu] {} moc sua bang roi (da ap: {}, cong tac: {}, lan nap cuoi: {})", ok ? "DAT " : "HONG",
			SuaLoot.daChay() ? "co" : "khong", SuaLoot.BAT ? "bat" : "tat", l == null ? "chua co" : l.gon());
		return ok;
	}

	/** sha256 của tài nguyên mà game đang dùng cho đường dẫn data/&lt;ns&gt;/...; null = không có hoặc đọc lỗi (tính là hỏng). */
	private static String dangNap(MinecraftServer s, String duong) {
		String[] p = duong.split("/", 3);
		var tai = s.getResourceManager().getResource(Identifier.fromNamespaceAndPath(p[1], p[2]));
		if (tai.isEmpty()) return null;
		try (InputStream vao = tai.get().open()) {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(vao.readAllBytes()));
		} catch (IOException | NoSuchAlgorithmException e) {
			DarknessLib.LOG.warn("khong doc duoc {}", duong, e);
			return null;
		}
	}

	private static boolean in(String ten, int tong, List<String> thieu, boolean khongBietKiem) {
		boolean ok = tong > 0 && thieu.isEmpty() && !khongBietKiem;
		String thay = (tong - thieu.size()) + "/" + tong
			+ (khongBietKiem ? ", khong biet cach kiem nhom nay" : "")
			+ (thieu.isEmpty() ? "" : ", thieu " + thieu.subList(0, Math.min(IN_TOI_DA, thieu.size())));
		DarknessLib.LOG.info("[Thu] {} {} ({})", ok ? "DAT " : "HONG", ten, thay);
		return ok;
	}

	/** Cách tìm một id theo loại dữ liệu; null = loại chưa biết kiểm (tính là hỏng). */
	private static Predicate<Identifier> cachTim(MinecraftServer s, String loai) {
		return switch (loai) {
			case "function" -> id -> s.getFunctions().get(id).isPresent();
			case "advancement" -> id -> s.getAdvancements().get(id) != null;
			case "recipe" -> id -> s.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id)).isPresent();
			case "loot_table" -> id -> s.reloadableRegistries().lookup().lookup(Registries.LOOT_TABLE)
				.flatMap(r -> r.get(ResourceKey.create(Registries.LOOT_TABLE, id))).isPresent();
			case "enchantment" -> trong(s, Registries.ENCHANTMENT);
			case "damage_type" -> trong(s, Registries.DAMAGE_TYPE);
			case "villager_trade" -> trong(s, Registries.VILLAGER_TRADE);
			default -> null;
		};
	}

	private static <T> Predicate<Identifier> trong(MinecraftServer s, ResourceKey<Registry<T>> khoa) {
		return id -> s.registryAccess().lookupOrThrow(khoa).containsKey(id);
	}

	/** Id các phần tử của một tag đang chạy (đã mở cả tag lồng); null = không có tag. */
	private static List<String> thanhVien(MinecraftServer s, String loai, Identifier id) {
		if (loai.equals("function")) {
			return s.getFunctions().getTag(id).map(ds -> ds.stream().map(f -> f.id().toString()).toList()).orElse(null);
		}
		ResourceKey<Registry<Object>> khoa = ResourceKey.createRegistryKey(Identifier.withDefaultNamespace(loai));
		return s.registryAccess().lookup(khoa)
			.flatMap(r -> r.get(TagKey.create(khoa, id)))
			.map(TuKiem::ten)
			.orElse(null);
	}

	private static List<String> ten(HolderSet.Named<Object> tap) {
		return tap.stream().map(h -> h.unwrapKey().map(k -> k.identifier().toString()).orElse("?")).toList();
	}
}
