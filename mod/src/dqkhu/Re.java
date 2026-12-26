package dqkhu;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dqboss.BossApi;
import dqchung.CongTac;
import dqchung.DemMs;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quantri.VungBaoVe;

/** Rễ trong ô: chọn chỗ, dựng, gỡ, bấm. */
final class Re {
	/** Thẻ của mọi thực thể Rễ. */
	static final String THE = "dqkhu.vat";
	static final int DOI_TOI_DA = 16;
	private static final int LE_O = 48;
	private static final int THU_TRANH_BIEN = 32;
	private static final Logger LOG = LoggerFactory.getLogger("dqkhu");

	private record Khoa(BanCo.O o, int i) {}

	interface Nha {
		@Nullable String gan(ServerLevel w, BlockPos p, int r);
	}

	interface Vung {
		boolean gan(Level w, BlockPos p, int le);
	}

	/** Người chơi bấm chuột phải vào một Rễ. Lát sau (Chiến, Tĩnh, Cống, màn hình) nối vào đây. */
	interface Bam {
		void bam(ServerPlayer p, BanCo.O o, int i);
	}

	static Bam bam = (p, o, i) -> {};
	/** Nguồn kiểm nhà và vùng bảo vệ; bài thử thay được. Hộp máy, công trình lấy ở BanCo. */
	static Nha ganNha = BossApi::ganNha;
	static Vung vungGan = VungBaoVe::gan;

	/** Sổ thực thể đang dựng: {khối, chữ, chạm}. Không lưu: qua lần tắt mở thì thực thể cũ là mồ côi và bị xoá. */
	private static final Map<Khoa, UUID[]> BO = new LinkedHashMap<>();
	private static final Set<UUID> CUA_SO = new HashSet<>();
	private static final List<Entity> MO_COI = new ArrayList<>();

	private Re() {}

	static void dangKy() {
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			if (e.entityTags().contains(THE) && !CUA_SO.contains(e.getUUID())) MO_COI.add(e);
		});
		ServerTickEvents.END_SERVER_TICK.register(Re::nhip);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> goHet());
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			BO.clear();
			CUA_SO.clear();
			MO_COI.clear();
		});
		UseEntityCallback.EVENT.register((ai, w, tay, e, hit) -> ai instanceof ServerPlayer p && tay == InteractionHand.MAIN_HAND && !p.isSpectator() && cham(p, e)
			? InteractionResult.SUCCESS : InteractionResult.PASS);
	}

	/** Mọi Rễ của ô đã xong mà chưa hạ Thủ Khu: chỗ Rễ cuối là ổ Thủ Khu, vẫn bấm được. */
	static boolean oThuKhu(BanCo.OSo os, int i) {
		return !os.thu && os.sang.isEmpty() && i == os.cuoi && i >= 0 && i < os.re.size() && os.re.stream().allMatch(r -> r.xong);
	}

	/** Thực thể của hệ khác trong gói mang thẻ THE: ghi vào sổ để không bị dọn như mồ côi. */
	static void giu(UUID u) {
		CUA_SO.add(u);
	}

	static void bo(UUID u) {
		CUA_SO.remove(u);
	}

	/** Chỗ đứng của Rễ, y tính lần đầu khi chunk đã nạp; chưa nạp thì null. Không ép nạp. */
	static @Nullable BlockPos datCho(ServerLevel w, BanCo.O o, int i) {
		BanCo.ReSo r = re(o, i);
		if (r == null || w.getChunkSource().getChunkNow(r.x >> 4, r.z >> 4) == null) return null;
		if (r.y == BanCo.CHUA_Y) r.y = w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, r.x, r.z);
		return new BlockPos(r.x, r.y, r.z);
	}

	/** Chỗ này có xa nhà, vùng bảo vệ, máy và công trình không. */
	static boolean kiemCho(ServerLevel w, BlockPos p) {
		int le = CauHinh.tranhNha;
		if (ganNha.gan(w, p, le) != null || vungGan.gan(w, p, le)) return false;
		String chieu = w.dimension().identifier().toString();
		for (var ds : List.of(BanCo.hopMay.apply(chieu), BanCo.hopCongTrinh.apply(chieu))) {
			for (int[] h : ds) {
				if (p.getX() >= h[0] - le && p.getX() <= h[3] + le && p.getZ() >= h[2] - le && p.getZ() <= h[5] + le) return false;
			}
		}
		return true;
	}

	/**
	 * Kiểm chỗ lúc tới gần và trước khi mở trận. false = chưa dùng được: chunk chưa nạp, hoặc vướng nên đã dời
	 * (quá 16 lần thì Rễ tự tan, không thưởng).
	 */
	static boolean soatCho(ServerLevel w, BanCo.O o, int i) {
		BlockPos p = datCho(w, o, i);
		if (p == null) return false;
		if (kiemCho(w, p)) return true;
		go(o, i);
		BanCo.ReSo r = re(o, i);
		// ổ Thủ Khu được thêm một lượt dời nữa; hết thì cho qua để ô không kẹt
		if (r.lan >= (r.xong ? 2 * DOI_TOI_DA : DOI_TOI_DA)) {
			if (r.xong) {
				BanCo.oSo(o).thu = true;
				LOG.warn("[Khu] khong con cho dat o Thu Khu o {},{}, cho qua", o.i(), o.j());
			} else {
				BanCo.xongRe(o, i, "tan");
			}
			return false;
		}
		r.lan++;
		int[] c = chon(w, o, i, r.lan);
		r.x = c[0];
		r.z = c[1];
		r.y = BanCo.CHUA_Y;
		return false;
	}

	/** {x, z} tất định theo hạt, cách mép ô 48 khối, tránh biển; hỏi quần xã từ hạt giống nên không sinh chunk. */
	static int[] chon(ServerLevel w, BanCo.O o, int i, int lan) {
		int canh = BanCo.canhO(), le = Math.min(LE_O, canh / 4);
		int x0 = BanCo.gocX(o.i()) + le, z0 = BanCo.gocZ(o.j()) + le;
		long h = BanCo.so.hat;
		for (int n : new int[] {o.i(), o.j(), i, lan}) h = (h ^ h >>> 33) * 0xff51afd7ed558ccdL + n;
		RandomSource r = RandomSource.create(h);
		var nguon = w.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(w.getChunkSource().randomState());
		int x = 0, z = 0;
		for (int t = 0; t < THU_TRANH_BIEN; t++) {
			x = x0 + r.nextInt(canh - 2 * le);
			z = z0 + r.nextInt(canh - 2 * le);
			if (!nguon.getNoiseBiome(x >> 2, w.getSeaLevel() >> 2, z >> 2).is(BiomeTags.IS_OCEAN)) break;
		}
		return new int[] {x, z}; // toàn biển thì Rễ nằm trên mặt nước
	}

	static void dung(ServerLevel w, BanCo.O o, int i) {
		if (!CongTac.bat("khu")) return;
		BanCo.OSo os = BanCo.oSo(o);
		BanCo.ReSo r = re(o, i);
		if (r == null || r.xong && !oThuKhu(os, i) || !os.sang.isEmpty()) return;
		BlockPos p = datCho(w, o, i);
		// chưa nạp xong thực thể mà dựng thì dễ thành hai bộ chồng nhau
		if (p == null || !w.areEntitiesLoaded(ChunkPos.pack(p)) || !w.isPositionEntityTicking(p)) return;
		Khoa k = new Khoa(o, i);
		UUID[] cu = BO.get(k);
		if (cu != null && w.getEntity(cu[0]) != null && w.getEntity(cu[1]) != null && w.getEntity(cu[2]) != null) return;
		go(o, i);
		if (!soatCho(w, o, i)) return;

		UUID[] id = {UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()};
		// ghi sổ TRƯỚC khi thêm, để ENTITY_LOAD không coi là mồ côi
		BO.put(k, id);
		for (UUID u : id) CUA_SO.add(u);
		String sang = "brightness:{sky:15,block:15},view_range:2f";
		boolean du = them(w, p, id[0], 0, EntityTypes.BLOCK_DISPLAY, "{block_state:{id:\"minecraft:crying_obsidian\"},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
			+ "translation:[-0.2f,0f,-0.2f],scale:[0.4f,24f,0.4f]},width:1f,height:24f," + sang + "}");
		du &= them(w, p, id[1], 2.6, EntityTypes.TEXT_DISPLAY, "{text:{text:\"" + (r.xong ? "Ổ Thủ Khu" : "Rễ") + "\",color:\"light_purple\"},billboard:\"center\"," + sang + "}");
		du &= them(w, p, id[2], 0, EntityTypes.INTERACTION, "{width:1.6f,height:2.2f,response:1b}");
		if (!du) {
			LOG.error("[Khu] khong them duoc thuc the Re o {},{} so {}", o.i(), o.j(), i);
			go(o, i);
		}
	}

	private static boolean them(ServerLevel w, BlockPos p, UUID id, double cao, EntityType<?> loai, String snbt) {
		Entity e;
		try {
			e = EntityType.loadEntityRecursive(loai, TagParser.parseCompoundFully(snbt), w, EntitySpawnReason.COMMAND, x -> x);
		} catch (CommandSyntaxException x) {
			throw new IllegalStateException(snbt, x);
		}
		if (e == null) return false;
		e.setUUID(id);
		e.snapTo(p.getX() + 0.5, p.getY() + cao, p.getZ() + 0.5, 0, 0);
		e.addTag(THE);
		return w.addFreshEntity(e);
	}

	static void go(BanCo.O o, int i) {
		UUID[] id = BO.remove(new Khoa(o, i));
		if (id == null) return;
		for (UUID u : id) {
			CUA_SO.remove(u);
			// chunk đã dỡ thì không thấy ở đây; nạp lại sẽ bị xoá như mồ côi
			Entity e = BanCo.may == null ? null : BanCo.may.overworld().getEntity(u);
			if (e != null) e.discard();
		}
	}

	static void goHet() {
		for (Khoa k : List.copyOf(BO.keySet())) go(k.o(), k.i());
	}

	/** true nếu e là chỗ bấm của một Rễ (đã chuyển cho bam). */
	static boolean cham(ServerPlayer p, Entity e) {
		if (!CongTac.bat("khu")) return false;
		for (var x : BO.entrySet()) {
			if (!x.getValue()[2].equals(e.getUUID())) continue;
			bam.bam(p, x.getKey().o(), x.getKey().i());
			return true;
		}
		return false;
	}

	private static BanCo.@Nullable ReSo re(BanCo.O o, int i) {
		BanCo.OSo os = BanCo.oSo(o);
		return os == null || i < 0 || i >= os.re.size() ? null : os.re.get(i);
	}

	private static void nhip(MinecraftServer s) {
		if (!MO_COI.isEmpty()) {
			MO_COI.forEach(Entity::discard);
			MO_COI.clear();
		}
		if (s.getTickCount() % 20 != 0 || BanCo.may == null) return;
		try (var d = DemMs.do_("khu")) {
			if (BanCo.sanSang() && CongTac.bat("khu")) soat(s.overworld());
			else goHet();
		}
	}

	/** Dựng Rễ khi có người trong dungRe khối, gỡ khi mọi người cách hơn goRe khối (tính theo mặt bằng). */
	private static void soat(ServerLevel w) {
		List<ServerPlayer> ai = w.players().stream().filter(p -> !p.isSpectator()).toList();
		Set<Khoa> song = new HashSet<>();
		double dung = (double) CauHinh.dungRe * CauHinh.dungRe, xa = (double) CauHinh.goRe * CauHinh.goRe;
		for (var x : BanCo.so.o.entrySet()) {
			BanCo.OSo os = x.getValue();
			if (!os.sang.isEmpty()) continue;
			for (int i = 0; i < os.re.size(); i++) {
				BanCo.ReSo r = os.re.get(i);
				if (r.xong && !oThuKhu(os, i)) continue;
				song.add(new Khoa(x.getKey(), i));
				double gan = Double.MAX_VALUE;
				for (ServerPlayer p : ai) {
					double dx = p.getX() - r.x - 0.5, dz = p.getZ() - r.z - 0.5;
					gan = Math.min(gan, dx * dx + dz * dz);
				}
				if (gan <= dung) dung(w, x.getKey(), i);
				else if (gan > xa) go(x.getKey(), i);
			}
		}
		for (Khoa k : List.copyOf(BO.keySet())) if (!song.contains(k)) go(k.o(), k.i());
	}
}
