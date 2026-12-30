package dq2congtrinh;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dqboss.BossApi;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.LenhChoi;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.ChorusPlantBlock;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LilyPadBlock;
import net.minecraft.world.level.block.MangroveRootsBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.LavaFluid;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Lối vào Miền Thắp Đêm (thapdem:mien), công tắc "mien": lệnh /mien hoặc nút trong Sổ. Người đi đứng yên 5 giây, bị đánh hay xê dịch thì huỷ.
 * Vào: tới chỗ khô gần tâm, ngoài mọi công trình, nhớ điểm vào của từng người. Ra: về đúng chỗ đã đi. Chết trong miền thì game lo như mọi nơi khác.
 * Chunk chỗ đến được nạp bằng vé trước rồi mới đọc khối, nên luồng game không đứng chờ.
 */
final class CongMien implements Goi2 {
	static final ResourceKey<Level> MIEN = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("thapdem", "mien"));
	private static final int DEM = 100;
	private static final int CHO_NAP = 600;
	/** Mỗi lần thử đọc các cột cách tâm không quá chừng này khối: vé bán kính 1 chunk luôn phủ đủ. */
	private static final int BAN_KINH = 16;
	/** Đi bộ ra được tới cách chỗ đáp chừng này khối thì coi là không bị nhốt. */
	static final int XA_RA = 8;
	/** Đất quanh đó cao hơn chân quá chừng này khối là đang ở đáy khe. */
	static final int KHE = 12;

	/** Loại ô của lưới tìm chỗ đáp. */
	static final int TRONG = 0, SAN = 1, NUOC = 2, NGUY = 3, LA = 4;

	/** Lưới khối để chọn chỗ đáp; bài thử đưa lưới giả vào. */
	interface Luoi {
		int o(int x, int y, int z);

		/** Độ cao khối cao nhất có thể khác ô trống của cột; thấp hơn đáy nghĩa là cột không đọc được. */
		int dinh(int x, int z);
	}

	/** Điều kiện thêm cho chỗ đặt chân. */
	interface Loc {
		boolean nhan(int x, int y, int z);
	}

	/** Một chỗ đã nhớ trong hồ sơ, ghi thành "chiều;x;y;z;yaw;pitch". */
	record Cho(String chieu, double x, double y, double z, float yaw, float pitch) {
		String ma() {
			return chieu + ";" + x + ";" + y + ";" + z + ";" + yaw + ";" + pitch;
		}

		static @Nullable Cho doc(String s) {
			String[] a = s.split(";");
			if (a.length != 6) return null;
			try {
				Cho c = new Cho(a[0], Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3]), Float.parseFloat(a[4]), Float.parseFloat(a[5]));
				return Double.isFinite(c.x + c.y + c.z + c.yaw + c.pitch) ? c : null;
			} catch (NumberFormatException e) {
				return null;
			}
		}
	}

	/**
	 * Thứ tự thử của một chuyến: quanh chỗ đã nhớ, quanh tâm miền, rồi mới tới chỗ dự phòng đã gặp dọc đường. Mỗi chuyến một bản riêng, không dính tới game.
	 * Chỗ dự phòng: ngoài công trình nhưng địa thế xấu thì hơn, trong công trình là hết cách.
	 */
	static final class TimDap {
		private final Deque<int[]> con = new ArrayDeque<>();
		private @Nullable Supplier<List<int[]>> tam;
		private int @Nullable [] nho, xau, trong, chot;

		/** nho {x, y, z}: chỗ vào lần trước. tam: các điểm quanh tâm miền, chỉ hỏi khi cần tới. */
		TimDap(int @Nullable [] nho, Supplier<List<int[]>> tam) {
			this.nho = nho;
			this.tam = tam;
			if (nho != null) con.addAll(diemThu(nho[0], nho[2]));
		}

		/** Chuyến về: chỉ một chỗ. */
		TimDap(int x, int z) {
			con.add(new int[] {x, z});
		}

		/** Tâm chỗ thử kế tiếp {x, z}; null là hết cách. */
		int @Nullable [] tiep() {
			if (con.isEmpty() && tam != null) {
				con.addAll(tam.get());
				tam = null;
			}
			if (con.isEmpty() && chot == null) {
				chot = xau != null ? xau : trong;
				if (chot != null) con.add(new int[] {chot[0], chot[2]});
			}
			return con.poll();
		}

		/** Chỗ đặt chân {x, y, z} quanh (cx, cz), đất ở đó đã nạp; null là chưa ưng, thử chỗ kế. goc: lưới thật; dat: lưới coi cây cối như lá. */
		int @Nullable [] xet(Luoi goc, Luoi dat, int cx, int cz, int day, Loc ngoai) {
			if (chot != null) return dapDuoc(goc, chot[0], chot[1], chot[2]) ? chot : chonCho(goc, cx, cz, BAN_KINH, day);
			int[] cu = nho;
			nho = null;
			if (cu != null && dapDuoc(goc, cu[0], cu[1], cu[2])) {
				if (ngoai.nhan(cu[0], cu[1], cu[2])) return cu;
				trong = cu;
			}
			int[] a = chonCho(dat, cx, cz, BAN_KINH, day, (x, y, z) -> ngoai.nhan(x, y, z) && diaTheTot(dat, x, y, z));
			if (a != null) return a;
			if (xau == null) xau = chonCho(goc, cx, cz, BAN_KINH, day, ngoai);
			if (xau == null && trong == null) trong = chonCho(goc, cx, cz, BAN_KINH, day);
			return null;
		}
	}

	private static final class Chuyen {
		final ServerPlayer p;
		final boolean ve;
		/** Chỉ chuyến người chơi tự xin mới đòi đứng yên; đưa ra khỏi miền đã đóng thì không. */
		final boolean dungYen;
		final Vec3 dau;
		final ResourceKey<Level> tu;
		final TimDap tim;
		/** Chỗ phải về; chuyến vào thì null. */
		final @Nullable Cho nho;
		/** null khi về giường hoặc điểm sinh. */
		@Nullable ServerLevel w;
		BlockPos o = BlockPos.ZERO;
		@Nullable CompletableFuture<?> nap;
		int dem, doi, tuoi;

		Chuyen(ServerPlayer p, boolean ve, boolean dungYen, @Nullable ServerLevel w, @Nullable Cho nho, TimDap tim) {
			this.p = p;
			this.ve = ve;
			this.dungYen = dungYen;
			this.w = w;
			this.nho = nho;
			this.tim = tim;
			dau = p.position();
			tu = p.level().dimension();
			dem = dungYen ? DEM : 0;
		}

		/** Xin chunk quanh chỗ thử kế tiếp; false là không còn chỗ nào. */
		boolean nap() {
			int[] d = tim.tiep();
			if (d == null) return false;
			o = new BlockPos(d[0], 64, d[1]);
			doi = 0;
			nap = w.getChunkSource().addTicketAndLoadWithRadius(TicketType.PORTAL, ChunkPos.containing(o), 1);
			return true;
		}
	}

	private static final Map<UUID, Chuyen> DANG = new HashMap<>();

	@Override
	public void dangKy() {
		// công tắc tắt giữa chừng thì lệnh vẫn mở chừng nào còn người đứng trong miền, để họ có lối về
		LenhChoi.dang("mien", (p, a) -> {
			if (p.level().dimension().equals(MIEN)) ve(p);
			else if (Bat.co("mien")) vao(p);
			else Chu.chat(p, "Miền Thắp Đêm đang đóng.", ChatFormatting.GRAY);
		}, () -> Bat.co("mien") || conNguoiTrongMien());
		DanSan.dangKy();
		Nhip2.moi(1, s -> nhip());
		Nhip2.CHET.add(p -> DANG.remove(p.getUUID()));
		Nhip2.RA.add(p -> DANG.remove(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> DANG.clear());
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> {
			if (DANG.isEmpty() || !(e instanceof ServerPlayer p) || !(nhan > 0 || chan)) return;
			Chuyen c = DANG.get(p.getUUID());
			if (c != null && c.dungYen) {
				DANG.remove(p.getUUID());
				Chu.chat(p, "Bạn bị đánh, lối đi đã khép.", ChatFormatting.RED);
			}
		});
		Nhip2.BOSS_HA.add((s, ma, duCong, lanDau, trongRaid) -> {
			if (!Bat.co("mien")) return;
			for (UUID u : duCong) {
				ServerPlayer p = s.getPlayerList().getPlayer(u);
				if (p == null || HoSo.docSo(p, "mien.boss") > 0) continue;
				HoSo.ghiSo(p, "mien.boss", 1);
				Chu.chat(p, "Lối vào Miền Thắp Đêm đã mở. Gõ /mien để đi.", ChatFormatting.GOLD);
			}
		});
		// vào lại game mà còn đứng trong miền đã tắt: đưa ra, sau một giây cho người chơi nạp xong
		Nhip2.VAO.add(vao -> {
			UUID id = vao.getUUID();
			Nhip2.sau(20, () -> {
				ServerPlayer p = Nhip2.server() == null ? null : Nhip2.server().getPlayerList().getPlayer(id);
				if (p != null && p.level().dimension().equals(MIEN) && !Bat.co("mien")) {
					Chu.chat(p, "Miền Thắp Đêm đang đóng, đưa bạn về chỗ cũ.", ChatFormatting.GRAY);
					batDauVe(p, false);
				}
			});
		});
	}

	private static boolean conNguoiTrongMien() {
		var s = Nhip2.server();
		return s != null && s.getPlayerList().getPlayers().stream().anyMatch(p -> p.level().dimension().equals(MIEN));
	}

	// ---------- Xin đi ----------
	static boolean daHaBoss(ServerPlayer p) {
		if (HoSo.docSo(p, "mien.boss") > 0) return true;
		for (String ma : Kho2.tatCa("boss").keySet()) if (HoSo.docSo(p, khoaBoss(ma)) > 0) return true;
		try { // boss hạ từ trước khi có miền chỉ nằm trong sổ của hệ boss
			for (var b : BossApi.danhSach()) if (BossApi.daHa(b.ma(), p.getUUID())) return true;
		} catch (RuntimeException | LinkageError e) {
			Khoi2.LOG.warn("[mien] khong hoi duoc so boss: {}", e.toString());
		}
		return false;
	}

	static String khoaBoss(String ma) {
		return Mon2.khoa("boss2." + ma);
	}

	/** Chiều dựng tạm: không mở lối từ đó và không đưa ai về đó. */
	static boolean tamThoi(String chieu) {
		return chieu.startsWith("mcendgame:") || chieu.equals("thapdem:san");
	}

	private static boolean roiDuoc(ServerPlayer p) {
		if (DANG.containsKey(p.getUUID())) Chu.nhanh(p, "Lối đang mở, đứng yên chờ nhé.", ChatFormatting.GRAY);
		else if (!p.isAlive() || p.isSpectator() || Guc.dangGuc(p)) Chu.chat(p, "Lúc này chưa đi được.", ChatFormatting.RED);
		else return true;
		return false;
	}

	static void vao(ServerPlayer p) {
		if (!Bat.co("mien") || p.level().dimension().equals(MIEN) || !roiDuoc(p)) return;
		if (tamThoi(p.level().dimension().identifier().toString())) {
			Chu.chat(p, "Ở đây không mở được lối. Ra ngoài rồi thử lại.", ChatFormatting.RED);
			return;
		}
		if (!daHaBoss(p)) {
			Chu.chat(p, "Lối vào còn khép. Hạ một boss bất kỳ thì mở.", ChatFormatting.GRAY);
			return;
		}
		ServerLevel w = p.level().getServer().getLevel(MIEN);
		if (w == null) {
			Chu.chat(p, "Máy chủ chưa dựng được Miền Thắp Đêm.", ChatFormatting.RED);
			return;
		}
		Cho cu = Cho.doc(HoSo.docChu(p, "mien.vao"));
		int[] nho = cu == null || !w.getWorldBorder().isWithinBounds(cu.x, cu.z) ? null : new int[] {(int) Math.floor(cu.x), (int) Math.floor(cu.y), (int) Math.floor(cu.z)};
		batDau(new Chuyen(p, false, true, w, null, new TimDap(nho, () -> tamBo(w))));
	}

	static void ve(ServerPlayer p) {
		if (p.level().dimension().equals(MIEN) && roiDuoc(p)) batDauVe(p, true);
	}

	private static void batDauVe(ServerPlayer p, boolean dungYen) {
		Cho cu = Cho.doc(HoSo.docChu(p, "mien.ve"));
		ServerLevel w = null;
		if (cu != null && !tamThoi(cu.chieu) && Identifier.tryParse(cu.chieu) instanceof Identifier id) {
			ResourceKey<Level> chieu = ResourceKey.create(Registries.DIMENSION, id);
			if (!chieu.equals(MIEN)) w = p.level().getServer().getLevel(chieu);
		}
		batDau(new Chuyen(p, true, dungYen, w, cu, w == null ? new TimDap(0, 0) : new TimDap((int) Math.floor(cu.x), (int) Math.floor(cu.z))));
	}

	private static void batDau(Chuyen c) {
		if (c.w != null) c.nap();
		DANG.put(c.p.getUUID(), c);
		if (c.dungYen) c.p.level().playSound(null, c.p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.4f);
	}

	/** Đất liền gần tâm miền nhất (hỏi nguồn quần xã, chưa sinh chunk nào), rồi các chỗ thử quanh đó. */
	static List<int[]> tamBo(ServerLevel w) {
		var bo = w.findClosestBiome3d(h -> h.unwrapKey().map(k -> datLien(k.identifier().toString())).orElse(false), new BlockPos(0, 72, 0), 2048, 64, 64);
		return bo == null ? diemThu(0, 0) : diemThu(bo.getFirst().getX(), bo.getFirst().getZ());
	}

	/** Biển sâu là nước; bãi triều nằm vắt qua mép biển nên phần lớn cũng ngập. */
	static boolean datLien(String quanXa) {
		return !quanXa.equals("thapdem:bien_sau") && !quanXa.equals("thapdem:bai_trieu");
	}

	// ---------- Đếm và đi ----------
	private static void nhip() {
		if (DANG.isEmpty()) return;
		for (Chuyen c : List.copyOf(DANG.values())) {
			boolean con = false;
			try {
				con = buoc(c);
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[mien] bo chuyen cua {}", c.p.getGameProfile().name(), e);
				Chu.chat(c.p, "Lối đi trục trặc, thử lại sau nhé.", ChatFormatting.RED);
			}
			if (!con) DANG.remove(c.p.getUUID(), c);
		}
	}

	/** Một tick của chuyến đi; false là xong hoặc bỏ. */
	private static boolean buoc(Chuyen c) {
		ServerPlayer p = c.p;
		if (!p.isAlive() || p.isRemoved() || p.hasDisconnected() || Guc.dangGuc(p)) return false;
		if (!c.ve && !Bat.co("mien")) {
			Chu.chat(p, "Lối vào vừa đóng.", ChatFormatting.GRAY);
			return false;
		}
		if (!p.level().dimension().equals(c.tu) || c.dungYen && lech(p, c.dau)) {
			Chu.chat(p, "Bạn xê dịch nên lối đã khép. Đứng yên rồi thử lại.", ChatFormatting.RED);
			return false;
		}
		if (++c.tuoi % 4 == 0 && c.dungYen) {
			p.level().sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 16, 0.4, 0.6, 0.4, 0.3);
			p.level().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.2, p.getZ(), 2, 0.5, 0.1, 0.5, 0.02);
		}
		if (c.dem > 0) {
			if (c.dem % 20 == 0) Chu.nhanh(p, "Đứng yên, " + c.dem / 20 + " giây nữa lối mở.", ChatFormatting.LIGHT_PURPLE);
			c.dem--;
			return true;
		}
		if (c.w == null) {
			TeleportTransition t = p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
			if (t.newLevel().dimension().equals(MIEN)) t = TeleportTransition.createDefault(p, TeleportTransition.DO_NOTHING); // giường nằm trong miền
			p.stopRiding();
			p.teleport(t);
			p.resetFallDistance();
			Chu.chat(p, "Chỗ cũ không dùng được, đã đưa bạn về giường hoặc điểm sinh.", ChatFormatting.GREEN);
			return false;
		}
		if (!c.nap.isDone()) {
			if (++c.doi % 20 == 0) Chu.nhanh(p, "Đang mở đường, đợi chút nhé.", ChatFormatting.GRAY);
			if (c.doi % 100 == 0) c.w.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(c.o), 1);
			if (c.doi <= CHO_NAP) return true;
			Chu.chat(p, "Đường đi tải lâu quá, thử lại sau nhé.", ChatFormatting.RED);
			return false;
		}
		Vec3 v = c.ve ? choVe(c) : choDap(c);
		if (v == null) {
			if (c.nap()) return true;
			if (!c.ve) {
				Chu.chat(p, "Chưa tìm được chỗ đặt chân khô ráo, thử lại sau nhé.", ChatFormatting.RED);
				return false;
			}
			c.w = null;
			return true;
		}
		float yaw = p.getYRot(), pitch = p.getXRot();
		if (c.ve) {
			yaw = c.nho.yaw;
			pitch = c.nho.pitch;
		} else {
			HoSo.ghiChu(p, "mien.ve", new Cho(c.tu.identifier().toString(), p.getX(), p.getY(), p.getZ(), yaw, pitch).ma());
			// chỗ dự phòng trong công trình thì không nhớ: lần sau tìm lại từ tâm miền
			HoSo.ghiChu(p, "mien.vao", trongCongTrinh(c.w, (int) Math.floor(v.x), (int) Math.floor(v.z)) ? "" : new Cho(MIEN.identifier().toString(), v.x, v.y, v.z, yaw, pitch).ma());
		}
		den(p, c.w, v, yaw, pitch);
		Chu.chat(p, c.ve ? "Đã về chỗ cũ." : "Đã tới Miền Thắp Đêm. Gõ /mien để về chỗ vừa đi.", ChatFormatting.GREEN);
		return false;
	}

	/** Lệch quá 0,1 khối; trong nước người tự chìm nổi nên chỉ tính ngang. */
	private static boolean lech(ServerPlayer p, Vec3 dau) {
		Vec3 d = p.position().subtract(dau);
		return d.x * d.x + d.z * d.z > 0.01 || !p.isInWater() && Math.abs(d.y) > 0.1;
	}

	private static void den(ServerPlayer p, ServerLevel w, Vec3 v, float yaw, float pitch) {
		if (p.isSleeping()) p.stopSleeping();
		p.stopRiding();
		p.teleportTo(w, v.x, v.y, v.z, Set.of(), yaw, pitch, true);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		if (!p.getAbilities().flying && w.noCollision(new AABB(v.x - 0.3, v.y - 4, v.z - 0.3, v.x + 0.3, v.y, v.z + 0.3)) && w.getFluidState(BlockPos.containing(v)).isEmpty())
			p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200));
		w.playSound(null, BlockPos.containing(v), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8f, 1.6f);
	}

	// ---------- Chỗ đến ----------
	private static @Nullable Vec3 choDap(Chuyen c) {
		ServerLevel w = c.w;
		int[] a = c.tim.xet(luoi(w), luoi(w, CongMien::loaiDat), c.o.getX(), c.o.getZ(), w.getMinY() + 1, (x, y, z) -> !trongCongTrinh(w, x, z));
		return a == null ? null : new Vec3(a[0] + 0.5, a[1], a[2] + 0.5);
	}

	/**
	 * Chunk chứa cột này có công trình của mod chạm vào không. Hỏi sổ tham chiếu của chính chunk ấy, vì chunk gốc của công trình có thể nằm ngoài
	 * phần đất chuyến đi nạp. Chunk sinh dở chưa có sổ thì getChunkNow không trả về, và coi như có.
	 */
	static boolean trongCongTrinh(ServerLevel w, int x, int z) {
		LevelChunk c = w.getChunkSource().getChunkNow(x >> 4, z >> 4);
		if (c == null) return true;
		var so = w.registryAccess().lookupOrThrow(Registries.STRUCTURE);
		for (var e : c.getAllReferences().entrySet()) {
			Identifier id = e.getValue().isEmpty() ? null : so.getKey(e.getKey());
			if (id != null && id.getNamespace().equals("thapdem")) return true;
		}
		return false;
	}

	/** Đúng chỗ đã đi; chỗ đó nay bị lấp hay mất sàn thì lấy chỗ sát bên, rồi mới tới chỗ khô quanh đó. */
	private static @Nullable Vec3 choVe(Chuyen c) {
		Vec3 goc = new Vec3(c.nho.x, c.nho.y, c.nho.z);
		for (int dy : new int[] {0, 1, -1, 2}) {
			for (int r = 0; r <= 1; r++) {
				for (int[] d : vong(r)) {
					Vec3 v = goc.add(d[0], dy, d[1]);
					if (yen(c.w, c.p, v)) return v;
				}
			}
		}
		int[] a = chonCho(luoi(c.w), c.o.getX(), c.o.getZ(), BAN_KINH, c.w.getMinY() + 1);
		return a == null ? null : new Vec3(a[0] + 0.5, a[1], a[2] + 0.5);
	}

	private static boolean yen(ServerLevel w, ServerPlayer p, Vec3 v) {
		AABB hop = p.getDimensions(Pose.STANDING).makeBoundingBox(v).deflate(1e-7);
		if (!w.noCollision(p, hop) || w.getBlockStates(hop.expandTowards(0, -1, 0)).anyMatch(s -> loai(s) == NGUY)) return false;
		return p.getAbilities().flying || !w.getFluidState(BlockPos.containing(v)).isEmpty()
			// hỏi sàn không kèm người: giàn giáo chỉ đỡ ai đang ở cao hơn nó, mà người ấy còn ở miền, thấp hơn căn cứ trên trời
			|| rotAnToan(sau -> !w.noCollision(hop.expandTowards(0, -sau, 0)),
				sau -> w.getBlockStates(hop.expandTowards(0, -sau, 0)).anyMatch(s -> loai(s) == NGUY));
	}

	/** Rơi từ chỗ này xuống: gặp sàn trong 3 khối mà trước đó không gặp gì nguy. coSan, coNguy nhận độ sâu 1 tới 3 dưới chân. */
	static boolean rotAnToan(IntPredicate coSan, IntPredicate coNguy) {
		for (int sau = 1; sau <= 3; sau++) {
			if (coSan.test(sau)) return true;
			if (coNguy.test(sau)) return false;
		}
		return false;
	}

	/** Chỉ đọc chunk đã nạp; chunk chưa nạp hay ngoài biên thế giới coi là chỗ nguy. */
	static Luoi luoi(ServerLevel w) {
		return luoi(w, CongMien::loai);
	}

	private static Luoi luoi(ServerLevel w, ToIntFunction<BlockState> loai) {
		var o = new BlockPos.MutableBlockPos();
		return new Luoi() {
			private @Nullable LevelChunk chunk(int x, int z) {
				return w.getWorldBorder().isWithinBounds(o.set(x, 0, z)) ? w.getChunkSource().getChunkNow(x >> 4, z >> 4) : null;
			}

			@Override
			public int o(int x, int y, int z) {
				LevelChunk c = chunk(x, z);
				return c == null ? NGUY : loai.applyAsInt(c.getBlockState(o.set(x, y, z)));
			}

			@Override
			public int dinh(int x, int z) {
				LevelChunk c = chunk(x, z);
				return c == null ? Integer.MIN_VALUE : c.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
			}
		};
	}

	static int loai(BlockState s) {
		var nuoc = s.getFluidState();
		Block b = s.getBlock();
		if (nuoc.getType() instanceof LavaFluid || b instanceof BaseFireBlock || b instanceof CactusBlock || b instanceof CampfireBlock
			|| b instanceof SweetBerryBushBlock || b == Blocks.MAGMA_BLOCK || b == Blocks.POWDER_SNOW || b == Blocks.POINTED_DRIPSTONE) return NGUY;
		if (!nuoc.isEmpty()) return NUOC;
		if (b instanceof LeavesBlock) return LA;
		return s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty() ? TRONG : SAN;
	}

	/** Như loai, nhưng thân, mũ nấm và những thứ mọc cao khác là cây chứ không phải đất: tìm chỗ đáp thì nhìn xuyên xuống dưới. */
	static int loaiDat(BlockState s) {
		int o = loai(s);
		Block b = s.getBlock();
		return o == SAN && (b instanceof HugeMushroomBlock || b == Blocks.NETHER_WART_BLOCK || b == Blocks.WARPED_WART_BLOCK || b == Blocks.SHROOMLIGHT || b instanceof BambooStalkBlock
			|| b instanceof ChorusPlantBlock || b instanceof ChorusFlowerBlock || b instanceof LilyPadBlock || b instanceof MangroveRootsBlock) ? LA : o;
	}

	/** Chân ở y: chân và đầu trống, ngay dưới là sàn đặc, quanh đó không có dung nham hay lửa. */
	static boolean dapDuoc(Luoi l, int x, int y, int z) {
		if (l.o(x, y, z) != TRONG || l.o(x, y + 1, z) != TRONG || l.o(x, y - 1, z) != SAN) return false;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				for (int dy = -1; dy <= 1; dy++) if (l.o(x + dx, y + dy, z + dz) == NGUY) return false;
			}
		}
		return true;
	}

	/** Chỗ đáp được này có đáng chọn không: không sát mép vực, không ở đáy khe, đi bộ ra ngoài được. */
	static boolean diaTheTot(Luoi l, int x, int y, int z) {
		return !matVuc(l, x, y, z) && !dayKhe(l, x, y, z) && coLoiRa(l, x, y, z);
	}

	/** Một trong tám cột sát bên tụt quá 3 khối, hoặc rơi xuống đó là gặp chỗ nguy. */
	static boolean matVuc(Luoi l, int x, int y, int z) {
		for (int[] d : vong(1)) {
			int sau = 0;
			while (sau <= 4 && l.o(x + d[0], y - sau, z + d[1]) == TRONG) sau++;
			if (sau > 4 || l.o(x + d[0], y - sau, z + d[1]) == NGUY) return true;
		}
		return false;
	}

	/** Từ nửa số hướng trở lên có đất cao hơn hẳn: khe vực dài thì đi dọc đáy vẫn được mà không leo lên được. */
	static boolean dayKhe(Luoi l, int x, int y, int z) {
		int cao = 0;
		for (int[] d : vong(1)) if (datCaoToi(l, x + d[0] * XA_RA, z + d[1] * XA_RA, y + KHE)) cao++;
		return cao >= 4;
	}

	/** Cột này có đất từ độ cao y trở lên không; tán cây cao thì không phải đất. */
	private static boolean datCaoToi(Luoi l, int x, int z, int y) {
		for (int h = l.dinh(x, z); h >= y; h--) {
			int o = l.o(x, h, z);
			if (o != TRONG && o != LA) return true;
		}
		return false;
	}

	/** Đi bộ (nhảy lên 1, xuống tối đa 3, bơi được) ra tới cách đây XA_RA khối: không phải lòng giếng, ngọn cột hay mặt tán cây. */
	static boolean coLoiRa(Luoi l, int x, int y, int z) {
		Deque<BlockPos> con = new ArrayDeque<>();
		Set<BlockPos> da = new HashSet<>();
		con.add(new BlockPos(x, y, z));
		while (!con.isEmpty()) {
			BlockPos c = con.removeLast(); // đi sâu trước: chỗ thoáng thì vài bước là tới
			int a = c.getX(), b = c.getY(), e = c.getZ();
			if (Math.max(Math.abs(a - x), Math.abs(e - z)) >= XA_RA) return true;
			if (!da.add(c)) continue;
			for (Direction h : Direction.Plane.HORIZONTAL) {
				int k = a + h.getStepX(), m = e + h.getStepZ();
				if (lot(l.o(a, b + 2, e)) && dung(l, k, b + 1, m)) con.add(new BlockPos(k, b + 1, m));
				if (!lot(l.o(k, b + 1, m))) continue;
				for (int sau = 0; sau <= 3 && lot(l.o(k, b - sau, m)); sau++) if (dung(l, k, b - sau, m)) {
					con.add(new BlockPos(k, b - sau, m));
					break;
				}
			}
			if (l.o(a, b, e) == NUOC) for (int dy = -1; dy <= 1; dy += 2) if (Math.abs(b + dy - y) <= BAN_KINH && dung(l, a, b + dy, e)) con.add(new BlockPos(a, b + dy, e));
		}
		return false;
	}

	private static boolean lot(int o) {
		return o == TRONG || o == NUOC;
	}

	private static boolean dung(Luoi l, int x, int y, int z) {
		int o = l.o(x, y, z);
		if (!lot(o) || !lot(l.o(x, y + 1, z))) return false;
		int duoi = l.o(x, y - 1, z);
		return o == NUOC || duoi == SAN || duoi == LA;
	}

	/** Chỗ đáp {x, y, z} gần (cx, cz) nhất trên mặt đất, không chui xuống dưới nước hay dung nham; null là quanh đây không có. */
	static int @Nullable [] chonCho(Luoi l, int cx, int cz, int banKinh, int day) {
		return chonCho(l, cx, cz, banKinh, day, (x, y, z) -> true);
	}

	static int @Nullable [] chonCho(Luoi l, int cx, int cz, int banKinh, int day, Loc loc) {
		for (int r = 0; r <= banKinh; r++) {
			for (int[] d : vong(r)) {
				int x = cx + d[0], z = cz + d[1];
				for (int y = l.dinh(x, z); y >= day; y--) {
					int o = l.o(x, y, z);
					if (o == TRONG || o == LA) continue;
					if (o == SAN && dapDuoc(l, x, y + 1, z) && loc.nhan(x, y + 1, z)) return new int[] {x, y + 1, z};
					break;
				}
			}
		}
		return null;
	}

	/** Các ô {dx, dz} trên viền hình vuông cách tâm đúng r. */
	static List<int[]> vong(int r) {
		List<int[]> ra = new ArrayList<>();
		if (r == 0) ra.add(new int[] {0, 0});
		for (int i = -r; i < r; i++) {
			ra.add(new int[] {i, -r});
			ra.add(new int[] {r, i});
			ra.add(new int[] {-i, r});
			ra.add(new int[] {-r, -i});
		}
		return ra;
	}

	/** Tâm các chỗ thử: điểm gốc, rồi hai vòng tám hướng xa dần. */
	static List<int[]> diemThu(int gx, int gz) {
		List<int[]> ra = new ArrayList<>();
		ra.add(new int[] {gx, gz});
		for (int xa : new int[] {96, 240}) for (int[] d : vong(1)) ra.add(new int[] {gx + d[0] * xa, gz + d[1] * xa});
		return ra;
	}
}
