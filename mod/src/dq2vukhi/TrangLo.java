package dq2vukhi;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.So2;
import dq2nen.loi.Json2;
import dqchung.Khoi;
import dqchung.Man;
import dqchung.Nut;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Trang "Lò Rèn" trong Sổ: món đang cầm và bậc kế, nhận món bậc I, đồ nghề. Chỉ vẽ và chuyển nút; luật nằm ở LoRen. */
public final class TrangLo implements Goi2 {
	static final String MA = "bac";
	private static final int MOI_TRANG = 10;
	/** Đuôi nút nhận món bậc I khi chưa phải trả gì. */
	private static final String LAN_DAU = "dau";
	private static final String[] LA_MA = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"};
	/** Mục đang xem của từng người: "mon", "nhan" hoặc "do:<trang>"; chưa ghi là "mon". */
	private static final Map<UUID, String> MUC = new HashMap<>();

	@Override
	public void dangKy() {
		So2.trang(MA, "Lò Rèn", "Lò rèn mười hai bậc", "minecraft:smithing_table", () -> Bat.co("bac"), TrangLo::ve, TrangLo::bam);
		Nhip2.RA.add(p -> MUC.remove(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> MUC.clear());
	}

	// ---- bấm ----

	private static void bam(ServerPlayer p, String nut) {
		try {
			String[] x = nut.split(":");
			LoRen.KetQua k = null;
			if (nut.startsWith("muc:")) MUC.put(p.getUUID(), nut.substring(4));
			else if (x[0].equals("nang") && x.length == 3) {
				// nút vẽ cho món nào thì chỉ nâng đúng món ấy, kể cả khi người chơi đã đổi tay
				k = x[2].equals(dauTay(p.getMainHandItem())) ? LoRen.nangTay(p, x[1]) : LoRen.KetQua.hong("Món trên tay đã đổi, xem lại rồi bấm.");
				if (k.xong()) Chu.chat(p, "Rèn xong: " + tenMon(x[1]) + ", bậc " + soBac(LoRen.bacCay(x[1])) + ".", ChatFormatting.GOLD);
			} else if (x[0].equals("nhan") && x.length == 3) k = LoRen.nhanBacMot(p, x[1], !x[2].equals(LAN_DAU));
			else if (x[0].equals("ren") && x.length == 3) k = LoRen.renDoNghe(p, x[1]);
			if (k != null && !k.xong()) Chu.nhanh(p, k.loi(), ChatFormatting.RED);
			So2.moTrang(p, MA);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] trang lo ren loi o nut {}", nut, e);
			Chu.nhanh(p, "Lò gặp trục trặc, thử lại sau.", ChatFormatting.RED);
		}
	}

	/** Món nào trên tay: mã và seri. Đổi món hay vừa lên bậc là khác, nên nút của màn cũ không còn hiệu lực. */
	static String dauTay(ItemStack s) {
		CompoundTag t = Mon2.dau(s);
		return t == null ? "0" : t.getStringOr("m", "") + "." + Long.toHexString(t.getLongOr("sr", 0));
	}

	// ---- vẽ ----

	private static void ve(ServerPlayer p, Man m) {
		String muc = MUC.getOrDefault(p.getUUID(), "mon");
		try {
			ToLongFunction<String> so = LoRen.vi(p)::so;
			if (muc.equals("nhan")) veNhan(m, vai -> LoRen.daPhat(p, vai), so);
			else if (muc.startsWith("do:")) veDoNghe(m, Integer.parseInt(muc.substring(3)), so);
			else veMon(m, p.getMainHandItem(), LoRen.canLua(), so);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] trang lo ren khong ve duoc muc {}", muc, e);
			m.them(Khoi.dong("Lò gặp trục trặc, thử lại sau.").mau("red"));
		}
		m.nut("muc:mon", "Món đang cầm").nut("muc:nhan", "Nhận món bậc I").nut("muc:do:0", "Đồ nghề");
	}

	static void veMon(Man m, ItemStack mon, boolean thuLua, ToLongFunction<String> so) {
		String ma = Mon2.ma(mon);
		JsonObject o = Mon2.duLieu(ma);
		if (o == null) {
			m.them(Khoi.dong("Cầm một vũ khí của lò ở tay chính rồi mở lại trang này."));
			m.them(Khoi.dong("Chưa có món nào? Bấm \"Nhận món bậc I\", mỗi vai cho một món không lấy gì.").mau("gray"));
			return;
		}
		int n = Mon2.bac(mon);
		m.them(Khoi.the(tenMon(ma) + ", bậc " + soBac(n) + " " + tenBac(n)).mau("gold").mon(nen(o)));
		if (LoRen.bacCay(ma) == 0) {
			if (Kho2.mot("vukhi", ma) != null) m.them(Khoi.dong(chiSo(o, o)));
			if (LoRen.chiu(LoRen.bac(n)) < 1) m.them(Khoi.dong("Bớt đòn phải chịu khi cầm: " + botDon(n) + "."));
			m.them(Khoi.dong("Món này không lên bậc ở lò. Chỉ vũ khí nhận ở lò mới rèn tiếp được.").mau("gray"));
			return;
		}
		String a = LoRen.maKe(ma, "a"), b = LoRen.maKe(ma, "b"), tay = dauTay(mon);
		if (a.isEmpty()) {
			m.them(Khoi.dong(chiSo(o, o)));
			m.them(Khoi.dong("Đây là bậc cao nhất, hai nhánh đã về một mối.").mau("gold"));
			return;
		}
		int ke = LoRen.bacCay(a);
		JsonObject bac = LoRen.bac(ke);
		List<LoRen.Can> can = bac == null || LoRen.gia(bac, 1).isEmpty() ? List.of() : LoRen.can(bac, LoRen.vaiCay(ma), thuLua && ke == 12, so);
		boolean du = !can.isEmpty() && can.stream().allMatch(LoRen.Can::du);
		for (String den : a.equals(b) ? List.of(a) : List.of(a, b)) veDich(m, o, n, den, ke, tay, du);
		if (!a.equals(b)) m.them(Khoi.dong("Chọn một nhánh. Sau này đổi sang nhánh kia tốn 1 Sáp Rạng Đông, bậc giữ nguyên.").mau("yellow"));
		if (can.isEmpty()) m.them(Khoi.dong("Bậc " + soBac(ke) + " chưa mở.").mau("gray"));
		else {
			String mo = Json2.chu(bac, "mo", "");
			String moTa = Json2.chu(bac, "mo_ta", "");
			if (!mo.isEmpty()) m.them(Khoi.dong("Bậc này mở: " + mo + ".").mau("aqua"));
			if (!moTa.isEmpty()) m.them(Khoi.dong(moTa).mau("gray"));
			can.forEach(c -> veCan(m, c));
		}
		String doi = LoRen.maDoiNhanh(ma);
		if (doi.isEmpty() || Mon2.duLieu(doi) == null) return;
		List<LoRen.Can> gia = LoRen.canGia(LoRen.GIA_DOI_NHANH, so);
		boolean doiDuoc = gia.stream().allMatch(LoRen.Can::du);
		m.them(Khoi.muc("Đổi nhánh: " + tenMon(doi) + tenNhanh(doi)).mon(nen(Mon2.duLieu(doi))).nut(new Nut("nang:" + doi + ":" + tay, doiDuoc ? "Đổi" : "Chưa đủ", !doiDuoc)));
		m.them(Khoi.dong(chiSo(o, Mon2.duLieu(doi))));
		gia.forEach(c -> veCan(m, c));
	}

	private static void veDich(Man m, JsonObject cu, int bacCu, String den, int ke, String tay, boolean du) {
		JsonObject o = Mon2.duLieu(den);
		if (o == null) {
			m.them(Khoi.dong("Món bậc " + soBac(ke) + tenNhanh(den) + " chưa có ở lò.").mau("gray"));
			return;
		}
		m.them(Khoi.the("Bậc " + soBac(ke) + " " + tenBac(ke) + ": " + tenMon(den) + tenNhanh(den)).mon(nen(o)).nut(new Nut("nang:" + den + ":" + tay, du ? "Rèn" : "Chưa đủ", !du)));
		m.them(Khoi.dong(chiSo(cu, o)));
		if (LoRen.chiu(LoRen.bac(ke)) < 1) m.them(Khoi.dong("Bớt đòn phải chịu: " + botDon(bacCu) + " → " + botDon(ke)));
		List<String> co = tenDong(cu), them = new ArrayList<>(tenDong(o));
		them.removeAll(co);
		if (!them.isEmpty()) m.them(Khoi.dong("Thêm nết mới: " + String.join(", ", them)).mau("aqua"));
	}

	private static void veCan(Man m, LoRen.Can c) {
		m.them(Khoi.thanh(c.ten() + " " + Math.min(c.co(), c.can()) + "/" + c.can(), (double) c.co() / c.can()).mau(c.du() ? "green" : "red"));
		if (!c.du() && !c.oDau().isEmpty()) m.them(Khoi.dong("Kiếm ở đâu: " + c.oDau()).mau("gray"));
	}

	static void veNhan(Man m, Predicate<String> daPhat, ToLongFunction<String> so) {
		List<LoRen.Can> gia = LoRen.canGia(LoRen.giaBacMot(true), so);
		boolean du = !gia.isEmpty() && gia.stream().allMatch(LoRen.Can::du);
		String tra = String.join(", ", gia.stream().map(c -> c.can() + " " + c.ten()).toList());
		m.them(Khoi.dong("Mỗi vai cho một món bậc I không lấy gì. " + (gia.isEmpty() ? "" : "Làm mất thì trả " + tra + " để nhận lại.")));
		m.them(Khoi.dong("Rèn tiếp chính món ấy tới bậc XII.").mau("gray"));
		// số đang có nằm trong mã nút: nhận lại xong thì mã đổi, nên bấm đúp không trừ hai lần
		String con = String.join("_", gia.stream().map(c -> String.valueOf(c.co())).toList());
		int dem = 0;
		for (String ma : Kho2.tatCa("vukhi").keySet()) {
			if (LoRen.bacCay(ma) != 1) continue;
			dem++;
			String vai = LoRen.vaiCay(ma);
			boolean roi = daPhat.test(vai);
			JsonObject v = Kho2.mot("vai", vai);
			m.them(Khoi.muc((v == null ? vai : Json2.chu(v, "ten", vai)) + ": " + tenMon(ma)).mon(nen(Mon2.duLieu(ma))).nut(new Nut("nhan:" + vai + ":" + (roi ? con : LAN_DAU), !roi ? "Nhận" : du ? "Nhận lại" : "Đã nhận", roi && !du)));
		}
		if (dem == 0) m.them(Khoi.dong("Lò chưa có món nào để phát.").mau("gray"));
		else gia.forEach(c -> m.them(Khoi.dong(c.ten() + " đang có: " + c.co() + (c.du() || c.oDau().isEmpty() ? "" : ". Kiếm ở đâu: " + c.oDau())).mau("gray")));
	}

	static void veDoNghe(Man m, int trang, ToLongFunction<String> so) {
		List<String> ds = LoRen.doNghe();
		ds.removeIf(x -> !Bat.co(LoRen.congTac(x)));
		if (ds.isEmpty()) {
			m.them(Khoi.dong("Lò chưa có đồ nghề nào để rèn.").mau("gray"));
			return;
		}
		// số Tro Canh còn lại nằm trong mã nút: rèn xong thì mã đổi, nên bấm đúp không trừ hai lần
		long con = so.applyAsLong("nl.tro_canh");
		int tu = Math.max(0, Math.min(trang, (ds.size() - 1) / MOI_TRANG)) * MOI_TRANG, den = Math.min(ds.size(), tu + MOI_TRANG);
		for (String ma : ds.subList(tu, den)) {
			JsonObject o = Mon2.duLieu(ma);
			int n = LoRen.bacCua(ma);
			Map<String, Long> gia = LoRen.giaDoNghe(n);
			List<LoRen.Can> can = LoRen.canGia(gia, so);
			boolean du = !can.isEmpty() && can.stream().allMatch(LoRen.Can::du);
			m.them(Khoi.the(tenMon(ma) + ", bậc " + soBac(n)).mon(nen(o)).nut(new Nut("ren:" + ma + ":" + con, can.isEmpty() ? "Chưa mở" : du ? "Rèn" : "Chưa đủ", !du)));
			List<String> moTa = Json2.dsChu(o, "mo_ta");
			if (!moTa.isEmpty()) m.them(Khoi.dong(moTa.getFirst()).mau("gray"));
			if (!can.isEmpty()) m.them(Khoi.dong("Cần: " + String.join(", ", can.stream().map(c -> c.ten() + " " + Math.min(c.co(), c.can()) + "/" + c.can()).toList())).mau(du ? "green" : "red"));
			for (LoRen.Can c : can) if (!c.du()) m.them(Khoi.dong("Thiếu " + c.ten() + ": " + c.oDau()).mau("gray"));
		}
		int t = tu / MOI_TRANG;
		if (t > 0) m.nut("muc:do:" + (t - 1), "Đồ nghề, trang trước");
		if (den < ds.size()) m.nut("muc:do:" + (t + 1), "Đồ nghề, trang sau");
	}

	// ---- chữ ----

	static String soBac(int n) {
		return n > 0 && n < LA_MA.length ? LA_MA[n] : "?";
	}

	static String tenBac(int n) {
		JsonObject b = LoRen.bac(n);
		return b == null ? "" : Json2.chu(b, "ten", "");
	}

	static String tenMon(String ma) {
		JsonObject o = Mon2.duLieu(ma);
		return o == null ? ma : Json2.chu(o, "ten", ma);
	}

	/** " (nhánh Lời Thề)" theo tên nhánh của vai; món không rẽ nhánh thì rỗng. */
	static String tenNhanh(String ma) {
		String n = LoRen.nhanhCay(ma);
		if (n.isEmpty()) return "";
		JsonObject v = Kho2.mot("vai", LoRen.vaiCay(ma));
		return " (nhánh " + (v != null && v.get("nhanh") instanceof JsonObject t ? Json2.chu(t, n, n.toUpperCase()) : n.toUpperCase()) + ")";
	}

	private static String nen(JsonObject o) {
		return "minecraft:" + Json2.chu(o, "nen", "iron_sword");
	}

	private static List<String> tenDong(JsonObject o) {
		return Json2.ds(o, "dong").stream().map(x -> {
			String ma = Json2.chu(x, "ma", "");
			JsonObject d = Kho2.mot("dong", ma);
			return d == null ? ma : Json2.chu(d, "ten", ma);
		}).toList();
	}

	/** Chỉ số trước và sau; cùng một món thì chỉ in một số. Cung, nỏ: sát thương là của một phát căng đủ. */
	static String chiSo(JsonObject cu, JsonObject moi) {
		List<String> ra = new ArrayList<>();
		String[][] cot = {{"danh", "Sát thương"}, {"toc", "Tốc đánh"}, {"tam", "Tầm với thêm"}, {"giap", "Giáp thêm"}};
		boolean ban = ChayDong.nenBan(Json2.chu(moi, "nen", ""));
		for (String[] c : cot) {
			if (ban && c[0].equals("toc")) continue; // cung, nỏ bắn nhanh chậm theo tay kéo, không theo số này
			double x = Json2.so(cu, c[0], 0), y = Json2.so(moi, c[0], 0);
			if (x != 0 || y != 0) ra.add(c[1] + " " + (x == y ? so(x) : so(x) + " → " + so(y)));
		}
		return String.join(" · ", ra);
	}

	static String botDon(int bac) {
		return Math.round((1 - LoRen.chiu(LoRen.bac(bac))) * 100) + " %";
	}

	/** Số kiểu Việt, tối đa hai số lẻ: 10.2 thành "10,2". */
	static String so(double v) {
		return java.math.BigDecimal.valueOf(Math.round(v * 100), 2).stripTrailingZeros().toPlainString().replace('.', ',');
	}
}
