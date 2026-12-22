package quantri;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import eu.pb4.trinkets.api.TrinketAttachment;
import eu.pb4.trinkets.api.TrinketInventory;
import eu.pb4.trinkets.api.TrinketsApi;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ContainerComponent;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import quantri.mixin.PlayerListAccessor;

/**
 * Xem, chuyển và hoàn tác kho đồ. Chỉ chạy trên luồng chính. Người đang chơi: sửa thẳng trên người; người ngoại tuyến: sửa playerdata,
 * chỉ ghi lại đúng ô đã đổi, mọi dữ liệu khác trong tệp giữ nguyên.
 */
final class KhoDo {
	private static final int GIU = 20;
	private static final String[] GIAP = {"head", "chest", "legs", "feet"};
	/** Khoang: mã, tên hiện, số ô (trinkets tính riêng). */
	private static final Object[][] KHOANG = {{"tay", "Thanh tay", 9}, {"tui", "Túi đồ", 27}, {"giap", "Giáp", 4}, {"phu", "Tay phụ", 1}, {"ender", "Rương Ender", 27}};

	private final MinecraftServer server;
	private final RegistryOps<Tag> ops;

	KhoDo(MinecraftServer server) {
		this.server = server;
		this.ops = RegistryOps.create(NbtOps.INSTANCE, server.registryAccess());
	}

	// ---------- Một hồ sơ người chơi, đang chơi hoặc trong tệp ----------
	final class HoSo {
		final UUID id;
		final String ten;
		final @Nullable ServerPlayer p;
		private @Nullable CompoundTag tag;
		/** Ô đã đọc (ngoại tuyến); ô có dữ liệu không đọc được nằm trong hong và được coi là đã đầy. */
		private final Map<String, ItemStack> doc = new LinkedHashMap<>();
		private final Set<String> hong = new LinkedHashSet<>();
		private final Set<String> sua = new LinkedHashSet<>();

		private HoSo(UUID id, String ten, ServerPlayer p) {
			this.id = id;
			this.ten = ten;
			this.p = p;
		}

		private HoSo(UUID id, String ten, CompoundTag tag) {
			this.id = id;
			this.ten = ten;
			this.p = null;
			this.tag = tag;
			for (int i = 0; i < tag.getListOrEmpty("Inventory").size(); i++) {
				CompoundTag t = tag.getListOrEmpty("Inventory").getCompoundOrEmpty(i);
				int o = t.getByteOr("Slot", (byte) -1) & 255;
				if (o < 36) nap((o < 9 ? "tay." : "tui.") + o, t);
			}
			for (int i = 0; i < tag.getListOrEmpty("EnderItems").size(); i++) {
				CompoundTag t = tag.getListOrEmpty("EnderItems").getCompoundOrEmpty(i);
				int o = t.getByteOr("Slot", (byte) -1) & 255;
				if (o < 27) nap("ender." + o, t);
			}
			CompoundTag mac = tag.getCompoundOrEmpty("equipment");
			for (String s : GIAP) if (!mac.getCompoundOrEmpty(s).isEmpty()) nap("giap." + s, mac.getCompoundOrEmpty(s));
			if (!mac.getCompoundOrEmpty("offhand").isEmpty()) nap("phu.offhand", mac.getCompoundOrEmpty("offhand"));
			if (coTrinkets()) {
				CompoundTag tr = tag.getCompoundOrEmpty("trinkets");
				if (tr.getIntOr("__version", 0) > 0) {
					for (String k : tr.keySet()) {
						ListTag ds = tr.getCompoundOrEmpty(k).getListOrEmpty("Items");
						for (int i = 0; i < ds.size(); i++) {
							CompoundTag t = ds.getCompoundOrEmpty(i);
							nap("trinkets." + k + "#" + t.getIntOr("Slot", 0), t);
						}
					}
				}
			}
		}

		private void nap(String o, CompoundTag t) {
			CompoundTag bo = t.copy();
			bo.remove("Slot");
			var kq = ItemStack.CODEC.parse(ops, bo).result();
			if (kq.isPresent()) doc.put(o, kq.get());
			else hong.add(o);
		}

		boolean live() {
			return p != null;
		}

		ItemStack lay(String o) {
			if (p == null) return doc.getOrDefault(o, ItemStack.EMPTY);
			String k = o.substring(0, o.indexOf('.'));
			String s = o.substring(o.indexOf('.') + 1);
			return switch (k) {
				case "tay", "tui" -> p.getInventory().getItem(Integer.parseInt(s));
				case "giap" -> p.getItemBySlot(EquipmentSlot.byName(s));
				case "phu" -> p.getItemBySlot(EquipmentSlot.OFFHAND);
				case "ender" -> p.getEnderChestInventory().getItem(Integer.parseInt(s));
				default -> {
					var inv = oTrinket(p, s);
					yield inv == null ? ItemStack.EMPTY : inv.getItem(so(s));
				}
			};
		}

		/** Có chỗ cho ô này và đang trống. */
		boolean trong(String o) {
			if (!lay(o).isEmpty() || hong.contains(o)) return false;
			if (!o.startsWith("trinkets.")) return true;
			if (!coTrinkets()) return false;
			String s = o.substring(9);
			if (p != null) {
				var inv = oTrinket(p, s);
				return inv != null && so(s) < inv.getContainerSize();
			}
			// ngoại tuyến không biết người này có mấy ô mỗi loại: chỉ dám dùng ô đầu
			return so(s) == 0 && tag.getCompoundOrEmpty("trinkets").getIntOr("__version", 1) > 0;
		}

		void dat(String o, ItemStack v) {
			if (p == null) {
				if (v.isEmpty()) doc.remove(o);
				else doc.put(o, v);
				sua.add(o);
				return;
			}
			String k = o.substring(0, o.indexOf('.'));
			String s = o.substring(o.indexOf('.') + 1);
			switch (k) {
				case "tay", "tui" -> p.getInventory().setItem(Integer.parseInt(s), v);
				case "giap" -> p.setItemSlot(EquipmentSlot.byName(s), v);
				case "phu" -> p.setItemSlot(EquipmentSlot.OFFHAND, v);
				case "ender" -> p.getEnderChestInventory().setItem(Integer.parseInt(s), v);
				default -> oTrinket(p, s).setItem(so(s), v);
			}
		}

		/** Mọi ô đang có đồ, theo thứ tự giáp, tay phụ, tay, túi, ender, trinkets. */
		List<String> coDo() {
			List<String> ds = new ArrayList<>();
			for (String s : GIAP) ds.add("giap." + s);
			ds.add("phu.offhand");
			for (int i = 0; i < 36; i++) ds.add((i < 9 ? "tay." : "tui.") + i);
			for (int i = 0; i < 27; i++) ds.add("ender." + i);
			ds.removeIf(o -> lay(o).isEmpty());
			if (p == null) doc.keySet().stream().filter(o -> o.startsWith("trinkets.")).forEach(ds::add);
			else if (coTrinkets()) {
				trinket(p).forEach((k, inv) -> {
					for (int i = 0; i < inv.getContainerSize(); i++) if (!inv.getItem(i).isEmpty()) ds.add("trinkets." + k + "#" + i);
				});
			}
			return ds;
		}

		int xp() {
			int cap = p != null ? p.experienceLevel : tag.getIntOr("XpLevel", 0);
			float le = p != null ? p.experienceProgress : tag.getFloatOr("XpP", 0);
			return diemTu(cap) + Math.round(le * diemCap(cap));
		}

		void datXp(int diem) {
			int cap = 0;
			while (cap < 100_000 && diemTu(cap + 1) <= diem) cap++;
			float le = (float) (diem - diemTu(cap)) / diemCap(cap);
			if (p != null) {
				p.setExperienceLevels(cap);
				p.setExperiencePoints((int) Math.round(le * diemCap(cap)));
			} else {
				tag.putInt("XpLevel", cap);
				tag.putFloat("XpP", le);
				sua.add("xp");
			}
		}

		/** Ghi xuống đĩa ngay. */
		void luu() throws IOException {
			if (p != null) {
				p.getInventory().setChanged();
				p.getEnderChestInventory().setChanged();
				p.inventoryMenu.broadcastChanges();
				((PlayerListAccessor) server.getPlayerList()).quantri$luu(p);
				return;
			}
			if (sua.isEmpty()) return;
			for (String o : sua) if (!o.equals("xp")) ghi(o, lay(o));
			sua.clear();
			Path f = tepNguoi(id);
			Files.copy(f, f.resolveSibling(id + ".dat.bak"), StandardCopyOption.REPLACE_EXISTING);
			Path tam = f.resolveSibling(id + ".dat.tmp");
			NbtIo.writeCompressed(tag, tam);
			Files.move(tam, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		}

		private void ghi(String o, ItemStack v) {
			CompoundTag moi = v.isEmpty() ? null : (CompoundTag) ItemStack.CODEC.encodeStart(ops, v).getOrThrow();
			String k = o.substring(0, o.indexOf('.'));
			String s = o.substring(o.indexOf('.') + 1);
			switch (k) {
				case "giap", "phu" -> {
					CompoundTag mac = tag.getCompoundOrEmpty("equipment");
					if (moi == null) mac.remove(s);
					else mac.put(s, moi);
					tag.put("equipment", mac);
				}
				case "trinkets" -> {
					String loai = s.substring(0, s.lastIndexOf('#'));
					CompoundTag tr = tag.getCompoundOrEmpty("trinkets");
					if (tr.isEmpty()) tr.putInt("__version", 1);
					CompoundTag nhom = tr.getCompoundOrEmpty(loai);
					ListTag ds = nhom.getListOrEmpty("Items");
					ds.removeIf(t -> t.asCompound().orElseThrow().getIntOr("Slot", 0) == so(s));
					if (moi != null) {
						moi.putInt("Slot", so(s));
						ds.add(moi);
					}
					nhom.put("Items", ds);
					tr.put(loai, nhom);
					tag.put("trinkets", tr);
				}
				default -> {
					String ten = k.equals("ender") ? "EnderItems" : "Inventory";
					int so = Integer.parseInt(s);
					ListTag ds = tag.getListOrEmpty(ten);
					ds.removeIf(t -> (t.asCompound().orElseThrow().getByteOr("Slot", (byte) -1) & 255) == so);
					if (moi != null) {
						moi.putByte("Slot", (byte) so);
						ds.add(moi);
					}
					tag.put(ten, ds);
				}
			}
		}
	}

	private static boolean coTrinkets() {
		return FabricLoader.getInstance().isModLoaded("trinkets_updated") || FabricLoader.getInstance().isModLoaded("trinkets");
	}

	/** "nhóm/ô" -> túi ô của loại đó. */
	private static Map<String, TrinketInventory> trinket(ServerPlayer p) {
		Map<String, TrinketInventory> ds = new LinkedHashMap<>();
		TrinketAttachment a = TrinketsApi.getAttachment(p);
		if (a != null) ds.putAll(a.getInventories());
		return ds;
	}

	private static TrinketInventory oTrinket(ServerPlayer p, String s) {
		return trinket(p).get(s.substring(0, s.lastIndexOf('#')));
	}

	private static int so(String s) {
		return Integer.parseInt(s.substring(s.lastIndexOf('#') + 1));
	}

	private static int diemTu(int cap) {
		if (cap <= 16) return cap * cap + 6 * cap;
		if (cap <= 31) return (int) (2.5 * cap * cap - 40.5 * cap + 360);
		return (int) Math.min(Integer.MAX_VALUE, 4.5 * cap * cap - 162.5 * cap + 2220);
	}

	private static int diemCap(int cap) {
		return cap >= 30 ? 112 + (cap - 30) * 9 : cap >= 15 ? 37 + (cap - 15) * 5 : 7 + cap * 2;
	}

	// ---------- Mở hồ sơ ----------
	private Path tepNguoi(UUID id) {
		return server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id + ".dat");
	}

	private static UUID uuid(String s) {
		if (!s.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")) throw new IllegalArgumentException("mã người chơi không hợp lệ");
		return UUID.fromString(s);
	}

	/** Đang ở bước vào game: server đã đọc playerdata nhưng người chưa vào, sửa tệp lúc này sẽ bị bản trong bộ nhớ ghi đè (nhân đôi đồ). */
	private boolean dangVao(UUID id) {
		for (var c : server.getConnection().getConnections()) {
			if (c.getPacketListener() instanceof ServerCommonPacketListenerImpl l && !(l instanceof ServerGamePacketListenerImpl) && l.getOwner().id().equals(id)) return true;
		}
		return false;
	}

	private String tenCua(UUID id) {
		try {
			for (JsonElement e : JsonParser.parseString(Files.readString(server.getWorldPath(LevelResource.ROOT).resolve("quantri/members.json"))).getAsJsonObject().asMap().entrySet().stream()
					.filter(x -> x.getKey().equals(id.toString())).map(Map.Entry::getValue).toList()) {
				JsonElement t = e.getAsJsonObject().get("name");
				if (t != null && !t.isJsonNull()) return t.getAsString();
			}
		} catch (Exception e) {
			// chưa có sổ thành viên
		}
		return id.toString().substring(0, 8);
	}

	HoSo mo(String ma) throws IOException {
		return mo(uuid(ma), server.getPlayerList().getPlayer(uuid(ma)));
	}

	/** nguoi = null thì đọc playerdata. */
	HoSo mo(UUID id, @Nullable ServerPlayer nguoi) throws IOException {
		if (nguoi != null) return new HoSo(id, nguoi.getGameProfile().name(), nguoi);
		if (!Files.exists(tepNguoi(id))) throw new IllegalArgumentException("người này chưa từng vào server");
		CompoundTag t = NbtIo.readCompressed(tepNguoi(id), NbtAccounter.unlimitedHeap());
		int ban = NbtUtils.getDataVersion(t, -1);
		t = DataFixTypes.PLAYER.updateToCurrentVersion(server.getFixerUpper(), t, ban);
		NbtUtils.addCurrentDataVersion(t);
		return new HoSo(id, tenCua(id), t);
	}

	// ---------- Xem ----------
	JsonObject xem(HoSo h) {
		JsonObject r = new JsonObject();
		r.addProperty("id", h.id.toString());
		r.addProperty("ten", h.ten);
		r.addProperty("live", h.live());
		ServerPlayer p = h.p;
		if (p != null) {
			r.addProperty("capDo", p.experienceLevel);
			r.addProperty("mau", Bridge.round(p.getHealth()));
			r.addProperty("mauToiDa", Bridge.round(p.getMaxHealth()));
			r.addProperty("doi", p.getFoodData().getFoodLevel());
			r.addProperty("chieu", p.level().dimension().identifier().toString());
			r.addProperty("x", p.getBlockX());
			r.addProperty("y", p.getBlockY());
			r.addProperty("z", p.getBlockZ());
		} else {
			CompoundTag t = h.tag;
			double toiDa = 20;
			for (int i = 0; i < t.getListOrEmpty("attributes").size(); i++) {
				CompoundTag a = t.getListOrEmpty("attributes").getCompoundOrEmpty(i);
				if (!a.getStringOr("id", "").equals("minecraft:max_health")) continue;
				toiDa = a.getDoubleOr("base", 20);
				for (int j = 0; j < a.getListOrEmpty("modifiers").size(); j++) {
					CompoundTag m = a.getListOrEmpty("modifiers").getCompoundOrEmpty(j);
					if (m.getStringOr("operation", "").equals("add_value")) toiDa += m.getDoubleOr("amount", 0);
				}
			}
			r.addProperty("capDo", t.getIntOr("XpLevel", 0));
			r.addProperty("mau", Bridge.round(t.getFloatOr("Health", 0)));
			r.addProperty("mauToiDa", Bridge.round(toiDa));
			r.addProperty("doi", t.getIntOr("foodLevel", 20));
			r.addProperty("chieu", t.getStringOr("Dimension", "minecraft:overworld"));
			var vt = t.getListOrEmpty("Pos");
			r.addProperty("x", (int) Math.floor(vt.getDoubleOr(0, 0)));
			r.addProperty("y", (int) Math.floor(vt.getDoubleOr(1, 0)));
			r.addProperty("z", (int) Math.floor(vt.getDoubleOr(2, 0)));
		}
		List<String> coDo = h.coDo();
		JsonArray khoang = new JsonArray();
		for (Object[] k : KHOANG) khoang.add(khoang(h, (String) k[0], (String) k[1], (int) k[2], coDo));
		long tr = coDo.stream().filter(o -> o.startsWith("trinkets.")).count();
		if (coTrinkets()) khoang.add(khoang(h, "trinkets", "Phụ kiện (Trinkets)", (int) tr, coDo));
		r.add("khoang", khoang);
		return r;
	}

	private JsonObject khoang(HoSo h, String ma, String ten, int soO, List<String> coDo) {
		JsonObject k = new JsonObject();
		k.addProperty("ma", ma);
		k.addProperty("ten", ten);
		k.addProperty("soO", soO);
		JsonArray ds = new JsonArray();
		coDo.stream().filter(o -> o.startsWith(ma + ".")).sorted(Comparator.comparingInt(o -> o.matches("(tay|tui|ender)\\.\\d+") ? Integer.parseInt(o.substring(o.indexOf('.') + 1)) : 0))
			.forEach(o -> ds.add(mon(h, o, h.lay(o))));
		k.add("o", ds);
		return k;
	}

	private static String maDo(ItemStack s) {
		return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
	}

	private JsonObject mon(HoSo h, String o, ItemStack s) {
		JsonObject m = new JsonObject();
		m.addProperty("o", o);
		m.addProperty("id", maDo(s));
		m.addProperty("ten", s.getHoverName().getString());
		m.addProperty("so", s.getCount());
		if (s.getMaxDamage() > 0) {
			JsonObject b = new JsonObject();
			b.addProperty("con", s.getMaxDamage() - s.getDamageValue());
			b.addProperty("max", s.getMaxDamage());
			m.add("doBen", b);
		} else {
			m.add("doBen", com.google.gson.JsonNull.INSTANCE);
		}
		JsonArray phep = new JsonArray();
		EnchantmentHelper.getEnchantmentsForCrafting(s).entrySet().forEach(e -> {
			JsonObject x = new JsonObject();
			x.addProperty("ten", e.getKey().value().description().getString());
			x.addProperty("cap", e.getIntValue());
			phep.add(x);
		});
		m.add("phep", phep);
		m.addProperty("hiem", s.getRarity().name().toLowerCase(java.util.Locale.ROOT));
		JsonArray dong = new JsonArray();
		try {
			s.getTooltipLines(Item.TooltipContext.of(server.overworld()), h.p, TooltipFlag.NORMAL).stream().skip(1).map(c -> c.getString())
				.filter(t -> !t.isBlank()).limit(12).forEach(dong::add);
		} catch (RuntimeException | NoClassDefFoundError e) {
			// mod vẽ mô tả bằng mã phía client: bỏ qua phần mô tả
		}
		m.add("dong", dong);
		List<ItemStack> ruot = new ArrayList<>();
		for (TypedDataComponent<?> c : s.getComponents()) {
			if (c.value() instanceof ContainerComponent cc) {
				try (Stream<ItemStack> ds = cc.itemCopies()) {
					ds.filter(x -> !x.isEmpty()).forEach(ruot::add);
				}
			}
		}
		if (ruot.isEmpty()) {
			m.add("ruot", com.google.gson.JsonNull.INSTANCE);
		} else {
			JsonArray ds = new JsonArray();
			ruot.forEach(x -> {
				JsonObject y = new JsonObject();
				y.addProperty("id", maDo(x));
				y.addProperty("ten", x.getHoverName().getString());
				y.addProperty("so", x.getCount());
				ds.add(y);
			});
			m.add("ruot", ds);
		}
		return m;
	}

	// ---------- Chuyển ----------
	private static JsonObject loi(String t) {
		JsonObject r = new JsonObject();
		r.addProperty("ok", false);
		r.addProperty("loi", t);
		return r;
	}

	/** Đóng rương, bàn chế tạo... đang mở để đồ trên con trỏ và trong bàn về túi trước khi đụng vào kho. */
	private static void dongMenu(HoSo h) {
		if (h.p == null) return;
		h.p.closeContainer();
		h.p.inventoryMenu.removed(h.p);
	}

	private static final String DANG_LUU = "Đang lưu thế giới, chờ vài giây rồi bấm lại.";

	JsonObject chuyen(String tu, String den, @Nullable List<String> chon, boolean xp) throws IOException {
		if (Backup.dangLuu) return loi(DANG_LUU);
		UUID a = uuid(tu), b = uuid(den);
		if (a.equals(b)) return loi("Người cho và người nhận là một.");
		if (dangVao(a) || dangVao(b)) return loi("Có người đang đăng nhập dở, chờ vài giây rồi bấm lại.");
		return chuyen(mo(a, server.getPlayerList().getPlayer(a)), mo(b, server.getPlayerList().getPlayer(b)), chon, xp);
	}

	JsonObject chuyen(HoSo a, HoSo b, @Nullable List<String> chon, boolean xp) throws IOException {
		dongMenu(a);
		dongMenu(b);
		List<String> coDo = a.coDo();
		List<String> ds = chon == null ? coDo : coDo.stream().filter(chon::contains).toList();
		if (ds.isEmpty() && !(xp && a.xp() > 0)) return loi("Không có gì để chuyển (ô đã trống?).");
		String ma = System.currentTimeMillis() + "-" + Long.toHexString(java.util.concurrent.ThreadLocalRandom.current().nextLong() >>> 40);
		JsonObject ban = new JsonObject();
		ban.addProperty("id", ma);
		ban.addProperty("luc", System.currentTimeMillis());
		ban.add("tu", nguoi(a));
		ban.add("den", nguoi(b));
		ban.addProperty("truocTu", chup(a));
		ban.addProperty("truocDen", chup(b));
		JsonArray daChuyen = new JsonArray();
		ban.add("mon", daChuyen);
		ban.addProperty("soMon", 0);
		ban.addProperty("xp", 0);
		ban.addProperty("daHoan", false);
		ghiBan(ban); // chụp trước khi đụng vào đồ: ghi không được thì dừng, chưa mất gì

		Anh cuA = anh(a), cuB = anh(b);
		try {
			return chuyen(a, b, ds, xp, ban, daChuyen);
		} catch (IOException | RuntimeException e) { // hỏng giữa chừng: cả hai về như cũ, bỏ bản lưu
			traLai(a, cuA);
			traLai(b, cuB);
			Files.deleteIfExists(thuMuc().resolve(ma + ".json"));
			throw e;
		}
	}

	/** Ảnh trong bộ nhớ để trả lại khi hỏng giữa chừng. */
	private record Anh(java.util.Map<String, ItemStack> o, int xp) {}

	private static Anh anh(HoSo h) {
		java.util.Map<String, ItemStack> m = new java.util.LinkedHashMap<>();
		for (String o : h.coDo()) m.put(o, h.lay(o).copy());
		return new Anh(m, h.xp());
	}

	private static void traLai(HoSo h, Anh x) {
		try {
			for (String o : h.coDo()) if (!x.o.containsKey(o)) h.dat(o, ItemStack.EMPTY);
			x.o.forEach(h::dat);
			h.datXp(x.xp);
			h.luu();
		} catch (IOException | RuntimeException e) {
			Bridge.LOG.error("[Kho] khong tra lai duoc do cua {}", h.ten, e);
		}
	}

	private JsonObject chuyen(HoSo a, HoSo b, List<String> ds, boolean xp, JsonObject ban, JsonArray daChuyen) throws IOException {
		String ma = ban.get("id").getAsString();
		int soMon = 0, conLai = 0;
		for (String o : ds) {
			ItemStack s = a.lay(o);
			ItemStack goc = s.copy();
			int con = s.getCount();
			List<String> noi = noiNhan(o);
			// ô đúng chỗ (giáp, tay phụ, phụ kiện) trước, rồi gộp vào chồng sẵn có, rồi ô trống
			String rieng = noi.isEmpty() || o.startsWith("tay.") || o.startsWith("tui.") || o.startsWith("ender.") ? null : o;
			if (rieng != null && b.trong(rieng)) con = bo(b, rieng, goc, con, daChuyen);
			for (String d : noi) {
				if (con == 0) break;
				ItemStack x = b.lay(d);
				if (!x.isEmpty() && ItemStack.isSameItemSameComponents(x, goc) && x.getCount() < x.getMaxStackSize()) con = bo(b, d, goc, con, daChuyen);
			}
			for (String d : noi) {
				if (con == 0) break;
				if (b.trong(d)) con = bo(b, d, goc, con, daChuyen);
			}
			if (con < goc.getCount()) {
				soMon++;
				a.dat(o, con == 0 ? ItemStack.EMPTY : goc.copyWithCount(con));
			}
			if (con > 0) conLai++;
		}
		if (xp) {
			int diem = a.xp();
			if (diem > 0) {
				b.datXp((int) Math.min(Integer.MAX_VALUE, (long) b.xp() + diem));
				a.datXp(0);
				ban.addProperty("xp", diem);
			}
		}
		ban.addProperty("soMon", soMon);
		ghiBan(ban);
		a.luu();
		b.luu();
		Bridge.LOG.info("[Kho] chuyen {} -> {}: {} mon, con lai {}, xp {}, ban luu {}", a.ten, b.ten, soMon, conLai, ban.get("xp").getAsInt(), ma);
		JsonObject r = new JsonObject();
		r.addProperty("ok", true);
		r.addProperty("soMon", soMon);
		r.addProperty("conLai", conLai);
		r.addProperty("banLuu", ma);
		return r;
	}

	/** Các ô của người nhận được phép chứa đồ lấy từ ô này. */
	private static List<String> noiNhan(String o) {
		List<String> ds = new ArrayList<>();
		if (o.startsWith("giap.") || o.startsWith("phu.") || o.startsWith("trinkets.")) ds.add(o);
		if (o.startsWith("ender.")) for (int i = 0; i < 27; i++) ds.add("ender." + i);
		// ô túi trước, thanh tay sau; đồ từ thanh tay thì ưu tiên thanh tay
		if (o.startsWith("tay.")) for (int i = 0; i < 36; i++) ds.add((i < 9 ? "tay." : "tui.") + i);
		else {
			for (int i = 9; i < 36; i++) ds.add("tui." + i);
			for (int i = 0; i < 9; i++) ds.add("tay." + i);
		}
		return ds;
	}

	/** Bỏ vào ô d được bao nhiêu thì bỏ; trả số còn lại. */
	private int bo(HoSo b, String d, ItemStack mau, int con, JsonArray daChuyen) {
		ItemStack x = b.lay(d);
		int co = x.getCount();
		int toiDa = d.startsWith("giap.") || d.startsWith("trinkets.") ? 1 : mau.getMaxStackSize();
		int them = Math.min(con, toiDa - co);
		if (them <= 0) return con;
		b.dat(d, mau.copyWithCount(co + them));
		JsonObject m = new JsonObject();
		m.addProperty("den", d);
		m.addProperty("so", them);
		m.addProperty("mon", ItemStack.CODEC.encodeStart(ops, mau).getOrThrow().toString());
		daChuyen.add(m);
		return con - them;
	}

	private static JsonObject nguoi(HoSo h) {
		JsonObject o = new JsonObject();
		o.addProperty("id", h.id.toString());
		o.addProperty("ten", h.ten);
		return o;
	}

	/** Ảnh chụp mọi ô và kinh nghiệm (SNBT), để cứu bằng tay khi cần. */
	private String chup(HoSo h) {
		CompoundTag t = new CompoundTag();
		for (String o : h.coDo()) ItemStack.CODEC.encodeStart(ops, h.lay(o)).result().ifPresent(x -> t.put(o, x));
		t.putInt("xp", h.xp());
		return t.toString();
	}

	// ---------- Bản lưu ----------
	private Path thuMuc() {
		return server.getWorldPath(LevelResource.ROOT).resolve("quantri/kho-luu");
	}

	private void ghiBan(JsonObject ban) throws IOException {
		Files.createDirectories(thuMuc());
		Path tam = thuMuc().resolve("ghi.tmp");
		Files.writeString(tam, ban.toString());
		Files.move(tam, thuMuc().resolve(ban.get("id").getAsString() + ".json"), StandardCopyOption.REPLACE_EXISTING);
		List<Path> cu = dsBan();
		for (int i = GIU; i < cu.size(); i++) Files.delete(cu.get(i));
	}

	/** Mới nhất trước. */
	private List<Path> dsBan() throws IOException {
		if (!Files.isDirectory(thuMuc())) return List.of();
		try (Stream<Path> f = Files.list(thuMuc())) {
			return f.filter(x -> x.getFileName().toString().endsWith(".json")).sorted(Comparator.comparing((Path x) -> x.getFileName().toString()).reversed()).toList();
		}
	}

	JsonObject banLuu() throws IOException {
		JsonArray ds = new JsonArray();
		for (Path f : dsBan()) {
			try {
				JsonObject b = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
				for (String k : List.of("truocTu", "truocDen", "mon", "xp")) b.remove(k);
				ds.add(b);
			} catch (Exception e) {
				Bridge.LOG.warn("[Kho] ban luu hong {}: {}", f.getFileName(), e.toString());
			}
		}
		JsonObject r = new JsonObject();
		r.add("ds", ds);
		return r;
	}

	JsonObject hoanTac(String ma) throws IOException {
		if (Backup.dangLuu) return loi(DANG_LUU);
		if (!ma.matches("\\d{1,19}-[0-9a-f]{1,16}")) return loi("Mã bản lưu không hợp lệ.");
		Path f = thuMuc().resolve(ma + ".json");
		if (!Files.exists(f)) return loi("Không còn bản lưu này (chỉ giữ " + GIU + " bản gần nhất).");
		JsonObject ban = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
		UUID a = uuid(ban.getAsJsonObject("tu").get("id").getAsString()), b = uuid(ban.getAsJsonObject("den").get("id").getAsString());
		if (dangVao(a) || dangVao(b)) return loi("Có người đang đăng nhập dở, chờ vài giây rồi bấm lại.");
		return hoanTac(ban, mo(a, server.getPlayerList().getPlayer(a)), mo(b, server.getPlayerList().getPlayer(b)));
	}

	/** Lấy lại đúng những món đã chuyển. Thiếu một món là không làm gì cả, nên không bao giờ nhân đôi hay mất đồ. */
	JsonObject hoanTac(JsonObject ban, HoSo tu, HoSo den) throws IOException {
		if (ban.get("daHoan").getAsBoolean()) return loi("Bản này đã hoàn tác rồi.");
		dongMenu(tu);
		dongMenu(den);
		// gom theo loại món
		Map<String, Integer> can = new LinkedHashMap<>();
		for (JsonElement e : ban.getAsJsonArray("mon")) can.merge(e.getAsJsonObject().get("mon").getAsString(), e.getAsJsonObject().get("so").getAsInt(), Integer::sum);
		List<String> cuaDen = den.coDo();
		Map<String, Integer> lay = new LinkedHashMap<>(); // ô của người nhận -> số lấy
		List<Object[]> tra = new ArrayList<>(); // {món, số}
		for (var c : can.entrySet()) {
			ItemStack mau;
			try {
				mau = ItemStack.CODEC.parse(ops, net.minecraft.nbt.TagParser.parseCompoundFully(c.getKey())).getOrThrow();
			} catch (Exception e) {
				return loi("Bản lưu có món không còn đọc được: " + e.getMessage());
			}
			int con = c.getValue();
			// ô đã nhận trước, rồi mới tới ô khác có cùng món
			List<String> thu = new ArrayList<>();
			for (JsonElement e : ban.getAsJsonArray("mon")) if (e.getAsJsonObject().get("mon").getAsString().equals(c.getKey())) thu.add(e.getAsJsonObject().get("den").getAsString());
			thu.addAll(cuaDen);
			for (String o : thu) {
				if (con == 0) break;
				ItemStack x = den.lay(o);
				if (x.isEmpty() || !ItemStack.isSameItemSameComponents(x, mau)) continue;
				int n = Math.min(con, x.getCount() - lay.getOrDefault(o, 0));
				if (n <= 0) continue;
				lay.merge(o, n, Integer::sum);
				con -= n;
			}
			if (con > 0) return loi(den.ten + " đã dùng, cất đi hoặc làm thay đổi đồ sau lần chuyển (thiếu " + con + " × " + mau.getHoverName().getString() + "), hoàn tác không còn an toàn.");
			tra.add(new Object[] {mau, c.getValue()});
		}
		int xp = ban.get("xp").getAsInt();
		if (xp > den.xp()) return loi(den.ten + " đã tiêu bớt kinh nghiệm sau lần chuyển, hoàn tác không còn an toàn.");
		// người cho phải còn đủ ô trống: tính trước, không đủ thì thôi
		List<String> noi = new ArrayList<>();
		for (String s : GIAP) noi.add("giap." + s);
		noi.add("phu.offhand");
		for (int i = 0; i < 36; i++) noi.add((i < 9 ? "tay." : "tui.") + i);
		for (int i = 0; i < 27; i++) noi.add("ender." + i);
		// ưu tiên trả về đúng chỗ cũ
		CompoundTag cu;
		try {
			cu = net.minecraft.nbt.TagParser.parseCompoundFully(ban.get("truocTu").getAsString());
		} catch (Exception e) {
			cu = new CompoundTag();
		}
		Map<String, ItemStack> dat = new LinkedHashMap<>();
		for (Object[] t : tra) {
			ItemStack mau = (ItemStack) t[0];
			int con = (int) t[1];
			List<String> thu = new ArrayList<>();
			// ô cũ chỉ đầy lại đúng số trước khi chuyển, để hai chồng giống nhau không bị dồn làm một
			Map<String, Integer> truoc = new LinkedHashMap<>();
			for (String o : cu.keySet()) {
				if (o.equals("xp")) continue;
				ItemStack.CODEC.parse(ops, cu.get(o)).result().filter(x -> ItemStack.isSameItemSameComponents(x, mau)).ifPresent(x -> truoc.put(o, x.getCount()));
			}
			thu.addAll(truoc.keySet());
			int soCu = thu.size(), thuTu = 0;
			thu.addAll(noi.stream().filter(o -> !o.startsWith("giap.") && !o.startsWith("phu.")).toList());
			for (String o : thu) {
				if (con == 0) break;
				ItemStack x = dat.getOrDefault(o, tu.lay(o));
				boolean giap = o.startsWith("giap.") || o.startsWith("trinkets.");
				int toiDa = thuTu++ < soCu ? truoc.get(o) : giap ? 1 : mau.getMaxStackSize();
				if (x.isEmpty() ? !tu.trong(o) : !ItemStack.isSameItemSameComponents(x, mau)) continue;
				int n = Math.min(con, toiDa - x.getCount());
				if (n <= 0) continue;
				dat.put(o, mau.copyWithCount(x.getCount() + n));
				con -= n;
			}
			if (con > 0) return loi(tu.ten + " không còn đủ chỗ trống để nhận lại đồ.");
		}
		Anh cuTu = anh(tu), cuDen = anh(den);
		try {
			lay.forEach((o, n) -> den.dat(o, den.lay(o).getCount() == n ? ItemStack.EMPTY : den.lay(o).copyWithCount(den.lay(o).getCount() - n)));
			dat.forEach(tu::dat);
			if (xp > 0) {
				den.datXp(den.xp() - xp);
				tu.datXp(tu.xp() + xp);
			}
			ban.addProperty("daHoan", true);
			ghiBan(ban);
			den.luu();
			tu.luu();
		} catch (IOException | RuntimeException e) {
			traLai(den, cuDen);
			traLai(tu, cuTu);
			ban.addProperty("daHoan", false);
			ghiBan(ban);
			throw e;
		}
		Bridge.LOG.info("[Kho] hoan tac {}: {} <- {}", ban.get("id").getAsString(), tu.ten, den.ten);
		JsonObject r = new JsonObject();
		r.addProperty("ok", true);
		return r;
	}
}
