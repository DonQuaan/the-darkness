package dq2vai;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.So2;
import dq2nen.Vung;
import dq2nen.loi.Json2;
import dqchung.Khoi;
import dqchung.Man;
import dqchung.Nut;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Di Thư Người Thắp Đèn: mỗi vai một trang trong Sổ Thắp Đêm, chữ sinh ra từ dữ liệu (vai, vukhi, bac, dong, boss, bảng nguyên liệu).
 * Mục nào dữ liệu còn nháp hoặc chưa có thì bỏ qua. Phần dựng chữ (trang) không đụng game nên thử được ngoài game.
 */
public final class HuongDan implements Goi2 {
	static final String CONG_TAC = "hd";
	static final String NHOM = "Di Thư Người Thắp Đèn";
	static final int DOC_MOI_TRANG = 8;
	private static final String GIOI = "gioi";
	/** Mục đang xem của từng người, dạng "vai|mục"; sang trang vai khác thì về mục đầu. */
	private static final Map<UUID, String> MUC = new HashMap<>();

	@Override
	public void dangKy() {
		Kho2.tatCa("vai").keySet().forEach(vai -> So2.trang("hd." + vai, NHOM, DqVai.ten(vai), bieuTuong(vai), () -> hien(vai),
			(p, m) -> ve(p, vai, m), (p, n) -> bam(p, vai, n)));
		Nhip2.RA.add(p -> MUC.remove(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> MUC.clear());
	}

	// ---- phần đụng game ----

	private static boolean hien(String vai) {
		return Bat.co(CONG_TAC) && DqVai.mo(vai) && sanSang(Kho2.mot("vai", vai));
	}

	private static void ve(ServerPlayer p, String vai, Man m) {
		String[] x = MUC.getOrDefault(p.getUUID(), "").split("\\|", 2);
		try {
			trang(m, vai, x.length == 2 && x[0].equals(vai) ? x[1] : GIOI);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] trang huong dan cua vai {} loi", vai, e);
			m.them(Khoi.dong("Trang này đang chép dở, bạn quay lại sau nhé."));
		}
	}

	private static void bam(ServerPlayer p, String vai, String nut) {
		if (nut.startsWith("muc:")) {
			MUC.put(p.getUUID(), vai + "|" + nut.substring(4));
			So2.moTrang(p, "hd." + vai);
		} else if (nut.equals("lo") && !So2.moTrang(p, "bac")) {
			Chu.nhanh(p, "Lò Rèn chưa mở trên thế giới này.", ChatFormatting.YELLOW);
		}
	}

	// ---- phần dựng chữ ----

	static boolean sanSang(@Nullable JsonObject o) {
		return o != null && !Json2.co(o, "nhap", false);
	}

	/** Các mục có nội dung của một vai: mã mục và chữ trên nút. */
	static Map<String, String> cacMuc(String vai) {
		Map<String, String> ra = new LinkedHashMap<>();
		JsonObject v = Kho2.mot("vai", vai);
		if (v == null) return ra;
		ra.put(GIOI, "Vai làm gì");
		if (coBac(1)) ra.put("cay:0", "Cây bậc I tới VI");
		if (coBac(7)) ra.put("cay:1", "Cây bậc VII tới XII");
		if (!Json2.ds(v, "loi_dung").isEmpty() || !Json2.dsChu(v, "meo").isEmpty()) ra.put("loi", "Lối dựng và mẹo");
		int so = docBan(vai).size();
		for (int t = 0; t * DOC_MOI_TRANG < so; t++) ra.put("doc:" + t, so > DOC_MOI_TRANG ? "Độc bản " + (t + 1) : "Độc bản");
		return ra;
	}

	/** Dựng một mục của trang vai vào màn trống, kèm nút chuyển mục. Mục lạ thì về mục đầu. */
	static void trang(Man m, String vai, String muc) {
		JsonObject v = Kho2.mot("vai", vai);
		if (v == null) {
			m.them(Khoi.dong("Chưa có gì để chép về vai này."));
			return;
		}
		Map<String, String> ds = cacMuc(vai);
		String chon = ds.containsKey(muc) ? muc : GIOI;
		if (chon.startsWith("cay:")) cay(m, vai, v, chon.equals("cay:0") ? 1 : 7);
		else if (chon.startsWith("doc:")) veDocBan(m, vai, Integer.parseInt(chon.substring(4)));
		else if (chon.equals("loi")) loiDung(m, v);
		else gioiThieu(m, vai, v);
		ds.forEach((ma, chu) -> m.nut(new Nut("muc:" + ma, chu, ma.equals(chon))));
		if (chon.startsWith("cay:")) m.nut("lo", "Mở Lò Rèn");
	}

	private static void gioiThieu(Man m, String vai, JsonObject v) {
		String ten = Json2.chu(v, "ten", vai), nhom = Json2.chu(v, "nhom", "");
		m.them(Khoi.the(nhom.isEmpty() ? ten : ten + ": " + nhom).mau("gold").mon(bieuTuong(vai)));
		dong(m, "", Json2.chu(v, "y", ""));
		dong(m, "Tay phụ hợp: ", Json2.chu(v, "tay_phu", ""));
		m.them(Khoi.dong("Nhận vai: gõ /vai " + ten + ". Vai có hiệu lực khi tay chính cầm vũ khí của vai. Muốn đổi vai thì đợi "
			+ DqVai.NGHI_DOI / 20 + " giây không giao chiến."));
		if (v.get("noi_tai") instanceof JsonObject n) {
			m.them(Khoi.the("Nội tại: " + Json2.chu(n, "ten", "")).mau("aqua"));
			dong(m, "", Json2.chu(n, "mo_ta", ""));
		}
		dong(m, "", TrangVai.dongMotMinh(v));
		List<JsonObject> chieu = Json2.ds(v, "chieu");
		for (JsonObject c : chieu) {
			String nhanh = Json2.chu(c, "nhanh", "");
			m.them(Khoi.the("Chiêu " + Json2.chu(c, "ten", "") + " (nhánh " + tenNhanh(v, nhanh) + ")").mau("green"));
			int hoi = Json2.nguyen(c, "hoi", 0);
			m.them(Khoi.dong("Bấm: " + (nhanh.equals("b") ? "ngồi rồi bấm phím đổi tay (F)" : "phím đổi tay (F) khi đang đứng")
				+ (hoi > 0 ? ". Hồi " + ChieuVai.giay(hoi) + " giây." : ".")));
			dong(m, "", Json2.chu(c, "mo_ta", ""));
		}
		if (!chieu.isEmpty()) m.them(Khoi.dong("Trước bậc VII cả hai chiêu chỉ chạy " + Math.round(ChieuVai.CHUA_CHON_NHANH * 100)
			+ " % sức. Từ bậc VII chọn một nhánh: chiêu nhánh ấy đủ sức, chiêu kia tạm khoá tới bậc XII thì dùng trọn cả hai.").mau("gray"));
		if (v.get("tuyet_ky") instanceof JsonObject t) {
			m.them(Khoi.the("Tuyệt kỹ " + Json2.chu(t, "ten", "")).mau("light_purple"));
			m.them(Khoi.dong("Bấm: vạch đầy thì ngước lên trời quá 60 độ rồi bấm F, đang đứng. Có từ bậc " + ChieuVai.laMa(SoVai.BAC_TUYET_KY)
				+ ", đủ sức từ bậc " + ChieuVai.laMa(SoVai.BAC_TUYET_KY_DU) + "."));
			dong(m, "", Json2.chu(t, "mo_ta", ""));
		}
		if (v.get("vach") instanceof JsonObject x) {
			m.them(Khoi.dong("Nạp vạch (đầy là " + so(SoVai.VACH_DAY) + "): đánh trúng được " + so(Json2.so(x, "danh", 0)) + ", bị đánh được "
				+ so(Json2.so(x, "bi_danh", 0)) + "."));
		}
		m.them(Khoi.dong("Bạn đã đổi phím đổi tay thì gõ /vai chieu 1, /vai chieu 2 hoặc /vai chieu cuoi.").mau("gray"));
	}

	private static void cay(Man m, String vai, JsonObject v, int tu) {
		Set<String> nguyenLieu = new LinkedHashSet<>(), donKem = new LinkedHashSet<>();
		for (int n = tu; n < tu + 6; n++) {
			JsonObject bac = bac(n);
			if (bac == null) continue;
			List<JsonObject> mon = monBac(vai, n);
			String dau = "Bậc " + ChieuVai.laMa(n) + " " + Json2.chu(bac, "ten", "");
			List<String> ten = mon.stream().map(o -> Json2.chu(o, "ten", "") + duoiNhanh(v, Json2.chu(o, "nhanh", ""))).toList();
			Khoi the = Khoi.the(ten.isEmpty() ? dau : dau + ": " + String.join(" hoặc ", ten)).mau("gold");
			if (!mon.isEmpty()) the.mon(nen(mon.getFirst()));
			m.them(the);
			String mo = Json2.chu(bac, "mo", "");
			if (!mo.isEmpty()) m.them(Khoi.dong("Mở ra: " + mo + "."));
			for (JsonObject o : mon) {
				String nhanh = Json2.chu(o, "nhanh", "");
				dong(m, mon.size() > 1 && !nhanh.isEmpty() ? "Nhánh " + tenNhanh(v, nhanh) + ": " : "", chiSo(o, donKem));
			}
			String gia = chuGia(bac);
			if (!gia.isEmpty()) m.them(Khoi.dong("Giá: " + gia + "."));
			else if (n == 1) m.them(Khoi.dong("Nhận ở Lò Rèn, mỗi vai một món. Lần đầu không mất gì, làm mất thì trả giá mới nhận lại được."));
			if (bac.get("gia") instanceof JsonObject g) nguyenLieu.addAll(g.keySet());
			if (bac.get("dieu_kien") instanceof JsonObject dk) {
				List<String> can = new ArrayList<>();
				int chung = Json2.nguyen(dk, "vat_chung", 0);
				if (chung > 0) {
					nguyenLieu.add("vat_chung");
					can.add(NguyenLieu.ten("vat_chung") + " " + chung + " (không mất)");
				}
				String hang = Json2.chu(dk, "boss_hang", "");
				if (!hang.isEmpty()) can.add("đã hạ một boss hạng " + hang + (hang.equals("S") ? "" : " trở lên"));
				if (n == 12) can.add("qua trận thử lửa nếu trang Thử lửa đã mở");
				if (!can.isEmpty()) m.them(Khoi.dong("Cần thêm: " + String.join(", ", can) + "."));
			}
		}
		if (!nguyenLieu.isEmpty()) m.them(Khoi.the("Chỗ kiếm nguyên liệu").mau("aqua"));
		JsonObject bang = Kho2.mot("bang", "nguyenlieu");
		for (String ma : nguyenLieu) {
			if (bang != null && bang.get("muc") instanceof JsonObject muc && muc.get(ma) instanceof JsonObject o) {
				dong(m, NguyenLieu.ten(ma) + ": ", Json2.chu(o, "nguon", ""));
			}
		}
		if (!donKem.isEmpty()) m.them(Khoi.the("Đòn kèm trên vũ khí").mau("aqua"));
		for (String ma : donKem) {
			JsonObject d = Kho2.mot("dong", ma);
			dong(m, Json2.chu(d, "ten", ma) + ": ", Json2.chu(d, "mo_ta", ""));
		}
	}

	private static void loiDung(Man m, JsonObject v) {
		for (JsonObject l : Json2.ds(v, "loi_dung")) {
			String nhanh = Json2.chu(l, "nhanh", "");
			m.them(Khoi.the("Lối dựng " + Json2.chu(l, "ten", "") + duoiNhanh(v, nhanh)).mau("green"));
			dong(m, "Trang bị: ", Json2.chu(l, "do", ""));
			dong(m, "Hợp khi: ", Json2.chu(l, "khi", ""));
		}
		List<String> meo = Json2.dsChu(v, "meo");
		if (!meo.isEmpty()) m.them(Khoi.the("Mẹo").mau("gold"));
		for (String s : meo) m.them(Khoi.muc(s));
	}

	private static void veDocBan(Man m, String vai, int trang) {
		List<JsonObject> ds = docBan(vai);
		m.them(Khoi.dong("Độc bản là món riêng của vai, mỗi món có một nguồn và một cách đánh khác."));
		// "chỗ gặp" trong dữ liệu boss chỉ là chuyện kể; cách gọi thật là sân bốn bệ lửa trong miền
		m.them(Khoi.dong("Công trình nằm trong Miền Thắp Đêm (gõ /mien hoặc mở trang Miền Thắp Đêm trong Sổ). Boss ra ở sân bốn bệ lửa cùng vùng với nó, mỗi lần đốt đủ được một con.").mau("gray"));
		int tu = Math.min(trang * DOC_MOI_TRANG, ds.size());
		for (JsonObject o : ds.subList(tu, Math.min(ds.size(), tu + DOC_MOI_TRANG))) {
			m.them(Khoi.the(Json2.chu(o, "ten", "") + ", bậc " + ChieuVai.laMa(Json2.nguyen(o, "bac", 0))).mau("gold").mon(nen(o)));
			dong(m, "", chiSo(o, new LinkedHashSet<>()));
			dong(m, "", String.join(" ", Json2.dsChu(o, "mo_ta")));
			m.them(Khoi.dong(noiRoi(o)).mau("gray"));
		}
	}

	/** Độc bản của vai đã biết chỗ kiếm, bậc thấp đứng trước. */
	static List<JsonObject> docBan(String vai) {
		return Kho2.tatCa("vukhi").values().stream()
			.filter(o -> sanSang(o) && Json2.chu(o, "loai", "").equals("doc") && Json2.chu(o, "vai", "").equals(vai) && !noiRoi(o).isEmpty())
			.sorted(Comparator.comparingInt(o -> Json2.nguyen(o, "bac", 0))).toList();
	}

	/** Câu nói món này kiếm ở đâu, rỗng khi nguồn chưa có hoặc còn nháp. */
	static String noiRoi(JsonObject mon) {
		if (!(mon.get("nguon") instanceof JsonObject n)) return "";
		for (Map.Entry<String, JsonElement> e : n.entrySet()) {
			String ma = e.getValue().getAsString();
			switch (e.getKey()) {
				case "boss" -> {
					JsonObject b = Kho2.mot("boss", ma);
					if (!sanSang(b)) return "";
					// có tệp viết sẵn dấu chấm cuối câu, bỏ đi để khỏi thành hai dấu
					String gap = Json2.chu(b, "noi_gap", "").replaceAll("[\\s.]+$", "");
					return "Rơi từ " + Json2.chu(b, "ten", ma) + ", boss hạng " + Json2.chu(b, "hang", "B") + " vùng " + Vung.ten(Json2.chu(b, "vung", "")) + "."
						+ (gap.isEmpty() ? "" : " Chỗ gặp: " + gap + ".");
				}
				case "quai" -> {
					JsonObject q = Kho2.mot("quai", ma);
					return sanSang(q) ? "Rơi từ quái " + Json2.chu(q, "ten", ma) + "." : "";
				}
				case "congtrinh" -> {
					JsonObject c = congTrinh(ma);
					return c == null ? "" : "Tìm trong công trình " + Json2.chu(c, "ten", ma) + ".";
				}
				case "coche" -> {
					JsonObject c = Kho2.mot("coche", ma);
					return sanSang(c) ? "Kiếm qua hoạt động " + Json2.chu(c, "ten", ma) + "." : "";
				}
				case "raid" -> {
					return "Phần thưởng của raid.";
				}
				case "lo_ren" -> {
					return "Rèn ở Lò Rèn.";
				}
				default -> {
					return "";
				}
			}
		}
		return "";
	}

	/** Công trình theo mã riêng hoặc mã mặt bằng (lấy bản đầu tiên đã xong của mặt bằng ấy). */
	private static @Nullable JsonObject congTrinh(String ma) {
		JsonObject o = Kho2.mot("congtrinh", ma);
		if (sanSang(o)) return o;
		return Kho2.tatCa("congtrinh").values().stream().filter(c -> sanSang(c) && Json2.chu(c, "mat_bang", "").equals(ma)).findFirst().orElse(null);
	}

	// ---- mảnh chữ dùng chung ----

	static @Nullable JsonObject bac(int so) {
		return Kho2.mot("bac", String.format(Locale.ROOT, "b%02d", so));
	}

	private static boolean coBac(int tu) {
		for (int n = tu; n < tu + 6; n++) if (bac(n) != null) return true;
		return false;
	}

	/** Món cây của một bậc: bản thân, hoặc hai bản theo nhánh. */
	private static List<JsonObject> monBac(String vai, int bac) {
		String goc = "cay_" + vai + "_" + String.format(Locale.ROOT, "%02d", bac);
		List<JsonObject> ra = new ArrayList<>();
		for (String duoi : List.of("", "_a", "_b")) {
			JsonObject o = Kho2.mot("vukhi", goc + duoi);
			if (sanSang(o)) ra.add(o);
		}
		return ra;
	}

	/** "Tro Canh 650, Than Hồn 22" theo đúng thứ tự trong tệp bậc; rỗng khi bậc không tốn gì. */
	static String chuGia(JsonObject bac) {
		if (!(bac.get("gia") instanceof JsonObject g)) return "";
		List<String> ra = new ArrayList<>();
		for (String ma : g.keySet()) {
			int n = Json2.nguyen(g, ma, 0);
			if (n > 0) ra.add(NguyenLieu.ten(ma) + " " + n);
		}
		return String.join(", ", ra);
	}

	/** Chỉ số và tên đòn kèm của một món; mã đòn kèm đã kể được gom vào donKem. */
	private static String chiSo(JsonObject mon, Set<String> donKem) {
		List<String> ra = new ArrayList<>();
		String[][] cot = {{"danh", "Sát thương"}, {"toc", "Tốc đánh"}, {"tam", "Tầm với thêm"}, {"giap", "Giáp thêm"}};
		for (String[] c : cot) {
			double x = Json2.so(mon, c[0], 0);
			if (x != 0) ra.add(c[1] + " " + so(x));
		}
		List<String> ten = new ArrayList<>();
		for (JsonObject d : Json2.ds(mon, "dong")) {
			String ma = Json2.chu(d, "ma", "");
			JsonObject tep = Kho2.mot("dong", ma);
			if (!sanSang(tep)) continue;
			donKem.add(ma);
			ten.add(Json2.chu(tep, "ten", ma));
		}
		if (!ten.isEmpty()) ra.add("Đòn kèm: " + String.join(", ", ten));
		return String.join(" · ", ra);
	}

	private static String tenNhanh(JsonObject vai, String nhanh) {
		String macDinh = nhanh.toUpperCase(Locale.ROOT);
		return vai.get("nhanh") instanceof JsonObject n ? Json2.chu(n, nhanh, macDinh) : macDinh;
	}

	/** " (nhánh Lời Thề)"; món hay lối không theo nhánh a, b thì rỗng. */
	private static String duoiNhanh(JsonObject vai, String nhanh) {
		return nhanh.equals("a") || nhanh.equals("b") ? " (nhánh " + tenNhanh(vai, nhanh) + ")" : "";
	}

	/** Thêm một dòng "dau + chu"; chữ rỗng thì không thêm gì. */
	private static void dong(Man m, String dau, String chu) {
		if (!chu.isEmpty()) m.them(Khoi.dong(dau + chu));
	}

	private static String nen(JsonObject mon) {
		return "minecraft:" + Json2.chu(mon, "nen", "iron_sword");
	}

	/** Biểu tượng của vai: món cây bậc thấp nhất đã có, chưa có thì độc bản đầu, chưa có nữa thì quyển sách. */
	static String bieuTuong(String vai) {
		for (int n = 1; n <= 12; n++) {
			List<JsonObject> mon = monBac(vai, n);
			if (!mon.isEmpty()) return nen(mon.getFirst());
		}
		List<JsonObject> doc = docBan(vai);
		return doc.isEmpty() ? "minecraft:book" : nen(doc.getFirst());
	}

	/** Số kiểu Việt, tối đa hai số lẻ: 10.2 thành "10,2". */
	static String so(double v) {
		return java.math.BigDecimal.valueOf(Math.round(v * 100), 2).stripTrailingZeros().toPlainString().replace('.', ',');
	}
}
