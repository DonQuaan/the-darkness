package dqmay;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityProcessor;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.LavaFluid;
import net.minecraft.world.level.material.WaterFluid;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Một lượt đặt hoặc gỡ, chia lát theo tick. Mỗi lúc chỉ một lượt. */
final class Viec {
	private static final TicketType VE = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE);
	private static final int CO = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;

	private enum Buoc { CHO, CHUP, DAT, KICH }

	static Viec dang;
	/** Lỗi của lượt vừa rồi, hiện ở /dqmay ds. */
	static String loiCuoi;

	private final ServerLevel w;
	private final So.May may;
	private final boolean go;
	/** Lệnh chạy sau khi đặt xong, "~" tính từ gốc máy; null = đang gỡ. */
	private final List<String> lenh;
	private final Khoi moi;
	/** Người quản trị đã đồng ý đè (khối, rương, thú của người chơi). */
	private final boolean ep;
	private final BlockPos goc;
	private final List<ChunkPos> chunk = new ArrayList<>();
	private Khoi cu;
	private Buoc buoc = Buoc.CHO;
	private int i, cho;

	private Viec(ServerLevel w, So.May may, Khoi moi, List<String> lenh, boolean ep) {
		this.ep = ep;
		this.w = w;
		this.may = may;
		this.moi = moi;
		this.lenh = lenh;
		go = lenh == null;
		goc = may.goc();
		for (int x = may.x >> 4; x <= (may.x + may.dx - 1) >> 4; x++)
			for (int z = may.z >> 4; z <= (may.z + may.dz - 1) >> 4; z++) chunk.add(new ChunkPos(x, z));
		chunk.forEach(c -> w.getChunkSource().addTicketWithRadius(VE, c, 2));
	}

	/** lenh = null: gỡ, "moi" là bản chụp nền cũ. */
	static void batDau(ServerLevel w, So.May may, Khoi moi, List<String> lenh, boolean ep) {
		loiCuoi = null;
		dang = new Viec(w, may, moi, lenh, ep);
	}

	/** Đang đặt, đang gỡ, hoặc còn máy phải gỡ tiếp sau khi sập. */
	static boolean ban() {
		return dang != null || So.choGoTiep() != null;
	}

	/** Sập ngay sau khi gỡ: thế giới trên đĩa có thể còn máy, gỡ tiếp từ bản chụp. */
	static void goTiep(MinecraftServer s) {
		So.May m = dang == null ? So.choGoTiep() : null;
		if (m == null) return;
		m.choGoTiep = false;
		m.luuLuc = Long.MAX_VALUE; // gỡ tiếp mà hỏng thì giữ mục này để lần bật sau thử lại
		try {
			Khoi cu = Khoi.doc(s, So.banChup(m.id));
			// máy mới đã đặt đè lên chỗ này thì bản chụp cũ hết đúng, không trả nữa
			if (So.may.values().stream().anyMatch(n -> n.de(m.chieu, m.goc(), cu))) {
				m.luuLuc = 0;
				return;
			}
			DqMay.LOG.info("[May] {} go luc server sap, go tiep", m.id);
			batDau(Canh.chieu(s, m.chieu), m, cu, null, true);
		} catch (Exception e) {
			DqMay.LOG.error("[May] go tiep {} loi", m.id, e);
			loiCuoi = m.id + ": " + e.getMessage();
		}
	}

	static void tick(MinecraftServer s) {
		Viec v = dang;
		if (v == null) return;
		try {
			if (v.chay()) v.dong();
		} catch (Exception e) {
			// giữ nguyên sổ: bản chụp đã ghi thì /dqmay go vẫn hoàn tác được
			DqMay.LOG.error("[May] {} {} loi", v.go ? "go" : "dat", v.may.id, e);
			loiCuoi = v.may.id + ": " + e.getMessage();
			if (!v.go && v.buoc.compareTo(Buoc.DAT) < 0) So.may.remove(v.may.id); // chưa sửa gì
			So.luu();
			v.dong();
		}
	}

	private void dong() {
		chunk.forEach(c -> w.getChunkSource().removeTicketWithRadius(VE, c, 2));
		dang = null;
	}

	static void huy() {
		if (dang != null) dang.dong();
	}

	/** Trả true khi xong. */
	private boolean chay() throws Exception {
		long han = System.nanoTime() + CauHinh.msMoiTick * 1_000_000L;
		if (buoc == Buoc.CHO) {
			for (ChunkPos c : chunk) if (!w.getChunkSource().hasChunk(c.x(), c.z()) || !w.areEntitiesLoaded(c.pack())) {
				if (++cho > 1200) throw new IllegalStateException("khong nap duoc chunk");
				return false;
			}
			if (!go && !ep) {
				// lúc xem thử chunk có thể chưa nạp thực thể: giờ mới đếm chắc được, chưa sửa gì nên huỷ
				int thu = (int) Khoi.trongHop(w, moi.hop(goc)).stream().filter(Viec::cuaNguoi).count();
				if (thu > 0) {
					Lenh.nhoThu(may.chieu, goc, may.ten, thu);
					throw new IllegalStateException("co thu nuoi, dan lang hoac do cua nguoi choi trong hop (them ep neu chac chan)");
				}
			}
			if (go) {
				Cot.go(w, may, moi);
				xoaLich();
				donThucThe();
				buoc = Buoc.DAT;
			} else {
				cu = new Khoi(moi.dx, moi.dy, moi.dz);
				buoc = Buoc.CHUP;
			}
		}
		if (buoc == Buoc.CHUP) {
			while (i < cu.o.length) {
				cu.chup(w, goc, i++);
				if ((i & 255) == 0 && System.nanoTime() > han) return false;
			}
			cu.chupCo(w, goc);
			cu.chupThucThe(w, goc);
			cu.ghi(So.banChup(may.id));
			may.trangThai = "dang-dat";
			if (!So.luu()) throw new IllegalStateException("khong ghi duoc so");
			xoaLich();
			// thực thể đang đứng trong vùng đã nằm trong bản chụp, dọn để khỏi kẹt trong máy
			Khoi.trongHop(w, moi.hop(goc)).forEach(Entity::discard);
			buoc = Buoc.DAT;
			i = 0;
			return false;
		}
		if (buoc == Buoc.DAT) {
			while (i < moi.o.length) {
				dat(i++);
				if ((i & 63) == 0 && System.nanoTime() > han) {
					if (go) cuuNguoi(); // người bước vào lúc đang gỡ: sàn mất dần, đợi tới cuối thì đã rơi khỏi hộp
					return false;
				}
			}
			if (go) {
				moi.traCo(w, goc, CO);
				xoaLich();
				donThucThe(); // đồ rơi ra trong lúc đang gỡ
				themCu();
				baoNgoai();
				cuuNguoi();
				So.xoaXong(may);
				return true;
			}
			buoc = Buoc.KICH;
			i = 0;
			return false;
		}
		while (i < moi.o.length) {
			kich(i++);
			if ((i & 63) == 0 && System.nanoTime() > han) return false;
		}
		themMoi();
		chayLenh();
		Cot.dat(w, may);
		cuuNguoi();
		may.trangThai = "xong";
		if (Boolean.TRUE.equals(Canh.dangBat(w.getServer(), may))) Canh.gat(w.getServer(), may, false); // máy mới đặt luôn nghỉ, chờ người bật
		So.luu();
		return true;
	}

	private void chayLenh() {
		var s = w.getServer();
		var nguon = s.createCommandSourceStack().withLevel(w).withPosition(Vec3.atLowerCornerOf(goc)).withSuppressedOutput();
		for (String l : lenh) {
			boolean[] duoc = {false};
			s.getCommands().performPrefixedCommand(nguon.withCallback((ok, so) -> duoc[0] |= ok), l);
			if (!duoc[0]) DqMay.LOG.warn("[May] lenh sau dan khong chay duoc: {}", l);
		}
	}

	private void dat(int n) {
		BlockState s = moi.o[n];
		if (s == null) return;
		BlockPos p = moi.vi(goc, n);
		// bỏ block entity cũ trước, không cho rơi đồ; phải hỏi tới nó đã: ở chunk vừa nạp nó còn là dữ liệu chờ, setBlock với cờ CO không gỡ
		// phần chờ ấy nên đồ cũ sẽ chui vào rương mới đặt đúng ô này
		if (w.getBlockState(p).hasBlockEntity()) {
			w.getBlockEntity(p);
			w.setBlock(p, Blocks.AIR.defaultBlockState(), CO);
		}
		w.setBlock(p, s, CO);
		CompoundTag c = moi.be.get(n);
		BlockEntity b = c == null ? null : w.getBlockEntity(p);
		if (b != null) try (var loi = new ProblemReporter.ScopedCollector(DqMay.LOG)) {
			b.loadWithComponents(TagValueInput.create(loi, w.registryAccess(), c));
			b.setChanged();
			w.sendBlockUpdated(p, s, s, Block.UPDATE_CLIENTS);
		}
	}

	private void kich(int n) {
		BlockState s = moi.o[n];
		if (s == null || s.isAir()) return;
		BlockPos p = moi.vi(goc, n);
		var nuoc = w.getFluidState(p);
		if (!nuoc.isEmpty()) w.scheduleTick(p, nuoc.getType(), nuoc.getType().getTickDelay(w));
		w.updateNeighborsAt(p, w.getBlockState(p).getBlock());
	}

	private void xoaLich() {
		BoundingBox h = new BoundingBox(may.x, may.y, may.z, may.x + may.dx - 1, may.y + may.dy - 1, may.z + may.dz - 1);
		w.getBlockTicks().clearArea(h);
		w.getFluidTicks().clearArea(h);
		w.clearBlockEvents(h);
	}

	/**
	 * Thú đã thuần, vật có tên, dân làng, giá áo giáp, tranh, xe hay thuyền đang chở đồ: của người chơi, không được xoá.
	 * Xe rương còn bảng loot là của hầm mỏ tự nhiên.
	 */
	static boolean cuaNguoi(Entity e) {
		return e instanceof OwnableEntity t && t.getOwnerReference() != null || e.hasCustomName() || e instanceof AbstractVillager || e instanceof ArmorStand || e instanceof HangingEntity
			|| e instanceof ContainerEntity c && c.getContainerLootTable() == null && !c.isEmpty();
	}

	/** Khi gỡ: bỏ mọi thứ mang dấu của máy (dù đã đi ra ngoài) và mọi thực thể trong hộp; của người chơi thì dời ra cạnh hộp. */
	private void donThucThe() {
		AABB h = moi.hop(goc);
		String dau = "dqmay." + may.id;
		List<Entity> bo = new ArrayList<>();
		Set<Entity> doi = new LinkedHashSet<>();
		for (Entity e : w.getAllEntities()) {
			if (e instanceof Player) continue;
			if (e.entityTags().contains(dau)) bo.add(e);
			else if (h.contains(e.position())) {
				Entity xe = e.getRootVehicle().entityTags().contains(dau) ? e : e.getRootVehicle();
				if (xe.getSelfAndPassengers().anyMatch(x -> cuaNguoi(x) && !x.entityTags().contains(dau))) doi.add(xe);
				else bo.add(e);
			}
		}
		bo.forEach(Entity::discard);
		doi.forEach(this::doiRa);
	}

	/** Đưa ra sát ngoài hộp, ở cạnh gần nhất có chỗ đứng. */
	private void doiRa(Entity e) {
		BlockPos o = e.blockPosition();
		var canh = new ArrayList<>(List.of(new BlockPos(may.x - 2, o.getY(), o.getZ()), new BlockPos(may.x + may.dx + 1, o.getY(), o.getZ()),
			new BlockPos(o.getX(), o.getY(), may.z - 2), new BlockPos(o.getX(), o.getY(), may.z + may.dz + 1)));
		canh.sort(Comparator.comparingDouble(q -> q.distSqr(o)));
		BlockPos cho = canh.stream().map(q -> choGan(w, e, q)).filter(Objects::nonNull).findFirst().orElse(canh.getFirst());
		e.teleportTo(cho.getX() + 0.5, cho.getY(), cho.getZ() + 0.5);
		e.setDeltaMovement(Vec3.ZERO);
		e.resetFallDistance();
	}

	/** Trả nền không báo cho khối bên cạnh: lá, dây leo, mầm đước mọc lấn ra ngoài hộp phải được hỏi lại để tự rụng. */
	private void baoNgoai() {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int x = -1; x <= may.dx; x++)
			for (int y = -1; y <= may.dy; y++)
				for (int z = -1; z <= may.dz; z++) {
					// chỉ lớp vỏ sát ngoài hộp: ruột hộp thì nhảy thẳng sang mặt bên kia
					if (z == 0 && x >= 0 && x < may.dx && y >= 0 && y < may.dy) z = may.dz;
					BlockState s = w.getBlockState(p.set(may.x + x, may.y + y, may.z + z));
					if (s.is(BlockTags.LEAVES) || s.is(Blocks.VINE) || s.is(Blocks.MANGROVE_PROPAGULE) || s.is(Blocks.COCOA))
						Block.updateOrDestroy(s, Block.updateFromNeighbourShapes(s, w, p), w, p.immutable(), Block.UPDATE_ALL);
				}
	}

	static Entity nap(ServerLevel w, CompoundTag n, ProblemReporter loi) {
		return EntityType.loadEntityRecursive(TagValueInput.create(loi, w.registryAccess(), n), w, EntitySpawnReason.LOAD, EntityProcessor.NOP);
	}

	private void themCu() {
		try (var loi = new ProblemReporter.ScopedCollector(DqMay.LOG)) {
			for (CompoundTag n : moi.thucThe) {
				Entity e = nap(w, n, loi);
				if (e == null) continue;
				Entity cuoi = w.getEntity(e.getUUID());
				if (cuoi != null) cuoi.discard(); // thú đã thuần còn đó: thay bằng bản chụp
				if (!w.tryAddFreshEntityWithPassengers(e)) DqMay.LOG.warn("[May] khong tra lai duoc {}", e);
			}
		}
	}

	private void themMoi() {
		try (var loi = new ProblemReporter.ScopedCollector(DqMay.LOG)) {
			for (CompoundTag n : moi.thucThe) {
				Entity e = nap(w, Khoi.doiCho(n, goc), loi);
				if (e == null) throw new IllegalStateException("khong tao duoc thuc the " + n.getCompoundOrEmpty("nbt").getStringOr("id", "?"));
				e.getSelfAndPassengers().forEach(x -> x.addTag("dqmay." + may.id));
				w.tryAddFreshEntityWithPassengers(e);
			}
		}
	}

	/** Người chơi bị kẹt trong khối, hụt chân hoặc ngập đầu: đưa tới chỗ đứng được gần nhất trong cùng cột. */
	private void cuuNguoi() {
		AABB h = moi.hop(goc).inflate(1);
		for (ServerPlayer p : List.copyOf(w.players())) {
			if (!h.intersects(p.getBoundingBox()) || p.isSpectator() || on(p)) continue;
			BlockPos cho = choGan(w, p, p.blockPosition());
			if (cho != null) p.teleportTo(cho.getX() + 0.5, cho.getY(), cho.getZ() + 0.5);
			// giữa biển không có chỗ khô, mà thả xuống mặt nước thì người đang treo máy chìm dần: đưa về điểm hồi sinh
			else p.teleport(p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING));
			p.resetFallDistance();
		}
	}

	/** Đang đứng hoặc đang bơi mà đầu còn thở được: không đụng vào. */
	private boolean on(ServerPlayer p) {
		BlockPos q = p.blockPosition();
		return w.noCollision(p, p.getBoundingBox()) && w.getFluidState(BlockPos.containing(p.getEyePosition())).isEmpty() && !(w.getFluidState(q).getType() instanceof LavaFluid)
			&& (coSan(w, q) || nuoc(q) || nuoc(q.below()));
	}

	private boolean nuoc(BlockPos q) {
		return w.getFluidState(q).getType() instanceof WaterFluid;
	}

	private static boolean coSan(ServerLevel w, BlockPos q) {
		return !w.getBlockState(q.below()).getCollisionShape(w, q.below()).isEmpty();
	}

	/** Ô khô có sàn gần q nhất trong cùng cột, null nếu không có. Không tìm xuyên qua nước xuống hang dưới đáy biển. */
	static BlockPos choGan(ServerLevel w, Entity e, BlockPos q) {
		boolean xuong = true;
		for (int d = 0; d < w.getHeight(); d++) {
			if (dung(w, e, q.above(d))) return q.above(d);
			if (xuong && dung(w, e, q.below(d))) return q.below(d);
			xuong &= w.getFluidState(q.below(d)).isEmpty();
		}
		return null;
	}

	private static boolean dung(ServerLevel w, Entity e, BlockPos q) {
		if (q.getY() <= w.getMinY() || q.getY() >= w.getMaxY()) return false;
		AABB hop = e.getDimensions(e.getPose()).makeBoundingBox(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
		return w.noCollision(e, hop) && w.getFluidState(q).isEmpty() && w.getFluidState(q.above()).isEmpty() && coSan(w, q);
	}
}
