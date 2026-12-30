package dq2raid;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Qua2;
import dq2nen.So2;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dq2raid.MoRaid.Diem;
import dq2raid.MoRaid.KetQua;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.LenhChoi;
import dqchung.Man;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

/**
 * Bốn rương chiến lợi phẩm và rút lui của raid mới. Trận xong thì phần của từng người ghi vào sổ thế giới "raid_ruong" trong bốn rương
 * (Công, Thủ, Trợ, Cả đội), mở trong Sổ lúc nào cũng được; công tắc raid2.ruong tắt thì trao thẳng khi người ấy đã ra khỏi trận.
 * Lúc nghỉ từ sau đợt 3, quá nửa đội bấm Rút thì trận dừng và giữ một phần. Số nằm trong "so" của hai tệp dq2/coche.
 */
final class RuongRaid implements Goi2, MoRaid.Nghe {
	/** Ngăn của gói trong Tran.nho. */
	static final String NGAN = "raid-ruong";
	static final String SO = "raid_ruong";
	static final String TRANG = "ruong_raid";
	static final String LENH = "rutraid";
	/** Món trao mỗi lượt tối đa một chồng: Qua2 chỉ trao khi đủ ô trống cho cả lượt, gộp quá nhiều thì không bao giờ trao được. */
	static final int MOI_LAN = 64;

	enum Ruong {
		CONG("cong", "Rương Công", "đầy theo sát thương bạn gây lên quái", "minecraft:iron_sword", d -> d.gay),
		THU("thu", "Rương Thủ", "đầy theo đòn bạn đứng ra chịu", "minecraft:shield", d -> d.chiu),
		TRO("tro", "Rương Trợ", "đầy khi bạn đỡ đồng đội gục dậy hay hồi máu cho đội", "minecraft:totem_of_undying", d -> d.tro),
		DOI("doi", "Rương Cả đội", "ai đánh tới cuối hoặc có góp sức đều có phần bằng nhau", "minecraft:chest", null);

		final String khoa;
		final String ten;
		final String cach;
		final String mon;
		/** null: chia đều, không theo công. */
		final @Nullable ToDoubleFunction<Diem> cong;

		Ruong(String khoa, String ten, String cach, String mon, @Nullable ToDoubleFunction<Diem> cong) {
			this.khoa = khoa;
			this.ten = ten;
			this.cach = cach;
			this.mon = mon;
			this.cong = cong;
		}

		static @Nullable Ruong theo(String khoa) {
			for (Ruong r : values()) if (r.khoa.equals(khoa)) return r;
			return null;
		}
	}

	/** qua: mỗi rương một bảng mã quà -> số lượng cho một người, một đợt, ở tầng 1. */
	record Cau(Map<Ruong, Map<String, Double>> qua, Map<String, String> ten, int tuDot, double rut, double thua, double tiLeVat, int tranXui) {}

	/** Trạng thái của một trận, nằm trong Tran.nho nên mất cùng trận. */
	static final class Ghi {
		/** Đợt cuối cùng đã dọn xong. */
		int xong;
		boolean dangNghi;
		boolean daChia;
		final Set<UUID> phieu = new HashSet<>();
	}

	enum Phieu { CHUA_LUC, DA_BO, GHI, RUT }

	RuongRaid() {}

	@Override public void dangKy() {
		MoRaid.NGHE.add(this);
		LenhChoi.dang(LENH, (p, a) -> rutLui(p), () -> Bat.co("raid2"));
		So2.trang(TRANG, "Raid", "Rương raid", "minecraft:chest", () -> Bat.co("raid2.ruong"), this::ve, this::bam);
		Nhip2.moiNguoi(40, this::traoThang);
	}

	// ---------- Số thuần ----------
	static Cau doc(@Nullable JsonObject ruong, @Nullable JsonObject rut) {
		JsonObject a = so(ruong), b = so(rut);
		Map<Ruong, Map<String, Double>> qua = new EnumMap<>(Ruong.class);
		for (Ruong r : Ruong.values()) {
			Map<String, Double> m = new LinkedHashMap<>();
			if (a.get(r.khoa) instanceof JsonObject o) o.entrySet().forEach(e -> m.put(e.getKey(), e.getValue().getAsDouble()));
			qua.put(r, m);
		}
		Map<String, String> ten = new LinkedHashMap<>();
		if (a.get("ten") instanceof JsonObject o) o.entrySet().forEach(e -> ten.put(e.getKey(), e.getValue().getAsString()));
		return new Cau(qua, ten, Json2.nguyen(b, "tu_dot", 3), Json2.so(b, "rut", 0.6), Json2.so(b, "thua", 0.25),
			Json2.so(a, "ti_le_vat", 0.1), Json2.nguyen(a, "tran_xui", 10));
	}

	private static JsonObject so(@Nullable JsonObject muc) {
		return muc != null && muc.get("so") instanceof JsonObject o ? o : new JsonObject();
	}

	private static Cau cau() {
		return doc(Kho2.mot("coche", "bon_ruong_chien_loi_pham"), Kho2.mot("coche", "rut_lui_giu_phan"));
	}

	/** Số đợt được tính quà: thắng là trọn trận, còn lại là số đợt đã dọn xong. */
	static int daQua(KetQua kq, int soDot, int xong) {
		return kq == KetQua.THANG ? soDot : Math.clamp(xong, 0, soDot);
	}

	static double phanGiu(KetQua kq, Cau c) {
		return switch (kq) {
			case THANG -> 1;
			case RUT -> c.rut;
			case THUA -> c.thua;
		};
	}

	static double luong(double moiDot, int daQua, int tang, double giu) {
		return moiDot * daQua * Math.sqrt(Math.max(1, tang)) * giu;
	}

	/** Chia số nguyên theo công, không thừa không thiếu (phần lẻ lớn nhất lấy trước); không ai có công thì chia đều. */
	static long[] chia(long tong, double[] cong) {
		int n = cong.length;
		long[] ra = new long[n];
		if (n == 0 || tong <= 0) return ra;
		double tongCong = 0;
		for (double v : cong) tongCong += v > 0 ? v : 0;
		double[] du = new double[n];
		long da = 0;
		for (int i = 0; i < n; i++) {
			double phan = tongCong > 0 ? tong * (cong[i] > 0 ? cong[i] : 0) / tongCong : (double) tong / n;
			ra[i] = (long) phan;
			du[i] = phan - ra[i];
			da += ra[i];
		}
		for (; da < tong; da++) {
			int lon = 0;
			for (int i = 1; i < n; i++) if (du[i] > du[lon]) lon = i;
			ra[lon]++;
			du[lon] = -1;
		}
		return ra;
	}

	/** Phần của từng người trong từng rương. Ba rương công: kho chung lớn theo số người rồi chia theo công; rương cả đội: ai cũng như nhau. */
	static Map<UUID, Map<Ruong, Map<String, Long>>> chiaRuong(Cau c, List<UUID> doi, Function<UUID, Diem> diem, int daQua, int tang, double giu, DoubleSupplier rut) {
		Map<UUID, Map<Ruong, Map<String, Long>>> ra = new LinkedHashMap<>();
		for (UUID u : doi) ra.put(u, new EnumMap<>(Ruong.class));
		if (daQua <= 0 || doi.isEmpty()) return ra;
		for (Ruong r : Ruong.values()) {
			double[] cong = r.cong == null ? null : doi.stream().mapToDouble(u -> r.cong.applyAsDouble(diem.apply(u))).toArray();
			for (var e : c.qua.get(r).entrySet()) {
				double moiNguoi = luong(e.getValue(), daQua, tang, giu);
				long[] phan;
				if (cong == null) { // làm tròn lên: đã qua một đợt thì không ai về tay trắng
					phan = new long[doi.size()];
					java.util.Arrays.fill(phan, (long) Math.ceil(moiNguoi - 1e-9));
				} else phan = chia(NguyenLieu.lamTron(moiNguoi * doi.size(), rut.getAsDouble()), cong);
				for (int i = 0; i < phan.length; i++)
					if (phan[i] > 0) ra.get(doi.get(i)).computeIfAbsent(r, k -> new LinkedHashMap<>()).put(e.getKey(), phan[i]);
			}
		}
		return ra;
	}

	static boolean quaNua(int phieu, int nguoi) {
		return nguoi > 0 && phieu * 2 > nguoi;
	}

	/** Chỉ đếm phiếu của người còn đứng trong sân. */
	static int demPhieu(Set<UUID> phieu, Collection<UUID> coMat) {
		return (int) coMat.stream().filter(phieu::contains).count();
	}

	// ---------- Sổ bốn rương ----------
	static void cong(JsonObject so, UUID ai, Ruong r, String ma, long soLuong) {
		if (soLuong <= 0) return;
		if (!(so.get(ai.toString()) instanceof JsonObject)) so.add(ai.toString(), new JsonObject());
		JsonObject nguoi = so.getAsJsonObject(ai.toString());
		if (!(nguoi.get(r.khoa) instanceof JsonObject)) nguoi.add(r.khoa, new JsonObject());
		JsonObject ruong = nguoi.getAsJsonObject(r.khoa);
		ruong.addProperty(ma, (ruong.has(ma) ? ruong.get(ma).getAsLong() : 0) + soLuong);
	}

	static Map<String, Long> xem(JsonObject so, UUID ai, Ruong r) {
		Map<String, Long> ra = new LinkedHashMap<>();
		if (so.get(ai.toString()) instanceof JsonObject nguoi && nguoi.get(r.khoa) instanceof JsonObject ruong)
			ruong.entrySet().forEach(e -> ra.put(e.getKey(), e.getValue().getAsLong()));
		return ra;
	}

	/** Lấy hết một rương ra khỏi sổ; người không còn gì thì bỏ luôn tên. */
	static Map<String, Long> lay(JsonObject so, UUID ai, Ruong r) {
		Map<String, Long> ra = xem(so, ai, r);
		if (so.get(ai.toString()) instanceof JsonObject nguoi) {
			nguoi.remove(r.khoa);
			if (nguoi.isEmpty()) so.remove(ai.toString());
		}
		return ra;
	}

	// ---------- Theo trận ----------
	static Ghi ghi(MoRaid.Tran t) {
		return (Ghi) t.nho().computeIfAbsent(NGAN, k -> new Ghi());
	}

	@Override public void moDot(MoRaid.Tran t, int dot) {
		Ghi g = ghi(t);
		g.dangNghi = false;
		g.phieu.clear();
	}

	@Override public void nghi(MoRaid.Tran t, int dotVuaXong) {
		Ghi g = ghi(t);
		g.xong = dotVuaXong;
		g.dangNghi = true;
		g.phieu.clear();
		Cau c = cau();
		if (dotVuaXong < c.tuDot || !Bat.co("raid2")) return;
		String cau = "Muốn mang quà về ngay? Quá nửa đội bấm Rút thì giữ " + phanTram(c.rut) + " phần đã có. Ở lại mà thắng thì được trọn, thua còn "
			+ phanTram(c.thua) + ". ";
		for (ServerPlayer p : t.nguoi())
			p.sendSystemMessage(Chu.hien(cau, ChatFormatting.GOLD)
				.append(Chu.hien("[Rút lui]", ChatFormatting.AQUA).withStyle(x -> x.withClickEvent(new ClickEvent.RunCommand("/" + LENH)))));
	}

	/** Đã có người muốn rút mà chưa đủ phiếu thì xin thêm giờ nghỉ (khung chờ tối đa 30 giây). */
	@Override public boolean nghiXong(MoRaid.Tran t) {
		return ghi(t).phieu.isEmpty();
	}

	/** Một lần bấm Rút; đủ quá nửa người có mặt thì dừng trận ngay. */
	static Phieu boPhieu(MoRaid.Tran t, UUID ai, Collection<UUID> coMat, Cau c) {
		Ghi g = ghi(t);
		if (!g.dangNghi || g.xong < c.tuDot || !coMat.contains(ai)) return Phieu.CHUA_LUC;
		boolean moi = g.phieu.add(ai);
		if (!quaNua(demPhieu(g.phieu, coMat), coMat.size())) return moi ? Phieu.GHI : Phieu.DA_BO;
		g.dangNghi = false;
		t.dung(KetQua.RUT, "Cả đội quyết định rút lui và giữ " + phanTram(c.rut) + " phần thưởng.");
		return Phieu.RUT;
	}

	private static String phanTram(double v) {
		return Math.round(v * 100) + " %";
	}

	private static List<UUID> coMat(MoRaid.Tran t) {
		return t.nguoi().stream().filter(p -> !Guc.dangGuc(p)).map(ServerPlayer::getUUID).toList();
	}

	private void rutLui(ServerPlayer p) {
		MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
		if (t == null) {
			Chu.chat(p, "Bạn không ở trong trận raid nào.", ChatFormatting.GRAY);
			return;
		}
		Cau c = cau();
		List<UUID> coMat = coMat(t);
		List<ServerPlayer> nghe = t.nguoi();
		String ten = p.getGameProfile().name();
		switch (boPhieu(t, p.getUUID(), coMat, c)) {
			case CHUA_LUC -> Chu.chat(p, "Chỉ rút được khi đang đứng trong sân, vào giờ nghỉ từ sau đợt " + c.tuDot + ".", ChatFormatting.YELLOW);
			case DA_BO -> Chu.chat(p, "Bạn đã bấm Rút rồi, chờ đồng đội.", ChatFormatting.GRAY);
			case GHI -> {
				String cau = ten + " muốn rút (" + demPhieu(ghi(t).phieu, coMat) + "/" + coMat.size() + "). Quá nửa đội thì cả đội về.";
				for (ServerPlayer x : nghe) Chu.chat(x, cau, ChatFormatting.YELLOW);
			}
			case RUT -> {
				for (ServerPlayer x : nghe) Chu.chat(x, "Lá phiếu của " + ten + " đã đủ quá nửa, cả đội rút.", ChatFormatting.GOLD);
			}
		}
	}

	@Override public void het(MoRaid.Tran t, KetQua kq) {
		Ghi g = ghi(t);
		g.dangNghi = false;
		if (g.daChia) return;
		g.daChia = true;
		int daQua = daQua(kq, t.soDot(), g.xong);
		if (daQua <= 0) {
			for (ServerPlayer p : cuaDoi(t)) Chu.chat(p, "Chưa dọn xong đợt nào nên trận này không có chiến lợi phẩm.", ChatFormatting.GRAY);
			return;
		}
		Cau c = cau();
		var ngauNhien = ThreadLocalRandom.current();
		List<UUID> coPhan = MayTrang.duPhan(t);
		var phan = chiaRuong(c, coPhan, t::diem, daQua, t.tang(), phanGiu(kq, c), ngauNhien::nextDouble);
		JsonObject so = SoTG.so(SO);
		phan.forEach((ai, ruong) -> {
			ServerPlayer p = nguoiChoi(t, ai);
			ruong.forEach((r, m) -> m.forEach((ma, n) -> {
				// nguyên liệu do chơi mà có thì nhân hệ số của người ấy ngay lúc này, mở rương muộn không đổi được gì
				long duoc = ma.startsWith("nl:") && p != null ? NguyenLieu.lamTron(n * NguyenLieu.heSo(p), ngauNhien.nextDouble()) : n;
				cong(so, ai, r, ma, duoc);
			}));
		});
		SoTG.ghi(SO);
		String bao = loiBao(kq, daQua, c, trongSo());
		for (ServerPlayer p : cuaDoi(t)) {
			if (coPhan.contains(p.getUUID())) Chu.chat(p, bao, ChatFormatting.GREEN);
			else Chu.chat(p, "Bạn rời trận sớm và chưa góp đủ sức nên trận này không có phần. Lần sau ở lại tới cuối nhé.", ChatFormatting.YELLOW);
		}
		if (kq == KetQua.THANG) thuVat(t, c, coPhan);
	}

	/** Thắng chiến dịch thì mỗi người có cơ hội nhận vũ khí riêng của chiến dịch ấy. */
	private static void thuVat(MoRaid.Tran t, Cau c, List<UUID> coPhan) {
		String cd = t.chienDich();
		if (cd.isEmpty()) return;
		JsonObject muc = MoRaid.muc(cd);
		String ten = muc == null ? "raid" : Json2.chu(muc, "ten", "raid");
		for (ServerPlayer p : cuaDoi(t)) if (coPhan.contains(p.getUUID())) Mon2.thuTrao(p, "raid", cd, c.tiLeVat, c.tranXui, ten);
	}

	/** Câu báo cuối trận: được bao nhiêu và lấy ở đâu. */
	static String loiBao(KetQua kq, int daQua, Cau c, boolean trongSo) {
		String duoc = switch (kq) {
			case THANG -> "Bạn được trọn quà của " + daQua + " đợt";
			case RUT -> "Rút lui giữ " + phanTram(c.rut) + " quà của " + daQua + " đợt";
			case THUA -> "Thua vẫn giữ " + phanTram(c.thua) + " quà của " + daQua + " đợt đã dọn";
		};
		return duoc + (trongSo ? ", đã cất vào bốn rương. Mở Sổ Thắp Đêm, trang Rương raid, lúc nào cũng được." : ", sẽ trao khi bạn rời trận.");
	}

	/** Mọi người của trận đang ở trên máy chủ, kể cả ai đã ngã hay rời sân. */
	private static List<ServerPlayer> cuaDoi(MoRaid.Tran t) {
		List<ServerPlayer> ra = new ArrayList<>();
		for (UUID u : t.doi()) if (nguoiChoi(t, u) instanceof ServerPlayer p) ra.add(p);
		return ra;
	}

	private static @Nullable ServerPlayer nguoiChoi(MoRaid.Tran t, UUID ai) {
		ServerLevel w = t.w();
		return w == null ? null : w.getServer().getPlayerList().getPlayer(ai);
	}

	// ---------- Mở rương ----------
	private void ve(ServerPlayer p, Man m) {
		Cau c = cau();
		MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
		if (t != null && ghi(t).dangNghi && ghi(t).xong >= c.tuDot) {
			List<UUID> coMat = coMat(t);
			m.them(Khoi.the("Đang nghỉ sau đợt " + ghi(t).xong + ". Muốn rút: " + demPhieu(ghi(t).phieu, coMat) + "/" + coMat.size() + " phiếu.")
				.mau("gold").mon("minecraft:bell").nut("rut", "Rút lui"));
		}
		m.them(Khoi.dong("Thắng nhận trọn, rút lui giữ " + phanTram(c.rut) + ", thua giữ " + phanTram(c.thua) + ". Quà nằm đây tới khi bạn mở."));
		JsonObject so = SoTG.so(SO);
		for (Ruong r : Ruong.values()) {
			Map<String, Long> co = xem(so, p.getUUID(), r);
			if (co.isEmpty()) m.them(Khoi.the(r.ten + " đang trống, " + r.cach + ".").mau("gray").mon(r.mon));
			else m.them(Khoi.the(r.ten + ": " + lietKe(c, co)).mau("green").mon(r.mon).nut(r.khoa, "Mở"));
		}
	}

	private static String lietKe(Cau c, Map<String, Long> co) {
		List<String> ra = new ArrayList<>();
		co.forEach((ma, n) -> ra.add(n + " " + (ma.startsWith("nl:") ? NguyenLieu.ten(ma.substring(3)) : c.ten.getOrDefault(ma, ma))));
		return String.join(", ", ra);
	}

	private void bam(ServerPlayer p, String nut) {
		if (!p.isAlive()) return;
		if (Guc.dangGuc(p)) {
			Chu.chat(p, Guc.CHUA_DUNG, ChatFormatting.YELLOW);
			return;
		}
		if (nut.equals("rut")) rutLui(p);
		else if (Ruong.theo(nut) instanceof Ruong r) mo(p, r);
		So2.moTrang(p, TRANG);
	}

	private static void mo(ServerPlayer p, Ruong r) {
		Map<String, Long> co = lay(SoTG.so(SO), p.getUUID(), r);
		if (co.isEmpty()) return;
		SoTG.ghi(SO); // gạch sổ trước rồi mới trao: bấm hai lần không nhận hai lần
		trao(p, co, r.ten);
		ServerLevel w = p.level();
		w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHEST_OPEN, SoundSource.PLAYERS, 1, 1);
		w.sendParticles(switch (r) {
			case CONG -> ParticleTypes.CRIT;
			case THU -> ParticleTypes.WAX_ON;
			case TRO -> ParticleTypes.HEART;
			case DOI -> ParticleTypes.HAPPY_VILLAGER;
		}, p.getX(), p.getY() + 1.2, p.getZ(), 16, 0.5, 0.5, 0.5, 0.1);
	}

	/** Qua2 lo phần túi đầy: chưa nhận được thì ghi nợ. */
	private static void trao(ServerPlayer p, Map<String, Long> co, String lyDo) {
		co.forEach((ma, n) -> {
			for (int so : cacLuot(ma, n)) Qua2.trao(p, ma, so, lyDo);
		});
	}

	/** Nguyên liệu nằm trong hồ sơ nên trao một lượt; món thì chia từng chồng. */
	static List<Integer> cacLuot(String ma, long n) {
		int toi = ma.startsWith("nl:") ? Integer.MAX_VALUE : MOI_LAN;
		List<Integer> ra = new ArrayList<>();
		for (long con = n; con > 0; con -= toi) ra.add((int) Math.min(con, toi));
		return ra;
	}

	/** Quà chỉ nằm lại trong rương khi người chơi mở được trang của nó (cần cả Sổ Thắp Đêm). */
	private static boolean trongSo() {
		return Bat.co("raid2.ruong") && So2.coMan();
	}

	/** raid2.ruong hay Sổ tắt: ai đã ra khỏi trận thì nhận thẳng mọi thứ còn trong sổ, kể cả phần để từ trước. */
	private void traoThang(ServerPlayer p) {
		UUID ai = p.getUUID();
		if (!SoTG.so(SO).has(ai.toString()) || !p.isAlive() || Guc.dangGuc(p) || trongSo() || MoRaid.cua.apply(ai) != null) return;
		for (Ruong r : Ruong.values()) {
			Map<String, Long> co = lay(SoTG.so(SO), ai, r);
			if (co.isEmpty()) continue;
			SoTG.ghi(SO);
			trao(p, co, r.ten);
		}
	}
}
