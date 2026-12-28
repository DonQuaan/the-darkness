package dqcosu;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dqchung.CongTac;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.ChunkPos;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Thực thể của hố và hòm: dựng, gỡ, dọn mồ côi. Không đổi khối nào. */
final class VatSu {
	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");
	/** Thẻ của mọi thực thể Cổ Sử. */
	static final String THE = "dqcosu.vat";
	private static final String SANG = "brightness:{sky:15,block:15}";
	private static final String XOAY = "left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]";
	/** Mảng sỏi lạ dẹt trên mặt đất. */
	private static final String DAT = "{block_state:{id:\"minecraft:suspicious_gravel\"},transformation:{" + XOAY + ",translation:[-0.5f,0f,-0.5f],scale:[1f,0.1f,1f]}," + SANG + "}";
	private static final String RUONG = "{block_state:{id:\"minecraft:chest\"},transformation:{" + XOAY + ",translation:[-0.4f,0f,-0.4f],scale:[0.8f,0.8f,0.8f]}," + SANG + "}";

	/** Một bộ đang dựng: {khối, chữ, ô chạm}; ô chạm null khi hố đã khai hết. */
	private record Bo(BlockPos cho, String chu, UUID[] id) {}

	/** Khoá "h:" + id di tích, "o:" + mã vụ. Không lưu: qua lần tắt mở thì thực thể cũ là mồ côi và bị xoá. */
	private static final Map<String, Bo> BO = new LinkedHashMap<>();
	private static final Set<UUID> CUA_SO = new HashSet<>();
	private static final List<Entity> MO_COI = new ArrayList<>();

	private VatSu() {}

	static void dangKy() {
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			if (e.entityTags().contains(THE) && !CUA_SO.contains(e.getUUID())) MO_COI.add(e);
		});
		// dọn cả khi hệ tắt
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (MO_COI.isEmpty()) return;
			MO_COI.forEach(Entity::discard);
			MO_COI.clear();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			BO.clear();
			CUA_SO.clear();
			MO_COI.clear();
		});
	}

	/** Gọi mỗi nhịp khi hệ bật và sổ lành. */
	static void tick(MinecraftServer s) {
		if (s.getTickCount() % 20 == 0) soat(s.overworld());
	}

	/** Dựng khi có người trong dungHo khối, gỡ khi mọi người cách hơn goHo khối (tính theo mặt bằng). */
	static void soat(ServerLevel w) {
		Set<String> song = new HashSet<>();
		List<ServerPlayer> ai = w.players().stream().filter(p -> !p.isSpectator()).toList();
		for (SoSu.DiTich d : SoSu.so.di.values()) {
			if (SoSu.vuCua(d).stream().allMatch(v -> SoSu.mauO(v, d).isEmpty())) continue;
			String k = "h:" + d.id;
			song.add(k);
			// chưa có chỗ hố thì đo tới hộp công trình
			BlockPos p = d.hoKhai;
			double gan = p == null ? gan(ai, d.hop[0], d.hop[2], d.hop[3], d.hop[5]) : gan(ai, p.getX(), p.getZ(), p.getX(), p.getZ());
			if (gan > CauHinh.goHo) {
				go(k);
			} else if (gan <= CauHinh.dungHo || BO.containsKey(k)) {
				dungHo(w, k, d);
			}
		}
		for (SoSu.Vu v : SoSu.so.vu) {
			BlockPos p = v.hom;
			if (v.tt != SoSu.TrangThai.LUAN || p == null) continue;
			String k = "o:" + v.ma;
			song.add(k);
			double gan = gan(ai, p.getX(), p.getZ(), p.getX(), p.getZ());
			if (gan > CauHinh.goHo) {
				go(k);
			} else if (gan <= CauHinh.dungHo && !con(w, k, p, "Hòm cổ")) {
				dung(w, k, p, "Hòm cổ", RUONG, 1.2, true);
			}
		}
		for (String k : List.copyOf(BO.keySet())) if (!song.contains(k)) go(k);
	}

	/** Khoảng cách mặt bằng từ người gần nhất tới hình chữ nhật (tính theo tâm khối). */
	private static double gan(List<ServerPlayer> ai, int x1, int z1, int x2, int z2) {
		double gan = Double.MAX_VALUE;
		for (ServerPlayer p : ai) {
			double dx = Math.max(Math.max(x1 + 0.5 - p.getX(), p.getX() - x2 - 0.5), 0);
			double dz = Math.max(Math.max(z1 + 0.5 - p.getZ(), p.getZ() - z2 - 0.5), 0);
			gan = Math.min(gan, Math.hypot(dx, dz));
		}
		return gan;
	}

	private static void dungHo(ServerLevel w, String k, SoSu.DiTich d) {
		int lop = HoKhai.lopQuet(d);
		String chu = lop > 0 ? "Hố khai · còn " + lop + " lớp" : "Đã khai hết";
		if (d.hoKhai != null && con(w, k, d.hoKhai, chu)) return;
		BlockPos p = HoKhai.cho(w, d);
		if (p != null) dung(w, k, p, chu, DAT, 1.0, lop > 0);
	}

	/** Bộ này còn đủ, đúng chỗ, đúng chữ. */
	private static boolean con(ServerLevel w, String k, BlockPos p, String chu) {
		Bo b = BO.get(k);
		if (b == null || !b.cho().equals(p) || !b.chu().equals(chu)) return false;
		for (UUID u : b.id()) if (u != null && w.getEntity(u) == null) return false;
		return true;
	}

	private static void dung(ServerLevel w, String k, BlockPos p, String chu, String khoi, double caoChu, boolean cham) {
		go(k);
		// chưa nạp xong thực thể mà dựng thì dễ thành hai bộ chồng nhau
		if (!w.areEntitiesLoaded(ChunkPos.pack(p)) || !w.isPositionEntityTicking(p)) return;
		UUID[] id = {UUID.randomUUID(), UUID.randomUUID(), cham ? UUID.randomUUID() : null};
		// ghi sổ TRƯỚC khi thêm, để ENTITY_LOAD không coi là mồ côi
		BO.put(k, new Bo(p.immutable(), chu, id));
		for (UUID u : id) if (u != null) CUA_SO.add(u);
		var ops = w.registryAccess().createSerializationContext(NbtOps.INSTANCE);
		boolean du = them(w, p, id[0], 0, EntityTypes.BLOCK_DISPLAY, khoi, t -> {});
		du &= them(w, p, id[1], caoChu, EntityTypes.TEXT_DISPLAY, "{billboard:\"center\"," + SANG + "}",
			t -> t.put("text", ComponentSerialization.CODEC.encodeStart(ops, Component.literal(chu)).getOrThrow()));
		if (cham) du &= them(w, p, id[2], 0, EntityTypes.INTERACTION, "{width:1.2f,height:1f,response:1b}", t -> {});
		if (!du) {
			LOG.error("[CoSu] khong them duoc thuc the {}", k.charAt(0) == 'h' ? "ho khai" : "hom");
			go(k);
		}
	}

	private static boolean them(ServerLevel w, BlockPos p, UUID id, double cao, EntityType<?> loai, String snbt, Consumer<CompoundTag> nap) {
		CompoundTag tag;
		try {
			tag = TagParser.parseCompoundFully(snbt);
		} catch (CommandSyntaxException x) {
			throw new IllegalStateException(snbt, x);
		}
		nap.accept(tag);
		Entity e = EntityType.loadEntityRecursive(loai, tag, w, EntitySpawnReason.COMMAND, x -> x);
		if (e == null) return false;
		e.setUUID(id);
		e.snapTo(p.getX() + 0.5, p.getY() + cao, p.getZ() + 0.5, 0, 0);
		e.addTag(THE);
		return w.addFreshEntity(e);
	}

	private static void go(String k) {
		Bo b = BO.remove(k);
		if (b == null) return;
		MinecraftServer s = DqCoSu.may;
		for (UUID u : b.id()) {
			if (u == null) continue;
			CUA_SO.remove(u);
			// chunk đã dỡ thì không thấy ở đây; nạp lại sẽ bị xoá như mồ côi
			Entity e = s == null ? null : s.overworld().getEntity(u);
			if (e != null) e.discard();
		}
	}

	static void goHet() {
		for (String k : List.copyOf(BO.keySet())) go(k);
	}

	/** Thực thể đang ghi sổ của một khoá: {khối, chữ, ô chạm} (bài thử). */
	static UUID @Nullable [] cua(String k) {
		Bo b = BO.get(k);
		return b == null ? null : b.id().clone();
	}

	static int soBo() {
		return BO.size();
	}

	/** Người chơi bấm tay chính vào một thực thể; true = của hệ, đã xử lý. */
	static boolean cham(ServerPlayer p, Entity e) {
		if (!CongTac.bat("cosu") || SoSu.so.ngung || !e.entityTags().contains(THE)) return false;
		for (var x : BO.entrySet()) {
			if (!e.getUUID().equals(x.getValue().id()[2])) continue;
			String k = x.getKey(), ma = k.substring(2);
			if (k.startsWith("h:")) {
				SoSu.DiTich d = SoSu.so.di.get(ma);
				if (d != null) HoKhai.bam(p, d);
			} else {
				SoSu.Vu v = SoSu.vu(ma);
				if (v != null && !Hom.mo(p, v)) p.sendOverlayMessage(Component.literal("Lúc này bạn chưa mở được."));
			}
			return true;
		}
		return false;
	}
}
