package dq2congtrinh;

import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.So2;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Ngay;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * Bài tự kiểm trong game "the-gioi-2": dòng 13 tới 24 của bảng 5A (việc trong công trình, bảng rơi, dò tìm, sân đấu). Chỉ có trên máy thử.
 * Lệnh place của game chỉ đặt khối, không ghi công trình vào chunk, nên ChiMuc không thấy; bài tự ghi thêm phần ấy và gỡ ra lúc dọn.
 */
final class Thu2B implements Goi2 {
	private static final String A = "ThuTg2A", B = "ThuTg2B", C = "ThuTg2C";
	private static final List<String> NGUOI = List.of(A, B, C);
	/** Khoá cha đứng trước khoá con: bật lần lượt rồi mới đọc khoá sau thì ra đúng trạng thái riêng của khoá ấy. */
	private static final List<String> KHOA = List.of("mien", "nd", "nd.congtrinh", "nd.quai", "nd.boss", "so2");
	private static final TicketType VE = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE);
	private static final int CO = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
	private static final String SO_VIEC = "ctviec", THE_NHEN = "thu2b.nhen";
	/** Hai công trình của bài cách nhau ít nhất chừng này khối, để đứng ở nơi này là đã xa nơi kia quá 96 khối. */
	private static final int CACH_NHAU = 192;
	/** Số đo sinh đất: cạnh hình vuông chunk mỗi chiều, và đợi tối đa chừng này tick mỗi chiều để cả bài không quá hạn. */
	private static final int CANH_DO = 8, HAN_DO = 1200;
	/** Từ độ sáng này nhện thôi tự đánh (SpiderTargetGoal của game). */
	private static final double NHEN_HIEN = 0.5;
	/** Lúc tick đang chạy bắt đầu, nano giây. */
	private static long dauTick;

	@Override
	public void dangKy() {
		if (BaiThu2.MAY_THU) ServerTickEvents.START_SERVER_TICK.register(s -> dauTick = System.nanoTime());
		BaiThu2.dang("the-gioi-2", b -> new Chay(b).soan());
	}

	// ---------- Phần thuần ----------
	/** Số nhận được có đúng bằng goc nhân hệ số không; phần lẻ được làm tròn có may rủi nên lên hay xuống đều đúng. */
	static boolean phanDung(long nhan, int goc, double heSo) {
		return nhan >= (long) Math.floor(goc * heSo + 1e-9) && nhan <= (long) Math.ceil(goc * heSo - 1e-9);
	}

	/** Điểm nằm ngoài hộp theo bề ngang, cách mép xa khối, đi thẳng ra từ điểm cua về phía mép gần nó nhất. */
	static Vec3 ngoaiCua(BoundingBox h, Vec3 cua, double xa) {
		double tay = cua.x - h.minX(), dong = h.maxX() + 1 - cua.x, bac = cua.z - h.minZ(), nam = h.maxZ() + 1 - cua.z;
		double gan = Math.min(Math.min(tay, dong), Math.min(bac, nam));
		if (gan == tay) return new Vec3(h.minX() - xa, cua.y, cua.z);
		if (gan == dong) return new Vec3(h.maxX() + 1 + xa, cua.y, cua.z);
		return new Vec3(cua.x, cua.y, gan == bac ? h.minZ() - xa : h.maxZ() + 1 + xa);
	}

	/** Độ sáng 0 tới 1 mà game hỏi khi quyết định nhện có tự đánh không: muc 0 tới 15 của ô, nen là ambient_light của chiều. */
	static double doSang(int muc, double nen) {
		double x = muc / 15.0;
		return nen + (1 - nen) * x / (4 - 3 * x);
	}

	static String gio(long dongHo) {
		return "ngay " + Math.floorDiv(dongHo, 24000L) + " tick " + Math.floorMod(dongHo, 24000L);
	}

	/** Một dòng của bảng: đã hỏng giữa chừng thì các bước còn lại của riêng dòng ấy bị bỏ, dòng khác vẫn chạy. */
	private static final class Dong {
		final String ten;
		boolean bo;

		Dong(String ten) {
			this.ten = ten + " ";
		}
	}

	/** Quái đã thấy trong một công trình. */
	private static final class Dem {
		final Set<UUID> thay = new HashSet<>();
		int dauDan, ket;
	}

	/**
	 * Một lượt đo sinh 64 chunk chưa sinh của một chiều, mỗi lượt xin một hàng 8 chunk. Cách xin và cách tính giống hàm nap của bài the-gioi-1
	 * để hai số đo so được với nhau.
	 */
	private static final class DoSinh {
		final ServerLevel w;
		final BlockPos tam;
		final ChunkPos goc;
		final long[] xin = new long[CANH_DO * CANH_DO];
		final AtomicLongArray xong = new AtomicLongArray(CANH_DO * CANH_DO);
		int hang, daVe;
		final long dau = System.nanoTime();
		long truoc = dau, nhipMax;

		DoSinh(ServerLevel w, BlockPos tam) {
			this.w = w;
			this.tam = tam;
			goc = new ChunkPos((tam.getX() >> 4) - CANH_DO / 2, (tam.getZ() >> 4) - CANH_DO / 2);
		}

		ChunkPos chunk(int i) {
			return new ChunkPos(goc.x() + i % CANH_DO, goc.z() + i / CANH_DO);
		}

		/** Gọi mỗi tick; true khi cả 64 chunk đã nạp xong. */
		boolean nhip() {
			long nay = System.nanoTime();
			nhipMax = Math.max(nhipMax, nay - truoc);
			truoc = nay;
			for (int i = 0; i < daVe; i++) if (xong.get(i) == 0) return false;
			if (hang == CANH_DO) {
				for (int i = 0; i < xin.length; i++) if (w.getChunkSource().getChunkNow(chunk(i).x(), chunk(i).z()) == null) return false;
				return true;
			}
			for (int x = 0; x < CANH_DO; x++) {
				int i = daVe++;
				xin[i] = System.nanoTime();
				w.getChunkSource().addTicketAndLoadWithRadius(VE, chunk(i), 0).whenComplete((k, loi) -> xong.set(i, System.nanoTime()));
			}
			hang++;
			return false;
		}

		String soDo() {
			int n = 0;
			long tong = 0, lau = 0;
			for (int i = 0; i < daVe; i++) {
				long x = xong.get(i);
				if (x == 0) continue;
				n++;
				tong = Math.max(tong, x - dau);
				lau = Math.max(lau, x - xin[i]);
			}
			return String.format(java.util.Locale.ROOT, "%d/%d chunk xong, trung binh %.1f ms mot chunk, cho lau nhat %.0f ms tu luc xin, khoang dai nhat giua hai tick %.0f ms",
				n, xin.length, tong / 1e6 / Math.max(n, 1), lau / 1e6, nhipMax / 1e6);
		}

		/** Gỡ mọi vé đã xin; gọi nhiều lần cũng được. */
		void go() {
			for (int i = 0; i < daVe; i++) w.getChunkSource().removeTicketWithRadius(VE, chunk(i), 0);
			daVe = 0;
			hang = CANH_DO;
		}
	}

	// ---------- Một lần chạy ----------
	private static final class Chay {
		final BaiThu2.Bai b;
		final MinecraftServer s;
		final int tu = Nhip2.tick();
		final Map<String, Boolean> khoaCu = new LinkedHashMap<>();
		final Map<String, Vec3> nha = new HashMap<>();
		final Map<String, UUID> id = new HashMap<>();
		/** Người -> khoá hồ sơ -> số lúc đầu. */
		final Map<String, Map<String, Long>> hoSoCu = new HashMap<>();
		final List<String> vao = new ArrayList<>(), ra = new ArrayList<>();
		final Noi.OCongTrinh ngheVao = (p, ma, hop, quay, khoa) -> vao.add(p.getScoreboardName() + "|" + ma + "|" + khoa);
		final Noi.OCongTrinh ngheRa = (p, ma, hop, quay, khoa) -> ra.add(p.getScoreboardName() + "|" + ma + "|" + khoa);
		/** tatCa: mọi công trình của bài, kể cả nơi chỉ mới xin chunk; dung: nơi đã đặt khối. */
		final List<CongTrinh> tatCa = new ArrayList<>(), dung = new ArrayList<>();
		final Map<BlockPos, BlockState> khoiGiuong = new LinkedHashMap<>();
		final List<Noi.San> san = new ArrayList<>();
		final List<Entity> thucThe = new ArrayList<>();
		final List<DoSinh> doSinh = new ArrayList<>();
		final String tenDo = "thu2b " + System.nanoTime();
		ServerLevel mien;
		int @Nullable [] tamBo;
		int iViTri;
		List<int[]> viTri = List.of();
		@Nullable Difficulty khoCu;
		@Nullable Long gioCu;

		Chay(BaiThu2.Bai b) {
			this.b = b;
			s = b.s;
		}

		// ---- khung bước ----
		void lam(Dong d, BaiThu2.Viec v) {
			b.lam(() -> {
				if (d.bo) return;
				try {
					v.chay();
				} catch (Exception | LinkageError e) {
					nem(d, e);
				}
			});
		}

		private void nem(Dong d, Throwable e) {
			d.bo = true;
			b.kiem(d.ten + "nem loi, bo phan con lai cua dong nay", false, e);
			Khoi2.LOG.error("[2.0] bai thu the-gioi-2, {}", d.ten, e);
		}

		/** Đợi có hạn; quá hạn thì chỉ dòng này hỏng. Cứ 10 giây in một dòng để bộ chạy không tưởng bài đã im. */
		void doi(Dong d, String y, int han, BooleanSupplier dung) {
			cho(d, y, han, true, dung);
		}

		void cho(Dong d, String y, int han, boolean batBuoc, BooleanSupplier dung) {
			int[] n = {0};
			b.doi(d.ten + y, han + 20, () -> {
				if (d.bo) return true;
				if (++n[0] % 200 == 0) ghi(d.ten + "dang doi " + y + ", da " + n[0] + " tick");
				try {
					if (dung.getAsBoolean()) return true;
				} catch (RuntimeException | LinkageError e) {
					nem(d, e);
					return true;
				}
				if (n[0] < han) return false;
				if (batBuoc) {
					d.bo = true;
					b.kiem(d.ten + "doi " + y, false, "qua " + han + " tick");
				}
				return true;
			});
		}

		void nghi(Dong d, int tick) {
			int[] n = {0};
			cho(d, "nghi", tick + 5, false, () -> ++n[0] >= tick);
		}

		static void ghi(String chu) {
			Khoi2.LOG.info("[Thu] {}", chu);
		}

		// ---- người giả ----
		ServerPlayer p(String ten) {
			ServerPlayer p = b.nguoi(ten);
			if (p == null) throw new IllegalStateException("nguoi gia " + ten + " khong con trong game");
			return p;
		}

		static void dua(ServerPlayer p, ServerLevel w, Vec3 v) {
			p.stopRiding();
			p.teleportTo(w, v.x, v.y, v.z, Set.of(), 0, 0, true);
			p.setDeltaMovement(Vec3.ZERO);
			p.resetFallDistance();
		}

		void veNha(String ten) {
			dua(p(ten), s.overworld(), nha.get(ten));
		}

		static List<String> maNguyenLieu() {
			return List.copyOf(Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc").keySet());
		}

		Map<String, Long> tui(String ten) {
			Map<String, Long> ra = new HashMap<>();
			for (String nl : maNguyenLieu()) ra.put(nl, NguyenLieu.co(p(ten), nl));
			return ra;
		}

		/** Phần thưởng nhận từ lúc truoc tới giờ, ví dụ {dong_an=9, than_hon=3}; bỏ món không đổi. */
		Map<String, Long> them(String ten, Map<String, Long> truoc) {
			Map<String, Long> ra = new java.util.TreeMap<>();
			tui(ten).forEach((nl, so) -> {
				if (so - truoc.get(nl) != 0) ra.put(nl, so - truoc.get(nl));
			});
			return ra;
		}

		void kiemThuong(Dong d, String ten, CongTrinh n, Map<String, Long> truoc) {
			Map<String, Integer> can = ViecCT.phanThuong(Json2.chu(n.o, "kieu", ""), Json2.nguyen(n.o, "hang_ruong", 1));
			Map<String, Long> duoc = them(ten, truoc);
			double he = NguyenLieu.heSo(p(ten));
			boolean dung = duoc.keySet().equals(can.keySet()) && can.entrySet().stream().allMatch(e -> phanDung(duoc.get(e.getKey()), e.getValue(), he));
			b.kiem(d.ten + ten + " nhan dung phan thuong", dung, "nhan " + duoc + ", phai la " + can + " x " + he);
		}

		void kiemChuaThuong(Dong d, String y, String ten, Map<String, Long> truoc) {
			b.kiem(d.ten + y, them(ten, truoc).isEmpty(), ten + " nhan " + them(ten, truoc));
		}

		void nhoHoSo(String ten) {
			ServerPlayer p = p(ten);
			nha.put(ten, p.position());
			id.put(ten, p.getUUID());
			List<String> k = new ArrayList<>(List.of("mien.boss"));
			for (String nl : maNguyenLieu()) k.add("nl." + nl);
			for (String ma : List.of("o01_3", "o01_4", "o01_5", "o01_6")) {
				JsonObject o = Kho2.mot("congtrinh", ma);
				k.add(DiaChi.KHOA + ma);
				k.add(DiaChi.KHOA_MOC + Json2.chu(o, "vung", ""));
				String mb = Json2.chu(o, "mat_bang", ma);
				k.add(Mon2.khoa("xui.congtrinh." + mb));
				k.add(Mon2.khoa("rot.congtrinh." + mb));
			}
			Map<String, Long> cu = new HashMap<>();
			for (String x : k) cu.put(x, HoSo.docSo(p, x));
			hoSoCu.put(ten, cu);
			p.setGameMode(GameType.SURVIVAL);
			p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, MobEffectInstance.INFINITE_DURATION, 4, false, false));
			p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, false, false));
		}

		// ---- hỏi trạng thái ----
		static Map<?, ?> bang(Class<?> lop, String ten) {
			try {
				var f = lop.getDeclaredField(ten);
				f.setAccessible(true);
				return (Map<?, ?>) f.get(null);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("khong doc duoc " + lop.getSimpleName() + "." + ten, e);
			}
		}

		static boolean coPhien(CongTrinh n) {
			return bang(ViecCT.class, "PHIEN").containsKey(n.khoa);
		}

		long dongHo() {
			return s.overworld().getOverworldClockTime();
		}

		/** Mili giây từ đầu tick này tới lúc hỏi. Sổ tickTimes của game chốt trước END_SERVER_TICK nên không thấy việc của Nhip2 và của bài thử. */
		static double tickMs() {
			return ms(dauTick);
		}

		/** Có chỗ trả về và chỗ ấy trong tầm tìm của ChiMuc; xa hơn là lấy từ sổ cũ, không phải vừa tìm ra. */
		static boolean trongTam(@Nullable BlockPos o, BlockPos gan) {
			return o != null && Math.hypot(o.getX() - gan.getX(), o.getZ() - gan.getZ()) <= ChiMuc.XA_CHUNK * 16;
		}

		static double ms(long tuNano) {
			return Math.round((System.nanoTime() - tuNano) / 1e4) / 100.0;
		}

		static List<Entity> cua(CongTrinh n, Class<? extends Entity> loai) {
			return n.w.getEntities((Entity) null, AABB.of(n.hop).inflate(24), e -> loai.isInstance(e) && !e.isRemoved() && e.entityTags().contains(ViecCT.THE));
		}

		/** Ghi các con mới thấy, đếm con kẹt trong khối; giet: hạ con đã ra được 5 tick (không tính công cho ai, để không lẫn thưởng của quái). */
		static void soi(CongTrinh n, Dem d, boolean giet) {
			for (Entity e : cua(n, Mob.class)) {
				Mob m = (Mob) e;
				if (d.thay.add(m.getUUID())) {
					JsonObject o = Kho2.mot("quai", Noi.quai.ma(m));
					if (o != null && Json2.chu(o, "loai", "").equals("tinh_anh")) d.dauDan++;
					if (!n.w.noCollision(m, m.getBoundingBox().deflate(0.01))) d.ket++;
				} else if (giet && m.isAlive() && m.tickCount >= 5) m.kill(n.w);
			}
		}

		/** Bấm vào mốc đứng ở chỗ này, đi đúng đường sự kiện của game; false khi không có mốc nào. */
		static boolean bam(ServerPlayer p, CongTrinh n, Vec3 cho) {
			for (Entity e : cua(n, Interaction.class)) {
				if (e.position().distanceTo(cho) > 0.5) continue;
				UseEntityCallback.EVENT.invoker().interact(p, n.w, InteractionHand.MAIN_HAND, e, new EntityHitResult(e));
				return true;
			}
			return false;
		}

		/** Mở thử mọi rương theo mốc của tệp; trả số rương mở được. */
		static int moRuong(ServerPlayer p, CongTrinh n) {
			int mo = 0;
			for (Vec3 v : n.c.moc("ruong")) {
				BlockPos o = BlockPos.containing(v);
				p.gameMode.useItemOn(p, n.w, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(o), Direction.UP, o, false));
				if (p.containerMenu != p.inventoryMenu) mo++;
				p.closeContainer();
			}
			return mo;
		}

		/** Trong tám hướng quanh rương, mấy hướng nhìn vào thì trúng rương mà không bị mốc bấm che. */
		static int huongBam(CongTrinh n, BlockPos ruong) {
			int duoc = 0;
			Vec3 giua = Vec3.atCenterOf(ruong);
			List<Entity> moc = cua(n, Interaction.class);
			for (Vec3 h : ViecCT.vong(Vec3.ZERO, 2, 8)) {
				Vec3 mat = giua.add(h.x, 1.12, h.z);
				BlockHitResult t = n.w.clip(new ClipContext(mat, giua, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, CollisionContext.empty()));
				if (t.getBlockPos().equals(ruong) && moc.stream().noneMatch(e -> e.getBoundingBox().clip(mat, t.getLocation()).isPresent())) duoc++;
			}
			return duoc;
		}

		// ---- vào, ra công trình ----
		void vaoTrong(Dong d, String ten, CongTrinh n, boolean oCua) {
			int[] truoc = {0};
			// dòng trước dừng giữa chừng thì người này có thể còn ở trong một công trình: đưa ra đã, không thì không có tin báo vào
			lam(d, () -> {
				if (bang(ChiMuc.class, "TRONG").containsKey(id.get(ten))) veNha(ten);
			});
			doi(d, ten + " da ra khoi cong trinh truoc", 100, () -> !bang(ChiMuc.class, "TRONG").containsKey(id.get(ten)));
			lam(d, () -> {
				truoc[0] = vao.size();
				dua(p(ten), n.w, oCua ? n.c.moc("cua").getFirst() : n.choDung());
			});
			doi(d, ten + " buoc vao " + n.ten, 120, () -> vao.subList(Math.min(truoc[0], vao.size()), vao.size()).contains(ten + "|" + n.ma + "|" + n.khoa));
			nghi(d, 2);
		}

		void raNgoai(Dong d, String ten, CongTrinh n) {
			int[] truoc = {0};
			lam(d, () -> {
				truoc[0] = ra.size();
				veNha(ten);
			});
			doi(d, ten + " roi " + n.ten, 120, () -> ra.subList(Math.min(truoc[0], ra.size()), ra.size()).contains(ten + "|" + n.ma + "|" + n.khoa));
		}

		// ---------- Soạn bài ----------
		void soan() {
			b.don(this::donHet);
			for (String ten : NGUOI) b.goiNguoi(ten);
			Dong dau = new Dong("chuan bi");
			lam(dau, () -> {
				mien = s.getLevel(CongMien.MIEN);
				if (mien == null) throw new IllegalStateException("khong co chieu thapdem:mien");
				for (String k : KHOA) {
					khoaCu.put(k, Bat.co(k));
					CongTac.dat(k, true);
				}
				khoCu = s.overworld().getDifficulty();
				if (khoCu == Difficulty.PEACEFUL) b.lenh("difficulty normal");
				gioCu = dongHo();
				Noi.VAO_CONG_TRINH.add(ngheVao);
				Noi.RA_CONG_TRINH.add(ngheRa);
				for (String ten : NGUOI) nhoHoSo(ten);
				b.kiem("chuan bi cong tac bat du", KHOA.stream().allMatch(Bat::co), "truoc do " + khoaCu);
			});
			doTim(dong("5A-20", dau));
			trangMien(dong("5A-21", dau));
			bangRoi(dong("5A-19", dau));

			CongTrinh gieng = new CongTrinh("o01_6", null), cot = new CongTrinh("o01_3", null), bat = new CongTrinh("o01_4", null);
			CongTrinh thoat = new CongTrinh("o01_5", true), giu = new CongTrinh("o01_5", false);
			b.lam(() -> ghi("ghi chu: lenh place chi dat khoi, khong ghi cong trinh vao chunk nen ChiMuc khong thay; bai tu ghi them phan ay de buoc vao la nhan ra"));
			for (CongTrinh n : List.of(gieng, cot, bat, thoat, giu)) n.soanDung(dau);
			yenBinh(gieng);
			oQuai(gieng, false);
			go(gieng);
			diTich(bat, cot);
			guc(bat);
			moLai(bat);
			go(bat);
			oQuai(cot, true);
			go(cot);
			layAn(thoat);
			go(thoat);
			giuVong(giu);
			nguTrongMien(giu);
			go(giu);
			sanDau(dong("5A-22", dau), dong("5A-24", dau));
			// để cuối bài: đất mới sinh và việc lưu nó không làm lệch số đo của các dòng trên
			doSinhDat(dong("do sinh dat overworld", dau), s::overworld, this::datXaThuong);
			doSinhDat(dong("do sinh dat mien", dau), () -> mien, this::datXa);
			b.lam(() -> ghi("the-gioi-2 chay het " + (Nhip2.tick() - tu) + " tick"));
		}

		/** Dòng mới; phần chuẩn bị đã hỏng thì bỏ cả dòng và nói rõ. */
		Dong dong(String ma, Dong can) {
			Dong d = new Dong(ma);
			b.lam(() -> {
				if (!can.bo) return;
				d.bo = true;
				ghi("BO QUA " + ma + ": " + can.ten + "chua dung duoc");
			});
			return d;
		}

		void go(CongTrinh n) {
			b.lam(n::go);
		}

		// ---------- 5A-20: hỏi tìm công trình ----------
		void doTim(Dong d) {
			UUID chung = new UUID(0, 0);
			BlockPos[] noi = {null, null};
			int[] lan = {0, 0}; // số lần được trả lời, số tick đã đợi
			long[] moc = {0, 0}; // lần xem trước, tổng thời gian phần 2.0 tới lần xem trước
			double[] lau = {0, 0, 0, 0}; // lời gọi hoi, phần của mod trong một tick, khoảng giữa hai tick, tick dài nhất
			lam(d, () -> ghi("ghi chu 5A-20: nhip trung binh " + ChiMuc.msTick() + " ms moi tick, ChiMuc chi tim noi moi khi khong qua " + ChiMuc.MS_TRAN + " ms"));
			doi(d, "den luot tim chung", ChiMuc.HOI_TIM + 40, () -> !(bang(ChiMuc.class, "TIM_LUC").get(chung) instanceof Integer l) || Nhip2.tick() - l >= ChiMuc.HOI_TIM);
			// đợi nhịp nhẹ SAU cùng: chờ tới lượt có khi mất một phút, nhịp đo trước đó không còn đúng lúc hỏi
			doi(d, "server thong tha", 900, () -> ChiMuc.msTick() < ChiMuc.MS_TRAN - 1);
			lam(d, () -> {
				b.kiem(d.ten + "mien khong co ai", mien.players().isEmpty(), mien.players().size() + " nguoi");
				noi[0] = datXa();
				boolean daNap = mien.getChunkSource().hasChunk(noi[0].getX() >> 4, noi[0].getZ() >> 4);
				Noi.KhiTim khi = (q, o) -> {
					noi[1] = o;
					lan[0]++;
				};
				b.kiem(d.ten + "tim chi tra noi da biet, khong do", !trongTam(Noi.noi.tim(mien, noi[0], ""), noi[0]), "hoi tai " + noi[0].toShortString());
				long t = System.nanoTime();
				boolean phaiDoi = Noi.noi.hoi(null, mien, noi[0], "", khi);
				lau[0] = ms(t);
				b.kiem(d.ten + "hoi o dat chua sinh: nhan loi roi tra loi sau, khong giu luong game", phaiDoi && lan[0] == 0 && !daNap && lau[0] < 10, "phai doi " + phaiDoi + ", loi goi mat " + lau[0] + " ms");
				boolean lai = Noi.noi.hoi(null, mien, noi[0], "", khi);
				b.kiem(d.ten + "hoi don khi dang do: khong them luot", lai && lan[0] == 0, lai);
				moc[0] = System.nanoTime();
				moc[1] = modNs();
			});
			cho(d, "cau tra loi", 400, false, () -> {
				long nay = System.nanoTime(), mod = modNs();
				lan[1]++;
				if (mod >= moc[1]) lau[1] = Math.max(lau[1], (mod - moc[1]) / 1e6); // sổ mili giây về 0 mỗi phút, tick ấy bỏ qua
				lau[2] = Math.max(lau[2], (nay - moc[0]) / 1e6);
				lau[3] = Math.max(lau[3], tickMs());
				moc[0] = nay;
				moc[1] = mod;
				return lan[0] > 0;
			});
			nghi(d, 2);
			lam(d, () -> {
				b.kiem(d.ten + "hoi o dat chua sinh thi tra toa do, dung mot lan", trongTam(noi[1], noi[0]) && lan[0] == 1, "hoi tai " + noi[0].toShortString() + ", tra " + noi[1] + " sau " + lan[1] + " tick, tra loi " + lan[0] + " lan");
				b.kiem(d.ten + "trong luc do, phan cua mod tren luong game duoi 10 ms moi tick", lan[0] == 1 && lau[1] < 10, "nhieu nhat " + Math.round(lau[1] * 100) / 100.0 + " ms; tick dai nhat " + lau[3] + " ms, khoang dai nhat giua hai tick " + Math.round(lau[2]) + " ms");
				b.kiem(d.ten + "do xong khong nap chunk nao o cho ay", noi[1] != null && !mien.getChunkSource().hasChunk(noi[1].getX() >> 4, noi[1].getZ() >> 4), noi[1]);
				// đo xong rồi mới bắt game tính thật bước đặt công trình, để so toạ độ; lời gọi này giữ luồng game nên chỉ bài thử được dùng
				String ma = noi[1] == null ? null : ChiMuc.maTai(noi[1]);
				b.kiem(d.ten + "game dat dung cong trinh ay o dung cho ay", ma != null && gameDat(ma, noi[0], noi[1]), ma);
			});
			// lần tìm vừa rồi có thể làm nặng số đo tick: đợi nhẹ lại (vẫn trong 60 giây) để phép sau chỉ còn vướng đúng hạn 60 giây
			doi(d, "server nhe lai sau lan tim dau", 900, () -> ChiMuc.msTick() < ChiMuc.MS_TRAN - 1);
			lam(d, () -> {
				Object luc = bang(ChiMuc.class, "TIM_LUC").get(chung);
				String khac = Kho2.tatCa("congtrinh").keySet().stream().filter(m -> !bang(ChiMuc.class, "VUA_TIM").containsKey(m)
					&& ChiMuc.ganNhat(ChiMuc.nhanhSo("noi"), ChiMuc.MIEN, 0, 0, Double.MAX_VALUE, m::equals) == null).findFirst().orElseThrow();
				BlockPos[] tra = {BlockPos.ZERO};
				long t = System.nanoTime();
				boolean phaiDoi = Noi.noi.hoi(null, mien, noi[0], khac, (q, x) -> tra[0] = x);
				double mat = ms(t);
				BlockPos o = tra[0];
				b.kiem(d.ten + "hoi ma khac trong 60 giay thi khong tim them", !phaiDoi && o == null && luc != null && luc.equals(bang(ChiMuc.class, "TIM_LUC").get(chung)),
					"ma " + khac + " tra " + o + ", mat " + mat + " ms, lan tim truoc o tick " + luc + ", nay " + Nhip2.tick() + ", trung binh " + ChiMuc.msTick() + " ms moi tick");
			});
			doi(d, "server thong tha lai", 900, () -> ChiMuc.msTick() < ChiMuc.MS_TRAN - 1);
			ServerPlayer[] ai = {null};
			lam(d, () -> {
				ServerPlayer p = p(A);
				lan[0] = 0;
				long t = System.nanoTime();
				boolean phaiDoi = Noi.noi.hoi(p, mien, p.blockPosition(), "", (q, o) -> {
					ai[0] = q;
					noi[1] = o;
					lan[0]++;
				});
				double mat = ms(t);
				boolean tinhCho = bang(ChiMuc.class, "TIM_LUC").containsKey(p.getUUID());
				b.kiem(d.ten + "dung o overworld ma hoi thi tinh suat cho chinh nguoi ay", tinhCho || trongTam(noi[1], p.blockPosition()), "phai doi " + phaiDoi + ", co suat rieng " + tinhCho + ", mat " + mat + " ms");
			});
			cho(d, "cau tra loi cho nguoi o overworld", 400, false, () -> lan[0] > 0);
			lam(d, () -> b.kiem(d.ten + "tra loi dung nguoi da hoi", lan[0] == 1 && ai[0] == p(A), "tra " + noi[1] + " cho " + (ai[0] == null ? null : ai[0].getScoreboardName())));
		}

		/** Tổng nano giây phần 2.0 đã dùng trong nhịp game, theo sổ của DemMs; về 0 mỗi phút. */
		static long modNs() {
			Object o = bang(DemMs.class, "HE").get("dq2");
			if (o == null) return 0;
			try {
				var f = o.getClass().getDeclaredField("cong");
				f.setAccessible(true);
				return f.getLong(o);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("khong doc duoc so mili giay cua 2.0", e);
			}
		}

		/** Game tính thật bước đặt công trình ở các ô quanh gan: có công trình ma với tâm hộp đúng o không. */
		boolean gameDat(String ma, BlockPos gan, BlockPos o) {
			Structure loai = mien.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Identifier.fromNamespaceAndPath("thapdem", ma));
			for (ChiMuc.OXem x : ChiMuc.oXem(mien.getChunkSource().getGeneratorState(), gan, Set.of(ma))) {
				StructureStart st = mien.getChunk(x.chunk().x(), x.chunk().z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(loai);
				if (st == null || st.getPieces().isEmpty()) continue;
				BlockPos tam = ChiMuc.hopCua(st).getCenter();
				return tam.getX() == o.getX() && tam.getZ() == o.getZ();
			}
			return false;
		}

		/** Một chỗ ở miền rất xa gốc, cả quanh đó cùng một vùng đất liền; hỏi nguồn quần xã nên không sinh chunk nào. */
		BlockPos datXa() {
			var nguon = mien.getChunkSource().getGenerator().getBiomeSource().createCachingResolver(mien.getChunkSource().randomState());
			double xa = Math.min(40000, mien.getWorldBorder().getSize() * 0.4);
			var r = new java.util.Random();
			BlockPos o = BlockPos.ZERO;
			for (int lan = 0; lan < 400; lan++) {
				double g = r.nextDouble() * Math.PI * 2, x = xa * (0.6 + 0.4 * r.nextDouble());
				o = BlockPos.containing(Math.cos(g) * x, 80, Math.sin(g) * x);
				Set<String> thay = new HashSet<>();
				for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
					thay.add(nguon.getNoiseBiome((o.getX() + dx * 200) >> 2, 20, (o.getZ() + dz * 200) >> 2).unwrapKey().map(k -> k.identifier().toString()).orElse(""));
				if (thay.size() == 1 && TrangMien.vungCua(thay.iterator().next()) >= 0 && CongMien.datLien(thay.iterator().next())) return o;
			}
			return o;
		}

		// ---------- 5A-21: trang Miền Thắp Đêm ----------
		void trangMien(Dong d) {
			double[] lau = {0, 0, 0};
			int[] n = {0};
			lam(d, () -> {
				HoSo.ghiSo(p(A), "mien.boss", 1);
				long t = System.nanoTime();
				boolean mo = So2.moTrang(p(A), "mien");
				lau[0] = ms(t);
				lau[1] = tickMs();
				b.kiem(d.ten + "mo trang lan dau", mo, lau[0] + " ms");
			});
			doi(d, "do xong huong", 1200, () -> {
				n[0]++;
				lau[1] = Math.max(lau[1], tickMs());
				return bang(TrangMien.class, "XONG").containsKey(id.get(A));
			});
			lam(d, () -> {
				long t = System.nanoTime();
				boolean mo = So2.moTrang(p(A), "mien");
				lau[2] = ms(t);
				b.kiem(d.ten + "mo lai trang sau khi do", mo, lau[2] + " ms");
				ghi("ghi chu 5A-21: tick dai nhat luc mo trang va do huong la " + lau[1] + " ms, do trong " + n[0] + " tick");
			});
		}

		// ---------- 5A-19: bảng rơi ----------
		void bangRoi(Dong d) {
			List<Identifier> bang = new ArrayList<>();
			List<String> loi = new ArrayList<>();
			int[] i = {0}, mon = {0};
			lam(d, () -> {
				var doc = FileToIdConverter.json("loot_table");
				for (Identifier f : doc.listMatchingResources(s.getResourceManager()).keySet()) {
					Identifier ma = doc.fileToId(f);
					if (ma.getNamespace().equals("thapdem") && ma.getPath().startsWith("chests/")) bang.add(ma);
				}
				ServerPlayer p = p(A);
				b.lenh("clear " + A);
				b.lenh("loot give " + A + " loot thapdem:chests/phe_tich/3");
				int co = 0;
				for (ItemStack x : p.getInventory()) if (!x.isEmpty()) co++;
				b.kiem(d.ten + "lenh loot give cho phe_tich/3 ra do", co > 0, co + " o do");
				b.lenh("clear " + A);
			});
			doi(d, "rut het moi bang", 600, () -> {
				for (int k = 0; k < 2 && i[0] < bang.size(); k++) {
					Identifier ma = bang.get(i[0]++);
					LootTable t = s.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ma));
					LootParams thamSo = new LootParams.Builder(s.overworld()).withParameter(LootContextParams.ORIGIN, nha.get(A)).create(LootContextParamSets.CHEST);
					int rong = 0;
					for (int lan = 0; lan < 20; lan++) {
						List<ItemStack> ds = t.getRandomItems(thamSo);
						if (ds.isEmpty()) rong++;
						for (ItemStack x : ds) {
							mon[0]++;
							String m2 = Mon2.ma(x);
							if (x.isEmpty() || !m2.isEmpty() && Mon2.duLieu(m2) == null) loi.add(ma.getPath() + " ra mon la " + x + " " + m2);
						}
					}
					if (t == LootTable.EMPTY || rong > 0) loi.add(ma.getPath() + (t == LootTable.EMPTY ? " khong nap duoc" : " rong " + rong + "/20 lan"));
				}
				return i[0] >= bang.size();
			});
			lam(d, () -> b.kiem(d.ten + "bang nao cung ra do, khong ma la", !bang.isEmpty() && loi.isEmpty(), bang.size() + " bang x 20 lan, " + mon[0] + " chong do, loi " + loi));
		}

		// ---------- 5A-17: Yên bình ----------
		void yenBinh(CongTrinh n) {
			Dong d = dong("5A-17", n.d);
			List<Map<String, Long>> truoc = new ArrayList<>();
			Dem dem = new Dem();
			int[] luc = {0};
			lam(d, () -> b.lenh("difficulty peaceful"));
			vaoTrong(d, A, n, false);
			lam(d, () -> {
				truoc.add(tui(A));
				luc[0] = Nhip2.tick();
				b.kiem(d.ten + "vao o quai luc Yen binh thi phien van mo", coPhien(n) && n.w.getDifficulty() == Difficulty.PEACEFUL, n.w.getDifficulty());
			});
			doi(d, "o quai tu dung", 1500, () -> {
				soi(n, dem, false);
				return !coPhien(n);
			});
			lam(d, () -> {
				boolean trong = n.hop.isInside(p(A).blockPosition());
				b.kiem(d.ten + "o dung vi khong goi duoc quai, khong phai vi vang nguoi", trong && dem.thay.isEmpty(), "sau " + (Nhip2.tick() - luc[0]) + " tick, nguoi con trong hop " + trong + ", quai " + dem.thay.size());
				b.kiem(d.ten + "khong ghi la da xong", !SoTG.so(SO_VIEC).has(n.khoa), SoTG.so(SO_VIEC).get(n.khoa));
				kiemChuaThuong(d, "khong co thuong", A, truoc.getFirst());
				ghi("BO QUA 5A-17: chi mot phan, cau bao dung gui vao chat cua nguoi gia nen bai khong doc duoc, xem bang mat");
			});
			b.lam(() -> b.lenh("difficulty " + (khoCu == null || khoCu == Difficulty.PEACEFUL ? "normal" : khoCu.getSerializedName())));
			raNgoai(d, A, n);
			vaoTrong(d, A, n, false);
			lam(d, () -> b.kiem(d.ten + "di ra roi vao lai thi lam lai duoc tu dau", coPhien(n), coPhien(n)));
			lam(d, () -> veNha(A));
			cho(d, "phien dong", 60, false, () -> !coPhien(n));
			nghi(d, 45);
		}

		// ---------- 5A-13: ổ quái ----------
		void oQuai(CongTrinh n, boolean coNgoai) {
			Dong d = dong("5A-13 " + n.ma, n.d);
			Map<String, Map<String, Long>> truoc = new HashMap<>();
			Dem dem = new Dem();
			int[] luc = {0};
			vaoTrong(d, A, n, false);
			if (coNgoai) vaoTrong(d, B, n, false);
			lam(d, () -> {
				luc[0] = Nhip2.tick();
				b.kiem(d.ten + "phien mo khi co nguoi vao", coPhien(n), n.khoa);
				if (coNgoai) for (String ten : List.of(B, C)) {
					Vec3 v = ngoaiCua(n.hop, n.c.moc("cua").getFirst(), 10);
					dua(p(ten), n.w, new Vec3(v.x, n.w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(v.x), (int) Math.floor(v.z)), v.z));
				}
				for (String ten : NGUOI) truoc.put(ten, tui(ten));
			});
			doi(d, "het ba luot", 2400, () -> {
				soi(n, dem, true);
				if (coPhien(n) && !n.hop.isInside(p(A).blockPosition())) dua(p(A), n.w, n.choDung());
				return !coPhien(n);
			});
			lam(d, () -> {
				b.kiem(d.ten + "du 4 + 6 + 8 con, dung mot con dau dan", dem.thay.size() == 18 && dem.dauDan == 1,
					dem.thay.size() + " con, " + dem.dauDan + " dau dan, " + dem.ket + " con ket, trong " + (Nhip2.tick() - luc[0]) + " tick");
				b.kiem(d.ten + "khong con nao ra trong khoi", dem.ket == 0, dem.ket);
				kiemThuong(d, A, n, truoc.get(A));
				if (!coNgoai) return;
				double xa = ViecCT.xa(n.hop, p(B).position());
				b.kiem(d.ten + "nguoi da vao roi ra dung ngoai con trong tam " + ViecCT.SAT_HOP + " khoi", xa >= 8 && xa <= ViecCT.SAT_HOP, Math.round(xa * 10) / 10.0 + " khoi");
				kiemThuong(d, B, n, truoc.get(B));
				kiemChuaThuong(d, "nguoi chua tung vao thi khong co phan", C, truoc.get(C));
			});
			lam(d, () -> {
				for (String ten : NGUOI) veNha(ten);
			});
			nghi(d, 45);
		}

		// ---------- 5A-14: di tích, bấm sai ----------
		void diTich(CongTrinh n, CongTrinh noiXa) {
			Dong d = dong("5A-14", n.d);
			Dem dem = new Dem();
			vaoTrong(d, A, n, false);
			doi(d, "du moc den", 40, () -> cua(n, Interaction.class).size() == den(n).size());
			for (int k = 1; k <= 4; k++) {
				int lan = k;
				lam(d, () -> {
					boolean trung = bam(p(A), n, den(n).get(1));
					soi(n, dem, false);
					int song = cua(n, Mob.class).size();
					b.kiem(d.ten + "bam sai lan " + lan, trung && song > 0 && song <= 8, song + " con dang song, ket " + dem.ket);
				});
				nghi(d, 8);
			}
			lam(d, () -> {
				b.kiem(d.ten + "khong con nao ra trong tuong", dem.ket == 0, dem.ket + " tren " + dem.thay.size());
				if (noiXa.d.bo) veNha(A);
				else dua(p(A), n.w, noiXa.choDung());
				double xa = p(A).level() == n.w ? ViecCT.xa(n.hop, p(A).position()) : -1;
				ghi("ghi chu 5A-14: ThuTg2A dang cach di tich " + Math.round(xa) + " khoi (-1 la o chieu khac)");
			});
			doi(d, "phien dong khi di xa qua " + ViecCT.XA + " khoi", 100, () -> !coPhien(n));
			nghi(d, 20);
			lam(d, () -> b.kiem(d.ten + "di xa thi khong sot quai, khong sot moc", cua(n, Entity.class).isEmpty(), cua(n, Entity.class).size() + " thuc the con lai"));
			nghi(d, 45);
			vaoTrong(d, A, n, false);
			doi(d, "du moc den khi quay lai", 60, () -> cua(n, Interaction.class).size() == den(n).size());
			lam(d, () -> b.kiem(d.ten + "quay lai thi lam lai tu dau, khong co quai cu", coPhien(n) && cua(n, Mob.class).isEmpty(), cua(n, Interaction.class).size() + " moc, " + cua(n, Mob.class).size() + " quai"));
			lam(d, () -> veNha(A));
			nghi(d, 45);
		}

		static List<Vec3> den(CongTrinh n) {
			return ViecDiTich.diem(n.c, 4, ViecDiTich.TEN.length, "be");
		}

		// ---------- 5A-16: gục lúc việc xong ----------
		void guc(CongTrinh n) {
			Dong d = dong("5A-16", n.d), g = dong("5A-16", n.d);
			Map<String, Map<String, Long>> truoc = new HashMap<>();
			int[] k = {0, 0};
			vaoTrong(d, A, n, false);
			vaoTrong(d, B, n, false);
			doi(d, "du moc den", 60, () -> cua(n, Interaction.class).size() == den(n).size());
			lam(d, () -> {
				for (String ten : List.of(A, B)) truoc.put(ten, tui(ten));
				if (Guc.ep(p(B), true)) return;
				g.bo = true;
				ghi("BO QUA 5A-16: khong lam ThuTg2B guc duoc (may thu thieu Hardcore Revival), chi thu duoc nguoi dang dung");
			});
			doi(d, "thap het den", 200, () -> {
				if (++k[0] % 8 != 0) return k[1] >= den(n).size();
				if (k[1] < den(n).size() && !bam(p(A), n, den(n).get(k[1]++))) throw new IllegalStateException("khong thay moc den " + (k[1] - 1));
				return false;
			});
			doi(d, "viec xong", 60, () -> !coPhien(n));
			lam(d, () -> kiemThuong(d, A, n, truoc.get(A)));
			b.lam(() -> g.bo |= d.bo);
			nghi(g, 60);
			lam(g, () -> {
				b.kiem(g.ten + "van dang guc", Guc.dangGuc(p(B)), Guc.dangGuc(p(B)));
				kiemChuaThuong(g, "dang guc thi chua nhan thuong", B, truoc.get(B));
				b.kiem(g.ten + "do day duoc", Guc.ep(p(B), false), !Guc.dangGuc(p(B)));
			});
			nghi(g, 45);
			lam(g, () -> kiemThuong(g, B, n, truoc.get(B)));
			nghi(g, 80);
			lam(g, () -> b.kiem(g.ten + "80 tick sau khong nhan them lan nua", phanDung(them(B, truoc.get(B)).values().stream().mapToLong(x -> x).sum(),
				ViecCT.soThuong(Json2.nguyen(n.o, "hang_ruong", 1)), NguyenLieu.heSo(p(B))), them(B, truoc.get(B))));
			b.lam(() -> {
				if (b.nguoi(B) != null) Guc.ep(b.nguoi(B), false);
				if (nha.containsKey(B)) veNha(B);
			});
		}

		// ---------- 5A-18: mở lại sau 3 ngày game ----------
		void moLai(CongTrinh n) {
			Dong d = dong("5A-18", n.d);
			lam(d, () -> {
				if (!SoTG.so(SO_VIEC).has(n.khoa)) throw new IllegalStateException("di tich chua xong lan nao nen khong thu duoc han mo lai");
			});
			int[] tien = {0, 2, 1};
			int daQua = 0;
			for (int them : tien) {
				daQua += them;
				int ngay = daQua;
				lam(d, () -> {
					if (them > 0) b.lenh("time add " + them * 24000);
				});
				nghi(d, 5);
				raNgoai(d, A, n);
				vaoTrong(d, A, n, false);
				lam(d, () -> {
					long nay = Ngay.homNay(s), qua = nay - SoTG.so(SO_VIEC).get(n.khoa).getAsLong();
					int con = ViecCT.conNgay(SoTG.so(SO_VIEC), n.khoa, nay);
					boolean mo = coPhien(n);
					b.kiem(d.ten + (ngay < ViecCT.NGAY_MO_LAI ? "chua du han thi dong" : "du " + ngay + " ngay thi mo lai"), qua >= ngay && mo == (qua >= ViecCT.NGAY_MO_LAI) && mo == (con == 0),
						"da qua " + qua + " ngay, con " + con + " ngay, phien " + (mo ? "mo" : "dong") + ", " + gio(dongHo()));
				});
			}
			lam(d, () -> veNha(A));
			b.lam(this::traGio);
			nghi(d, 45);
		}

		void traGio() {
			if (gioCu != null && dongHo() != gioCu) b.lenh("time add " + (gioCu - dongHo()));
		}

		// ---------- 5A-15: chốn hiểm ----------
		void layAn(CongTrinh n) {
			Dong d = dong("5A-15 lay an", n.d);
			Map<String, Map<String, Long>> truoc = new HashMap<>();
			Vec3[] an = {null};
			Dem dem = new Dem();
			vaoTrong(d, A, n, false);
			vaoTrong(d, B, n, false);
			lam(d, () -> {
				List<Vec3> ung = ViecHiem.choAn(n.c.moc("be"), n.c.moc("ruong"), ViecCT.tam(n.c));
				an[0] = ung.get(ViecHiem.trongCung(ung, n.c.moc("cua"), ViecCT.tam(n.c)));
				for (String ten : List.of(A, B)) truoc.put(ten, tui(ten));
				int so = n.c.moc("ruong").size(), mo = moRuong(p(A), n);
				b.kiem(d.ten + "mo duoc ruong truoc khi cam an", mo == so, mo + "/" + so);
				for (Vec3 v : n.c.moc("ruong")) {
					int huong = huongBam(n, BlockPos.containing(v));
					b.kiem(d.ten + "ruong khong bi moc bam che kin", huong > 0, "ruong " + BlockPos.containing(v).toShortString() + ", bam duoc tu " + huong + "/8 huong, an cach " + Math.round(v.distanceTo(an[0])) + " khoi");
				}
				b.kiem(d.ten + "bam duoc vao an", bam(p(A), n, an[0]), an[0]);
				soi(n, dem, false);
				b.kiem(d.ten + "quai chan loi ra khong ket", !dem.thay.isEmpty() && dem.ket == 0, dem.thay.size() + " con, ket " + dem.ket);
			});
			nghi(d, 8);
			lam(d, () -> {
				int so = n.c.moc("ruong").size(), mo = moRuong(p(A), n);
				b.kiem(d.ten + "mo duoc ruong sau khi cam an", mo == so, mo + "/" + so);
				b.kiem(d.ten + "an da roi moc, phien con mo", coPhien(n) && cua(n, Interaction.class).size() == n.c.moc("cua").size(), cua(n, Interaction.class).size() + " moc");
				dua(p(A), n.w, ngoaiCua(n.hop, n.c.moc("cua").getFirst(), 3));
			});
			doi(d, "viec xong khi nguoi mang an ra khoi cua", 60, () -> !coPhien(n));
			lam(d, () -> {
				b.kiem(d.ten + "nguoi mang an o ngoai, dong doi o trong", !n.hop.isInside(p(A).blockPosition()) && n.hop.isInside(p(B).blockPosition()), p(A).blockPosition().toShortString() + " va " + p(B).blockPosition().toShortString());
				kiemThuong(d, A, n, truoc.get(A));
				kiemThuong(d, B, n, truoc.get(B));
				veNha(A);
				veNha(B);
			});
			nghi(d, 45);
		}

		void giuVong(CongTrinh n) {
			Dong d = dong("5A-15 giu vong", n.d);
			Map<String, Map<String, Long>> truoc = new HashMap<>();
			Vec3[] tam = {null};
			Dem dem = new Dem();
			int[] luc = {0};
			vaoTrong(d, A, n, true);
			vaoTrong(d, B, n, true);
			nghi(d, 40);
			lam(d, () -> {
				tam[0] = ViecDiTich.diem(n.c, 1, 1, "be").getFirst();
				b.kiem(d.ten + "dung ngoai vong thi chua dem", coPhien(n) && ViecHiem.DA_GIU.getOrDefault(n.khoa, 0) == 0, ViecHiem.DA_GIU.get(n.khoa) + " nhip");
				List<Vec3> cho = ViecCT.toa(ViecCT.sanKho(n.c), tam[0], 7, 8, (int) ViecHiem.BAN_KINH + 1);
				long ket = cho.stream().filter(v -> !n.w.noCollision(new AABB(v.x - 0.3, v.y + 0.01, v.z - 0.3, v.x + 0.3, v.y + 1.95, v.z + 0.3))).count();
				b.kiem(d.ten + "cho quai ra quanh vong khong ket", !cho.isEmpty() && ket == 0, cho.size() + "/8 huong co cho dung, ket " + ket);
				int so = n.c.moc("ruong").size(), mo = moRuong(p(A), n);
				b.kiem(d.ten + "mo duoc ruong", mo == so, mo + "/" + so);
				for (String ten : List.of(A, B)) truoc.put(ten, tui(ten));
				dua(p(A), n.w, tam[0]);
				luc[0] = Nhip2.tick();
			});
			doi(d, "giu du 90 giay", 2300, () -> {
				soi(n, dem, true);
				Vec3 o = p(A).position();
				if (coPhien(n) && !ViecHiem.trongVong(o.x - tam[0].x, o.y - tam[0].y, o.z - tam[0].z)) dua(p(A), n.w, tam[0]);
				return !coPhien(n);
			});
			lam(d, () -> {
				int lau = Nhip2.tick() - luc[0];
				b.kiem(d.ten + "giu dung 90 giay", Math.abs(lau - ViecHiem.NHIP_GIU * 10) <= 100, lau + " tick");
				b.kiem(d.ten + "quai keo toi that va khong ket", !dem.thay.isEmpty() && dem.ket == 0, dem.thay.size() + " con, ket " + dem.ket);
				kiemThuong(d, A, n, truoc.get(A));
				kiemThuong(d, B, n, truoc.get(B));
				veNha(A);
				veNha(B);
			});
			nghi(d, 45);
		}

		// ---------- 5A-23: ngủ trong miền ----------
		void nguTrongMien(CongTrinh n) {
			Dong d = dong("5A-23", n.d);
			BlockPos[] g = {null};
			long[] t = {0};
			lam(d, () -> {
				g[0] = new BlockPos(n.hop.getCenter().getX(), n.hop.maxY() + 12, n.hop.getCenter().getZ());
				BlockState chan = Blocks.BED.pick(DyeColor.RED).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH).setValue(AbstractBedBlock.PART, BedPart.FOOT);
				for (BlockPos o : BlockPos.betweenClosed(g[0].offset(-1, -1, -1), g[0].offset(1, -1, 2))) datGiuong(o.immutable(), Blocks.STONE.defaultBlockState());
				datGiuong(g[0], chan);
				datGiuong(g[0].south(), chan.setValue(AbstractBedBlock.PART, BedPart.HEAD));
				toiGio(14000);
				dua(p(A), n.w, Vec3.atBottomCenterOf(g[0].east()));
				veNha(B);
			});
			nghi(d, 20);
			boolean[] mau = {false};
			lam(d, () -> {
				if (mau[0] = trangMau()) toiGio(6000); // trăng máu chỉ lặn khi trời sáng: qua sáng hôm sau rồi mới thử ở tối kế
			});
			nghi(d, 10);
			lam(d, () -> {
				if (mau[0]) toiGio(14000);
			});
			nghi(d, 10);
			lam(d, () -> {
				t[0] = dongHo();
				p(A).gameMode.useItemOn(p(A), n.w, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(g[0]), Direction.UP, g[0], false));
				b.kiem(d.ten + "nam ngu duoc trong mien, ThuTg2B o overworld", p(A).isSleeping() && p(B).level() == s.overworld(), "dang ngu " + p(A).isSleeping() + ", " + gio(t[0])
					+ ", trang mau " + trangMau() + ", troi toi " + n.w.isDarkOutside() + ", cach giuong " + Math.round(p(A).position().distanceTo(Vec3.atBottomCenterOf(g[0])) * 10) / 10.0);
			});
			cho(d, "nguoi ngu day", 260, false, () -> !p(A).isSleeping());
			lam(d, () -> {
				long nay = dongHo();
				ghi("ghi chu 5A-23: gio chung truoc khi ngu " + gio(t[0]) + ", sau " + gio(nay) + ", dong ho nhay " + (nay - t[0]) + " tick; ThuTg2A " + (p(A).isSleeping() ? "van dang ngu" : "da day")
					+ ". Hanh vi da biet, nguoi dieu phoi quyet");
				if (p(A).isSleeping()) p(A).stopSleepInBed(true, true);
				veNha(A);
			});
			b.lam(() -> {
				goGiuong();
				traGio();
			});
		}

		/** Chỉnh tới giờ này của hôm nay, đã qua thì của ngày mai. */
		void toiGio(long trongNgay) {
			b.lenh("time add " + Math.floorMod(trongNgay - dongHo(), 24000L));
		}

		/** Đêm trăng máu của mod ssbm (ngày chia hết cho số trong cấu hình của nó, tính cả ngày 0): không giường nào ở chiều nào cho ngủ. */
		static boolean trangMau() throws ReflectiveOperationException {
			return FabricLoader.getInstance().isModLoaded("ssbm") && Class.forName("anchikai.ssbm.ServerSideBloodMoon").getField("bloodMoonActive").getBoolean(null);
		}

		void datGiuong(BlockPos o, BlockState k) {
			khoiGiuong.putIfAbsent(o, mien.getBlockState(o));
			mien.setBlock(o, k, CO);
		}

		void goGiuong() {
			khoiGiuong.forEach((o, k) -> mien.setBlock(o, k, CO));
			khoiGiuong.clear();
		}

		// ---------- 5A-22 và 5A-24: sân đấu ----------
		void sanDau(Dong d, Dong tra) {
			List<String> ds = List.copyOf(Kho2.mot("bang", "san").getAsJsonObject("muc").keySet());
			Noi.San[] m = {null};
			Mob[] nhen = {null};
			double[] sang = {0};
			boolean[] danh = {false};
			for (String ma : ds) {
				Dong x = new Dong("5A-22 san " + ma);
				b.lam(() -> {
					x.bo = d.bo;
					nhen[0] = null;
					danh[0] = false;
				});
				doi(x, "muon san", 400, () -> (m[0] = Noi.san.muon(s.overworld(), ma)) != null && san.add(m[0]));
				doi(x, "dan xong", 1200, () -> m[0].xong());
				// game tính ánh sáng ở luồng riêng: dán xong khối thì vài tick sau độ sáng mới đúng, đo sớm là lấy nhầm chỗ sáng làm chỗ tối
				CompletableFuture<?>[] tinhSang = {null};
				double[][] som = {null};
				int[] doiSang = {0};
				lam(x, () -> {
					som[0] = sangCho(m[0]);
					tinhSang[0] = choSang(m[0]);
				});
				doi(x, "game tinh xong anh sang cua san", 1200, () -> {
					doiSang[0]++;
					return tinhSang[0].isDone();
				});
				lam(x, () -> {
					double[] nay = sangCho(m[0]);
					long lech = IntStream.range(0, nay.length).filter(i -> nay[i] != som[0][i]).count();
					ghi("ghi chu 5A-22: san " + ma + " doi game tinh sang " + doiSang[0] + " tick, " + lech + "/" + nay.length + " be va cua doi do sang trong luc doi");
				});
				lam(x, () -> {
					List<Vec3> cho = new ArrayList<>(m[0].be());
					cho.addAll(m[0].cua());
					ServerLevel w = m[0].w();
					Vec3 toi = cho.getFirst();
					int choSang = 0;
					for (Vec3 v : cho) {
						if (sang(w, v) >= NHEN_HIEN) choSang++;
						if (sang(w, v) < sang(w, toi)) toi = v;
					}
					dua(p(A), w, toi);
					Vec3 v = canh(w, toi);
					sang[0] = sang(w, v);
					b.lenh("execute in thapdem:san run summon minecraft:spider " + String.format(java.util.Locale.ROOT, "%.3f %.3f %.3f", v.x, v.y, v.z) + " {Tags:[\"" + THE_NHEN + "\"]}");
					List<Entity> thay = w.getEntities((Entity) null, new AABB(v, v).inflate(6), e -> e.entityTags().contains(THE_NHEN));
					if (thay.isEmpty()) throw new IllegalStateException("lenh summon khong ra nhen o " + v);
					nhen[0] = (Mob) thay.getFirst();
					thucThe.add(nhen[0]);
					ghi("ghi chu 5A-22: san " + ma + " co " + choSang + "/" + cho.size() + " be va cua sang qua nguong cua nhen, tha o cho toi nhat, do sang " + sang[0] + " (tu 0.5 la nhen hien)");
				});
				int[] xem = {0, 0, 0, 0}; // tick đã xem, tick chunk của nhện chạy thực thể, tick nhện ở chỗ tối, tick ở chỗ tối mà thấy người
				cho(x, "nhen danh", 160, false, () -> {
					if (nhen[0] == null) return false;
					xem[0]++;
					if (m[0].w().isPositionEntityTicking(nhen[0].blockPosition())) xem[1]++;
					if (sangNhen(nhen[0]) < NHEN_HIEN) {
						xem[2]++;
						if (nhen[0].hasLineOfSight(p(A))) xem[3]++;
					}
					return danh[0] = nhen[0].getTarget() == p(A) || p(A).getLastHurtByMob() == nhen[0];
				});
				lam(x, () -> {
					if (sang[0] < NHEN_HIEN) b.kiem(x.ten + "nhen tu danh", danh[0], soNhen(nhen[0], sang[0], xem));
					else ghi("ghi chu 5A-22: san " + ma + " sang deu, nhen " + (danh[0] ? "van danh" : "khong tu danh"));
				});
				b.lam(() -> {
					if (nhen[0] != null) nhen[0].discard();
					if (!ma.equals(ds.getLast()) && m[0] != null) m[0].tra();
				});
			}
			traSan(tra, m);
		}

		/** Đúng số mà SpiderTargetGoal hỏi để quyết định có tự đánh không; game đánh dấu cũ nhưng nhện vẫn dùng. */
		@SuppressWarnings("deprecation")
		static float sangNhen(Mob n) {
			return n.getLightLevelDependentMagicValue();
		}

		/** Đủ số để phân định vì sao nhện không nhắm: nó có chạy không, ở chỗ tối bao lâu, đang nhắm ai, và người giả có nhắm được không. */
		String soNhen(Mob n, double lucTha, int[] xem) {
			ServerPlayer p = p(A);
			return "do sang luc tha " + lucTha + ", luc nay " + sangNhen(n) + ", xem " + xem[0] + " tick, chunk chay thuc the " + xem[1] + ", nhen o cho toi " + xem[2] + ", o cho toi va thay nguoi " + xem[3]
				+ ", muc tieu " + n.getTarget() + ", nhen con song " + n.isAlive() + " tuoi " + n.tickCount + " tick o " + n.position()
				+ "; nguoi o " + p.position() + ", mau " + p.getHealth() + ", " + p.gameMode() + ", dang guc " + Guc.dangGuc(p) + ", nham duoc " + p.canBeSeenAsEnemy() + ", nhen danh duoc " + n.canAttack(p);
		}

		/** Độ sáng ở từng bệ rồi từng cửa của sân. */
		static double[] sangCho(Noi.San m) {
			return Stream.concat(m.be().stream(), m.cua().stream()).mapToDouble(v -> sang(m.w(), v)).toArray();
		}

		/** Xong khi mọi việc tính sáng đang chờ trong các chunk của sân đã chạy hết. */
		static CompletableFuture<?> choSang(Noi.San m) {
			List<CompletableFuture<?>> viec = new ArrayList<>();
			int x = Mth.floor(m.tam().x), z = Mth.floor(m.tam().z), r = DanSan.RONG / 2;
			for (int i = (x - r) >> 4; i <= (x + r) >> 4; i++) for (int j = (z - r) >> 4; j <= (z + r) >> 4; j++) viec.add(m.w().getChunkSource().getLightEngine().waitForPendingTasks(i, j));
			return CompletableFuture.allOf(viec.toArray(CompletableFuture[]::new));
		}

		static double sang(ServerLevel w, Vec3 v) {
			return doSang(w.getMaxLocalRawBrightness(BlockPos.containing(v)), w.dimensionType().ambientLight());
		}

		/** Chỗ cách v chừng ba khối đứng vừa một con nhện, có nền; không có thì ngay tại v. */
		static Vec3 canh(ServerLevel w, Vec3 v) {
			for (int r : new int[] {3, 2, 4}) for (Vec3 h : ViecCT.vong(Vec3.ZERO, r, 8)) for (int dy : new int[] {0, -1, 1, -2}) {
				Vec3 o = v.add(h.x, dy, h.z);
				AABB hop = new AABB(o.x - 0.7, o.y + 0.01, o.z - 0.7, o.x + 0.7, o.y + 0.9, o.z + 0.7);
				if (w.noCollision(hop) && !w.noCollision(hop.move(0, -0.6, 0)) && w.getFluidState(BlockPos.containing(o)).isEmpty()) return o;
			}
			return v;
		}

		void traSan(Dong d, Noi.San[] m) {
			lam(d, () -> {
				if (m[0] == null || !m[0].xong()) throw new IllegalStateException("khong co san nao dang muon de thu tra");
				ServerPlayer p = p(A);
				if (p.level() != m[0].w()) dua(p, m[0].w(), m[0].be().getFirst());
				ItemStack kc = new ItemStack(Items.DIAMOND, 3);
				kc.set(DataComponents.CUSTOM_NAME, Component.literal(tenDo));
				ItemEntity roi = p.drop(kc, true, Prediction.SERVER_ONLY);
				Wolf soi = EntityTypes.WOLF.create(m[0].w(), EntitySpawnReason.COMMAND);
				soi.snapTo(canh(m[0].w(), p.position()));
				soi.tame(p);
				soi.setCustomName(Component.literal(tenDo));
				m[0].w().addFreshEntity(soi);
				thucThe.add(soi);
				b.kiem(d.ten + "nem do va dat soi vao san", roi != null && roi.getOwner() == p && soi.getOwner() == p, roi + ", " + soi);
			});
			nghi(d, 5);
			lam(d, () -> {
				veNha(A);
				m[0].tra();
			});
			doi(d, "trong san het do cua nguoi choi", 300, () -> kimCuong(m[0].w(), m[0].tam()) + soi(m[0].w(), m[0].tam()) == 0);
			nghi(d, 60);
			lam(d, () -> {
				int tui = 0;
				for (String ten : NGUOI) for (ItemStack x : p(ten).getInventory()) if (x.getHoverName().getString().equals(tenDo)) tui += x.getCount();
				int dat = kimCuong(s.overworld(), nha.get(A)), soi = soi(s.overworld(), nha.get(A));
				b.kiem(d.ten + "ngoai san con dung ba vien kim cuong", dat + tui == 3, dat + " duoi dat, " + tui + " trong tui");
				b.kiem(d.ten + "ngoai san con dung mot con soi", soi == 1, soi);
			});
		}

		int kimCuong(ServerLevel w, Vec3 quanh) {
			return w.getEntitiesOfClass(ItemEntity.class, new AABB(quanh, quanh).inflate(64), i -> i.getItem().getHoverName().getString().equals(tenDo)).stream().mapToInt(i -> i.getItem().getCount()).sum();
		}

		List<Wolf> bay(ServerLevel w, Vec3 quanh) {
			return w.getEntitiesOfClass(Wolf.class, new AABB(quanh, quanh).inflate(64), e -> e.getCustomName() != null && e.getCustomName().getString().equals(tenDo));
		}

		int soi(ServerLevel w, Vec3 quanh) {
			return bay(w, quanh).size();
		}

		// ---------- Số đo: sinh đất mới ở overworld và ở miền ----------
		/** Chỉ ghi chú cho chủ server, không tính đạt hỏng: sinh đất chưa ai tới của một chiều tốn bao lâu. */
		void doSinhDat(Dong d, Supplier<ServerLevel> chieu, Supplier<BlockPos> noi) {
			DoSinh[] v = {null};
			nghi(d, 100); // việc trước đó, kể cả lượt đo trước, gỡ và lưu chunk xong rồi mới đo
			lam(d, () -> {
				v[0] = new DoSinh(chieu.get(), noi.get());
				doSinh.add(v[0]);
			});
			cho(d, "sinh 64 chunk", HAN_DO, false, () -> v[0].nhip());
			lam(d, () -> {
				ghi("ghi chu " + d.ten + "quanh x " + v[0].tam.getX() + " z " + v[0].tam.getZ() + ": " + v[0].soDo());
				v[0].go();
			});
		}

		/** Chỗ đất liền rất xa gốc ở overworld; chỉ hỏi nguồn quần xã nên không sinh chunk nào. */
		BlockPos datXaThuong() {
			ServerLevel w = s.overworld();
			var nguon = w.getChunkSource().getGenerator().getBiomeSource().createCachingResolver(w.getChunkSource().randomState());
			double xa = Math.min(40000, w.getWorldBorder().getSize() * 0.4);
			var r = new java.util.Random();
			BlockPos o = BlockPos.ZERO;
			for (int lan = 0; lan < 400; lan++) {
				double g = r.nextDouble() * Math.PI * 2, x = xa * (0.6 + 0.4 * r.nextDouble());
				o = BlockPos.containing(Math.cos(g) * x, 80, Math.sin(g) * x);
				boolean nuoc = false;
				for (int dx = -1; dx <= 1 && !nuoc; dx++) for (int dz = -1; dz <= 1 && !nuoc; dz++) {
					String ten = nguon.getNoiseBiome((o.getX() + dx * 64) >> 2, 16, (o.getZ() + dz * 64) >> 2).unwrapKey().map(k -> k.identifier().getPath()).orElse("");
					nuoc = ten.contains("ocean") || ten.contains("river");
				}
				if (!nuoc) return o;
			}
			return o;
		}

		// ---------- Dọn ----------
		private void thu(String viec, BaiThu2.Viec v) {
			try {
				v.chay();
			} catch (Exception | LinkageError e) {
				b.kiem("don: " + viec, false, e);
				Khoi2.LOG.error("[2.0] bai thu the-gioi-2 khong don duoc {}", viec, e);
			}
		}

		void donHet() {
			thu("do kho va gio", () -> {
				if (khoCu != null) b.lenh("difficulty " + khoCu.getSerializedName());
				traGio();
			});
			thu("nguoi nghe", () -> {
				Noi.VAO_CONG_TRINH.remove(ngheVao);
				Noi.RA_CONG_TRINH.remove(ngheRa);
			});
			for (String ten : NGUOI) thu("nguoi gia " + ten, () -> donNguoi(ten));
			for (CongTrinh n : tatCa) thu("cong trinh " + n.ten, n::go);
			thu("giuong", () -> {
				if (!khoiGiuong.isEmpty()) goGiuong();
			});
			thu("san va thuc the", () -> {
				for (Entity e : thucThe) e.discard();
				if (nha.containsKey(A)) {
					for (Wolf e : bay(s.overworld(), nha.get(A))) e.discard();
					for (ItemEntity i : s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(nha.get(A), nha.get(A)).inflate(64), x -> x.getItem().getHoverName().getString().equals(tenDo))) i.discard();
				}
				for (Noi.San x : san) x.tra();
			});
			thu("ve do sinh dat", () -> doSinh.forEach(DoSinh::go));
			thu("so", () -> {
				for (CongTrinh n : dung) {
					SoTG.so(SO_VIEC).remove(n.khoa);
					ChiMuc.nhanhSo("noi").remove(n.khoa);
					ViecHiem.DA_GIU.remove(n.khoa);
					if (ChiMuc.nhanhSo("dau").get(n.ma) instanceof JsonObject o && id.values().stream().anyMatch(u -> u.toString().equals(Json2.chu(o, "id", "")))) ChiMuc.nhanhSo("dau").remove(n.ma);
				}
				for (UUID u : id.values()) SoTG.so("qua").remove(u.toString());
				for (String so : List.of(SO_VIEC, ChiMuc.SO, "qua")) SoTG.ghi(so);
			});
			thu("cong tac", () -> {
				List<String> k = new ArrayList<>(khoaCu.keySet());
				for (int i = k.size() - 1; i >= 0; i--) CongTac.dat(k.get(i), khoaCu.get(k.get(i)));
			});
		}

		private void donNguoi(String ten) {
			ServerPlayer p = b.nguoi(ten);
			if (p == null || !hoSoCu.containsKey(ten)) return;
			if (Guc.dangGuc(p)) Guc.ep(p, false);
			if (p.isSleeping()) p.stopSleepInBed(true, true);
			veNha(ten);
			p.removeAllEffects();
			p.getInventory().clearContent();
			hoSoCu.get(ten).forEach((k, v) -> {
				if (HoSo.docSo(p, k) != v) HoSo.ghiSo(p, k, v);
			});
		}

		// ---------- Một công trình đặt tạm ----------
		private final class CongTrinh {
			final String ma, ten;
			/** true: phải là biến thể lấy ấn; false: biến thể giữ vòng; null: thế nào cũng được. */
			final @Nullable Boolean thoat;
			final JsonObject o;
			final Dong d;
			ServerLevel w;
			Structure loai;
			@Nullable StructureStart st;
			BoundingBox hop;
			String khoa = "";
			KieuViec.Cho c;
			List<ChunkPos> chunk = List.of();
			final Map<ChunkPos, Map<Structure, it.unimi.dsi.fastutil.longs.LongSet>> thamChieuCu = new HashMap<>();
			@Nullable Map<Structure, StructureStart> dauCu;
			BlockState @Nullable [] cu;
			boolean coVe;

			CongTrinh(String ma, @Nullable Boolean thoat) {
				this.ma = ma;
				this.thoat = thoat;
				ten = ma + (thoat == null ? "" : thoat ? " (lay an)" : " (giu vong)");
				o = Kho2.mot("congtrinh", ma);
				d = new Dong("dat " + ten);
				tatCa.add(this);
			}

			void soanDung(Dong can) {
				b.lam(() -> d.bo = can.bo || o == null);
				lam(d, () -> {
					w = mien;
					loai = w.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(Identifier.fromNamespaceAndPath("thapdem", ma)).map(Holder.Reference::value).orElseThrow();
					if (tamBo == null) {
						tamBo = CongMien.tamBo(w).getFirst();
						viTri = new ArrayList<>();
						for (int r = 0; r < 48; r++) viTri.addAll(CongMien.vong(r));
					}
				});
				doi(d, "chon cho va nap chunk", 3600, this::chonVaNap);
				lam(d, this::dat);
				nghi(d, 2);
			}

			/** Mỗi tick thử hai chỗ; tìm được thì xin chunk, chunk nạp xong mà vướng công trình có sẵn thì bỏ, thử chỗ khác. */
			private boolean chonVaNap() {
				for (int k = 0; st == null && k < 2; k++) thuCho();
				if (st == null) return false;
				for (ChunkPos x : chunk) if (w.getChunkSource().getChunkNow(x.x(), x.z()) == null || !w.areEntitiesLoaded(x.pack())) return false;
				if (!w.isPositionEntityTicking(hop.getCenter())) return false;
				if (!vuong()) return true;
				boVe();
				st = null;
				return false;
			}

			private void thuCho() {
				if (iViTri >= viTri.size()) throw new IllegalStateException("khong con cho phang nao quanh tam mien");
				int[] v = viTri.get(iViTri++);
				ChunkPos cp = new ChunkPos((tamBo[0] >> 4) + v[0] * 5, (tamBo[1] >> 4) + v[1] * 5);
				var nguon = w.getChunkSource();
				var sinh = nguon.getGenerator();
				// cùng tham số với lệnh place, nên lệnh ấy đặt ra đúng công trình này, đúng hướng xoay này
				StructureStart x = loai.generate(w.registryAccess().lookupOrThrow(Registries.STRUCTURE).wrapAsHolder(loai), w.dimension(), s.createCommandSourceStack().holderGetters(), sinh, sinh.getBiomeSource(),
					nguon.randomState().createClimateSampler(SamplerContext.EMPTY_UNCACHED), nguon.randomState(), w.getStructureTemplateManager(), w.getSeed(), cp, w, k -> true);
				if (x == null || x.getPieces().isEmpty()) return;
				BoundingBox h = BoundingBox.encapsulatingBoxes(x.getPieces().stream().map(StructurePiece::getBoundingBox).toList()).orElseThrow();
				String kh = ChiMuc.khoa(w.dimension().identifier().toString(), h.minX(), h.minY(), h.minZ());
				if (thoat != null && ViecHiem.bienTheThoat(kh) != thoat) return;
				for (CongTrinh k : dung) if (Math.hypot(k.hop.getCenter().getX() - h.getCenter().getX(), k.hop.getCenter().getZ() - h.getCenter().getZ()) < CACH_NHAU) return;
				int thap = Integer.MAX_VALUE, cao = Integer.MIN_VALUE;
				for (int dx = 0; dx <= 2; dx++) for (int dz = 0; dz <= 2; dz++) {
					int y = sinh.getFirstFreeHeight(h.minX() - 10 + dx * (h.getXSpan() + 20) / 2, h.minZ() - 10 + dz * (h.getZSpan() + 20) / 2, Heightmap.Types.WORLD_SURFACE_WG, w, nguon.randomState());
					thap = Math.min(thap, y);
					cao = Math.max(cao, y);
				}
				// càng tìm lâu càng chịu dốc hơn, để thế giới nhiều núi vẫn có chỗ
				if (thap <= sinh.getSeaLevel() || cao - thap > 3 + iViTri / 400) return;
				st = x;
				hop = h;
				khoa = kh;
				Set<ChunkPos> can = new java.util.LinkedHashSet<>(h.inflatedBy(16).intersectingChunks().toList());
				can.add(x.getChunkPos());
				chunk = List.copyOf(can);
				chunk.forEach(z -> nguon.addTicketWithRadius(VE, z, 2));
				coVe = true;
			}

			private boolean vuong() {
				for (ChunkPos x : chunk) {
					LevelChunk k = w.getChunkSource().getChunkNow(x.x(), x.z());
					for (BlockPos p : k.getBlockEntitiesPos()) if (hop.isInside(p)) return true;
					for (var e : k.getAllReferences().entrySet()) {
						Identifier id = w.registryAccess().lookupOrThrow(Registries.STRUCTURE).getKey(e.getKey());
						if (id != null && id.getNamespace().equals("thapdem") && !e.getValue().isEmpty()) return true;
					}
				}
				return false;
			}

			private void dat() {
				BoundingBox h = hop.inflatedBy(1);
				cu = new BlockState[h.getXSpan() * h.getYSpan() * h.getZSpan()];
				int i = 0;
				for (BlockPos p : BlockPos.betweenClosed(h.minX(), h.minY(), h.minZ(), h.maxX(), h.maxY(), h.maxZ())) cu[i++] = w.getBlockState(p);
				dung.add(this);
				c = new KieuViec.Cho(w, khoa, ma, o, hop, ChiMuc.quay(st.getPieces().getFirst().getRotation()));
				ChunkPos goc = st.getChunkPos();
				long t = System.nanoTime();
				b.lenh("execute in thapdem:mien run place structure thapdem:" + ma + " " + goc.getMinBlockX() + " " + hop.minY() + " " + goc.getMinBlockZ());
				double lau = ms(t);
				LevelChunk dau = w.getChunkSource().getChunkNow(goc.x(), goc.z());
				dauCu = new HashMap<>(dau.getAllStarts());
				dau.setStartForStructure(loai, st);
				for (ChunkPos x : hop.intersectingChunks().toList()) {
					LevelChunk k = w.getChunkSource().getChunkNow(x.x(), x.z());
					thamChieuCu.put(x, new HashMap<>(k.getAllReferences()));
					k.addReferenceForStructure(loai, goc.pack());
				}
				int ruong = 0;
				for (Vec3 v : c.moc("ruong")) if (w.getBlockEntity(BlockPos.containing(v)) instanceof RandomizableContainer r && r.getLootTable() != null
					&& s.reloadableRegistries().getLootTable(r.getLootTable()) != LootTable.EMPTY) ruong++;
				b.kiem(d.ten + "bang lenh place, ruong nam dung moc", ruong > 0 && ruong == c.moc("ruong").size(),
					ruong + "/" + c.moc("ruong").size() + " ruong co bang roi, " + hop.getCenter().toShortString() + ", quay " + c.quay() + ", " + lau + " ms");
				if (ruong == 0) d.bo = true;
			}

			/** Chỗ khô ráo gần giữa công trình nhất; giữa bị bít thì đứng ở cửa. */
			Vec3 choDung() {
				Vec3 tam = ViecCT.tam(c), v = ViecCT.sanKho(c).tim(tam.x, tam.z, tam.y);
				return v != null ? v : c.moc("cua").getFirst();
			}

			private void boVe() {
				if (coVe) chunk.forEach(x -> w.getChunkSource().removeTicketWithRadius(VE, x, 2));
				coVe = false;
			}

			/** Trả lại mọi khối và phần ghi trong chunk như trước khi đặt; gọi nhiều lần cũng được. */
			void go() {
				if (cu != null) {
					for (Entity e : w.getEntities((Entity) null, AABB.of(hop).inflate(24), x -> x instanceof ItemEntity || x.entityTags().contains(ViecCT.THE))) e.discard();
					BoundingBox h = hop.inflatedBy(1);
					int i = 0;
					for (BlockPos p : BlockPos.betweenClosed(h.minX(), h.minY(), h.minZ(), h.maxX(), h.maxY(), h.maxZ())) {
						BlockState k = cu[i++];
						if (w.getBlockState(p) != k) w.setBlock(p, k, CO);
					}
					cu = null;
				}
				if (dauCu != null) w.getChunk(st.getChunkPos().x(), st.getChunkPos().z()).setAllStarts(dauCu);
				dauCu = null;
				thamChieuCu.forEach((x, r) -> w.getChunk(x.x(), x.z()).setAllReferences(r));
				thamChieuCu.clear();
				boVe();
			}
		}
	}
}
