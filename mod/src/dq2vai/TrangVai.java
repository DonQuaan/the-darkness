package dq2vai;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Nhip2;
import dq2nen.So2;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.Man;
import dqchung.Nut;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerPlayer;

/**
 * Trang "Vai" trong Sổ Thắp Đêm (nhóm Bản thân): danh sách vai theo nhóm, gợi ý vai đội đang thiếu, và màn xem kỹ từng vai
 * kèm tinh thông, vai phụ. Chữ về vai đọc từ dq2/vai; chỉ độ khó tay là bảng ở đây.
 */
public final class TrangVai implements Goi2 {
	static final String TRANG = "vai";
	/** Người trong tầm này được tính là đội khi gợi ý vai. */
	private static final double TAM_GOI_Y = 48;
	static final List<String> NHOM = List.of("Tiền tuyến", "Đánh chính", "Phụ trợ");
	private static final Map<String, String> DO_KHO = Map.ofEntries(Map.entry("hiep_si", "vừa"), Map.entry("thiet_ve", "dễ"),
		Map.entry("cuong_chien", "vừa"), Map.entry("thuong_ky", "khó"), Map.entry("anh_sat", "khó"), Map.entry("tien_thu", "dễ"),
		Map.entry("hoa_khi_su", "vừa"), Map.entry("chu_su", "khó"), Map.entry("te_tu", "dễ"), Map.entry("trong_tran", "vừa"),
		Map.entry("ngu_linh_su", "dễ"), Map.entry("phong_an_su", "khó"));

	/** Một việc đội cần có người làm, nhận ra vai làm được việc ấy từ dữ liệu. */
	private record Can(String viec, Predicate<JsonObject> lam) {}

	private static final List<Can> CAN = List.of(
		new Can("người đỡ đòn", v -> Json2.so(v, "chiu", 1) <= 0.9),
		new Can("người đánh chính", v -> Json2.chu(v, "nhom", "").startsWith("công") && Json2.so(v, "gay", 1) >= 1.1),
		new Can("người hồi máu", v -> Json2.chu(v, "nhom", "").contains("hồi")),
		new Can("người tiếp sức hoặc khống chế", v -> loaiNhom(Json2.chu(v, "nhom", "")).equals("Phụ trợ")));

	/** Vai đang xem kỹ của từng người; không có thì đang ở danh sách. */
	private static final Map<UUID, String> XEM = new HashMap<>();

	@Override
	public void dangKy() {
		So2.trang(TRANG, "Bản thân", "Vai", "minecraft:iron_sword", () -> Bat.co("vai"), TrangVai::ve, TrangVai::bam);
		Nhip2.RA.add(p -> XEM.remove(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> XEM.clear());
	}

	// ---- phần tính, không đụng game ----

	/** Nhóm lớn của một vai theo chữ "nhom" trong dữ liệu. */
	static String loaiNhom(String nhom) {
		if (nhom.contains("thủ")) return NHOM.get(0);
		return nhom.startsWith("phụ trợ") ? NHOM.get(2) : NHOM.get(1);
	}

	static String doKho(String ma) {
		return DO_KHO.getOrDefault(ma, "vừa");
	}

	/** Một dòng: hai nhánh và phím của từng chiêu, đọc từ tệp vai. */
	static String dongPhim(JsonObject v) {
		StringBuilder s = new StringBuilder();
		JsonObject nhanh = v.get("nhanh") instanceof JsonObject n ? n : new JsonObject();
		s.append("Hai nhánh: ").append(Json2.chu(nhanh, "a", "A")).append(" và ").append(Json2.chu(nhanh, "b", "B")).append('.');
		JsonObject a = ChieuVai.chieu(v, "a"), b = ChieuVai.chieu(v, "b");
		if (a != null) s.append(" Đứng bấm F: ").append(Json2.chu(a, "ten", "")).append('.');
		if (b != null) s.append(" Ngồi bấm F: ").append(Json2.chu(b, "ten", "")).append('.');
		return s.append(" Vạch đầy (vũ khí từ bậc ").append(ChieuVai.laMa(SoVai.BAC_TUYET_KY)).append("), ngước lên bấm F: ")
			.append(ChieuVai.tenTuyetKy(v)).append('.').toString();
	}

	/** Phần bù khi đi một mình theo "mot_minh" của tệp vai; rỗng khi vai không khai (phần bù nếu có đã nằm trong câu nội tại). */
	static String dongMotMinh(JsonObject v) {
		if (!(v.get("mot_minh") instanceof JsonObject m)) return "";
		long danh = Math.round((Json2.so(m, "gay", 1) - 1) * 100), chiu = Math.round((1 - Json2.so(m, "chiu", 1)) * 100);
		List<String> y = new ArrayList<>();
		if (danh > 0) y.add("đánh mạnh hơn " + danh + " %");
		if (chiu > 0) y.add("chịu đòn nhẹ hơn " + chiu + " %");
		return y.isEmpty() ? "" : "Đi một mình (không ai trong 48 khối) thì " + String.join(" và ", y) + ".";
	}

	/** Tối đa hai việc đội đang không ai làm, mỗi việc kèm tên tối đa ba vai đang mở làm được. */
	static List<String> thieu(Collection<JsonObject> doi, Collection<JsonObject> dangMo) {
		List<String> ra = new ArrayList<>();
		for (Can c : CAN) {
			if (ra.size() >= 2 || doi.stream().anyMatch(c.lam)) continue;
			List<String> ten = dangMo.stream().filter(c.lam).limit(3).map(v -> Json2.chu(v, "ten", "")).toList();
			if (!ten.isEmpty()) ra.add("Đội đang thiếu " + c.viec + ". Thử: " + String.join(", ", ten) + ".");
		}
		return ra;
	}

	// ---- phần đụng game ----

	private static List<String> vaiMo() {
		return Kho2.tatCa("vai").keySet().stream().filter(DqVai::mo).toList();
	}

	private static void ve(ServerPlayer p, Man m) {
		String xem = XEM.getOrDefault(p.getUUID(), "");
		if (!xem.isEmpty() && DqVai.mo(xem)) chiTiet(p, m, xem);
		else danhSach(p, m);
	}

	private static void bam(ServerPlayer p, String nut) {
		if (nut.startsWith("nhan:")) DqVai.nhan(p, nut.substring(5));
		else if (nut.equals("thoi")) DqVai.nhan(p, "");
		else if (nut.startsWith("xem:")) XEM.put(p.getUUID(), nut.substring(4));
		else if (nut.equals("ds")) XEM.remove(p.getUUID());
		else if (nut.startsWith("phu:")) TinhThong.chonPhu(p, nut.substring(4));
		else if (nut.equals("bophu")) TinhThong.chonPhu(p, "");
		else if (nut.startsWith("hd:") && So2.moTrang(p, "hd." + nut.substring(3))) return;
		So2.moTrang(p, TRANG);
	}

	private static void chuaDoiDuoc(ServerPlayer p, Man m) {
		if (Guc.dangGuc(p)) {
			m.them(Khoi.dong("Bạn đang gục nên chưa đổi vai được. Đợi bạn bè tới đỡ dậy.").mau("yellow"));
			return;
		}
		int cho = DqVai.choDoi(p);
		if (cho > 0) m.them(Khoi.dong("Chưa đổi vai được: bạn vừa giao chiến. Không đánh nhau thêm " + ChieuVai.giay(cho) + " giây rồi bấm lại.").mau("yellow"));
	}

	private static void danhSach(ServerPlayer p, Man m) {
		String chinh = DqVai.ma(p);
		if (chinh.isEmpty()) {
			m.them(Khoi.dong("Bạn chưa theo vai nào. Vai có hiệu lực khi tay chính cầm vũ khí của vai ấy."));
		} else {
			String phu = TinhThong.phu(p, chinh);
			m.them(Khoi.dong("Bạn đang theo vai " + DqVai.ten(chinh) + ", tinh thông nấc " + TinhThong.nac(p, chinh) + "/" + TinhThong.NAC_CAO_NHAT
				+ (phu.isEmpty() ? "." : ", vai phụ " + DqVai.ten(phu) + ".")).mau("gold"));
		}
		chuaDoiDuoc(p, m);
		List<String> ds = vaiMo();
		goiY(p, m, ds);
		if (ds.isEmpty()) m.them(Khoi.dong("Chưa có vai nào mở."));
		for (String nhom : NHOM) {
			List<String> trong = ds.stream().filter(v -> loaiNhom(Json2.chu(Kho2.mot("vai", v), "nhom", "")).equals(nhom)).toList();
			if (trong.isEmpty()) continue;
			m.them(Khoi.muc(nhom).mau("aqua"));
			for (String ma : trong) the(m, ma, ma.equals(chinh));
		}
		if (!chinh.isEmpty()) m.nut("thoi", "Thôi vai");
	}

	/** Một thẻ vai trong danh sách; chỉ đọc dữ liệu. */
	static void the(Man m, String ma, boolean dangTheo) {
		JsonObject v = Kho2.mot("vai", ma);
		Khoi the = Khoi.the(DqVai.ten(ma) + " (độ khó tay: " + doKho(ma) + ")").mon(HuongDan.bieuTuong(ma));
		if (dangTheo) the.mau("gold");
		m.them(the.nut(new Nut("nhan:" + ma, dangTheo ? "Đang theo" : "Nhận vai", dangTheo)).nut("xem:" + ma, "Xem kỹ"));
		m.them(Khoi.dong(Json2.chu(v, "y", "")));
		m.them(Khoi.dong(dongPhim(v)).mau("gray"));
	}

	private static void goiY(ServerPlayer p, Man m, List<String> ds) {
		List<ServerPlayer> gan = new ArrayList<>();
		for (ServerPlayer q : p.level().players()) {
			if (q.isAlive() && !q.isSpectator() && q.distanceToSqr(p) <= TAM_GOI_Y * TAM_GOI_Y) gan.add(q);
		}
		if (gan.stream().allMatch(q -> q == p)) return;
		List<JsonObject> doi = new ArrayList<>();
		for (ServerPlayer q : gan) {
			JsonObject v = Kho2.mot("vai", DqVai.ma(q));
			if (v != null) doi.add(v);
		}
		for (String dong : thieu(doi, ds.stream().map(v -> Kho2.mot("vai", v)).toList())) m.them(Khoi.dong(dong).mau("green"));
	}

	private static void chiTiet(ServerPlayer p, Man m, String ma) {
		JsonObject v = Kho2.mot("vai", ma);
		String chinh = DqVai.ma(p);
		m.them(Khoi.the(DqVai.ten(ma) + ": " + Json2.chu(v, "nhom", "") + " (độ khó tay: " + doKho(ma) + ")").mau("gold").mon(HuongDan.bieuTuong(ma)));
		m.them(Khoi.dong(Json2.chu(v, "y", "")));
		chuaDoiDuoc(p, m);
		if (v.get("noi_tai") instanceof JsonObject n) m.them(Khoi.dong("Nội tại " + Json2.chu(n, "ten", "") + ": " + Json2.chu(n, "mo_ta", "")));
		String motMinh = dongMotMinh(v);
		if (!motMinh.isEmpty()) m.them(Khoi.dong(motMinh));
		for (String nhanh : List.of("a", "b")) {
			JsonObject c = ChieuVai.chieu(v, nhanh);
			if (c != null) m.them(Khoi.dong((nhanh.equals("a") ? "Đứng bấm F, " : "Ngồi bấm F, ") + Json2.chu(c, "ten", "") + " (hồi "
				+ ChieuVai.giay(Json2.nguyen(c, "hoi", 0)) + " giây): " + Json2.chu(c, "mo_ta", "")).mau("green"));
		}
		if (v.get("tuyet_ky") instanceof JsonObject t) m.them(Khoi.dong("Vũ khí từ bậc " + ChieuVai.laMa(SoVai.BAC_TUYET_KY) + ", vạch đầy, đang đứng, "
			+ "ngước lên quá 60 độ rồi bấm F, " + Json2.chu(t, "ten", "") + ": " + Json2.chu(t, "mo_ta", "")).mau("light_purple"));
		m.them(Khoi.dong("Đã đổi phím đổi tay thì gõ /vai chieu 1, /vai chieu 2 hoặc /vai chieu cuoi.").mau("gray"));
		tinhThong(p, m, v, ma);
		vaiPhu(p, m, ma, chinh);
		m.nut(new Nut("nhan:" + ma, ma.equals(chinh) ? "Đang theo" : "Nhận vai", ma.equals(chinh)));
		if (Bat.co(HuongDan.CONG_TAC)) m.nut("hd:" + ma, "Cây vũ khí và mẹo");
		m.nut("ds", "Danh sách vai");
	}

	private static void tinhThong(ServerPlayer p, Man m, JsonObject v, String ma) {
		long[] moc = TinhThong.so().moc();
		long diem = TinhThong.diem(p, ma);
		int nac = TinhThong.nac(diem, moc);
		if (nac < TinhThong.NAC_CAO_NHAT) {
			long tu = nac == 0 ? 0 : moc[nac - 1], den = moc[nac];
			m.them(Khoi.thanh("Tinh thông nấc " + nac + "/" + TinhThong.NAC_CAO_NHAT + ", còn " + (den - diem) + " điểm lên nấc sau",
				den > tu ? (double) (diem - tu) / (den - tu) : 0));
		} else {
			m.them(Khoi.thanh("Tinh thông đã đầy " + nac + "/" + TinhThong.NAC_CAO_NHAT, 1).mau("gold"));
		}
		if (nac < TinhThong.NAC_CAO_NHAT) {
			m.them(Khoi.dong("Hạ quái khi cầm vũ khí của vai, ra chiêu lúc đang giao chiến và góp công hạ boss đều được điểm cho vai đang theo. "
				+ "Giờ chơi này còn nhận được " + TinhThong.conLai(p) + " điểm.").mau("gray"));
		}
		m.them(Khoi.dong("Mỗi nấc bớt 1 % hồi chiêu, vai này đang bớt " + nac + " %.").mau("gray"));
		List<String> meo = Json2.dsChu(v, "meo"), danhXung = TinhThong.danhXung();
		for (int n = 1; n <= nac; n++) {
			String mo = TinhThong.moNac(n, DqVai.ten(ma), meo, danhXung);
			if (!mo.isEmpty()) m.them(Khoi.dong("Nấc " + n + ". " + mo));
		}
	}

	private static void vaiPhu(ServerPlayer p, Man m, String ma, String chinh) {
		if (chinh.isEmpty() || ma.equals(chinh)) return;
		int can = TinhThong.nacPhu();
		long phanTram = Math.round(TinhThong.tiLePhu() * 100);
		JsonObject v = Kho2.mot("vai", ma);
		m.them(Khoi.dong("Làm vai phụ thì không có chiêu của vai này, chỉ thêm " + phanTram + " % hệ số nền của nó: đòn đánh ra x"
			+ soLe(TinhThong.heNen(Json2.so(v, "gay", 1), TinhThong.tiLePhu())) + ", đòn nhận vào x" + soLe(TinhThong.heNen(Json2.so(v, "chiu", 1), TinhThong.tiLePhu())) + "."));
		if (TinhThong.phu(p, chinh).equals(ma)) m.nut("bophu", "Bỏ vai phụ");
		else if (TinhThong.nac(p, chinh) >= can) m.nut("phu:" + ma, "Chọn làm vai phụ");
		else m.them(Khoi.dong("Cần tinh thông " + DqVai.ten(chinh) + " nấc " + can + " mới chọn được vai phụ.").mau("gray"));
	}

	private static String soLe(double x) {
		return String.valueOf(Math.round(x * 100) / 100.0).replace('.', ',');
	}
}
