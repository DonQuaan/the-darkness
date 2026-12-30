package dq2nen;

import com.google.gson.JsonObject;
import dq2nen.loi.HoiChieu;
import dq2nen.loi.Json2;
import dq2nen.loi.TranGio;
import dqchung.HoSo;
import dqchung.Man;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;

/**
 * Khung của một cơ chế: giữ tham số trong JSON, công tắc, sổ, trang trong Sổ Thắp Đêm. Mọi móc đều tự xét công tắc và tự bắt lỗi;
 * lỗi 5 lần thì cơ chế ấy ngắt tới khi mở lại server (xem /dq20 tinhtrang).
 */
public final class KhungCoChe {
	static final Map<String, KhungCoChe> DANG = new LinkedHashMap<>();
	public final String ma;
	public final JsonObject o;
	private final JsonObject so;
	private int loi;
	/** mo() ném lỗi giữa chừng: các móc gắn trước chỗ lỗi phải im luôn, kể cả sau khi loi được đặt lại. */
	private boolean hong;

	KhungCoChe(String ma, JsonObject o) {
		this.ma = ma;
		this.o = o;
		so = o.has("so") ? o.getAsJsonObject("so") : new JsonObject();
	}

	static void moTatCa() {
		Kho2.tatCa("coche").forEach((ma, o) -> {
			if (Json2.co(o, "nhap", false) || !o.has("lop")) return; // bản nháp, hoặc cơ chế nằm trong một hệ lớn
			Khoi2.thu("coche/" + ma, () -> {
				KhungCoChe k = new KhungCoChe(ma, o);
				k.mo((CoChe) Khoi2.dung(o.get("lop").getAsString()));
				DANG.put(ma, k);
			});
		});
	}

	void mo(CoChe c) throws Exception {
		try {
			c.mo(this);
		} catch (Exception | LinkageError e) {
			hong = true;
			throw e;
		}
	}

	static List<String> daNgat() {
		return DANG.values().stream().filter(k -> k.loi >= 5).map(k -> k.ma).toList();
	}

	public boolean bat() {
		return !hong && loi < 5 && Bat.co("cc." + ma);
	}

	/** Số chỉnh được, trong "so" của tệp JSON. */
	public double so(String ten, double macDinh) {
		return Json2.so(so, ten, macDinh);
	}

	public int nguyen(String ten, int macDinh) {
		return (int) Math.round(so(ten, macDinh));
	}

	public String chu(String ten, String macDinh) {
		return Json2.chu(so, ten, macDinh);
	}

	public String ten() {
		return Json2.chu(o, "ten", ma);
	}

	/** Khoá hồ sơ của cơ chế này: "cc.&lt;mã&gt;.&lt;đuôi&gt;", tối đa 48 ký tự. */
	public String khoa(String duoi) {
		return "cc." + ma + "." + duoi;
	}

	/** Sổ chung của thế giới cho cơ chế này; sửa xong gọi ghi(). */
	public JsonObject soTheGioi() {
		return SoTG.so("cc_" + ma);
	}

	public void ghi() {
		SoTG.ghi("cc_" + ma);
	}

	private static final HoiChieu HOI = new HoiChieu();
	private static final Map<String, Map<UUID, Map<String, Object>>> NHO = new HashMap<>();

	static void dangKyDon() {
		Nhip2.moi(1200, s -> HOI.don(Nhip2.tick()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			HOI.xoa();
			NHO.clear();
			DANG.values().forEach(k -> k.loi = 0); // chơi đơn: mở thế giới khác là một lần mở server mới
		});
	}

	/** Người này đã thoát: bỏ trí nhớ tạm của họ. Nhip2 gọi sau mọi móc ra. */
	static void quenHet(UUID ai) {
		NHO.values().forEach(m -> m.remove(ai));
	}

	// ---------- Đồ nghề ----------
	/** Hồi chiêu theo người: true là dùng được và đã đặt hồi (tick); mất khi đóng server. */
	public boolean hoi(ServerPlayer p, String ten, int tick) {
		return HOI.dung(ma + "|" + ten + "|" + p.getUUID(), Nhip2.tick(), tick);
	}

	/** Số tick còn phải chờ của hồi ten. */
	public int conHoi(ServerPlayer p, String ten) {
		return HOI.con(ma + "|" + ten + "|" + p.getUUID(), Nhip2.tick());
	}

	/** Trần mỗi giờ CHƠI (không tính lúc vắng): xin so, trả số được phép; đã đủ tran trong giờ này thì 0. Nhớ trong hồ sơ. */
	public int tranGio(ServerPlayer p, String ten, int so, int tran) {
		String kh = khoaTran(ten);
		int gio = gioChoi(p);
		long cu = HoSo.docSo(p, kh);
		int duoc = TranGio.duoc(cu, gio, so, tran);
		if (duoc > 0) HoSo.ghiSo(p, kh, TranGio.moi(cu, gio, duoc));
		return duoc;
	}

	/** Số lượt còn lại của trần ấy trong giờ chơi này; chỉ xem, không tiêu lượt nào. */
	public int conTran(ServerPlayer p, String ten, int tran) {
		return TranGio.duoc(HoSo.docSo(p, khoaTran(ten)), gioChoi(p), tran, tran);
	}

	private String khoaTran(String ten) {
		return Mon2.khoa(khoa("tg." + ten));
	}

	private static int gioChoi(ServerPlayer p) {
		return p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) / 72000;
	}

	/** Trí nhớ tạm của một người trong cơ chế này; mất khi thoát. Người đã thoát thì chỉ đọc, không tạo mục mới. */
	@SuppressWarnings("unchecked")
	public <T> T nho(ServerPlayer p, String ten, Supplier<T> dau) {
		if (p.hasDisconnected()) {
			var cu = NHO.getOrDefault(ma, Map.of()).getOrDefault(p.getUUID(), Map.of()).get(ten);
			return cu != null ? (T) cu : dau.get();
		}
		return (T) NHO.computeIfAbsent(ma, k -> new HashMap<>()).computeIfAbsent(p.getUUID(), k -> new HashMap<>()).computeIfAbsent(ten, k -> dau.get());
	}

	public void quen(ServerPlayer p, String ten) {
		var m = NHO.getOrDefault(ma, Map.of()).get(p.getUUID());
		if (m != null) m.remove(ten);
	}

	/** Một dòng trên thanh đồ, tự giới hạn một dòng mỗi 5 giây cho mỗi người trong cơ chế này. */
	public void nhanh(ServerPlayer p, String chu, ChatFormatting mau) {
		if (hoi(p, "_nhanh", 100)) Chu.nhanh(p, chu, mau);
	}

	/** Trao quà, lý do là tên cơ chế. ma như Qua2. */
	public void qua(ServerPlayer p, String maQua, int so) {
		Qua2.trao(p, maQua, so, ten());
	}

	/** Chạy sau tick nhịp, có xét công tắc và bắt lỗi như mọi móc khác. */
	public void sau(int tick, Runnable viec) {
		Nhip2.sau(tick, () -> thu(viec));
	}

	/** Dọn trạng thái tĩnh khi đóng server; chạy cả khi công tắc tắt. */
	public void dongServer(Runnable viec) {
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> viec.run());
	}

	private void thu(Runnable r) {
		if (!bat()) return;
		try {
			r.run();
		} catch (RuntimeException e) {
			demLoi(e);
		}
	}

	private void demLoi(RuntimeException e) {
		loi++;
		Khoi2.LOG.error("[2.0] co che {} loi lan {}{}", ma, loi, loi >= 5 ? ", ngat toi khi mo lai server" : "", e);
	}

	private InteractionResult thuHoi(Supplier<InteractionResult> r) {
		InteractionResult[] ra = {InteractionResult.PASS};
		thu(() -> ra[0] = r.get());
		return ra[0];
	}

	// ---------- Móc ----------
	/** Mỗi cach tick; tối thiểu 20, việc nhẹ hơn thì dùng moc khác. */
	public void moiNhip(int cach, Nhip2.Server f) {
		Nhip2.moi(Math.max(20, cach), s -> thu(() -> f.chay(s)));
	}

	/** Mỗi cach tick cho từng người đang chơi (bỏ người xem và người chết); tối thiểu 10. */
	public void moiNguoi(int cach, Nhip2.Nguoi f) {
		Nhip2.moiNguoi(Math.max(10, cach), p -> {
			if (p.isAlive() && !p.isSpectator()) thu(() -> f.chay(p));
		});
	}

	/** Hạ một con quái thật; luật lọc ở Nhip2.duocTinh (không có thú hiền, thú nuôi, con của lồng sinh quái và máy farm). */
	public void haQuai(Nhip2.HaQuai f) {
		Nhip2.HA_QUAI.add((p, e, s) -> thu(() -> f.chay(p, e, s)));
	}

	/** Người đánh trúng (không tính đòn do GayDon phát). st là số TRƯỚC giáp và trước LopDon, cùng đơn vị với GayDon.don; máu mất thật thì hỏi Nhip2.vuaMat(doi). */
	public void danhTrung(Nhip2.Don f) {
		Nhip2.DANH_TRUNG.add((p, e, s, st) -> thu(() -> f.chay(p, e, s, st)));
	}

	/** Người bị quái đánh. st là máu mất THẬT, gồm máu hấp thụ; 0 khi đỡ trọn. */
	public void biDanh(Nhip2.Don f) {
		Nhip2.BI_DANH.add((p, e, s, st) -> thu(() -> f.chay(p, e, s, st)));
	}

	public void phaKhoi(Nhip2.PhaKhoi f) {
		Nhip2.PHA_KHOI.add((p, o, k) -> thu(() -> f.chay(p, o, k)));
	}

	/** Bấm chuột phải vào khối; trả PASS khi không nhận. */
	public void dungKhoi(Nhip2.DungKhoi f) {
		Nhip2.DUNG_KHOI.add((p, t, o) -> thuHoi(() -> f.chay(p, t, o)));
	}

	public void dungMon(Nhip2.DungMon f) {
		Nhip2.DUNG_MON.add((p, t, m) -> thuHoi(() -> f.chay(p, t, m)));
	}

	public void vao(Nhip2.Nguoi f) {
		Nhip2.VAO.add(p -> thu(() -> f.chay(p)));
	}

	public void ra(Nhip2.Nguoi f) {
		Nhip2.RA.add(p -> thu(() -> f.chay(p)));
	}

	public void chet(Nhip2.Nguoi f) {
		Nhip2.CHET.add(p -> thu(() -> f.chay(p)));
	}

	public void hoiSinh(Nhip2.Nguoi f) {
		Nhip2.HOI_SINH.add(p -> thu(() -> f.chay(p)));
	}

	public void ngayMoi(Nhip2.NgayMoi f) {
		Nhip2.NGAY_MOI.add((s, n) -> thu(() -> f.chay(s, n)));
	}

	public void bossHa(Nhip2.BossHa f) {
		Nhip2.BOSS_HA.add((s, m, d, l, r) -> thu(() -> f.chay(s, m, d, l, r)));
	}

	public void raidThang(Nhip2.RaidThang f) {
		Nhip2.RAID_THANG.add((s, ai) -> thu(() -> f.chay(s, ai)));
	}

	/** Lớp hệ số sát thương của cơ chế; tổng mọi cơ chế bị ép trong LuatDon. */
	public void lopDon(LopDon.Lop f) {
		LopDon.them("cc." + ma, dq2nen.loi.LuatDon.CO_CHE, d -> heDon(f, d));
	}

	double heDon(LopDon.Lop f, LopDon.Don d) {
		if (!bat()) return 1;
		try {
			return f.he(d);
		} catch (RuntimeException e) {
			demLoi(e);
			return 1;
		}
	}

	/** Trang riêng trong Sổ Thắp Đêm: ve thêm khối vào màn, bam nhận mã nút. Vẽ lại bằng k.moTrang(p). */
	public void trang(String mon, BiConsumer<ServerPlayer, Man> ve, BiConsumer<ServerPlayer, String> bam) {
		So2.trang("cc." + ma, Json2.chu(o, "nhom", "Cơ chế"), ten(), mon, this::bat, (p, m) -> thu(() -> ve.accept(p, m)), (p, n) -> thu(() -> bam.accept(p, n)));
	}

	public void moTrang(ServerPlayer p) {
		So2.moTrang(p, "cc." + ma);
	}

	/** Mọi cơ chế đã mở, cho trang giới thiệu và bài thử. */
	public static List<KhungCoChe> tatCa() {
		return new ArrayList<>(DANG.values());
	}
}
