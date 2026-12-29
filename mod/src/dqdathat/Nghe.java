package dqdathat;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.SoDo;
import dqchung.TreoMay;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Phiên nghe. Lượt này được gì chốt lúc bắt đầu; đứng yên đủ giây mới ghi sổ và đàn. Nhờ chốt lúc đầu, hai người cùng nghe một chỗ
 * thì nốt chỉ tăng một lần mà cả hai đều có công.
 */
final class Nghe {
	/** Gọi khi một người vừa góp công: "cau:i,j" hoặc "viec:ma". L4 gán. */
	static BiConsumer<ServerPlayer, String> coCong = (p, khoa) -> {};
	/** Đồng hồ nhịp; bài thử tráo. */
	static LongSupplier gio = () -> DqDatHat.may.getTickCount();

	private enum Loai { VIEC, DAT, DEM, LAI }

	/** cau = câu đang học (rỗng với LAI); tu, den = số nốt trước và sau lượt; biet, vi chỉ dùng cho LAI. */
	private record Phien(Vec3 cho, long tu0, Loai loai, @Nullable Viec4 viec, String o, HoDat nhacCu, int[] cau, int tu, int den,
		List<int[]> biet, @Nullable String vi) {}

	private static final Map<UUID, Phien> PHIEN = new LinkedHashMap<>();
	/** Nhịp bắt đầu lượt gần nhất của mỗi người. */
	private static final Map<UUID, Long> LAN = new LinkedHashMap<>();

	private Nghe() {}

	static void dangKy() {}

	/** null = đã bắt đầu; khác null = lý do từ chối. */
	static @Nullable String batDau(ServerPlayer p) {
		if (DqDatHat.may == null || !CongTac.bat("dathat") || !DqDatHat.dangBat || SoHat.so.ngung) return "Đất Biết Hát đang tắt.";
		if (p.level().dimension() != Level.OVERWORLD) return "Đất chỉ hát ở Thế Giới Thường.";
		if (!p.isAlive()) return "Lúc này bạn chưa nghe được.";
		if (p.isCreative() || p.isSpectator()) return "Chế độ sáng tạo và khán giả không nghe được đất.";
		if (Guc.dangGuc(p)) return Guc.CHUA_DUNG;
		if (TreoMay.dangTreo(p)) return "Bạn đang treo máy, cử động một chút rồi nghe.";
		UUID u = p.getUUID();
		if (dang(u) || Dien.dang(u)) return "Bạn đang nghe hoặc diễn dở.";
		long nay = gio.getAsLong();
		Long truoc = LAN.get(u);
		if (truoc != null && nay - truoc < CauHinh.ngheCach * 20L) return "Chờ " + Math.ceilDiv(CauHinh.ngheCach * 20L - (nay - truoc), 20L) + " giây nữa rồi nghe tiếp.";
		LAN.put(u, nay);
		PHIEN.put(u, chon(p, nay));
		return null;
	}

	/** Thứ tự ưu tiên: Câu Việc, Câu Đất, Khúc Đệm, nghe lại. */
	private static Phien chon(ServerPlayer p, long nay) {
		ServerLevel w = p.level();
		BlockPos cho = p.blockPosition();
		Vec3 v = p.position();
		String k = VungDat.khoa(cho);
		HoDat hoCho = VungDat.hoCho(w, cho);
		EnumSet<Viec4> chuaDu = EnumSet.noneOf(Viec4.class);
		for (Viec4 x : Viec4.values()) if (SoHat.so.viec.getOrDefault(x.ma, 0) < VungDat.NOT_VIEC) chuaDu.add(x);
		Viec4 viec = VungDat.nguon(w, p, chuaDu);
		if (viec != null) {
			int tu = SoHat.so.viec.getOrDefault(viec.ma, 0);
			return new Phien(v, nay, Loai.VIEC, viec, k, hoCho, Cau.cauViec(w.getSeed(), viec), tu, Math.min(VungDat.NOT_VIEC, tu + 2), List.of(), null);
		}
		if (!VungDat.thayTroi(w, cho)) return new Phien(v, nay, Loai.LAI, null, k, hoCho, new int[0], 0, 0, List.of(), "mai");

		SoHat.O o = SoHat.so.o.get(k);
		int soNot = o == null ? 0 : o.soNot;
		int canh = SoHat.canhO(), i = Math.floorDiv(cho.getX(), canh), j = Math.floorDiv(cho.getZ(), canh);
		if (soNot < VungDat.NOT_DAT && xaDiemCu(o, cho)) {
			HoDat ho = VungDat.hoO(w, i, j);
			int[] cau = o == null ? Cau.cauDat(w.getSeed(), i, j, ho) : o.cau;
			boolean dauTien = SoHat.so.o.values().stream().noneMatch(x -> x.soNot >= VungDat.NOT_DAT);
			int den = dauTien ? VungDat.NOT_DAT : Math.min(VungDat.NOT_DAT, soNot + 2);
			return new Phien(v, nay, Loai.DAT, null, k, ho, cau, soNot, den, List.of(), null);
		}
		if (!SoHat.so.dem.contains(hoCho.ma)) {
			int[] cau = Cau.cauDem(w.getSeed(), hoCho);
			return new Phien(v, nay, Loai.DEM, null, k, hoCho, cau, 0, cau.length, List.of(), null);
		}
		List<int[]> biet = new ArrayList<>();
		if (soNot > 0) biet.add(Arrays.copyOf(o.cau, soNot));
		biet.add(Cau.cauDem(w.getSeed(), hoCho));
		return new Phien(v, nay, Loai.LAI, null, k, hoCho, new int[0], 0, 0, biet, soNot < VungDat.NOT_DAT ? "gan" : "du");
	}

	/** Cách mọi điểm đã nghe của ô ít nhất cachDiemNghe khối trên mặt bằng. */
	private static boolean xaDiemCu(SoHat.@Nullable O o, BlockPos p) {
		if (o == null) return true;
		long can = (long) CauHinh.cachDiemNghe * CauHinh.cachDiemNghe;
		for (int[] d : o.diemNghe) {
			long dx = p.getX() - d[0], dz = p.getZ() - d[1];
			if (dx * dx + dz * dz < can) return false;
		}
		return true;
	}

	/** Lượt đang chạy của người này chỉ là nghe lại: lý do, để báo ngay lúc bắt đầu; null = có thứ mới hay không đang nghe. */
	static @Nullable String viSao(UUID u) {
		Phien f = PHIEN.get(u);
		return f == null || f.vi() == null ? null : Chu.vi(f.vi());
	}

	static void tick(MinecraftServer s) {
		if (PHIEN.isEmpty()) return;
		long nay = gio.getAsLong();
		for (var it = PHIEN.entrySet().iterator(); it.hasNext();) {
			var e = it.next();
			Phien f = e.getValue();
			ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
			if (p == null || !DqDatHat.duDieuKien(p) || p.position().distanceTo(f.cho()) > CauHinh.lechYen) {
				it.remove();
				if (p != null) DqDatHat.bao(p, "Lượt nghe dừng giữa chừng.");
				continue;
			}
			if (nay - f.tu0() < CauHinh.ngheGiay * 20L) continue;
			it.remove();
			xong(p, f);
		}
	}

	private static void xong(ServerPlayer p, Phien f) {
		UUID u = p.getUUID();
		List<int[]> dan = f.biet();
		int moiTu = Integer.MAX_VALUE;
		String khoaCong = null;
		switch (f.loai()) {
			case VIEC -> {
				String ma = f.viec().ma;
				SoHat.so.viec.merge(ma, f.den(), Math::max);
				SoHat.so.congViec.computeIfAbsent(u, x -> new LinkedHashSet<>()).add(ma);
				dan = List.of(Arrays.copyOf(f.cau(), f.den()));
				moiTu = f.tu();
				khoaCong = "viec:" + ma;
			}
			case DAT -> {
				SoHat.O o = SoHat.so.o.computeIfAbsent(f.o(), x -> {
					SoHat.O moi = new SoHat.O();
					moi.ho = f.nhacCu().ma;
					moi.cau = f.cau();
					return moi;
				});
				// ưu đãi «lượt đầu của cả nhóm» chốt lúc bắt đầu: ô khác xong trước thì lượt này chỉ còn 2 nốt
				int den = f.den() > f.tu() + 2 && SoHat.so.o.entrySet().stream().anyMatch(e -> !e.getKey().equals(f.o()) && e.getValue().soNot >= VungDat.NOT_DAT)
					? f.tu() + 2 : f.den();
				if (o.soNot < den) {
					o.soNot = den;
					BlockPos cho = BlockPos.containing(f.cho());
					o.diemNghe.add(new int[] {cho.getX(), cho.getZ()});
				}
				SoHat.so.congCau.computeIfAbsent(u, x -> new LinkedHashSet<>()).add(f.o());
				dan = List.of(Arrays.copyOf(o.cau, den));
				moiTu = f.tu();
				khoaCong = "cau:" + f.o();
			}
			case DEM -> {
				SoHat.so.dem.add(f.nhacCu().ma);
				dan = List.of(f.cau());
				moiTu = 0;
			}
			case LAI -> DqDatHat.bao(p, Chu.vi(f.vi()));
		}
		if (f.loai() != Loai.LAI) SoHat.luu();
		Tieng.hen(List.of(p), f.cho(), f.nhacCu(), dan, 1, moiTu);
		if (SoDo.dangMo()) SoDo.ghi("hatnghe", u, Map.of("loai", f.loai().name()));
		if (khoaCong != null) coCong.accept(p, khoaCong);
	}

	static boolean dang(UUID u) {
		return PHIEN.containsKey(u);
	}

	/** Người này thoát. Giữ giờ lượt trước để thoát vào lại không bỏ được thời gian chờ. */
	static void huy(UUID u) {
		PHIEN.remove(u);
	}

	static void xoaHet() {
		PHIEN.clear();
		LAN.clear();
	}
}
