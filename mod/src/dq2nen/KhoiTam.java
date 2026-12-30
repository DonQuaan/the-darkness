package dq2nen;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Khối tạm (cột, tường thấp, cầu sáng): đặt vào ô trống, tự trả ô như cũ khi hết giờ, khi chủ gỡ, khi tắt server. Sổ thế giới "khoitam" giữ ô cũ nên
 * server sập giữa chừng thì lần mở sau vẫn trả được: dòng đặt xuống đĩa ngay cuối tick, còn dòng đã trả giữ tới khi chunk được lưu lại.
 * Trả khối đi qua mọi lệnh cấm đặt khối của mod (xem {@link #dangTra()}); trả hỏng thì ô vẫn còn trong sổ và được thử lại.
 * Người chơi không đào được (trừ ô đặt với daoDuoc: đào là ô về như cũ, không rơi món), nổ không phá, pít tông không đẩy được khối tạm; mất chỗ tựa, nước, lửa, quái, sculk cũng không phá, không đổi, không bê đi được
 * và không đường nào rơi ra món (dq2nen.mixin, xem {@link #giu}). Đây là cách DUY NHẤT để 2.0 đặt khối ngoài chiều sân đấu.
 */
public final class KhoiTam {
	public static final int TRAN = 600;
	private static final String SO = "khoitam";

	/** Một ô đang mượn. het: tới tick này thì trả; lan: đã trả hỏng mấy lần. */
	private static final class O {
		final ServerLevel w;
		final BlockPos o;
		final BlockState cu, moi;
		final UUID cua;
		final boolean daoDuoc;
		int het, lan;

		O(ServerLevel w, BlockPos o, BlockState cu, BlockState moi, int het, UUID cua, boolean daoDuoc) {
			this.w = w;
			this.o = o;
			this.cu = cu;
			this.moi = moi;
			this.het = het;
			this.cua = cua;
			this.daoDuoc = daoDuoc;
		}
	}

	/** Kết quả một lần trả: ô đã về như cũ; ô đã thành khối khác nên để nguyên; bị chặn, còn phải thử lại. */
	enum Ket { XONG, BO, LAI }

	private static final Map<String, O> DANG = new HashMap<>();
	/** Ô đã trả nhưng chunk chưa chắc đã ghi lại: dòng còn trong sổ. Đầy thì bỏ dòng cũ nhất. */
	private static final Set<String> DA_TRA = new LinkedHashSet<>();
	/** Quá hạn chừng này tick mà chunk vẫn ngủ thì nạp lên trả, để không chiếm suất mãi. */
	private static final int CHO_CHUNK = 6000;
	/** Trả hỏng chừng này lần (giãn dần, khoảng hai phút) thì phiên này thôi thử. */
	static final int THU_TRA = 10;
	private static boolean vuaDat;
	/** Luồng đang ở giữa một lần trả khối; luồng khác đọc phải số cũ thì cũng không bao giờ bằng chính nó. */
	private static @Nullable Thread luongTra;

	private KhoiTam() {}

	static void dangKy() {
		Thu2A.khai();
		ServerLifecycleEvents.SERVER_STARTED.register(KhoiTam::traSoCu);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> List.copyOf(DANG.keySet()).forEach(KhoiTam::tra));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			DANG.clear();
			DA_TRA.clear();
			vuaDat = false;
		});
		// lưu kiểu flush: chunk và sổ vào chung một bản lưu, dòng đã trả bỏ được ngay trước khi SoTG xả. Lưu thường: đợi chunk ghi xong
		ServerLifecycleEvents.BEFORE_SAVE.register((s, flush, force) -> {
			if (flush && coLuu(s, force)) boDaTra();
		});
		ServerLifecycleEvents.AFTER_SAVE.register((s, flush, force) -> {
			if (coLuu(s, force)) boDaTra();
		});
		PlayerBlockBreakEvents.BEFORE.register((w, p, o, k, be) -> !(w instanceof ServerLevel l) || !dao(l, o));
		// đấu trường của raid soát nền trước khi dựng: ô đang là khối tạm của một trận thì không được chép làm đất đá cũ
		dqraid.RaidApi.khaiKhoiTam(KhoiTam::la);
		Nhip2.moi(10, s -> {
			int nay = Nhip2.tick();
			for (var e : List.copyOf(DANG.entrySet())) if (toiLuot(nay, e.getValue().het, () -> e.getValue().w.isLoaded(e.getValue().o))) tra(e.getKey());
		});
	}

	/** Tới hạn thì trả, trừ khi chunk đang ngủ: đợi nó tỉnh, tối đa thêm CHO_CHUNK tick. */
	static boolean toiLuot(int nay, int het, BooleanSupplier daNap) {
		return het <= nay && (nay - het >= CHO_CHUNK || daNap.getAsBoolean());
	}

	/** Lượt lưu này có thật sự ghi chunk không: server riêng tắt tự lưu (noSave), chỉ bản lưu mới ghi. */
	private static boolean coLuu(MinecraftServer s, boolean force) {
		if (!force) for (ServerLevel w : s.getAllLevels()) if (w.noSave) return false;
		return true;
	}

	private static void boDaTra() {
		if (DA_TRA.isEmpty()) return;
		JsonObject so = SoTG.so(SO);
		DA_TRA.forEach(so::remove);
		DA_TRA.clear();
		SoTG.ghi(SO);
	}

	/** Cuối tick có đặt khối thì sổ xuống đĩa ngay: chunk có thể được ghi từ tick sau. */
	static void cuoiNhip() {
		if (!vuaDat) return;
		vuaDat = false;
		SoTG.xaNgay(SO);
	}

	/** Có người vừa đào ô này. true: là khối tạm nên phải chặn lần đào; ô cho đào thì trả về như cũ luôn. Khối người chơi đặt đè lên thì đào như thường. */
	static boolean dao(ServerLevel w, BlockPos o) {
		O x = DANG.isEmpty() ? null : DANG.get(khoa(w, o));
		if (x == null || !cuaMinh(w.getBlockState(o), x.moi)) return false;
		if (x.daoDuoc) tra(khoa(w, o));
		return true;
	}

	/** Đặt một khối không ai đào được; xem bản dưới. */
	public static boolean dat(ServerLevel w, BlockPos o, BlockState moi, int song, UUID cua) {
		return dat(w, o, moi, song, cua, false);
	}

	/** Đặt một khối trong song tick, tính cho chủ cua (mã trận). false: ô không trống, chunk chưa nạp, hoặc hết suất. daoDuoc: người chơi đào được, đào xong ô về như cũ và không rơi món. */
	public static boolean dat(ServerLevel w, BlockPos o, BlockState moi, int song, UUID cua, boolean daoDuoc) {
		if (DANG.size() >= TRAN || !w.isLoaded(o) || moi.hasBlockEntity()) return false;
		BlockState cu = w.getBlockState(o);
		String k = khoa(w, o);
		if (DANG.containsKey(k) || !cu.canBeReplaced() || cu.hasBlockEntity()) return false;
		if (!w.setBlock(o, moi, 2 | 16)) return false;
		BlockPos cho = o.immutable();
		DANG.put(k, new O(w, cho, cu, moi, Nhip2.tick() + song, cua, daoDuoc));
		JsonObject x = new JsonObject();
		x.add("cu", BlockState.CODEC.encodeStart(JsonOps.INSTANCE, cu).getOrThrow());
		x.add("moi", BlockState.CODEC.encodeStart(JsonOps.INSTANCE, moi).getOrThrow());
		DA_TRA.remove(k);
		SoTG.so(SO).add(k, x);
		SoTG.ghi(SO);
		vuaDat = true;
		return true;
	}

	/** Trả hết khối của một chủ. */
	public static void go(UUID cua) {
		for (var e : List.copyOf(DANG.entrySet())) if (e.getValue().cua.equals(cua)) tra(e.getKey());
	}

	/** Trả một ô (cột bị đòn đánh sập). */
	public static void go(ServerLevel w, BlockPos o) {
		tra(khoa(w, o));
	}

	public static boolean la(ServerLevel w, BlockPos o) {
		return !DANG.isEmpty() && DANG.containsKey(khoa(w, o));
	}

	/**
	 * nay là khối đang ở ô o, và nó còn là khối tạm của sổ: các mixin hỏi câu này trước khi game phá, đổi hay nhả đồ của khối ấy. Người chơi đã đặt khối của
	 * mình đè lên (đèn vô hình, bụi khô thay được) thì false: khối ấy theo luật thường. Thế giới đang sinh dở hỏi từ luồng khác nên phải xét kiểu của w trước.
	 */
	public static boolean giu(LevelAccessor w, BlockPos o, BlockState nay) {
		if (!(w instanceof ServerLevel l) || DANG.isEmpty()) return false;
		O x = DANG.get(khoa(l, o));
		return x != null && cuaMinh(nay, x.moi);
	}

	/** Bọ bạc chui vào gạch đá của trận thì gạch thành khối có bọ: vẫn là khối của mình. */
	static boolean cuaMinh(BlockState nay, BlockState moi) {
		return nay.is(moi.getBlock()) || nay.getBlock() instanceof InfestedBlock b && b.getHostBlock() == moi.getBlock();
	}

	/** Các ô chủ này đang mượn. */
	public static List<BlockPos> cacO(UUID cua) {
		List<BlockPos> ra = new ArrayList<>();
		for (O x : DANG.values()) if (x.cua.equals(cua)) ra.add(x.o);
		return ra;
	}

	/**
	 * Chính luồng này đang trả một khối tạm về như cũ. Các lệnh cấm quái, boss đổi khối phải cho qua: boss thường chết ngay trong lúc lệnh cấm đang bật,
	 * mà khối trả lại chỉ xoá dấu của trận chứ không phá gì của ai.
	 */
	public static boolean dangTra() {
		return luongTra != null && luongTra == Thread.currentThread();
	}

	private static void tra(String k) {
		O x = DANG.get(k);
		if (x == null) return;
		RuntimeException loi = null;
		Ket ket;
		try {
			ket = traO(x.moi, x.cu, () -> x.w.getBlockState(x.o), s -> x.w.setBlock(x.o, s, 2 | 16));
		} catch (RuntimeException e) { // một ô hỏng không được bỏ dở các ô còn lại của chủ
			loi = e;
			ket = Ket.LAI;
		}
		if (ket == Ket.LAI) {
			int nay = Nhip2.tick();
			if (x.lan > 0 && nay < x.het) return; // chủ gọi gỡ thêm lần nữa trong lúc đang đợi: không tính là một lần hỏng
			if (++x.lan < THU_TRA) {
				x.het = nay + choLai(x.lan);
				return;
			}
			DANG.remove(k); // dòng trong sổ vẫn giữ: lần mở server sau thử lại
			Khoi2.LOG.error("[2.0] khong tra duoc khoi tam {} sau {} lan, de lan mo server sau", k, THU_TRA, loi);
			return;
		}
		DANG.remove(k);
		if (ket == Ket.XONG) daTra(k);
		else {
			SoTG.so(SO).remove(k);
			SoTG.ghi(SO);
		}
	}

	/** Đợi bao nhiêu tick sau lần trả hỏng thứ lan: 10, 20, 40... tối đa 600. */
	static int choLai(int lan) {
		return Math.min(600, 10 << Math.clamp(lan - 1, 0, 6));
	}

	/** Trả một ô. nay: khối đang ở đó; dat: đặt khối, false là bị chặn. Trong lúc đặt thì {@link #dangTra()} đúng với luồng này. */
	static Ket traO(BlockState moi, BlockState cu, Supplier<BlockState> nay, Predicate<BlockState> dat) {
		BlockState ve = traVe(nay.get(), moi, cu);
		if (ve == null) return Ket.BO;
		Thread truoc = luongTra;
		luongTra = Thread.currentThread();
		try {
			if (dat.test(ve)) return Ket.XONG;
		} finally {
			luongTra = truoc;
		}
		return nay.get() == ve ? Ket.XONG : Ket.LAI; // ô vốn đã là khối ấy thì game cũng báo false
	}

	/**
	 * Khối trả về cho ô đang là nay; null khi ai đó đã đổi ô này sang khối khác. Hàng rào đổi hướng nối, đèn ngập nước vẫn là khối của mình.
	 * Khối tạm bị xoá mất (rồng bay qua, mod khác) thì ô trống vẫn về khối cũ, trừ nước: người chơi đã múc nước ra thì không trả thêm lần nữa.
	 */
	static @Nullable BlockState traVe(BlockState nay, BlockState moi, BlockState cu) {
		if (nay.isAir()) return cu.getFluidState().isEmpty() ? cu : null;
		if (!cuaMinh(nay, moi)) return null;
		if (!cu.getFluidState().isEmpty() && !moi.getFluidState().isEmpty() && nay.getFluidState().isEmpty()) return Blocks.AIR.defaultBlockState();
		boolean ngap = cu.isAir() && moi.getFluidState().isEmpty() && !nay.getFluidState().isEmpty();
		return ngap ? nay.getFluidState().createLegacyBlock() : cu;
	}

	private static void daTra(String k) {
		DA_TRA.add(k);
		if (DA_TRA.size() <= 2 * TRAN) return;
		String cuNhat = DA_TRA.iterator().next();
		DA_TRA.remove(cuNhat);
		SoTG.so(SO).remove(cuNhat);
		SoTG.ghi(SO);
	}

	private static void traSoCu(MinecraftServer s) {
		JsonObject so = SoTG.so(SO);
		for (String k : new ArrayList<>(so.keySet())) {
			try {
				String[] p = k.split("\\|");
				ServerLevel w = s.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(p[0])));
				BlockPos o = new BlockPos(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
				JsonObject x = so.getAsJsonObject(k);
				BlockState moi = BlockState.CODEC.parse(JsonOps.INSTANCE, x.get("moi")).getOrThrow();
				BlockState cu = BlockState.CODEC.parse(JsonOps.INSTANCE, x.get("cu")).getOrThrow();
				Ket ket;
				try {
					ket = w == null ? Ket.BO : traO(moi, cu, () -> w.getBlockState(o), b -> w.setBlock(o, b, 2 | 16));
				} catch (RuntimeException e) { // dòng sổ đọc được mà ô ném lỗi: giữ dòng, thử lại như ô bị chặn
					ket = Ket.LAI;
				}
				if (ket == Ket.XONG) DA_TRA.add(k); // dòng còn trong sổ tới khi chunk được lưu
				if (ket == Ket.LAI) {
					O lai = new O(w, o, cu, moi, Nhip2.tick() + choLai(1), UUID.randomUUID(), false);
					lai.lan = 1;
					DANG.put(k, lai);
				}
				if (ket != Ket.BO) continue;
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] khong tra duoc khoi tam {}", k, e);
			}
			so.remove(k);
		}
		SoTG.ghi(SO);
	}

	private static String khoa(ServerLevel w, BlockPos o) {
		return w.dimension().identifier() + "|" + o.getX() + "|" + o.getY() + "|" + o.getZ();
	}
}
