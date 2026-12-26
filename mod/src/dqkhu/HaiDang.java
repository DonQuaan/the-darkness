package dqkhu;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dqchung.CongTac;
import dqchung.DemMs;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Hải Đăng: đèn trên tháp, nộp đủ thì ô sáng vĩnh viễn. */
final class HaiDang {
	private static final Logger LOG = LoggerFactory.getLogger("dqkhu");
	private static final int CAO = 10;
	private static final int BAN_KINH_DAT = 8;
	/** Đèn được tính: đèn lồng, đèn lồng linh hồn, đèn biển, đá phát sáng, ba loại đèn ếch. */
	private static final List<Block> DEN = List.of(Blocks.LANTERN, Blocks.SOUL_LANTERN, Blocks.SEA_LANTERN, Blocks.GLOWSTONE,
		Blocks.OCHRE_FROGLIGHT, Blocks.VERDANT_FROGLIGHT, Blocks.PEARLESCENT_FROGLIGHT);
	/** Thực thể đang dựng: {chữ, chạm}; chạm = null khi ô đã sáng. */
	private static final Map<BanCo.O, UUID[]> BO = new LinkedHashMap<>();

	private HaiDang() {}

	static void dangKy() {
		ServerTickEvents.END_SERVER_TICK.register(HaiDang::nhip);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> goHet());
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> BO.clear());
		UseEntityCallback.EVENT.register((ai, w, tay, e, hit) -> ai instanceof ServerPlayer p && tay == InteractionHand.MAIN_HAND && !p.isSpectator() && cham(p, e)
			? InteractionResult.SUCCESS : InteractionResult.PASS);
	}

	/** Ghi đèn gần người chơi làm Hải Đăng của ô; dựng lại được khi ô chưa sáng, điểm đã nộp giữ nguyên. */
	static boolean dat(ServerPlayer p, BanCo.O o) {
		if (!CongTac.bat("khu") || p.isCreative() || p.isSpectator() || p.level().dimension() != Level.OVERWORLD) return false;
		BanCo.OSo os = BanCo.oSo(o);
		if (os == null || !os.sang.isEmpty()) return false;
		if (!os.thu) return tuChoi(p, "Hạ Thủ Khu của ô này trước đã.");
		ServerLevel w = p.level();
		BlockPos c = p.blockPosition();
		for (BlockPos q : BlockPos.betweenClosed(c.offset(-3, -2, -3), c.offset(3, 3, 3))) {
			if (!o.equals(BanCo.oCua(q.getX(), q.getZ())) || !kiemThap(w, q)) continue;
			if (os.den == null) os.den = new BanCo.DenSo();
			os.den.x = q.getX();
			os.den.y = q.getY();
			os.den.z = q.getZ();
			go(o);
			dung(w, o, os);
			GopHang.bao(p, "Đã dựng Hải Đăng, nộp hàng vào đèn.");
			return true;
		}
		return tuChoi(p, "Cần đứng cạnh đèn trên cột đặc cao " + CAO + " khối, cao hơn đất quanh " + CAO + " khối, trong ô này.");
	}

	/** Đèn trên cột đặc liền đủ cao và cao hơn bề mặt trung bình xung quanh. Chỉ đọc chunk đã nạp. */
	static boolean kiemThap(ServerLevel w, BlockPos den) {
		if (w.getChunkSource().getChunkNow(den.getX() >> 4, den.getZ() >> 4) == null || !DEN.contains(w.getBlockState(den).getBlock())) return false;
		for (int k = 1; k <= CAO; k++) {
			BlockPos q = den.below(k);
			BlockState st = w.getBlockState(q);
			if (st.is(BlockTags.LEAVES) || !st.isCollisionShapeFullBlock(w, q)) return false;
		}
		long tong = 0, n = 0;
		for (int dx = -BAN_KINH_DAT; dx <= BAN_KINH_DAT; dx++) {
			for (int dz = -BAN_KINH_DAT; dz <= BAN_KINH_DAT; dz++) {
				// bỏ cột của chính tháp
				if (dx == 0 && dz == 0 || dx * dx + dz * dz > BAN_KINH_DAT * BAN_KINH_DAT) continue;
				int x = den.getX() + dx, z = den.getZ() + dz;
				if (w.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) return false;
				tong += w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				n++;
			}
		}
		return den.getY() * n - tong >= CAO * n;
	}

	static boolean nop(ServerPlayer p, BanCo.O o) {
		if (!CongTac.bat("khu") || p.level().dimension() != Level.OVERWORLD) return false;
		if (p.isCreative() || p.isSpectator()) return tuChoi(p, "Chế độ này không nộp được.");
		BanCo.OSo os = BanCo.oSo(o);
		if (os == null || os.den == null || !os.sang.isEmpty() || !os.thu) return false;
		ServerLevel w = p.level();
		if (!kiemThap(w, new BlockPos(os.den.x, os.den.y, os.den.z))) return tuChoi(p, "Tháp không còn đạt, sửa lại đã.");
		int can = CauHinh.haiDangDiem * 10 * os.sau;
		if (GopHang.diem(p.getMainHandItem()) == 0) return tuChoi(p, "Hải Đăng " + os.den.diem / 10 + "/" + can / 10 + " điểm hàng; cầm hàng để nộp.");
		os.den.diem += GopHang.nhan(p, can - os.den.diem);
		if (os.den.diem >= can) {
			BanCo.thapSang(o);
			go(o);
			dung(w, o, os);
			GopHang.bao(p, "Hải Đăng đã thắp, ô này sáng.");
		} else {
			GopHang.bao(p, "Hải Đăng " + os.den.diem / 10 + "/" + can / 10 + " điểm hàng.");
		}
		return true;
	}

	static boolean cham(ServerPlayer p, Entity e) {
		if (!CongTac.bat("khu")) return false;
		for (var x : BO.entrySet()) {
			if (!e.getUUID().equals(x.getValue()[1])) continue;
			nop(p, x.getKey());
			return true;
		}
		return false;
	}

	private static void dung(ServerLevel w, BanCo.O o, BanCo.OSo os) {
		BlockPos p = new BlockPos(os.den.x, os.den.y, os.den.z);
		if (w.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) == null || !w.areEntitiesLoaded(ChunkPos.pack(p)) || !w.isPositionEntityTicking(p)) return;
		boolean chim = os.sang.isEmpty();
		UUID[] cu = BO.get(o);
		if (cu != null && w.getEntity(cu[0]) != null && (chim ? cu[1] != null && w.getEntity(cu[1]) != null : cu[1] == null)) return;
		go(o);
		UUID[] id = {UUID.randomUUID(), chim ? UUID.randomUUID() : null};
		BO.put(o, id);
		boolean du = them(w, p, id[0], 1.6, EntityTypes.TEXT_DISPLAY,
			"{text:{text:\"Hải Đăng\",color:\"gold\"},billboard:\"center\",brightness:{sky:15,block:15},view_range:2f}");
		if (chim) du &= them(w, p, id[1], -0.05, EntityTypes.INTERACTION, "{width:1.1f,height:1.1f,response:1b}");
		if (!du) {
			LOG.error("[Khu] khong them duoc thuc the Hai Dang o {},{}", o.i(), o.j());
			go(o);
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
		// ghi sổ TRƯỚC khi thêm; bản đọc lại từ đĩa không còn trong sổ nên bị dọn, rồi dựng bộ mới ở đây
		e.addTag(Re.THE);
		Re.giu(id);
		return w.addFreshEntity(e);
	}

	private static void go(BanCo.O o) {
		UUID[] id = BO.remove(o);
		if (id == null) return;
		for (UUID u : id) {
			if (u != null) Re.bo(u);
			Entity e = u == null || BanCo.may == null ? null : BanCo.may.overworld().getEntity(u);
			if (e != null) e.discard();
		}
	}

	static void goHet() {
		for (BanCo.O o : List.copyOf(BO.keySet())) go(o);
	}

	private static void nhip(MinecraftServer s) {
		if (s.getTickCount() % 20 != 0 || BanCo.may == null) return;
		try (var d = DemMs.do_("khu")) {
			if (!BanCo.sanSang() || !CongTac.bat("khu")) {
				goHet();
				return;
			}
			ServerLevel w = s.overworld();
			for (BanCo.O o : List.copyOf(BO.keySet())) {
				BanCo.@Nullable OSo os = BanCo.oSo(o);
				if (os == null || os.den == null) go(o);
			}
			double gan2 = (double) CauHinh.dungRe * CauHinh.dungRe, xa2 = (double) CauHinh.goRe * CauHinh.goRe;
			for (var x : BanCo.so.o.entrySet()) {
				BanCo.OSo os = x.getValue();
				if (os.den == null) continue;
				double gan = Double.MAX_VALUE;
				for (ServerPlayer p : w.players()) {
					if (p.isSpectator()) continue;
					double dx = p.getX() - os.den.x - 0.5, dz = p.getZ() - os.den.z - 0.5;
					gan = Math.min(gan, dx * dx + dz * dz);
				}
				if (gan <= gan2) dung(w, x.getKey(), os);
				else if (gan > xa2) go(x.getKey());
			}
		}
	}

	private static boolean tuChoi(ServerPlayer p, String t) {
		GopHang.bao(p, t);
		return false;
	}
}
