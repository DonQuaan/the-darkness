package dqmaiam;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dqchung.CongTac;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import org.jspecify.annotations.Nullable;

/** Thực thể: dựng, gỡ, dọn mồ côi; chữ nổi và món nổi trên lò. */
final class Vat {
	/** Thẻ của mọi thực thể do Mái Ấm dựng. */
	static final String THE = "dqmaiam.vat";
	/** Vai của thực thể quanh một lò: chữ nổi, món nổi, khách lạ. Mỗi lò mỗi vai tối đa một thực thể. */
	static final String CHU = "chu", MON = "mon", KHACH = "khach";
	private static final double DUNG = 32, GO = 48, DOC = 24;
	private static final int DOI_GIAY = 10;

	/** Chữ và món đang hiện ở một lò. Chỉ nằm trong RAM. */
	private static final class Hien {
		int x, y, z, giay, thu;
		@Nullable String chu, mon;
	}

	private static final Map<Integer, Hien> HIEN = new HashMap<>();
	/** Mọi UUID đã dựng: lò bị xoá khỏi sổ rồi vẫn gỡ được. */
	private static final Set<UUID> DA_DUNG = new HashSet<>();
	private static final List<Entity> MO_COI = new ArrayList<>();

	private Vat() {}

	static void dangKy() {
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			if (e.entityTags().contains(THE) && !trongSo(e.getUUID())) MO_COI.add(e);
		});
		// vật mồ côi phải dọn cả khi hệ đang tắt; soát sổ lại lúc này vì chunk có thể nạp trước khi sổ mở
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (MO_COI.isEmpty()) return;
			for (Entity e : MO_COI) if (!trongSo(e.getUUID())) e.discard();
			MO_COI.clear();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			HIEN.clear();
			DA_DUNG.clear();
			MO_COI.clear();
		});
	}

	private static boolean trongSo(UUID u) {
		for (SoNha.Lo l : SoNha.so.lo.values()) if (l.vat.containsValue(u)) return true;
		return false;
	}

	static void tick(MinecraftServer s) {
		if (!CongTac.bat("maiam")) return;
		if (s.getTickCount() % 20 == 0) soat(s);
	}

	/** Việc mỗi giây: dựng khi có người trong 32 khối, gỡ khi mọi người cách hơn 48, đổi món 10 giây một lần. */
	static void soat(MinecraftServer s) {
		ServerLevel w = s.overworld();
		// lò đã bị bỏ khỏi sổ
		for (Integer id : List.copyOf(HIEN.keySet())) {
			if (SoNha.so.lo.containsKey(id)) continue;
			HIEN.remove(id);
			for (UUID u : List.copyOf(DA_DUNG)) if (!trongSo(u)) bo(w, u);
		}
		for (SoNha.Lo l : SoNha.so.lo.values()) soat(w, l);
	}

	private static void soat(ServerLevel w, SoNha.Lo l) {
		double min = Double.MAX_VALUE;
		for (ServerPlayer p : w.players()) {
			if (!p.isSpectator()) min = Math.min(min, p.distanceToSqr(l.x + 0.5, l.y, l.z + 0.5));
		}
		Hien h = HIEN.get(l.id);
		boolean doiCho = h != null && (h.x != l.x || h.y != l.y || h.z != l.z);
		if (l.chu == null || min > GO * GO || doiCho) {
			go(l, CHU);
			go(l, MON);
			HIEN.remove(l.id);
			if (!doiCho) return;
			h = null;
		}
		if (h == null) {
			if (l.chu == null || min > DUNG * DUNG) return;
			h = new Hien();
			h.x = l.x;
			h.y = l.y;
			h.z = l.z;
			HIEN.put(l.id, h);
		}
		h.giay += DqMaiAm.heSoThu;
		boolean doi = h.giay >= DOI_GIAY && min <= DOC * DOC;
		if (doi) {
			h.giay = 0;
			h.thu++;
		}
		List<SoNha.Khoe> khoe = MonKhoe.cuaNha(l);
		List<MonKhoe.KyVat> ky = new ArrayList<>();
		MonKhoe.KY_VAT.forEach((ma, k) -> {
			if (l.khach.getOrDefault(ma, 0) >= 3) ky.add(k);
		});
		int n = khoe.size() + ky.size(), i = n == 0 ? 0 : Math.floorMod(h.thu, n);
		SoNha.O chu = SoNha.so.o.get(l.chu);
		String ten = MonKhoe.sach(l.ten, 40);
		String dong = !ten.isEmpty() ? ten : "Nhà của " + (chu == null ? "ai đó" : MonKhoe.sach(chu.ten(), 40));
		ItemStack mon = ItemStack.EMPTY;
		String khoaMon = "";
		if (n > 0 && i < khoe.size()) {
			SoNha.Khoe k = khoe.get(i);
			mon = MonKhoe.monHien(k, w.registryAccess());
			khoaMon = k.mon() + k.tp();
			dong += "\n" + MonKhoe.tenMon(k) + " · " + MonKhoe.sach(k.ten(), 40);
		} else if (n > 0) {
			MonKhoe.KyVat k = ky.get(i - khoe.size());
			mon = new ItemStack(k.hinh());
			khoaMon = "ky:" + k.khach();
			dong += "\nKỷ vật của " + k.khach();
		}
		if (cua(l, CHU) == null) h.chu = null;
		if (cua(l, MON) == null) h.mon = null;
		// đang hiện thì chỉ đổi ở mốc 10 giây; món đầu tiên vừa có thì chữ hiện tên cùng lúc
		boolean monDau = h.mon == null && !mon.isEmpty();
		if (h.chu == null || (doi || monDau) && !h.chu.equals(dong)) h.chu = dungChu(w, l, dong) ? dong : null;
		if (h.mon == null || doi && !Objects.equals(h.mon, khoaMon)) {
			go(l, MON);
			h.mon = !mon.isEmpty() && dungMon(w, l, mon) ? khoaMon : null;
		}
	}

	private static boolean dungChu(ServerLevel w, SoNha.Lo l, String dong) {
		go(l, CHU);
		var ops = w.registryAccess().createSerializationContext(NbtOps.INSTANCE);
		return dung(w, l, CHU, x -> hienThi(x, l, EntityTypes.TEXT_DISPLAY, 2.3, "{billboard:\"center\"}",
			tag -> tag.put("text", ComponentSerialization.CODEC.encodeStart(ops, Component.literal(dong)).getOrThrow()))) != null;
	}

	private static boolean dungMon(ServerLevel w, SoNha.Lo l, ItemStack mon) {
		var ops = w.registryAccess().createSerializationContext(NbtOps.INSTANCE);
		return dung(w, l, MON, x -> hienThi(x, l, EntityTypes.ITEM_DISPLAY, 1.8,
			"{billboard:\"vertical\",item_display:\"ground\",transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[1f,1f,1f]}}",
			tag -> tag.put("item", ItemStack.CODEC.encodeStart(ops, mon).getOrThrow()))) != null;
	}

	/** Chữ của người chơi chỉ đi vào qua codec (nap), không bao giờ nối vào chuỗi SNBT. */
	private static @Nullable Entity hienThi(ServerLevel w, SoNha.Lo l, EntityType<?> loai, double cao, String snbt, Consumer<CompoundTag> nap) {
		CompoundTag tag;
		try {
			tag = TagParser.parseCompoundFully(snbt);
		} catch (CommandSyntaxException x) {
			throw new IllegalStateException(snbt, x);
		}
		nap.accept(tag);
		Entity e = EntityType.loadEntityRecursive(loai, tag, w, EntitySpawnReason.COMMAND, x -> x);
		if (e != null) e.snapTo(l.x + 0.5, l.y + cao, l.z + 0.5, 0, 0);
		return e;
	}

	static void goHet() {
		for (SoNha.Lo l : SoNha.so.lo.values()) {
			for (String vai : List.copyOf(l.vat.keySet())) go(l, vai);
		}
		MinecraftServer s = DqMaiAm.may;
		if (s != null) for (UUID u : List.copyOf(DA_DUNG)) bo(s.overworld(), u);
		HIEN.clear();
	}

	private static boolean nap(ServerLevel w, net.minecraft.core.BlockPos p) {
		return w.areEntitiesLoaded(ChunkPos.pack(p)) && w.isPositionEntityTicking(p);
	}

	/**
	 * Dựng thực thể thuộc lò l với vai đã cho: gắn thẻ {@link #THE}, ghi UUID vào sổ TRƯỚC khi thêm vào thế giới.
	 * tao trả thực thể đã đặt chỗ và dữ liệu nhưng CHƯA thêm vào thế giới (được trả null).
	 * Trả null khi chưa dựng được: hệ tắt, sổ ngưng, chỗ chưa nạp hay chưa chạy thực thể, hoặc vai này đang có thực thể sống.
	 */
	static @Nullable Entity dung(ServerLevel w, SoNha.Lo l, String vai, Function<ServerLevel, Entity> tao) {
		if (!CongTac.bat("maiam") || SoNha.so.ngung || SoNha.so.lo.get(l.id) != l || !nap(w, l.cho()) || cua(l, vai) != null) return null;
		Entity e = tao.apply(w);
		if (e == null || !nap(w, e.blockPosition())) return null;
		e.addTag(THE);
		l.vat.put(vai, e.getUUID());
		DA_DUNG.add(e.getUUID());
		if (w.addFreshEntity(e)) return e;
		l.vat.remove(vai);
		DA_DUNG.remove(e.getUUID());
		return null;
	}

	/** Thực thể đang sống của vai này ở lò l; null nếu không có hoặc chỗ đó chưa nạp. */
	static @Nullable Entity cua(SoNha.Lo l, String vai) {
		UUID u = l.vat.get(vai);
		MinecraftServer s = DqMaiAm.may;
		if (u == null || s == null) return null;
		Entity e = s.overworld().getEntity(u);
		return e == null || !e.isAlive() ? null : e;
	}

	/** Gỡ thực thể của vai này ở lò l và xoá khỏi sổ. Không có thì thôi. */
	static void go(SoNha.Lo l, String vai) {
		UUID u = l.vat.remove(vai);
		MinecraftServer s = DqMaiAm.may;
		if (u != null && s != null) bo(s.overworld(), u);
	}

	/** Chunk đã dỡ thì không thấy ở đây; nạp lại sẽ bị xoá như mồ côi. */
	private static void bo(ServerLevel w, UUID u) {
		DA_DUNG.remove(u);
		Entity e = w.getEntity(u);
		if (e != null) e.discard();
	}

	/** Lò mà thực thể e đang đóng vai này; null nếu e không phải vật của Mái Ấm với vai đó. */
	static SoNha.@Nullable Lo loCua(Entity e, String vai) {
		if (!e.entityTags().contains(THE)) return null;
		for (SoNha.Lo l : SoNha.so.lo.values()) if (e.getUUID().equals(l.vat.get(vai))) return l;
		return null;
	}
}
