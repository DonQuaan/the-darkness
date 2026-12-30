package dq2congtrinh;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Ngay;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jspecify.annotations.Nullable;

/**
 * Biết ai đang ở trong công trình 2.0 nào (chỉ trong Miền Thắp Đêm), báo lúc vào và lúc rời, ghi sổ thế giới "diachi", trả lời Noi.noi.
 * Sổ: {"noi": {khoá riêng: {ma, chieu, x, y, z, ngay, ai, id}}, "dau": {mã: {ai, id, ngay}}}; x y z là tâm công trình.
 */
public final class ChiMuc implements Goi2 {
	static final String SO = "diachi", MIEN = "thapdem:mien", CONG_TAC = "nd.congtrinh";
	/** Tìm nơi chưa ai thấy: không xa quá 32 chunk, mỗi người 60 giây một lần, server chậm quá 25 ms thì thôi (việc dò chạy ở luồng nền, nhưng lúc server đã chậm thì không chất thêm việc). */
	static final int XA_CHUNK = 32, HOI_TIM = 1200;
	static final double MS_TRAN = 25;
	/** Bước ra quá mép 2 khối mới coi là rời, để người đứng ngay mép không vào ra liên tục. */
	static final int MEP = 2;

	static final int RA = 1, VAO = 2;

	/** Công trình một người đang đứng trong. */
	record O(String ma, BoundingBox hop, int quay, String khoa) {}

	/** Suất tìm dùng chung cho lần hỏi không rõ của ai. */
	private static final UUID CHUNG = new UUID(0, 0);

	/** Một người có thể là người hỏi: cách chỗ hỏi mấy khối theo mặt đất, có ở đúng chiều được hỏi không. */
	record Gan(UUID id, double xa, boolean cungChieu) {}

	private static final Map<UUID, O> TRONG = new HashMap<>();
	private static final Map<UUID, Integer> TIM_LUC = new HashMap<>();
	/** Pha chạy sau mọi việc thường của END_SERVER_TICK. */
	private static final Identifier CUOI_TICK = Identifier.fromNamespaceAndPath("thapdem", "chimuc_do");
	/** Trung bình tính trên chừng này tick gần nhất. */
	private static final int CUA_SO = 100;
	private static long dauTick;
	private static double msTick;
	private static int soTick;
	/** Nơi vừa tìm ra mà chưa ai tới, theo mã: hỏi lại trong lúc đang đi thì trả ngay, không tìm nữa. */
	private static final Map<String, BlockPos> VUA_TIM = new HashMap<>();
	private static final HangTim<Thay> HANG = new HangTim<>(Util.backgroundExecutor().forName("timCongTrinh"));

	@Override
	public void dangKy() {
		Nhip2.moiNguoi(40, ChiMuc::nhip);
		Nhip2.RA.add(p -> {
			TIM_LUC.remove(p.getUUID());
			HANG.quen(p.getUUID());
			O cu = TRONG.remove(p.getUUID());
			if (cu != null) phat(Noi.RA_CONG_TRINH, p, cu);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			TRONG.clear();
			TIM_LUC.clear();
			VUA_TIM.clear();
			HANG.dong();
			dauTick = 0;
			msTick = 0;
			soTick = 0;
		});
		// getAverageTickTimeNanos của game chốt số trước END_SERVER_TICK nên bỏ sót việc của mọi hệ chạy ở đó, kể cả chính lần tìm này
		ServerTickEvents.START_SERVER_TICK.register(s -> dauTick = System.nanoTime());
		ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, CUOI_TICK);
		ServerTickEvents.END_SERVER_TICK.register(CUOI_TICK, s -> {
			if (dauTick != 0) msTick = trungBinh(msTick, ++soTick, (System.nanoTime() - dauTick) / 1e6);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> HANG.dong());
		Nhip2.moi(1, s -> HANG.giao());
		Noi.noi = new Noi.TimNoi() {
			@Override
			public @Nullable BlockPos tim(ServerLevel w, BlockPos gan, String ma) {
				return ChiMuc.tim(w, gan, ma);
			}

			@Override
			public boolean hoi(@Nullable ServerPlayer ai, ServerLevel w, BlockPos gan, String ma, Noi.KhiTim khi) {
				return ChiMuc.hoi(ai, w, gan, ma, khi);
			}
		};
	}

	// ---- vào, rời ----

	private static void nhip(ServerPlayer p) {
		if (!p.isAlive()) return;
		ServerLevel w = p.level();
		BlockPos o = p.blockPosition();
		O cu = TRONG.get(p.getUUID());
		boolean mo = Bat.co(CONG_TAC) && !p.isSpectator() && w.dimension().identifier().toString().equals(MIEN);
		boolean con = mo && cu != null && conTrong(cu.hop, o.getX(), o.getY(), o.getZ());
		O moi = mo && !con ? taiCho(w, o) : null;
		int viec = chuyen(cu == null ? null : cu.khoa, con, moi == null ? null : moi.khoa);
		if ((viec & RA) != 0) {
			TRONG.remove(p.getUUID());
			phat(Noi.RA_CONG_TRINH, p, cu);
		}
		if ((viec & VAO) != 0) TRONG.put(p.getUUID(), moi);
		O nay = TRONG.get(p.getUUID());
		try {
			// chế độ sáng tạo vẫn mở được việc của công trình nhưng không tính là tìm ra; đang gục thì đợi đứng dậy mới ghi
			if (nay != null && !p.isCreative() && !Guc.dangGuc(p)) ghiNhan(p, nay);
		} finally {
			// nhịp sau vẫn trong hộp thì không phát lại, nên sổ có lỗi cũng phải báo vào ở đây
			if ((viec & VAO) != 0) phat(Noi.VAO_CONG_TRINH, p, moi);
		}
	}

	/** Phải báo gì ở nhịp này: RA, VAO, cả hai, hoặc 0. cu, moi: khoá riêng của công trình đang ở và công trình thấy tại chỗ đứng. Thuần. */
	static int chuyen(@Nullable String cu, boolean conTrong, @Nullable String moi) {
		if (cu != null && (conTrong || cu.equals(moi))) return 0;
		return (cu != null ? RA : 0) | (moi != null ? VAO : 0);
	}

	static boolean conTrong(BoundingBox hop, int x, int y, int z) {
		return hop.inflatedBy(MEP).isInside(x, y, z);
	}

	/** Khoá riêng của một công trình cụ thể: chiều và góc nhỏ nhất của hộp. */
	static String khoa(String chieu, int x, int y, int z) {
		return chieu + "|" + x + "|" + y + "|" + z;
	}

	/** Số lần quay 90 độ theo chiều kim đồng hồ. */
	static int quay(@Nullable Rotation r) {
		return switch (r) {
			case CLOCKWISE_90 -> 1;
			case CLOCKWISE_180 -> 2;
			case COUNTERCLOCKWISE_90 -> 3;
			case null, default -> 0;
		};
	}

	/** Công trình 2.0 có hộp chứa chỗ này; chỉ đọc chunk đã nạp, không bắt game nạp thêm. */
	private static @Nullable O taiCho(ServerLevel w, BlockPos o) {
		LevelChunk day = w.getChunkSource().getChunkNow(o.getX() >> 4, o.getZ() >> 4);
		if (day == null) return null;
		Registry<Structure> so = w.registryAccess().lookupOrThrow(Registries.STRUCTURE);
		for (var e : day.getAllReferences().entrySet()) {
			Identifier id = so.getKey(e.getKey());
			if (id == null || !id.getNamespace().equals("thapdem") || Kho2.mot("congtrinh", id.getPath()) == null) continue;
			for (long goc : e.getValue()) {
				ChunkPos c = ChunkPos.unpack(goc);
				LevelChunk k = w.getChunkSource().getChunkNow(c.x(), c.z());
				StructureStart st = k == null ? null : w.structureManager().getStartForStructure(e.getKey(), k);
				if (st == null || st.getPieces().isEmpty()) continue;
				BoundingBox hop = hopCua(st);
				if (hop == null || !hop.isInside(o)) continue;
				return new O(id.getPath(), hop, quay(st.getPieces().getFirst().getRotation()), khoa(w.dimension().identifier().toString(), hop.minX(), hop.minY(), hop.minZ()));
			}
		}
		return null;
	}

	/** Hộp của StructureStart bị game nới thêm khi có san đất, nên tính lại từ các mảnh để góc nhỏ nhất đúng là góc khuôn. */
	static @Nullable BoundingBox hopCua(StructureStart st) {
		return BoundingBox.encapsulatingBoxes(st.getPieces().stream().map(StructurePiece::getBoundingBox).toList()).orElse(null);
	}

	/** Một người nghe hỏng không làm mất phần của người nghe khác. */
	private static void phat(List<Noi.OCongTrinh> ds, ServerPlayer p, O o) {
		for (Noi.OCongTrinh f : ds) {
			try {
				f.chay(p, o.ma, o.hop, o.quay, o.khoa);
			} catch (RuntimeException | LinkageError e) {
				Khoi2.LOG.error("[2.0] loi khi bao vao hoac roi cong trinh {}", o.ma, e);
			}
		}
	}

	// ---- sổ thế giới ----

	static JsonObject nhanhSo(String ten) {
		JsonObject so = SoTG.so(SO);
		if (!(so.get(ten) instanceof JsonObject)) so.add(ten, new JsonObject());
		return so.getAsJsonObject(ten);
	}

	private static void ghiNhan(ServerPlayer p, O o) {
		long ngay = Ngay.homNay(p.level().getServer());
		String ten = p.getScoreboardName(), id = p.getUUID().toString();
		BlockPos tam = o.hop.getCenter();
		if (ghiNoi(nhanhSo("noi"), o.khoa, o.ma, MIEN, tam.getX(), tam.getY(), tam.getZ(), ngay, ten, id)) SoTG.ghi(SO);
		boolean dau = ghiDau(nhanhSo("dau"), o.ma, ngay, ten, id);
		if (dau) SoTG.ghi(SO);
		DiaChi.timRa(p, o.ma, o.quay, dau);
	}

	/** Thêm một công trình cụ thể vào sổ; đã có thì giữ nguyên người tìm ra cũ và trả false. Thuần. */
	static boolean ghiNoi(JsonObject noi, String khoa, String ma, String chieu, int x, int y, int z, long ngay, String ai, String id) {
		if (noi.has(khoa)) return false;
		JsonObject m = nguoi(ngay, ai, id);
		m.addProperty("ma", ma);
		m.addProperty("chieu", chieu);
		m.addProperty("x", x);
		m.addProperty("y", y);
		m.addProperty("z", z);
		noi.add(khoa, m);
		return true;
	}

	/** Ghi tên người đầu tiên của cả server tìm ra mã này; đã có tên thì trả false. Thuần. */
	static boolean ghiDau(JsonObject dau, String ma, long ngay, String ai, String id) {
		if (dau.has(ma)) return false;
		dau.add(ma, nguoi(ngay, ai, id));
		return true;
	}

	private static JsonObject nguoi(long ngay, String ai, String id) {
		JsonObject o = new JsonObject();
		o.addProperty("ngay", ngay);
		o.addProperty("ai", ai);
		o.addProperty("id", id);
		return o;
	}

	/** Mục gần nhất trong sổ hợp điều kiện mã, tính theo mặt đất, không xa quá toiDa khối; null khi không có. Thuần. */
	static @Nullable JsonObject ganNhat(JsonObject noi, String chieu, int x, int z, double toiDa, Predicate<String> hop) {
		JsonObject ra = null;
		double tot = toiDa;
		for (var e : noi.entrySet()) {
			if (!(e.getValue() instanceof JsonObject o) || !Json2.chu(o, "chieu", "").equals(chieu) || !hop.test(Json2.chu(o, "ma", ""))) continue;
			double xa = Math.hypot(Json2.so(o, "x", 0) - x, Json2.so(o, "z", 0) - z);
			if (xa <= tot) {
				tot = xa;
				ra = o;
			}
		}
		return ra;
	}

	// ---- Noi.noi ----

	private static boolean hopLe(ServerLevel w, String ma) {
		return Bat.co(CONG_TAC) && w.dimension().identifier().toString().equals(MIEN) && (ma.isEmpty() || Kho2.mot("congtrinh", ma) != null);
	}

	/** Mã rỗng: mọi công trình người hỏi CHƯA tìm ra; có mã thì đúng mã ấy. */
	private static Predicate<String> hop(@Nullable ServerPlayer ai, String ma) {
		return ma.isEmpty() ? m -> ai == null || HoSo.docSo(ai, DiaChi.KHOA + m) == 0 : ma::equals;
	}

	/**
	 * Nơi gần nhất đã biết: hỏi sổ, rồi nơi vừa tìm. Mã rỗng thì chỉ xét trong XA_CHUNK, trừ khi xaCung: quanh đây không có gì thì lấy cả nơi ở xa trong sổ.
	 * Nơi chưa ai tới thì độ cao trả về là độ cao của gan.
	 */
	private static @Nullable BlockPos biet(BlockPos gan, String ma, Predicate<String> hop, boolean xaCung) {
		double xa = XA_CHUNK * 16;
		BlockPos so = cho(ganNhat(nhanhSo("noi"), MIEN, gan.getX(), gan.getZ(), ma.isEmpty() ? xa : Double.MAX_VALUE, hop));
		if (so != null) return so;
		BlockPos moi = null;
		for (var e : VUA_TIM.entrySet()) {
			if (hop.test(e.getKey()) && xaDat(e.getValue(), gan) <= xa && (moi == null || xaDat(e.getValue(), gan) < xaDat(moi, gan))) moi = e.getValue();
		}
		if (moi != null) return moi.atY(gan.getY());
		return ma.isEmpty() && xaCung ? cho(ganNhat(nhanhSo("noi"), MIEN, gan.getX(), gan.getZ(), Double.MAX_VALUE, hop)) : null;
	}

	private static @Nullable BlockPos tim(ServerLevel w, BlockPos gan, String ma) {
		return hopLe(w, ma) ? biet(gan, ma, hop(nguoiHoiTai(w, gan), ma), true) : null;
	}

	/** Biết sẵn thì trả ngay. Chưa biết mà còn lượt và server thong thả thì dò ở nền; dò hụt, hoặc không được dò, thì lấy nơi ở xa trong sổ. */
	private static boolean hoi(@Nullable ServerPlayer ai, ServerLevel w, BlockPos cho, String ma, Noi.KhiTim khi) {
		if (!hopLe(w, ma)) {
			khi.xong(ai, null);
			return false;
		}
		UUID suat = ai == null ? CHUNG : ai.getUUID();
		if (HANG.dangCho(suat)) return true;
		BlockPos gan = cho.immutable();
		Predicate<String> hop = hop(ai, ma);
		BlockPos san = biet(gan, ma, hop, false);
		if (san == null && duocTim(TIM_LUC.get(suat), Nhip2.tick(), msTick) && w.structureManager().shouldGenerateStructures()) {
			Set<String> can = canTim(w, hop);
			Nguon nguon = Nguon.cua(w);
			ResourceKey<Level> chieu = ai == null ? null : ai.level().dimension();
			if (!can.isEmpty() && HANG.nhan(suat, bo -> doNen(nguon, gan, can, bo), t -> {
				if (t != null) VUA_TIM.put(t.ma, t.tam);
				ServerPlayer q = ai == null ? null : w.getServer().getPlayerList().getPlayer(suat);
				if (ai != null && (q == null || !q.isAlive() || q.level().dimension() != chieu)) return;
				khi.xong(q, hopLe(w, ma) ? biet(gan, ma, hop(q, ma), true) : null);
			})) {
				TIM_LUC.put(suat, Nhip2.tick());
				return true;
			}
		}
		khi.xong(ai, san != null ? san : biet(gan, ma, hop, true));
		return false;
	}

	private static @Nullable BlockPos cho(@Nullable JsonObject o) {
		return o == null ? null : new BlockPos(Json2.nguyen(o, "x", 0), Json2.nguyen(o, "y", 64), Json2.nguyen(o, "z", 0));
	}

	/** Mã công trình ở chỗ mà tim hay hoi vừa trả về (so theo mặt đất); null khi chỉ biết toạ độ. */
	static @Nullable String maTai(BlockPos o) {
		for (var e : VUA_TIM.entrySet()) if (e.getValue().getX() == o.getX() && e.getValue().getZ() == o.getZ()) return e.getKey();
		JsonObject m = ganNhat(nhanhSo("noi"), MIEN, o.getX(), o.getZ(), 0, x -> true);
		return m == null ? null : Json2.chu(m, "ma", "");
	}

	private static double xaDat(BlockPos a, BlockPos b) {
		return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
	}

	/**
	 * Người hỏi của tim: hàm ấy không nói ai hỏi, nên tính cho người đứng gần toạ độ ấy nhất. Xét cả người ở chiều khác, vì ghép bản đồ hay nghe tin
	 * ở quán rượu là đứng ngoài miền mà hỏi vào miền bằng toạ độ chỗ mình đứng.
	 */
	private static @Nullable ServerPlayer nguoiHoiTai(ServerLevel w, BlockPos gan) {
		var ds = w.getServer().getPlayerList();
		UUID id = nguoiHoi(ds.getPlayers().stream().map(p -> new Gan(p.getUUID(), xaDat(p.blockPosition(), gan), p.level() == w)).toList());
		return id == null ? null : ds.getPlayer(id);
	}

	/** Người gần nhất trong 128 khối, bằng nhau thì lấy người ở đúng chiều; null khi không có ai. Thuần. */
	static @Nullable UUID nguoiHoi(List<Gan> ds) {
		return ds.stream().filter(g -> g.xa <= 128).min(Comparator.comparingDouble(Gan::xa).thenComparing(g -> !g.cungChieu)).map(Gan::id).orElse(null);
	}

	/** Mili giây trung bình của cả tick, tính luôn việc ở END_SERVER_TICK. */
	static double msTick() {
		return msTick;
	}

	/** Trung bình sau khi thêm số đo thứ n (từ 1): chưa đủ cửa sổ thì là trung bình cộng, đủ rồi thì trung bình trượt. Thuần. */
	static double trungBinh(double cu, int n, double ms) {
		return cu + (ms - cu) / Math.clamp(n, 1, CUA_SO);
	}

	/** Được dò lúc này không: đủ 60 giây từ lần trước và server còn thong thả. Thuần. */
	static boolean duocTim(@Nullable Integer lanTruoc, int nay, double ms) {
		return ms <= MS_TRAN && (lanTruoc == null || nay - lanTruoc >= HOI_TIM);
	}

	/** Bán kính tính bằng chunk đổi ra số vòng ô đặt, làm tròn lên. Thuần. */
	static int soVong(int chunk, int oDat) {
		return (chunk + oDat - 1) / oDat;
	}

	/** Mã các công trình đáng dò; rỗng khi chưa mã nào có trong sinh thế giới, lúc ấy không mất lượt hỏi. */
	private static Set<String> canTim(ServerLevel w, Predicate<String> hop) {
		Registry<Structure> so = w.registryAccess().lookupOrThrow(Registries.STRUCTURE);
		Set<String> ra = new HashSet<>();
		for (String ma : Kho2.tatCa("congtrinh").keySet()) if (hop.test(ma) && so.containsKey(Identifier.fromNamespaceAndPath("thapdem", ma))) ra.add(ma);
		return ra;
	}

	/** Một công trình dò ra: mã và tâm hộp. */
	record Thay(String ma, BlockPos tam) {}

	/** Một chunk mà cách rải của bộ công trình cho phép có công trình. */
	record OXem(StructureSet bo, ChunkPos chunk) {}

	/** Những thứ phép dò cần, lấy ra từ chiều ở luồng game rồi mới đưa sang luồng nền. */
	record Nguon(ChunkGenerator gen, ChunkGeneratorStructureState rai, RegistryAccess so, StructureTemplateManager khuon, LevelHeightAccessor cao, ResourceKey<Level> chieu) {
		static Nguon cua(ServerLevel w) {
			return new Nguon(w.getChunkSource().getGenerator(), w.getChunkSource().getGeneratorState(), w.registryAccess(), w.getServer().getStructureTemplateManager(),
				LevelHeightAccessor.create(w.getMinY(), w.getHeight()), w.dimension());
		}
	}

	/**
	 * Dò ở luồng nền: xem từng ô rải quanh gan, gần trước xa sau, tới khi gặp mã cần tìm. bo: lượt này bị bỏ chưa.
	 * Không dùng findNearestMapStructure: gọi ngoài luồng game thì nó vẫn đẩy việc xin chunk về luồng game rồi bắt luồng game đứng đợi. Ở đây chỉ tính lại từ hạt
	 * giống bằng đúng hàm mà game chạy trên các luồng sinh đất ở bước STRUCTURE_STARTS, với cùng tham số (ChunkGenerator.createStructures), nên ra đúng công
	 * trình sẽ mọc mà không chạm tới chunk, vé hay đĩa của thế giới.
	 */
	static @Nullable Thay doNen(Nguon n, BlockPos gan, Set<String> can, BooleanSupplier bo) {
		Registry<Structure> ten = n.so.lookupOrThrow(Registries.STRUCTURE);
		for (OXem o : oXem(n.rai, gan, can)) {
			if (bo.getAsBoolean()) return null;
			// bộ lấy mẫu có bộ nhớ đệm riêng, chỉ dùng cho một chunk ở một luồng, như game
			var mau = n.rai.randomState().createClimateSampler(SamplerContext.builder().enableCaches().build());
			StructureStart st = o.bo.tryGenerateStartInChunk(n.gen, n.so, n.rai, o.chunk, n.cao, n.khuon, n.chieu, mau);
			Identifier id = st == null ? null : ten.getKey(st.getStructure());
			BoundingBox hop = st == null ? null : hopCua(st);
			if (id == null || hop == null || !id.getNamespace().equals("thapdem") || !can.contains(id.getPath())) continue;
			if (xaDat(hop.getCenter(), gan) <= XA_CHUNK * 16) return new Thay(id.getPath(), hop.getCenter());
		}
		return null;
	}

	/** Các ô rải trong XA_CHUNK quanh gan của những bộ có mã cần tìm. Chỉ là phép tính trên hạt giống. */
	static List<OXem> oXem(ChunkGeneratorStructureState rai, BlockPos gan, Set<String> can) {
		List<OXem> ra = new ArrayList<>();
		for (Holder<StructureSet> h : rai.possibleStructureSets()) {
			StructureSet bo = h.value();
			if (!(bo.placement() instanceof RandomSpreadStructurePlacement r) || bo.structures().stream().noneMatch(e -> e.structure().unwrapKey()
				.filter(k -> k.identifier().getNamespace().equals("thapdem") && can.contains(k.identifier().getPath())).isPresent())) continue;
			int vong = soVong(XA_CHUNK, r.spacing());
			for (int i = -vong; i <= vong; i++) for (int j = -vong; j <= vong; j++) {
				ChunkPos c = r.getPotentialStructureChunk(rai.getLevelSeed(), (gan.getX() >> 4) + i * r.spacing(), (gan.getZ() >> 4) + j * r.spacing());
				if (xaDat(c.getWorldPosition(), gan) <= XA_CHUNK * 16 && r.isStructureChunk(rai, c.x(), c.z())) ra.add(new OXem(bo, c));
			}
		}
		ra.sort(Comparator.comparingDouble(o -> xaDat(o.chunk.getWorldPosition(), gan)));
		return ra;
	}

	/**
	 * Hàng dò chung: mỗi lúc đúng một lượt nằm ở bể luồng nền, lượt kế chỉ được đưa sang khi lượt trước đã giao xong. Mỗi người một lượt đang chờ.
	 * Mọi hàm gọi từ luồng game; câu trả lời cũng về luồng game, qua giao(). Không dính tới game nên thử được riêng.
	 */
	static final class HangTim<T> {
		/** Quá chừng này lượt đang chờ thì không nhận thêm, để không ai phải đợi hàng phút. */
		static final int TOI_DA = 8;

		private final class Luot {
			final UUID ai;
			final Function<BooleanSupplier, @Nullable T> tim;
			final Consumer<@Nullable T> xong;
			volatile boolean bo;

			Luot(UUID ai, Function<BooleanSupplier, @Nullable T> tim, Consumer<@Nullable T> xong) {
				this.ai = ai;
				this.tim = tim;
				this.xong = xong;
			}
		}

		/** Câu trả lời của một lượt, chờ luồng game tới lấy. */
		private record Tra<T>(HangTim<T>.Luot luot, @Nullable T kq) {}

		private final Executor nen;
		private final Map<UUID, Luot> cho = new HashMap<>();
		private final Queue<Luot> hang = new ArrayDeque<>();
		private @Nullable Luot dang;
		private volatile @Nullable Tra<T> tra;

		HangTim(Executor nen) {
			this.nen = nen;
		}

		boolean dangCho(UUID ai) {
			return cho.containsKey(ai);
		}

		/** tim chạy ở luồng nền, nhận cách hỏi "lượt này bị bỏ chưa"; ném lỗi thì ghi log và coi như không thấy. false khi hàng đầy hoặc người này đang chờ lượt trước. */
		boolean nhan(UUID ai, Function<BooleanSupplier, @Nullable T> tim, Consumer<@Nullable T> xong) {
			if (cho.size() >= TOI_DA || cho.containsKey(ai)) return false;
			Luot l = new Luot(ai, tim, xong);
			cho.put(ai, l);
			hang.add(l);
			tiep();
			return true;
		}

		/** Đang rảnh thì đưa lượt kế sang luồng nền. */
		private void tiep() {
			if (dang != null || (dang = hang.poll()) == null) return;
			Luot l = dang;
			nen.execute(() -> {
				T kq = null;
				try {
					if (!l.bo) kq = l.tim.apply(() -> l.bo);
				} catch (Throwable e) { // kể cả Error: phải có câu trả lời, không thì cả hàng kẹt lại
					if (!l.bo) Khoi2.LOG.error("[2.0] loi khi do cong trinh o luong nen", e);
				}
				tra = new Tra<>(l, kq);
			});
		}

		/** Mỗi tick ở luồng game: giao câu trả lời đã có rồi cho chạy lượt kế. Người nhận hỏng thì ghi log, lượt sau vẫn chạy. */
		void giao() {
			Tra<T> t = tra;
			if (t == null) return;
			tra = null;
			dang = null;
			if (cho.remove(t.luot.ai, t.luot)) {
				try {
					t.luot.xong.accept(t.kq);
				} catch (RuntimeException | LinkageError e) {
					Khoi2.LOG.error("[2.0] loi khi tra loi noi co cong trinh", e);
				}
			}
			tiep();
		}

		/** Người này đã thoát: bỏ lượt của họ. */
		void quen(UUID ai) {
			Luot l = cho.remove(ai);
			if (l == null) return;
			l.bo = true;
			hang.remove(l);
		}

		/** Server dừng: bỏ mọi lượt. Lượt đang dở tự thôi ở ô kế tiếp rồi mới nhường chỗ, nên không bao giờ có hai lượt cùng chạy; bể luồng là của game, game tự tắt. */
		void dong() {
			cho.values().forEach(l -> l.bo = true);
			cho.clear();
			hang.clear();
		}
	}
}
