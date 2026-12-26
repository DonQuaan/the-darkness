package dqmaiam;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Tìm bếp, nhận, ở chung, dời, rời; vùng nhà. Lò trống được đưa xuống cuối SoNha.so.lo,
 * nên thứ tự duyệt các lò trống là thứ tự trống từ lâu nhất.
 */
final class Bep {
	/** Ghi chuyện nhà; bài thử thay. */
	interface GhiChuyen {
		void ghi(SoNha.Lo l, String ma, @Nullable ServerPlayer ai, String them);
	}

	static GhiChuyen ghiChuyen = ChuyenNha::ghi;

	private Bep() {}

	static void dangKy() {}

	/** Điều kiện chung của mọi nút đổi dữ liệu; null = được. */
	static @Nullable String chan(ServerPlayer p) {
		if (!CongTac.bat("maiam")) return DqMaiAm.CHUA_BAT;
		if (SoNha.so.ngung) return "Sổ Mái Ấm đang hỏng, hệ đang ngưng.";
		if (p.isCreative() || p.isSpectator()) return "Chỉ làm được khi đang chơi sinh tồn.";
		if (!p.isAlive() || Guc.dangGuc(p)) return "Bạn đang gục, chưa làm được.";
		return null;
	}

	/** null = được, khác null = lý do từ chối. */
	static @Nullable String nhan(ServerPlayer p) {
		String loi = chan(p);
		if (loi != null) return loi;
		if (SoNha.loCua(p.getUUID()) != null) return "Bạn đã có nhà. Hãy rời nhà hoặc dời lò.";
		BlockPos bep = timBep(p);
		if (bep == null) return chuaCoBep();
		SoNha.Lo gan = loSat(bep, null);
		if (gan != null) {
			// lò trống thì tiếp quản; dời nó tới bếp này không được làm nó sát một lò khác
			boolean doiCho = !gan.cho().equals(bep);
			if (gan.chu != null || !SoNha.cuDan(gan).isEmpty() || doiCho && loSat(bep, gan) != null) return "Gần đây đã có lò. Bạn chỉ có thể ở chung.";
			if (doiCho) datLo(gan, bep);
			gan.ten = "Nhà của " + p.getGameProfile().name(); // chủ mới, tên mới; chuyện nhà và kỷ vật vẫn giữ
			vao(p, gan);
			ghiChuyen.ghi(gan, "lap", p, "");
			daNghe(p, gan);
			return null;
		}
		if (SoNha.so.lo.size() >= CauHinh.loToiDa && !boLoTrong()) return "Thế giới đã đủ số lò, chưa nhận thêm được.";
		SoNha.Lo l = new SoNha.Lo();
		l.id = SoNha.so.ke++;
		l.x = bep.getX();
		l.y = bep.getY();
		l.z = bep.getZ();
		l.ten = "Nhà của " + p.getGameProfile().name();
		l.lap = dqchung.Ngay.homNay(p.level().getServer()); // ngày game lúc lập, để tính mốc tuổi lò
		SoNha.so.lo.put(l.id, l);
		vao(p, l);
		ghiChuyen.ghi(l, "lap", p, "");
		daNghe(p, l);
		return null;
	}

	static @Nullable String oChung(ServerPlayer p) {
		String loi = chan(p);
		if (loi != null) return loi;
		BlockPos bep = timBep(p);
		if (bep == null) return chuaCoBep();
		SoNha.Lo l = loSat(bep, null);
		if (l == null) return "Quanh đây chưa có lò nào.";
		SoNha.Lo cu = SoNha.loCua(p.getUUID());
		if (cu == l) return "Bạn đang ở nhà này rồi.";
		if (cu != null) ra(p, cu);
		vao(p, l);
		ghiChuyen.ghi(l, "o", p, "");
		daNghe(p, l);
		return null;
	}

	static @Nullable String doi(ServerPlayer p) {
		String loi = chan(p);
		if (loi != null) return loi;
		SoNha.Lo l = SoNha.loCua(p.getUUID());
		if (l == null) return "Bạn chưa có nhà.";
		if (!p.getUUID().equals(l.chu)) return "Chỉ chủ nhà mới dời được lò.";
		BlockPos bep = timBep(p);
		if (bep == null) return chuaCoBep();
		if (bep.equals(l.cho())) return "Lò đang ở chính bếp này.";
		if (loSat(bep, l) != null) return "Chỗ này quá gần một lò khác.";
		datLo(l, bep);
		ghiChuyen.ghi(l, "doi", p, "");
		return null;
	}

	static @Nullable String roi(ServerPlayer p) {
		String loi = chan(p);
		if (loi != null) return loi;
		SoNha.Lo l = SoNha.loCua(p.getUUID());
		if (l == null) return "Bạn chưa có nhà.";
		ra(p, l);
		return null;
	}

	/** null = chunk chưa nạp. */
	static @Nullable Boolean chay(SoNha.Lo l) {
		if (!CongTac.bat("maiam") || DqMaiAm.may == null) return null;
		BlockPos cho = l.cho();
		LevelChunk k = DqMaiAm.may.overworld().getChunkSource().getChunkNow(cho.getX() >> 4, cho.getZ() >> 4);
		return k == null ? null : dangChay(k.getBlockState(cho));
	}

	/** Lò gần nhất mà p đang trong vùng nhà. */
	static SoNha.@Nullable Lo trongNha(ServerPlayer p) {
		if (!CongTac.bat("maiam") || p.level().dimension() != Level.OVERWORLD) return null;
		return SoNha.loGan(p.getX(), p.getY(), p.getZ(), CauHinh.vungNgang, CauHinh.vungCao);
	}

	/** Bếp đang cháy gần nhất trong tầm; chỉ Overworld, chỉ chunk đã nạp. */
	static @Nullable BlockPos timBep(ServerPlayer p) {
		if (p.level().dimension() != Level.OVERWORLD) return null;
		ServerLevel w = p.level();
		int r = CauHinh.timBep;
		BlockPos tam = p.blockPosition(), gan = null;
		double min = (double) r * r;
		for (BlockPos q : BlockPos.betweenClosed(tam.offset(-r - 1, -r - 1, -r - 1), tam.offset(r + 1, r + 1, r + 1))) {
			double d = p.position().distanceToSqr(Vec3.atBottomCenterOf(q));
			if (d > min) continue;
			LevelChunk k = w.getChunkSource().getChunkNow(q.getX() >> 4, q.getZ() >> 4);
			if (k == null || !dangChay(k.getBlockState(q))) continue;
			min = d;
			gan = q.immutable();
		}
		return gan;
	}

	private static boolean dangChay(BlockState st) {
		return st.is(BlockTags.CAMPFIRES) && st.getValue(CampfireBlock.LIT);
	}

	private static String chuaCoBep() {
		return "Hãy đứng trong " + CauHinh.timBep + " khối quanh một bếp lửa trại đang cháy ở Overworld.";
	}

	/** Lò gần bếp này nhất trong số các lò cách dưới cachLo theo mặt bằng, trừ lò bo; lò đúng chỗ bếp luôn thắng. */
	private static SoNha.@Nullable Lo loSat(BlockPos bep, SoNha.@Nullable Lo bo) {
		SoNha.Lo gan = null;
		long min = Long.MAX_VALUE;
		for (SoNha.Lo l : SoNha.so.lo.values()) {
			if (l == bo) continue;
			long dx = bep.getX() - l.x, dz = bep.getZ() - l.z, d = dx * dx + dz * dz;
			if (d >= (long) CauHinh.cachLo * CauHinh.cachLo && !l.cho().equals(bep)) continue;
			long xep = l.cho().equals(bep) ? -1 : d;
			if (xep >= min) continue;
			min = xep;
			gan = l;
		}
		return gan;
	}

	/** Chuyển lò sang bếp khác: gỡ thực thể còn đứng ở chỗ cũ, điểm đo về chưa đo. */
	private static void datLo(SoNha.Lo l, BlockPos bep) {
		goVat(l);
		l.x = bep.getX();
		l.y = bep.getY();
		l.z = bep.getZ();
		l.do_ = null;
	}

	/** Ghi người vào lò; lò trống thì người này làm chủ. */
	private static void vao(ServerPlayer p, SoNha.Lo l) {
		UUID u = p.getUUID();
		SoNha.so.o.remove(u);
		SoNha.so.o.put(u, new SoNha.O(l.id, p.getGameProfile().name(), DqMaiAm.gio.getAsLong()));
		if (l.chu == null) l.chu = u;
	}

	/** Người mới dọn vào không bị kể lại chuyện cũ. */
	private static void daNghe(ServerPlayer p, SoNha.Lo l) {
		HoSo.ghiSo(p, "maiam.nghe", l.seq);
	}

	private static void ra(ServerPlayer p, SoNha.Lo l) {
		MonKhoe.roiNha(l, p.getUUID());
		SoNha.so.o.remove(p.getUUID());
		var conLai = SoNha.cuDan(l);
		if (conLai.isEmpty()) {
			l.chu = null;
			SoNha.so.lo.remove(l.id);
			SoNha.so.lo.put(l.id, l);
		} else if (p.getUUID().equals(l.chu)) {
			l.chu = conLai.get(0);
		}
		ghiChuyen.ghi(l, "roi", p, "");
	}

	/** Bỏ lò trống lâu nhất; false nếu không còn lò trống. */
	private static boolean boLoTrong() {
		for (SoNha.Lo l : SoNha.so.lo.values()) {
			if (l.chu != null || !SoNha.cuDan(l).isEmpty()) continue;
			goVat(l);
			SoNha.so.lo.remove(l.id);
			return true;
		}
		return false;
	}

	private static void goVat(SoNha.Lo l) {
		Vat.go(l, Vat.CHU);
		Vat.go(l, Vat.MON);
		Vat.go(l, Vat.KHACH);
	}
}
