package quantri;

import dqcanbang.NapTruoc;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.LenhChoi;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.LavaFluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Về nhà (/nha), quay lại (dq quaylai), tới bạn (dq toi). "dq cancu" do mod raid giữ (nó biết chuông ở đâu); ở đây chỉ ghi điểm Quay lại cho nó.
 * Chỗ đến được nạp bằng vé chunk trước rồi mới đưa đi, nên luồng game không đứng chờ ổ đĩa. Chỉ chạy ở luồng chính.
 */
public final class DiChuyen {
	/** 3 giây đứng yên trước khi về nhà. */
	static final int DEM = 60;
	/** Chỗ đến 30 giây chưa nạp xong thì thôi: máy thử cần hơn 10 giây để sinh mới một chỗ chưa ai tới. */
	private static final int CHO_NAP = 600;
	static final long HAN_QUAY_LAI = 15 * 60_000;

	/** Chỗ vừa rời, hoặc vừa chết và còn đưa về được (chet): chỗ chết thì không bị ghi đè khi về nhà, tới bạn, tới căn cứ. */
	record Diem(ResourceKey<Level> chieu, Vec3 cho, float yaw, float pitch, long luc, boolean chet) {
		Diem(ResourceKey<Level> chieu, Vec3 cho, float yaw, float pitch, long luc) {
			this(chieu, cho, yaw, pitch, luc, false);
		}
	}

	/** Đích: o để nạp trước; cho tính chỗ đứng sau khi đã nạp, null = không tới được và báo câu "hong". */
	private record Dich(ServerLevel w, BlockPos o, Supplier<@Nullable Vec3> cho, float yaw, float pitch, String toi, String hong) {}

	private static final class Chuyen {
		final ServerPlayer p;
		final Vec3 dau;
		final ResourceKey<Level> chieuDau;
		final boolean dungYen; // chỉ /nha mới bắt đứng yên
		final boolean laQuayLai;
		Dich dich;
		@Nullable Dich duPhong;
		CompletableFuture<?> nap;
		int dem;
		int doi;
		int tuoi;

		Chuyen(ServerPlayer p, Dich dich, @Nullable Dich duPhong, boolean dungYen, boolean laQuayLai) {
			this.p = p;
			this.dau = p.position();
			this.chieuDau = p.level().dimension();
			this.dungYen = dungYen;
			this.laQuayLai = laQuayLai;
			this.dich = dich;
			this.duPhong = duPhong;
			this.dem = dungYen ? DEM : 0;
			nap();
		}

		void nap() {
			doi = 0;
			nap = dich.w.getChunkSource().addTicketAndLoadWithRadius(TicketType.PORTAL, ChunkPos.containing(dich.o), 1);
			NapTruoc.xin(dich.w, dich.o); // rộng hơn, chỉ nạp: tới nơi là thấy đất
		}

		/** Vé PORTAL chỉ sống 15 giây, đợi lâu thì xin lại. */
		void giuVe() {
			dich.w.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(dich.o), 1);
		}
	}

	private static final Map<UUID, Chuyen> DANG = new HashMap<>();
	/** Chỉ giữ trong RAM: hạn có 15 phút, khởi động lại mất thì đi bộ. */
	static final Map<UUID, Diem> QUAY_LAI = new HashMap<>();
	private static final List<BiPredicate<ServerLevel, BlockPos>> CO_TRAN = new CopyOnWriteArrayList<>();

	private DiChuyen() {}

	/**
	 * Móc hỏi "quanh chỗ này đang có trận" để Quay lại từ chối. Mod không biên dịch chung với quantri thì gọi bằng reflection
	 * (Class.forName("quantri.DiChuyen")); mod raid đã được nối sẵn ở {@link #noiRaid}.
	 */
	public static void dangKyTran(BiPredicate<ServerLevel, BlockPos> hoi) {
		CO_TRAN.add(hoi);
	}

	static boolean dangCoTran(ServerLevel w, BlockPos o) {
		for (var h : CO_TRAN) {
			try {
				if (h.test(w, o)) return true;
			} catch (RuntimeException e) {
				Bridge.LOG.error("[DiChuyen] ham hoi tran bi loi", e);
			}
		}
		return false;
	}

	static void dangKy() {
		LenhChoi.dang("nha", (p, a) -> veNha(p));
		LenhChoi.dang("dq quaylai", (p, a) -> quayLai(p));
		LenhChoi.dang("dq toi", (p, a) -> {
			if (a.length == 1) LenhNguoiChoi.tp(p, a[0]);
		});
		FabricLoader.getInstance().getObjectShare().put("dqquantri:coQuayLai", (Predicate<ServerPlayer>) DiChuyen::quayLaiDuoc);
		ServerTickEvents.END_SERVER_TICK.register(s -> tick());
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> {
			if (nhan > 0 && !DANG.isEmpty()) biDanh(e.getUUID());
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((e, nguon) -> {
			if (e instanceof ServerPlayer p) khiChet(p);
		});
		ServerLifecycleEvents.SERVER_STARTING.register(s -> {
			DANG.clear();
			QUAY_LAI.clear();
			noiRaid();
		});
	}

	/** Lúc này mọi mod đã nạp xong. Thiếu mod raid (hoặc bản cũ chưa có cửa này) thì thôi. */
	private static void noiRaid() {
		if (!CO_TRAN.isEmpty() || !FabricLoader.getInstance().isModLoaded("dqraid")) return;
		try {
			Class<?> api = Class.forName("dqraid.RaidApi");
			var tranGan = api.getMethod("coTranGan", ServerLevel.class, BlockPos.class); // tính cả trận boss
			api.getMethod("ngheTruocKhiToiCanCu", Consumer.class).invoke(null, (Consumer<ServerPlayer>) p -> {
				if (ghiDiemKhiRoi(p)) baoGiuChet(p);
			});
			dangKyTran((w, o) -> {
				try {
					return (Boolean) tranGan.invoke(null, w, o);
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
			});
			Bridge.LOG.info("[DiChuyen] da noi voi mod raid");
		} catch (ReflectiveOperationException e) {
			Bridge.LOG.warn("[DiChuyen] chua noi duoc voi mod raid: {}", e.toString());
		}
	}

	// ---------- Lệnh ----------
	static void veNha(ServerPlayer p) {
		if (!CongTac.bat("g4.nha")) {
			bao(p, "Về nhà đang tạm tắt.", ChatFormatting.GRAY);
			return;
		}
		if (!p.isAlive() || p.isSpectator()) {
			bao(p, "Lúc này chưa về được.", ChatFormatting.RED);
			return;
		}
		Dich canCu = canCu(p);
		Dich giuong = giuong(p, canCu != null);
		if (giuong == null && canCu == null) {
			bao(p, "Bạn chưa có giường, cũng chưa có Căn cứ.", ChatFormatting.RED);
			return;
		}
		DANG.put(p.getUUID(), giuong != null ? new Chuyen(p, giuong, canCu, true, false) : new Chuyen(p, canCu, null, true, false));
	}

	static void quayLai(ServerPlayer p) {
		if (!CongTac.bat("g4.quaylai")) {
			bao(p, "Quay lại đang tạm tắt.", ChatFormatting.GRAY);
			return;
		}
		if (!p.isAlive() || p.isSpectator()) {
			bao(p, "Lúc này chưa quay lại được.", ChatFormatting.RED);
			return;
		}
		Diem d = QUAY_LAI.get(p.getUUID());
		if (!conHan(d)) {
			bao(p, "Chưa có chỗ để quay lại. Chỉ quay được một lần, trong 15 phút sau khi bạn về nhà, tới bạn, tới căn cứ hoặc chết.", ChatFormatting.RED);
			return;
		}
		ServerLevel w = p.level().getServer().getLevel(d.chieu);
		if (w == null || chieuTam(d.chieu)) {
			thoiGiuChet(p);
			bao(p, "Chỗ đó không còn nữa.", ChatFormatting.RED);
			return;
		}
		BlockPos o = BlockPos.containing(d.cho);
		if (dangCoTran(w, o)) {
			bao(p, "Chỗ đó đang có trận đánh. Xong trận rồi quay lại nhé.", ChatFormatting.RED);
			return;
		}
		Dich dich = new Dich(w, o, () -> choQuayLai(w, p, d.cho), d.yaw, d.pitch, d.chet ? "✦ Đã quay lại chỗ vừa chết." : "✦ Đã quay lại.",
			"Chỗ đó nguy hiểm quá (dung nham, vực hoặc bị lấp), không đưa bạn tới được.");
		DANG.put(p.getUUID(), new Chuyen(p, dich, null, false, true));
	}

	private static boolean conHan(@Nullable Diem d) {
		return d != null && System.currentTimeMillis() - d.luc <= HAN_QUAY_LAI;
	}

	/** Cho màn hình phím G làm mờ nút: còn chỗ để quay lại không (lệnh vẫn tự kiểm lại mọi điều kiện). */
	static boolean quayLaiDuoc(ServerPlayer p) {
		return CongTac.bat("g4.quaylai") && conHan(QUAY_LAI.get(p.getUUID()));
	}

	// ---------- Đích ----------
	private static @Nullable Dich giuong(ServerPlayer p, boolean coCanCu) {
		ServerPlayer.RespawnConfig r = p.getRespawnConfig();
		if (r == null) return null;
		var d = r.respawnData();
		ServerLevel w = p.level().getServer().getLevel(d.dimension());
		if (w == null) return null;
		BlockPos o = d.pos();
		return new Dich(w, o, () -> choGiuong(w, p, o, d.yaw(), r.forced()), d.yaw(), d.pitch(), "✦ Đã về nhà.",
			coCanCu ? "Không thấy giường của bạn nữa, đưa bạn về Căn cứ." : "Không thấy giường của bạn nữa.");
	}

	/** Không dùng findRespawnPositionAndUseSpawnBlock vì hàm đó tiêu một nấc neo hồi sinh. */
	private static @Nullable Vec3 choGiuong(ServerLevel w, ServerPlayer p, BlockPos o, float yaw, boolean epBuoc) {
		BlockState st = w.getBlockState(o);
		var san = java.util.Optional.<Vec3>empty();
		if (st.getBlock() instanceof AbstractBedBlock) san = AbstractBedBlock.findStandUpPosition(EntityTypes.PLAYER, w, o, st.getValue(HorizontalDirectionalBlock.FACING), yaw);
		else if (st.getBlock() instanceof RespawnAnchorBlock && st.getValue(RespawnAnchorBlock.CHARGE) > 0) san = RespawnAnchorBlock.findStandUpPosition(EntityTypes.PLAYER, w, o);
		else if (!epBuoc) return null; // giường đã bị phá, neo đã cạn
		return choAnToan(w, p, san.orElse(Vec3.atBottomCenterOf(o)), 0);
	}

	/** Chỗ cố định ghi trong tệp vùng bảo vệ; tệp không ghi thì tâm vùng Căn cứ (vùng overworld đầu tiên). */
	private static @Nullable Dich canCu(ServerPlayer p) {
		var co = VungBaoVe.choNha();
		if (co != null) {
			ServerLevel w = p.level().getServer().overworld();
			return new Dich(w, BlockPos.containing(co.cho()), () -> ganDat(w, p, co.cho()), co.yaw(), 0, "✦ Đã về Căn cứ.", "Căn cứ đang chật quá, chưa tới được.");
		}
		List<int[]> v = VungBaoVe.cacVung("minecraft:overworld");
		if (v.isEmpty()) return null;
		int[] a = v.get(0);
		int x = (a[0] + a[2]) >> 1, z = (a[1] + a[3]) >> 1;
		ServerLevel w = p.level().getServer().overworld();
		return new Dich(w, new BlockPos(x, 64, z), () -> choAnToan(w, p, new Vec3(x + 0.5, w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5), 0),
			p.getYRot(), p.getXRot(), "✦ Đã về Căn cứ.", "Căn cứ đang chật quá, chưa tới được.");
	}

	/**
	 * Chỗ có sàn gần điểm đã chọn nhất: ưu tiên cùng tầng hoặc lệch một khối, rồi mới tới hai khối. Không dò từ đỉnh cột xuống,
	 * nên có nhà hay tháp dựng đè lên cũng không đưa người lên nóc.
	 */
	private static @Nullable Vec3 ganDat(ServerLevel w, ServerPlayer p, Vec3 goc) {
		var co = p.getDimensions(Pose.STANDING);
		for (int[] tang : new int[][] {{0, -1, 1}, {-2, 2}}) {
			for (int r = 0; r <= 6; r++) {
				for (int dy : tang) {
					for (int dx = -r; dx <= r; dx++) {
						for (int dz = -r; dz <= r; dz++) {
							if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
							Vec3 v = goc.add(dx, dy, dz);
							AABB hop = co.makeBoundingBox(v).deflate(1e-7);
							if (w.noCollision(p, hop) && coSan(w, p, v) && yenChan(w, hop, 0)) return v;
						}
					}
				}
			}
		}
		return null;
	}

	/** Ngay dưới giữa bàn chân có khối đỡ (chỉ chạm mép hộp thì như đứng cheo leo, không tính). */
	static boolean coSan(ServerLevel w, ServerPlayer p, Vec3 v) {
		return !w.noCollision(p, new AABB(v.x - 0.05, v.y - 0.1, v.z - 0.05, v.x + 0.05, v.y - 1e-7, v.z + 0.05));
	}

	/** Tới bạn: không lửa, dung nham quanh chân, và bên dưới (bạn đang bay) không phải dung nham, lửa hay vực không đáy. */
	static boolean yen(ServerLevel w, AABB o) {
		return yenChan(w, o, 1) && !Double.isNaN(sanDuoi(w, o));
	}

	/**
	 * Chỗ đứng lọt, không rớt khỏi đáy thế giới, không có dung nham hay lửa tại chỗ và ngay dưới chân.
	 * le: tránh luôn cả ô bên cạnh (Quay lại: chỗ vừa chết trong dung nham thì ô kề cũng nguy).
	 */
	private static @Nullable Vec3 choAnToan(ServerLevel w, ServerPlayer p, Vec3 goc, int le) {
		return LenhNguoiChoi.choDung(w, p, goc, o -> yenChan(w, o, le));
	}

	private static boolean yenChan(ServerLevel w, AABB o, int le) {
		return o.minY >= w.getMinY() && w.getBlockStates(o.inflate(le, 0, le).expandTowards(0, -2, 0)).noneMatch(DiChuyen::nguy);
	}

	private static boolean nguy(BlockState s) {
		return s.getFluidState().getType() instanceof LavaFluid || s.is(BlockTags.FIRE);
	}

	/** Rơi quá chừng này khối là mất máu. */
	static final int ROI_DUOC = 3;

	/**
	 * Chỗ vừa chết, vừa rời hay chỗ bạn đang đứng có thể ở giữa trời (bị hất khỏi cầu, đang bay): dò thẳng xuống mặt đỡ đầu tiên. Dung nham, lửa hay không có
	 * sàn tới đáy thế giới thì thử ô bên; cao quá thì đặt thẳng xuống sàn (đồ cũng rơi xuống đó), Rơi chậm chỉ đỡ được chừng 70 khối.
	 */
	static @Nullable Vec3 choQuayLai(ServerLevel w, ServerPlayer p, Vec3 goc) {
		Vec3 v = LenhNguoiChoi.choDung(w, p, goc, o -> {
			if (!yenChan(w, o, 1)) return false;
			double san = sanDuoi(w, o);
			if (Double.isNaN(san)) return false;
			if (o.minY - san <= ROI_DUOC) return true;
			AABB duoi = o.move(0, san - o.minY + 1e-7, 0);
			return w.noCollision(p, duoi) && yenChan(w, duoi, 1);
		});
		if (v == null) return null;
		double san = sanDuoi(w, p.getDimensions(Pose.STANDING).makeBoundingBox(v).deflate(1e-7));
		return v.y - san > ROI_DUOC ? new Vec3(v.x, san, v.z) : v;
	}

	/** Độ cao mặt đỡ đầu tiên (khối đặc hoặc nước) dưới hộp này; NaN nếu gặp dung nham, lửa hoặc rơi mãi ra ngoài đáy. */
	private static double sanDuoi(ServerLevel w, AABB o) {
		var oKhoi = new BlockPos.MutableBlockPos();
		for (int y = Mth.floor(o.minY - 1e-3); y >= w.getMinY(); y--) {
			double san = Double.NaN;
			for (int x = Mth.floor(o.minX); x <= Mth.floor(o.maxX); x++) {
				for (int z = Mth.floor(o.minZ); z <= Mth.floor(o.maxZ); z++) {
					BlockState s = w.getBlockState(oKhoi.set(x, y, z));
					if (nguy(s)) return Double.NaN;
					var nuoc = s.getFluidState();
					var hinh = s.getCollisionShape(w, oKhoi);
					double mat = Math.max(nuoc.isEmpty() ? -1 : nuoc.getHeight(w, oKhoi), hinh.isEmpty() ? -1 : hinh.max(Direction.Axis.Y));
					if (mat >= 0 && !(y + mat <= san)) san = y + mat;
				}
			}
			if (!Double.isNaN(san)) return san;
		}
		return Double.NaN;
	}

	// ---------- Đếm và đi ----------
	static void tick() {
		if (DANG.isEmpty()) return;
		for (Chuyen c : List.copyOf(DANG.values())) if (!buoc(c)) DANG.remove(c.p.getUUID(), c);
	}

	/** Một tick của chuyến đi; false = xong hoặc bỏ. */
	private static boolean buoc(Chuyen c) {
		ServerPlayer p = c.p;
		if (!p.isAlive() || p.hasDisconnected()) return false;
		if (Guc.dangGuc(p)) { // gục trong lúc đếm hoặc đợi nạp chỗ đến
			bao(p, "Bạn vừa gục nên thôi không đi nữa.", ChatFormatting.RED);
			return false;
		}
		if (c.dungYen && lech(c)) {
			bao(p, "Bạn bị xê dịch, đứng chỗ vắng rồi thử lại nhé.", ChatFormatting.RED);
			return false;
		}
		// vé nạp trước chỉ sống 20 tick sau khi chunk nạp xong; thôi đi thì thôi xin, vé tự hết
		if (++c.tuoi % 10 == 0) NapTruoc.xin(c.dich.w, c.dich.o);
		if (c.dem > 0) {
			if (c.dem % 20 == 0) p.sendOverlayMessage(Component.literal("Đứng yên, " + c.dem / 20 + " giây nữa về nhà."));
			c.dem--;
			return true;
		}
		if (!c.nap.isDone()) {
			if (++c.doi % 20 == 0) p.sendOverlayMessage(Component.literal("Đang tải chỗ đến, đợi chút nhé."));
			if (c.doi % 200 == 0) c.giuVe();
			if (c.doi <= CHO_NAP) return true;
			bao(p, "Chỗ đó tải lâu quá, thử lại sau nhé.", ChatFormatting.RED);
			return false;
		}
		Vec3 v = c.dich.cho.get();
		if (v == null) {
			bao(p, c.dich.hong, ChatFormatting.RED);
			if (c.laQuayLai) thoiGiuChet(p);
			if (c.duPhong == null) return false;
			c.dich = c.duPhong;
			c.duPhong = null;
			c.nap();
			return true;
		}
		boolean giuChet = false;
		if (c.laQuayLai) QUAY_LAI.remove(p.getUUID());
		else giuChet = ghiDiemKhiRoi(p); // ghi trước khi đi
		LenhNguoiChoi.den(p, c.dich.w, v, c.dich.yaw, c.dich.pitch);
		bao(p, c.dich.toi, ChatFormatting.GREEN);
		if (giuChet) baoGiuChet(p);
		Bridge.LOG.info("[DiChuyen] {} -> {} {}", p.getGameProfile().name(), c.dich.w.dimension().identifier(), BlockPos.containing(v).toShortString());
		return false;
	}

	/** Lệch quá 0,1 khối. Trong nước người tự chìm nổi nên chỉ tính ngang. */
	private static boolean lech(Chuyen c) {
		Vec3 d = c.p.position().subtract(c.dau);
		return !c.p.level().dimension().equals(c.chieuDau) || d.x * d.x + d.z * d.z > 0.01 || !c.p.isInWater() && Math.abs(d.y) > 0.1;
	}

	private static void biDanh(UUID id) {
		Chuyen c = DANG.get(id);
		if (c == null || !c.dungYen) return;
		DANG.remove(id);
		bao(c.p, "Bạn bị đánh, thôi không về nữa.", ChatFormatting.RED);
	}

	static void khiChet(ServerPlayer p) {
		DANG.remove(p.getUUID());
		ghiDiem(p, veDuoc(p.level().dimension(), p.getY(), p.level().getMinY()));
	}

	/** Chiều dựng tạm, xong là mất: hầm ngục và sân đấu raid. */
	private static boolean chieuTam(ResourceKey<Level> chieu) {
		return chieu.identifier().getNamespace().equals("mcendgame") || laSan(chieu);
	}

	/** Chiều sân đấu raid của 2.0: chỉ ở đó trong trận, xong trận thì sân được dọn cho đội khác. */
	static boolean laSan(ResourceKey<Level> chieu) {
		return chieu.identifier().toString().equals("thapdem:san");
	}

	/** Chết ở đây thì sau còn đưa về được không: chiều dựng tạm và dưới đáy thế giới thì chắc chắn không. */
	static boolean veDuoc(ResourceKey<Level> chieu, double y, int day) {
		return !chieuTam(chieu) && y >= day;
	}

	/** Quay lại vừa bị từ chối hẳn: vẫn nhớ chỗ đó nhưng không giữ nữa, để lần đi sau ghi đè được. */
	private static void thoiGiuChet(ServerPlayer p) {
		QUAY_LAI.computeIfPresent(p.getUUID(), (id, d) -> new Diem(d.chieu, d.cho, d.yaw, d.pitch, d.luc));
	}

	/** Nhớ chỗ đang đứng làm điểm Quay lại (sắp rời đi, hoặc vừa chết). */
	static void ghiDiem(ServerPlayer p) {
		ghiDiem(p, false);
	}

	/** Sắp về nhà hay tới căn cứ: ghi chỗ đang đứng, trừ khi đang giữ chỗ chết còn hạn (true = đang giữ). */
	private static boolean ghiDiemKhiRoi(ServerPlayer p) {
		if (choChet(p.getUUID())) return true;
		ghiDiem(p);
		return false;
	}

	static void baoGiuChet(ServerPlayer p) {
		if (CongTac.bat("g4.quaylai")) bao(p, "Quay lại vẫn đưa bạn về chỗ vừa chết.", ChatFormatting.GRAY);
	}

	private static void ghiDiem(ServerPlayer p, boolean chet) {
		if (laSan(p.level().dimension())) return; // giữ nguyên điểm cũ: chết trong sân không được xoá chỗ chết ngoài kia còn đồ
		QUAY_LAI.put(p.getUUID(), new Diem(p.level().dimension(), p.position(), p.getYRot(), p.getXRot(), System.currentTimeMillis(), chet));
	}

	/** Đang giữ chỗ chết còn hạn (đồ còn nằm đó): tới bạn, về nhà, tới căn cứ không được ghi đè. */
	static boolean choChet(UUID id) {
		Diem d = QUAY_LAI.get(id);
		return conHan(d) && d.chet;
	}

	private static void bao(ServerPlayer p, String t, ChatFormatting mau) {
		p.sendSystemMessage(DoKho.hien(t, mau));
	}

	/** Chỉ cho bộ tự kiểm: đang có chuyến chờ cho người này không. */
	static boolean dangDi(UUID id) {
		return DANG.containsKey(id);
	}
}
