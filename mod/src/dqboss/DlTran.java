package dqboss;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.KhoiTam;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Sổ cách phá và luật sân của từng trận boss dữ liệu. Tran gọi thẳng các hàm tĩnh ở đây (chỉ khi loai.laDuLieu()); mỗi việc được chuyển cho các Dang
 * của trận rồi phát tiếp qua DlNghe. Mọi lỗi của một Dang dừng ở đây: Dang ấy bị gỡ, trận chạy tiếp.
 * Điều người viết Dang cần biết:
 * - Trận dựng ở nhịp đầu tiên có người trong sân, nên tuoi của lần nhip đầu không chắc là 0 hay 1. Dựng đồ trong dung() hoặc ở lần nhip đầu của mình.
 * - Mọi cách phá chạy cùng lúc; luật sân thì chỉ một luật chạy, lúc đầu là luật đứng đầu danh sách.
 * - danh() tới sau khi máu boss đã chốt, nên đặt lại máu trong đó thì giữ được. Nhát kết liễu không báo.
 * - dinh() tới ở nhịp kế sau đòn, ngoài đoạn mã của chiêu, để t.pha() cắt được chiêu đang ra. Người ấy có thể đã gục hay chết vì chính đòn đó.
 * - danh() có thể tới giữa chiêu (gai giáp), lúc t.pha() không cắt được chiêu: ghi lại rồi gọi t.pha() ở lần nhip kế.
 * - Boss bị gỡ nạp cùng chunk thì don(), lúc có lại thì dựng Dang mới; don() phải chịu được t.boss bằng null.
 */
final class DlTran implements Goi2 {
	/** Một dãy Dang đang sống: ném lỗi thì gỡ, don của mỗi cái được gọi đúng một lần. */
	static final class Day<D> {
		private final List<D> ds = new ArrayList<>();
		private final Consumer<D> don;

		Day(Consumer<D> don) {
			this.don = don;
		}

		void them(D d) {
			ds.add(d);
		}

		int so() {
			return ds.size();
		}

		/** Gọi viec cho từng Dang còn sống. Trong lúc gọi, dãy có thể bị thêm bớt (cách phá cắt chiêu, luật sân đổi, trận kết thúc). */
		void goi(Consumer<D> viec) {
			if (ds.isEmpty()) return;
			for (D d : List.copyOf(ds)) {
				if (!con(d)) continue;
				try {
					viec.accept(d);
				} catch (RuntimeException | LinkageError e) {
					Khoi2.LOG.error("[2.0] {} loi giua tran, go khoi tran", d.getClass().getName(), e);
					go(d);
				}
			}
		}

		void donHet() {
			while (!ds.isEmpty()) go(ds.getFirst());
		}

		private boolean con(D d) {
			for (D x : ds) if (x == d) return true;
			return false;
		}

		private void go(D d) {
			if (!ds.removeIf(x -> x == d)) return; // bỏ khỏi dãy trước: don() có gọi vòng lại cũng không dọn lần hai
			try {
				don.accept(d);
			} catch (RuntimeException | LinkageError e) {
				Khoi2.LOG.error("[2.0] {} don khong xong", d.getClass().getName(), e);
			}
		}
	}

	private record Dinh(ServerPlayer p, boolean chan) {}

	/** Câu "loi" của các cách phá: cách thắng riêng của con này. Mỗi người trong sân nghe một lần mỗi trận, người vào muộn thì nghe lúc vào. */
	static final class LoiPha {
		private final List<String> cau = new ArrayList<>();
		private final Set<UUID> daNghe = new HashSet<>();
		private final int tu;

		/** tu: tuổi trận từ đó mới nói, để không đè lời ra mắt. */
		LoiPha(int tu) {
			this.tu = tu;
		}

		void them(String ten, String loi) {
			String c = ten + ": " + loi;
			if (!loi.isBlank() && !cau.contains(c)) cau.add(c);
		}

		/** Những câu người này cần nghe ngay bây giờ. */
		List<String> cho(UUID ai, int tuoi) {
			return !cau.isEmpty() && tuoi >= tu && daNghe.add(ai) ? cau : List.of();
		}
	}

	/** Phần của một trận. */
	private static final class So {
		final Day<CachPha.Dang> pha = new Day<>(CachPha.Dang::don);
		final Day<LuatSan.Dang> san = new Day<>(LuatSan.Dang::don);
		final LoiPha loi;
		/** Các lần dính đòn chờ tới nhịp kế. */
		List<Dinh> dinh = new ArrayList<>();
		/** Luật sân đang chạy là mục thứ mấy trong danh sách; giữ qua lần gỡ nạp. */
		int thuSan;
		/** Luật sân vừa dựng xong là luật có khối che được tia. */
		boolean che;
		/** false: boss đang bị gỡ nạp, chờ dựng lại. */
		boolean dangChay;

		So(int tuoi) {
			loi = new LoiPha(tuoi + CHO_LOI);
		}
	}

	/** Trận dựng xong chừng này tick mới nói cách phá. */
	static final int CHO_LOI = 60;
	private static final Map<Tran, So> SO = new HashMap<>();
	/** Khuôn đã dựng theo tên lớp; rỗng là lớp chưa có hoặc hỏng. */
	private static final Map<String, Optional<Object>> KHUON = new HashMap<>();
	private static final Set<String> DA_BAO = new HashSet<>();
	/** Việc dọn chờ ra khỏi lúc game đang gỡ thực thể: trả khối giữa lúc ấy có thể kéo chunk nạp lại. */
	private static final List<Runnable> HOAN = new ArrayList<>();
	/** Đang ở giữa một lần Tran.danh; ngoài lúc ấy thì đỡ khiên không liên quan tới boss, không ghi. */
	private static boolean trongDon;
	/** Người vừa đỡ được đòn bằng khiên trong lần Tran.danh đang chạy. */
	private static @Nullable ServerPlayer vuaDo;

	@Override
	public void dangKy() {
		DlBen.dangKy();
		DlNghe.them(new DlNghe.NgheTran() {
			@Override
			public void chieu(Tran t, String modun, boolean mo) {
				So s = dangChay(t);
				if (s == null) return;
				s.pha.goi(d -> d.chieu(modun, mo));
				s.san.goi(d -> d.chieu(modun, mo));
			}

			@Override
			public void viec(Tran t, String viec, ServerPlayer p) {
				So s = dangChay(t);
				if (s != null) s.pha.goi(d -> d.viec(viec, p));
			}
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, s, goc, nhan, chan) -> {
			if (chan && trongDon && e instanceof ServerPlayer p) vuaDo = p;
		});
		Nhip2.DUNG_KHOI.add(DlTran::cham);
		Nhip2.moi(1, s -> xaHoan());
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> xaHoan());
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> quen());
	}

	// ---------- Tran gọi ----------
	/** Mỗi tick của trận, lúc boss còn trong thế giới; lần đầu có người trong sân thì dựng. */
	static void nhip(Tran t) {
		So s = SO.get(t);
		if (s == null || !s.dangChay) {
			if (t.xong || t.gan.isEmpty()) return;
			s = dung(t, s);
		}
		if (!s.dinh.isEmpty()) {
			List<Dinh> ds = s.dinh;
			s.dinh = new ArrayList<>();
			for (Dinh x : ds) if (dangChay(t) == s && !x.p.isRemoved()) { // vừa thoát game hoặc sang chiều khác thì thôi
				s.pha.goi(d -> d.dinh(x.p, x.chan));
				if (dangChay(t) == s) DlNghe.phat(n -> n.dinh(t, x.p, x.chan));
			}
		}
		int tuoi = t.tuoi;
		for (ServerPlayer p : t.gan) for (String c : s.loi.cho(p.getUUID(), tuoi)) Chu.chat(p, c, ChatFormatting.YELLOW);
		s.pha.goi(d -> d.nhip(tuoi));
		s.san.goi(d -> d.nhip(tuoi));
		if (dangChay(t) == s) DlNghe.phat(n -> n.nhip(t, tuoi));
	}

	/** Boss vừa mất st máu vì đòn này; gọi sau khi máu đã chốt. Cách phá nhận đúng st; DlNghe nhận số trước lớp bền, vì nơi nghe đếm sát thương người chơi. */
	static void danh(Tran t, DamageSource nguon, float st) {
		So s = dangChay(t);
		ServerPlayer p = s == null ? null : Tran.nguoiDanh(nguon);
		if (p == null || !(st > 0)) return;
		float tho = DlBen.truocBen(t, st);
		s.pha.goi(d -> d.danh(p, nguon, st));
		if (dangChay(t) == s) DlNghe.phat(n -> n.danh(t, p, nguon, tho));
	}

	/** Trước khi boss gây một đòn: quên lần đỡ khiên cũ. */
	static void sapDanh() {
		trongDon = true;
		vuaDo = null;
	}

	/** Sau một đòn của boss. trung: đòn có ăn. Khiên chặn trọn thì trung là false nhưng vẫn báo; trượt vì đang miễn đòn thì không báo. */
	static void dinh(Tran t, ServerPlayer p, boolean trung) {
		boolean chan = vuaDo == p;
		trongDon = false;
		vuaDo = null;
		So s = dangChay(t);
		if (s != null && (trung || chan)) s.dinh.add(new Dinh(p, chan));
	}

	static void sangGd(Tran t, int gd) {
		So s = dangChay(t);
		if (s == null) return;
		s.san.goi(d -> d.sangGd(gd));
		if (dangChay(t) == s) DlNghe.phat(n -> n.sangGd(t, gd));
	}

	/** Boss bị gỡ nạp cùng chunk: vật của trận mất hết nên gỡ mọi Dang; có boss lại thì dựng mới. Trận chưa xong nên không báo xong. */
	static void roi(Tran t) {
		So s = dangChay(t);
		if (s == null) return;
		s.dangChay = false;
		s.dinh.clear();
		lucAnToan(() -> goHet(t, s));
	}

	/** Trận kết thúc, bị xoá, hoặc về lại từ đầu vì vắng người (khi ấy nhịp kế có người sẽ dựng lại như trận mới). */
	static void xong(Tran t) {
		So s = SO.remove(t);
		if (s == null) return;
		s.dinh.clear();
		lucAnToan(() -> {
			goHet(t, s);
			DlNghe.phat(n -> n.xong(t));
		});
	}

	/** Gỡ luật sân đang chạy rồi chạy luật thứ thu (đếm từ 0) trong danh sách của boss. Danh sách không có mục ấy thì giữ luật cũ. */
	static void doiLuatSan(Tran t, int thu) {
		So s = SO.get(t);
		if (s == null || thu < 0 || thu >= muc(t, "luat_san").size()) return;
		s.thuSan = thu;
		if (!s.dangChay) return; // đang gỡ nạp: lúc dựng lại sẽ lấy luật mới
		s.san.donHet();
		dungSan(t, s);
	}

	/** Luật sân này hứa với người chơi là nấp sau khối thì tránh được tia. */
	static boolean laCheChan(String ma) {
		return ma.equals("goc_khuat") || ma.equals("cot_sup");
	}

	/** Luật sân đang chạy có khối che được tia không; đổi luật giữa trận thì đổi theo. Boss gốc không có sổ nên luôn false. */
	static boolean cheChan(Tran t) {
		So s = dangChay(t);
		return s != null && s.che && s.san.so() > 0;
	}

	private static InteractionResult cham(ServerPlayer p, InteractionHand tay, BlockHitResult o) {
		if (SO.isEmpty()) return InteractionResult.PASS;
		for (Tran t : List.copyOf(SO.keySet())) {
			if (dangChay(t) == null || !t.trongTran(p)) continue;
			InteractionResult r = cham(t, p, tay, o);
			if (r != InteractionResult.PASS) return r;
		}
		return InteractionResult.PASS;
	}

	/** Hỏi lần lượt các cách phá của trận; cách phá đầu tiên nhận cú bấm thì những cái sau không được hỏi nữa. */
	static InteractionResult cham(Tran t, ServerPlayer p, InteractionHand tay, BlockHitResult o) {
		InteractionResult[] ra = {InteractionResult.PASS};
		So s = dangChay(t);
		if (s != null) s.pha.goi(d -> {
			if (ra[0] == InteractionResult.PASS && d.cham(p, tay, o) instanceof InteractionResult r) ra[0] = r;
		});
		return ra[0];
	}

	// ---------- Dựng và dọn ----------
	private static @Nullable So dangChay(Tran t) {
		So s = SO.get(t);
		return s != null && s.dangChay ? s : null;
	}

	/** cu: phần của trận này trước lần gỡ nạp, null là trận mới. */
	private static So dung(Tran t, @Nullable So cu) {
		xaHoan(); // lần dọn trước của chính trận này phải xong đã, kẻo nó gỡ cả khối vừa đặt
		So s = cu == null ? new So(t.tuoi) : cu;
		s.dangChay = true;
		SO.put(t, s);
		for (JsonObject x : muc(t, "cach_pha")) {
			if (!(khuon("cachpha", x, CachPha.class) instanceof CachPha k) || !them(t, s.pha, "cachpha", x, p -> k.dung(t, p))) continue;
			if (cu == null) s.loi.them(t.loai.ten, Json2.chu(x, "loi", ""));
		}
		dungSan(t, s);
		if (cu == null) DlNghe.phat(n -> n.batDau(t));
		return s;
	}

	private static void dungSan(Tran t, So s) {
		s.che = false;
		List<JsonObject> ds = muc(t, "luat_san");
		if (s.thuSan >= ds.size()) return;
		JsonObject x = ds.get(s.thuSan);
		if (khuon("luatsan", x, LuatSan.class) instanceof LuatSan k) s.che = them(t, s.san, "luatsan", x, p -> k.dung(t, p)) && laCheChan(Json2.chu(x, "ma", ""));
	}

	private interface DungDang<D> {
		@Nullable D dung(ThamSo p);
	}

	/** Trả true khi đã có Dang mới trong dãy. */
	private static <D> boolean them(Tran t, Day<D> day, String loai, JsonObject x, DungDang<D> v) {
		String ma = Json2.chu(x, "ma", "?");
		try {
			D d = v.dung(new ThamSo(Kho2.mot(loai, ma), x.has("so") ? x.getAsJsonObject("so") : new JsonObject(), t.loai.rgb));
			if (d == null) return false;
			day.them(d);
			return true;
		} catch (RuntimeException | LinkageError e) {
			baoMotLan(t.loai.ma + " " + loai + "/" + ma, e);
			return false;
		}
	}

	/** Lớp khuôn của một mục {"ma":..}; null khi mã lạ, lớp chưa có, dựng hỏng, hoặc lớp không phải loại kieu. */
	private static @Nullable Object khuon(String loai, JsonObject x, Class<?> kieu) {
		String ma = Json2.chu(x, "ma", "?");
		JsonObject khai = Kho2.mot(loai, ma);
		String lop = khai == null ? "" : Json2.chu(khai, "lop", "");
		if (lop.isEmpty()) {
			baoMotLan(loai + "/" + ma, "khong co khuon");
			return null;
		}
		Object k = KHUON.computeIfAbsent(lop, l -> {
			try {
				return Optional.of(Khoi2.dung(l));
			} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
				baoMotLan(loai + "/" + ma, e);
				return Optional.empty();
			}
		}).orElse(null);
		if (k == null || kieu.isInstance(k)) return k;
		baoMotLan(loai + "/" + ma, lop + " khong phai " + kieu.getSimpleName());
		return null;
	}

	private static List<JsonObject> muc(Tran t, String truong) {
		JsonObject o = Kho2.mot("boss", t.loai.ma);
		if (o == null) return List.of();
		try {
			return Json2.ds(o, truong);
		} catch (RuntimeException e) {
			baoMotLan(t.loai.ma + " " + truong, e);
			return List.of();
		}
	}

	private static void baoMotLan(String cho, Object loi) {
		Object goc = loi instanceof Throwable e && e.getCause() != null ? e.getCause() : loi; // hàm tạo ném lỗi thì lỗi thật nằm bên trong
		if (DA_BAO.add(cho)) Khoi2.LOG.warn("[2.0] tran boss bo qua {}: {}", cho, goc.toString());
	}

	private static void goHet(Tran t, So s) {
		s.pha.donHet();
		s.san.donHet();
		KhoiTam.go(t.id); // chốt chặn: Dang nào don hỏng thì khối của trận vẫn được trả
	}

	/** Chạy ngay, trừ khi game đang duyệt thực thể để gỡ; server đang tắt thì không còn nhịp nào nữa nên cũng chạy ngay. */
	private static void lucAnToan(Runnable viec) {
		if (SoTran.dangGo && !SoTran.dangTat()) HOAN.add(viec);
		else viec.run();
	}

	private static void xaHoan() {
		while (!HOAN.isEmpty()) {
			Runnable viec = HOAN.removeFirst();
			try {
				viec.run();
			} catch (RuntimeException | LinkageError e) { // dọn hỏng cho một trận thì không được làm hỏng trận đang dựng
				Khoi2.LOG.error("[2.0] don tran boss khong xong", e);
			}
		}
	}

	private static void quen() {
		SO.clear();
		HOAN.clear();
		trongDon = false;
		vuaDo = null;
	}

	/** Chỉ cho bài thử: số cách phá và số luật sân đang chạy của trận; {-1, -1} khi trận không có trong sổ. */
	static int[] dem(Tran t) {
		So s = SO.get(t);
		return s == null ? new int[] {-1, -1} : new int[] {s.pha.so(), s.san.so()};
	}
}
