package dqquai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import org.jspecify.annotations.Nullable;

/**
 * Enderman sinh thêm cho farm ở The End. Chỉ sinh trên "sàn mỏng" (một lớp khối, dưới có ít nhất 2 khối trống, kiểu bệ farm) nên đảo tự nhiên dày
 * không đông thêm; trong công trình (End City, tàu) cũng không, dù sàn ở đó cũng mỏng.
 * Có trần riêng, không tính trần quái chung: trên đảo ngoài địa hình Nullscape ăn hết trần chung, bệ farm gần như không được gì.
 */
final class TheEnd {
	static final String THE = "dqquai.end";
	/** Quét trên dưới người chơi chừng này khối để tìm sàn. */
	private static final int CAO = 64;
	private static final Set<Entity> dangSong = Collections.newSetFromMap(new IdentityHashMap<>());
	/** Chỗ đứng của từng người và tick bắt đầu đứng ở đó: chỉ người đứng một chỗ (đang farm) mới được sinh thêm, người đi thám hiểm thì không. */
	private static final Map<UUID, Cho> cho = new HashMap<>();

	private record Cho(BlockPos o, int tu) {}

	private TheEnd() {}

	static void khiVao(Entity e) {
		if (e instanceof Enderman && e.entityTags().contains(THE)) dangSong.add(e);
	}

	static void khiRa(Entity e) {
		dangSong.remove(e);
	}

	static void quenHet() {
		dangSong.clear();
		cho.clear();
	}

	static void moiTick(ServerLevel w, int tick) {
		if (CauHinh.endNhip <= 0 || tick % CauHinh.endNhip != 0 || w.dimension() != Level.END || w.players().isEmpty()) return;
		if (w.getDifficulty() == Difficulty.PEACEFUL || !w.getGameRules().get(GameRules.SPAWN_MOBS)) return;
		for (ServerPlayer p : w.players()) if (!p.isSpectator() && dungYen(p, tick)) sinhQuanh(w, p);
	}

	/** Đã loanh quanh trong 8 khối đủ lâu. */
	static boolean dungYen(ServerPlayer p, int tick) {
		Cho c = cho.get(p.getUUID());
		if (c == null || !c.o.closerThan(p.blockPosition(), 8)) {
			cho.put(p.getUUID(), c = new Cho(p.blockPosition(), tick));
		}
		return tick - c.tu >= CauHinh.endDungYen * 20;
	}

	/** Trả về số con vừa sinh quanh một người. */
	static int sinhQuanh(ServerLevel w, ServerPlayer p) {
		int con = CauHinh.endTran;
		for (Entity e : dangSong) if (e.level() == w && e.isAlive() && e.distanceToSqr(p) < 128 * 128) con--;
		int sinh = 0;
		RandomSource r = w.getRandom();
		for (int i = 0; i < CauHinh.endThu && sinh < Math.min(con, CauHinh.endMoiNhip); i++) {
			BlockPos cot = p.blockPosition().offset(r.nextInt(2 * CauHinh.endTam + 1) - CauHinh.endTam, 0, r.nextInt(2 * CauHinh.endTam + 1) - CauHinh.endTam);
			if (!w.isPositionEntityTicking(cot)) continue;
			BlockPos o = san(w, cot, r);
			if (o != null && sinh(w, o, p)) sinh++;
		}
		return sinh;
	}

	/** Một chỗ đứng ngẫu nhiên trong cột trên sàn mỏng: một lớp khối, dưới có ít nhất 2 khối trống. */
	static @Nullable BlockPos san(ServerLevel w, BlockPos cot, RandomSource r) {
		List<BlockPos> co = new ArrayList<>(2);
		BlockPos.MutableBlockPos o = new BlockPos.MutableBlockPos();
		int duoi = Math.max(w.getMinY() + 2, cot.getY() - CAO);
		int tren = Math.min(w.getMaxY(), cot.getY() + CAO);
		int rong = 0, rongDuoi = 0; // số khối không khí liền nhau ngay trước; khối không khí dưới sàn hiện tại
		boolean san = false;
		o.set(cot.getX(), 0, cot.getZ());
		for (int y = duoi - 2; y <= tren; y++) {
			var khoi = w.getBlockState(o.setY(y));
			// ngay trên sàn, khối không có va chạm (ray, tuyết một lớp) vẫn là chỗ đứng; thảm có va chạm nên Minecraft gốc cũng không sinh
			if (khoi.isAir() || san && khoi.getCollisionShape(w, o).isEmpty()) {
				if (san && rongDuoi >= 2) co.add(o.immutable());
				san = false;
				rong++;
			} else {
				san = rong > 0;
				rongDuoi = rong;
				rong = 0;
			}
		}
		return co.isEmpty() ? null : co.get(r.nextInt(co.size()));
	}

	static boolean sinh(ServerLevel w, BlockPos o, ServerPlayer p) {
		double x = o.getX() + 0.5, y = o.getY(), z = o.getZ() + 0.5;
		// đúng khoảng cách của Minecraft: không sát người (24) và không xa tới mức tự biến mất (128)
		if (w.hasNearbyAlivePlayer(x, y, z, 24) || p.distanceToSqr(x, y, z) > 120 * 120) return false;
		var loai = EntityTypes.ENDERMAN;
		if (!SpawnPlacements.isSpawnPositionOk(loai, w, o) || !SpawnPlacements.checkSpawnRules(loai, w, EntitySpawnReason.NATURAL, o, w.getRandom())) return false;
		if (!w.noCollision(loai.getSpawnAABB(x, y, z))) return false;
		// hỏi công trình sau cùng vì đắt nhất
		if (w.structureManager().getStructureWithPieceAt(o, c -> true) != null) return false;
		var m = loai.create(w, EntitySpawnReason.NATURAL);
		if (m == null) return false;
		m.snapTo(x, y, z, w.getRandom().nextFloat() * 360, 0);
		m.finalizeSpawn(w, w.getCurrentDifficultyAt(o), EntitySpawnReason.NATURAL, null);
		XepHang.sinhTuNhien(m);
		m.addTag(THE); // gắn sau khi quay hạng: quái mang thẻ dqquai thì không được quay nữa
		w.addFreshEntityWithPassengers(m);
		return true;
	}
}
