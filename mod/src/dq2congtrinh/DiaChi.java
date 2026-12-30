package dq2congtrinh;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Qua2;
import dq2nen.So2;
import dq2nen.Vung;
import dq2nen.loi.Json2;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

/**
 * Sổ Địa Chí của từng người: mỗi vùng đã tìm ra mấy nơi, đọc lại chuyện cũ, thưởng theo mốc.
 * Hồ sơ: diachi.&lt;mã&gt; = 1 khi đã tìm ra; diachi.v.&lt;vùng&gt; = số mốc của vùng đã nhận.
 */
public final class DiaChi implements Goi2 {
	static final String KHOA = "diachi.", KHOA_MOC = "diachi.v.";
	/** Mốc phần trăm của một vùng và quà của từng mốc. */
	static final int[] MOC = {10, 25, 50, 75, 100};
	static final String[] QUA = {"tro_canh", "dong_an", "than_hon", "manh_thien_dang", "sap_rang_dong"};
	static final int[] SO_QUA = {60, 10, 10, 4, 3};
	private static final int MOI_TRANG = 12;

	/** Trang đang xem của từng người: vùng (rỗng là trang tổng) và số trang. */
	private record Xem(String vung, int trang) {}

	private static final Map<UUID, Xem> XEM = new HashMap<>();

	@Override
	public void dangKy() {
		So2.trang("diachi", "Khám phá", "Sổ Địa Chí", "minecraft:filled_map", () -> Bat.co(ChiMuc.CONG_TAC), DiaChi::ve, DiaChi::bam);
		Nhip2.RA.add(p -> XEM.remove(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> XEM.clear());
	}

	// ---- tính toán thuần ----

	/** Mã công trình theo vùng, vùng xếp như Vung.TAT; bỏ tệp còn nháp vì chưa có ngoài thế giới. */
	static Map<String, List<String>> theoVung(Map<String, JsonObject> congTrinh) {
		Map<String, List<String>> ra = new LinkedHashMap<>();
		for (String v : Vung.TAT) ra.put(v, new ArrayList<>());
		congTrinh.forEach((ma, o) -> {
			List<String> ds = ra.get(Json2.chu(o, "vung", ""));
			if (ds != null && !Json2.co(o, "nhap", false)) ds.add(ma);
		});
		ra.values().removeIf(List::isEmpty);
		return ra;
	}

	/** Phải tìm ra bao nhiêu nơi trong tong nơi thì đạt phanTram, làm tròn lên. */
	static int can(int phanTram, int tong) {
		return (phanTram * tong + 99) / 100;
	}

	/** Đã đạt mấy mốc (0 tới 5); vùng chưa có công trình thì 0. */
	static int soMoc(int tim, int tong) {
		int n = 0;
		while (tong > 0 && n < MOC.length && tim >= can(MOC[n], tong)) n++;
		return n;
	}

	/** Thứ tự các mốc được nhận lúc này khi đã nhận daNhan mốc; bản sau thêm công trình làm tỉ lệ tụt cũng không trao lại. */
	static List<Integer> mocMoi(long daNhan, int tim, int tong) {
		List<Integer> ra = new ArrayList<>();
		for (int i = (int) Math.max(0, Math.min(MOC.length, daNhan)); i < soMoc(tim, tong); i++) ra.add(i);
		return ra;
	}

	/** Rút câu chuyện còn tối đa dai ký tự: ưu tiên dừng ở cuối câu, không được thì dừng ở khoảng trắng. */
	static String ngan(String su, int dai) {
		if (su.length() <= dai) return su;
		int cau = Math.max(su.lastIndexOf(". ", dai - 1), Math.max(su.lastIndexOf("! ", dai - 1), su.lastIndexOf("? ", dai - 1)));
		if (cau >= dai / 3) return su.substring(0, cau + 1);
		int trang = su.lastIndexOf(' ', dai - 3);
		return su.substring(0, trang > 0 ? trang : dai - 3) + "...";
	}

	// ---- tìm ra ----

	/** Người này đang đứng trong công trình ma. Đã tìm ra từ trước thì không làm gì. quay: khuôn ở đây xoay mấy lần 90 độ; dau: người đầu tiên của cả server. */
	static void timRa(ServerPlayer p, String ma, int quay, boolean dau) {
		JsonObject o = Kho2.mot("congtrinh", ma);
		if (o == null || HoSo.docSo(p, KHOA + ma) > 0) return;
		HoSo.ghiSo(p, KHOA + ma, 1); // ghi trước khi trao: có lỗi giữa chừng thì thiếu một phần quà, không bao giờ trao hai lần
		String ten = Json2.chu(o, "ten", ma), vung = Json2.chu(o, "vung", "");
		Chu.nhanh(p, ten, ChatFormatting.GOLD);
		Chu.chat(p, "Bạn vừa tìm ra " + ten + " ở " + Vung.ten(vung) + ".", ChatFormatting.GOLD);
		Chu.chat(p, ngan(ViecCT.xoay(Json2.chu(o, "su", ""), quay), 150), ChatFormatting.GRAY);
		if (dau) Chu.chat(p, "Chưa ai tới đây trước bạn. Sổ Địa Chí ghi tên bạn ở trang này.", ChatFormatting.YELLOW);
		Qua2.trao(p, "nl:dau_dia_chi", 1, ten);
		traoMoc(p, vung);
	}

	private static void traoMoc(ServerPlayer p, String vung) {
		List<String> ds = theoVung(Kho2.tatCa("congtrinh")).getOrDefault(vung, List.of());
		int tim = daTim(p, ds);
		for (int i : mocMoi(HoSo.docSo(p, KHOA_MOC + vung), tim, ds.size())) {
			HoSo.ghiSo(p, KHOA_MOC + vung, i + 1);
			Qua2.trao(p, "nl:" + QUA[i], SO_QUA[i], "tìm ra " + can(MOC[i], ds.size()) + " nơi ở " + Vung.ten(vung));
		}
	}

	private static int daTim(ServerPlayer p, List<String> ds) {
		return (int) ds.stream().filter(ma -> HoSo.docSo(p, KHOA + ma) > 0).count();
	}

	// ---- trang ----

	private static void bam(ServerPlayer p, String nut) {
		String[] x = nut.split(":");
		if (nut.equals("tong")) XEM.remove(p.getUUID());
		else if (x.length == 3 && x[0].equals("vung") && Vung.TAT.contains(x[1]) && x[2].matches("\\d{1,3}")) XEM.put(p.getUUID(), new Xem(x[1], Integer.parseInt(x[2])));
		else return;
		So2.moTrang(p, "diachi");
	}

	private static void ve(ServerPlayer p, Man m) {
		Map<String, List<String>> vung = theoVung(Kho2.tatCa("congtrinh"));
		Xem x = XEM.get(p.getUUID());
		if (x != null && vung.containsKey(x.vung)) veVung(p, m, x, vung.get(x.vung));
		else veTong(p, m, vung);
	}

	private static void veTong(ServerPlayer p, Man m, Map<String, List<String>> vung) {
		int tong = vung.values().stream().mapToInt(List::size).sum(), tim = vung.values().stream().mapToInt(ds -> daTim(p, ds)).sum();
		if (tong == 0) {
			m.them(Khoi.dong("Miền Thắp Đêm chưa có công trình nào."));
			return;
		}
		m.them(Khoi.dong("Bạn đã tìm ra " + tim + " trên " + tong + " công trình ở Miền Thắp Đêm. Bước vào trong là được ghi, mỗi nơi mới cho 1 " + NguyenLieu.ten("dau_dia_chi") + "."));
		vung.forEach((v, ds) -> {
			int n = daTim(p, ds);
			m.them(Khoi.thanh(Vung.ten(v) + ": " + n + " trên " + ds.size(), (double) n / ds.size()).mau(n == ds.size() ? "gold" : n > 0 ? "green" : "gray").nut("vung:" + v + ":0", "Xem"));
		});
	}

	private static void veVung(ServerPlayer p, Man m, Xem x, List<String> ds) {
		List<String> co = ds.stream().filter(ma -> HoSo.docSo(p, KHOA + ma) > 0).toList();
		m.them(Khoi.thanh(Vung.ten(x.vung) + ": " + co.size() + " trên " + ds.size(), (double) co.size() / ds.size()).mau("gold"));
		int nhan = (int) Math.max(0, Math.min(MOC.length, HoSo.docSo(p, KHOA_MOC + x.vung)));
		m.them(Khoi.dong(nhan == MOC.length ? "Bạn đã nhận đủ năm mốc thưởng của vùng này."
			: "Mốc kế: tìm ra " + can(MOC[nhan], ds.size()) + " nơi, nhận " + SO_QUA[nhan] + " " + NguyenLieu.ten(QUA[nhan]) + ".").mau("aqua"));
		int tu = Math.min(x.trang * MOI_TRANG, Math.max(0, (co.size() - 1) / MOI_TRANG * MOI_TRANG));
		boolean trongMien = p.level().dimension().identifier().toString().equals(ChiMuc.MIEN);
		for (String ma : co.subList(tu, Math.min(co.size(), tu + MOI_TRANG))) {
			JsonObject o = Kho2.mot("congtrinh", ma);
			if (o == null) continue;
			m.them(Khoi.the(Json2.chu(o, "ten", ma) + " (" + tenKieu(Json2.chu(o, "kieu", "")) + ")").mau("gold"));
			m.them(Khoi.dong(Json2.chu(o, "su", "")).mau("gray"));
			String ghi = ChiMuc.nhanhSo("dau").get(ma) instanceof JsonObject d ? "Người tìm ra trước nhất: " + Json2.chu(d, "ai", "") + "." : "";
			JsonObject gan = trongMien ? ChiMuc.ganNhat(ChiMuc.nhanhSo("noi"), ChiMuc.MIEN, p.getBlockX(), p.getBlockZ(), Double.MAX_VALUE, ma::equals) : null;
			if (gan != null) ghi += " Chỗ gần bạn nhất: x " + Json2.nguyen(gan, "x", 0) + ", z " + Json2.nguyen(gan, "z", 0) + ".";
			if (!ghi.isBlank()) m.them(Khoi.dong(ghi.strip()));
		}
		Map<String, Integer> con = new LinkedHashMap<>();
		for (String ma : ds) if (!co.contains(ma) && Kho2.mot("congtrinh", ma) instanceof JsonObject o) con.merge(tenKieu(Json2.chu(o, "kieu", "")), 1, Integer::sum);
		if (!con.isEmpty()) m.them(Khoi.dong("Chưa tìm ra: " + String.join(", ", con.entrySet().stream().map(e -> e.getValue() + " " + e.getKey()).toList()) + "."));
		int trang = tu / MOI_TRANG;
		if (trang > 0) m.nut("vung:" + x.vung + ":" + (trang - 1), "Trang trước");
		if (tu + MOI_TRANG < co.size()) m.nut("vung:" + x.vung + ":" + (trang + 1), "Trang sau");
		m.nut("tong", "Mọi vùng");
	}

	static String tenKieu(String kieu) {
		return switch (kieu) {
			case "san_boss" -> "sân đấu boss";
			case "o_quai" -> "ổ quái";
			case "di_tich" -> "di tích câu đố";
			case "hiem" -> "chốn hiểm";
			case "lang" -> "làng nghỉ";
			case "bia" -> "bia chữ";
			default -> "phế tích";
		};
	}
}
