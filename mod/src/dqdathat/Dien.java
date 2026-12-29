package dqdathat;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.SoDo;
import dqchung.TreoMay;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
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
 * Phiên diễn. Server đàn từng nốt một nên buổi hỏng giữa chừng thì im ngay; đàn tới nốt cuối mới có tác dụng và tính Ngấm.
 * Bè hai đàn chồng theo vị trí nốt của người diễn chính.
 */
final class Dien {
	/** L5 gán: bật tác dụng tạm, và tắt bài đang vang của một việc ở một ô. */
	static BiConsumer<ServerPlayer, HieuUng.Tam> apDung = (p, t) -> {};
	static BiConsumer<String, Viec4> tat = (o, v) -> {};
	/** Đồng hồ nhịp; bài thử tráo. */
	static LongSupplier gio = () -> DqDatHat.may.getTickCount();

	/** Người bè phải ở trong chừng này khối quanh người diễn lúc hoà giọng. */
	private static final int TAM_BE = 16;
	/** Chỉ hoà giọng được khi người diễn chưa tới nốt thứ ba. */
	private static final int NOT_CHOT_BE = 3;

	private record Be(UUID ai, Vec3 cho, HoDat nhacCu, int[] not, double thuan) {}

	private static final class Buoi {
		Vec3 cho;
		long tu0;
		String o;
		HoDat nhacCu;
		NguPhap.Doc doc;
		SoHat.Bai bai;
		int[] not;
		/** Nhịp (tính từ tu0) của từng nốt. */
		int[] moc;
		int daDan;
		@Nullable Be be;
	}

	/** Khoá = người diễn chính. */
	private static final Map<UUID, Buoi> PHIEN = new LinkedHashMap<>();
	/** Nhịp bắt đầu lượt gần nhất của mỗi người. */
	private static final Map<UUID, Long> LAN = new LinkedHashMap<>();

	private Dien() {}

	static void dangKy() {}

	/** null = đã bắt đầu; khác null = lý do từ chối. */
	static @Nullable String batDau(ServerPlayer p, SoHat.Bai b) {
		String loi = chanChung(p);
		if (loi != null) return loi;
		if (Ngam.bac() < 1) return "Đất chưa đáp lại ai: nhóm cần biết trọn một câu đất và một câu việc.";
		long nay = gio.getAsLong();
		loi = choHoi(p.getUUID(), nay);
		if (loi != null) return loi;
		if (PHIEN.size() >= CauHinh.dienToiDa) return "Đang có quá nhiều buổi diễn, chờ một lát.";
		int[] not = phang(b);
		if (not.length == 0) return "Bài này chưa có nốt nào.";
		ServerLevel w = p.level();
		BlockPos cho = p.blockPosition();
		NguPhap.Doc doc = NguPhap.doc(b.cau, VungDat.kho(w, cho));
		if (doc.lat() && Ngam.bac() < 2) return "Nhóm chưa tới bậc Tai để lật câu.";
		if (doc.viec() != Viec4.SOI && !VungDat.thayTroi(w, cho)) return "Cần đứng chỗ thấy trời.";

		Buoi f = new Buoi();
		f.cho = p.position();
		f.tu0 = nay;
		f.o = VungDat.khoa(cho);
		int canh = SoHat.canhO();
		f.nhacCu = VungDat.hoO(w, Math.floorDiv(cho.getX(), canh), Math.floorDiv(cho.getZ(), canh));
		f.doc = doc;
		f.bai = b;
		f.not = not;
		f.moc = moc(b);
		LAN.put(p.getUUID(), nay);
		PHIEN.put(p.getUUID(), f);
		return null;
	}

	/** Hoà giọng với người đang diễn gần nhất. null = đã nhập bè. */
	static @Nullable String hoaGiong(ServerPlayer p, SoHat.Bai b) {
		String loi = chanChung(p);
		if (loi != null) return loi;
		if (!CongTac.bat("dathat.behai")) return "Bè hai đang tắt.";
		if (Ngam.bac() < 3) return "Nhóm chưa tới bậc Tai để chơi bè hai.";
		long nay = gio.getAsLong();
		loi = choHoi(p.getUUID(), nay);
		if (loi != null) return loi;
		int[] not = phang(b);
		if (not.length == 0) return "Bài này chưa có nốt nào.";
		Buoi gan = null;
		double xaNhat = (double) TAM_BE * TAM_BE;
		for (var e : PHIEN.entrySet()) {
			Buoi f = e.getValue();
			if (f.be != null || f.daDan >= NOT_CHOT_BE) continue;
			ServerPlayer a = DqDatHat.may.getPlayerList().getPlayer(e.getKey());
			if (a == null || a.level() != p.level() || a.distanceToSqr(p) > xaNhat) continue;
			gan = f;
			xaNhat = a.distanceToSqr(p);
		}
		if (gan == null) return "Không có ai gần đây vừa mới bắt đầu diễn để hoà giọng.";
		LAN.put(p.getUUID(), nay);
		gan.be = new Be(p.getUUID(), p.position(), VungDat.hoCho(p.level(), p.blockPosition()), not, NguPhap.thuan(gan.bai.cau, b.cau));
		return null;
	}

	/** Có người khác ở gần vừa bắt đầu diễn, còn hoà giọng được. */
	static boolean coBuoiGan(ServerPlayer p) {
		for (var e : PHIEN.entrySet()) {
			if (e.getKey().equals(p.getUUID()) || e.getValue().be != null || e.getValue().daDan >= NOT_CHOT_BE) continue;
			ServerPlayer a = DqDatHat.may.getPlayerList().getPlayer(e.getKey());
			if (a != null && oGan(a, p)) return true;
		}
		return false;
	}

	/** Đủ gần để làm bè cho nhau. */
	static boolean oGan(ServerPlayer a, ServerPlayer b) {
		return a.level() == b.level() && a.distanceToSqr(b) <= (double) TAM_BE * TAM_BE;
	}

	private static @Nullable String chanChung(ServerPlayer p) {
		if (DqDatHat.may == null || !CongTac.bat("dathat") || !DqDatHat.dangBat || SoHat.so.ngung) return "Đất Biết Hát đang tắt.";
		if (p.level().dimension() != Level.OVERWORLD) return "Đất chỉ hát ở Thế Giới Thường.";
		if (!p.isAlive()) return "Lúc này bạn chưa diễn được.";
		if (p.isCreative() || p.isSpectator()) return "Chế độ sáng tạo và khán giả không diễn cho đất được.";
		if (Guc.dangGuc(p)) return Guc.CHUA_DUNG;
		if (TreoMay.dangTreo(p)) return "Bạn đang treo máy, cử động một chút rồi diễn.";
		if (dang(p.getUUID()) || Nghe.dang(p.getUUID())) return "Bạn đang nghe hoặc diễn dở.";
		return null;
	}

	private static @Nullable String choHoi(UUID u, long nay) {
		Long truoc = LAN.get(u);
		if (truoc == null || nay - truoc >= CauHinh.dienHoi * 20L) return null;
		return "Chờ " + Math.ceilDiv(CauHinh.dienHoi * 20L - (nay - truoc), 20L) + " giây nữa rồi diễn tiếp.";
	}

	private static int[] phang(SoHat.Bai b) {
		return b.cau.stream().flatMapToInt(Arrays::stream).toArray();
	}

	/** Mỗi nốt cách một nhịp nốt, giữa hai câu nghỉ thêm một nhịp nốt. */
	private static int[] moc(SoHat.Bai b) {
		int[] ra = new int[phang(b).length];
		int k = 0, luc = 0;
		for (int[] c : b.cau) {
			for (int i = 0; i < c.length; i++, luc += CauHinh.nhipNot) ra[k++] = luc;
			luc += CauHinh.nhipNot;
		}
		return ra;
	}

	static void tick(MinecraftServer s) {
		if (PHIEN.isEmpty()) return;
		long nay = gio.getAsLong();
		List<Map.Entry<UUID, Buoi>> xong = new ArrayList<>();
		for (var it = PHIEN.entrySet().iterator(); it.hasNext();) {
			var e = it.next();
			Buoi f = e.getValue();
			ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
			if (!conDung(p, f.cho)) {
				it.remove();
				if (p != null) DqDatHat.bao(p, "Buổi diễn dừng giữa chừng.");
				continue;
			}
			if (f.be != null) {
				ServerPlayer q = s.getPlayerList().getPlayer(f.be.ai());
				if (!conDung(q, f.be.cho())) {
					f.be = null;
					if (q != null) DqDatHat.bao(q, "Bạn đã rời bè.");
				}
			}
			while (f.daDan < f.not.length && nay - f.tu0 >= f.moc[f.daDan]) {
				dan(s, f, f.nhacCu, f.not[f.daDan]);
				if (f.be != null && f.daDan < f.be.not().length) dan(s, f, f.be.nhacCu(), f.be.not()[f.daDan]);
				f.daDan++;
			}
			if (f.daDan < f.not.length) continue;
			it.remove();
			xong.add(Map.entry(e.getKey(), f));
		}
		for (var e : xong) ketThuc(s.getPlayerList().getPlayer(e.getKey()), e.getValue());
	}

	private static boolean conDung(@Nullable ServerPlayer p, Vec3 cho) {
		return p != null && DqDatHat.duDieuKien(p) && p.position().distanceTo(cho) <= CauHinh.dienLech;
	}

	/** Người nghe: ai ở quanh chỗ diễn lúc nốt vang (người diễn luôn ở trong đó); người tắt tiếng do Tieng lọc. */
	private static void dan(MinecraftServer s, Buoi f, HoDat nhacCu, int bac) {
		double r = (double) CauHinh.ngheDuoc * CauHinh.ngheDuoc;
		List<ServerPlayer> ai = s.overworld().players().stream().filter(p -> p.position().distanceToSqr(f.cho) <= r).toList();
		// âm lượng 1 nghe được 16 khối
		Tieng.hen(ai, f.cho, nhacCu, List.of(new int[] {bac}), Math.max(1, CauHinh.ngheDuoc / 16f));
	}

	private static void ketThuc(ServerPlayer p, Buoi f) {
		NguPhap.Doc d = f.doc;
		BlockPos cho = BlockPos.containing(f.cho);
		if (SoDo.dangMo()) SoDo.ghi("hatdien", p.getUUID(), Map.of("viec", d.viec() == null ? "" : d.viec().ma, "lat", d.lat(), "be", f.be != null));
		if (d.loi() != null) {
			DqDatHat.bao(p, Chu.loiBai(d.loi()));
			return;
		}
		if (d.lat()) {
			tat.accept(f.o, d.viec());
		} else {
			int bac = Ngam.bac();
			boolean theo = !d.ketVe() && bac >= 2;
			int giay = (theo ? CauHinh.theoPhut : CauHinh.tamPhut) * 60 * Math.max(1, d.lap());
			if (f.be != null) giay = (int) Math.round(giay * (1 + 0.5 * f.be.thuan()));
			int r = theo ? CauHinh.theoBanKinh : Ngam.banKinhDien(bac);
			apDung.accept(p, new HieuUng.Tam(p.getUUID(), d.viec(), cho.getX(), cho.getZ(), r, giay, theo));
		}
		Ngam.xongBai(p, f.o, d, f.bai, cho);
	}

	/** Đang diễn chính hoặc đang bè. */
	static boolean dang(UUID u) {
		return PHIEN.containsKey(u) || PHIEN.values().stream().anyMatch(f -> f.be != null && f.be.ai().equals(u));
	}

	/** Người này thoát. Giữ giờ lượt trước để thoát vào lại không bỏ được thời gian chờ. */
	static void huy(UUID u) {
		PHIEN.remove(u);
		for (Buoi f : PHIEN.values()) if (f.be != null && f.be.ai().equals(u)) f.be = null;
	}

	static void xoaHet() {
		PHIEN.clear();
		LAN.clear();
	}
}
