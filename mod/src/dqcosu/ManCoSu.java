package dqcosu;

import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.Khoi;
import dqchung.LenhChoi;
import dqchung.Man;
import dqchung.ManHinh;
import dqchung.Nut;
import java.text.Collator;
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
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Năm màn "cosu", "cosuvu", "cosuluan", "cosusotay", "cosuluat", lệnh /cosu, điều kiện của nút ở phím G và dòng báo khi vào lãnh thổ.
 * Không màn nào in chỗ chôn; danh sách nơi và người xếp theo tên, không theo vai trong kịch bản.
 */
final class ManCoSu {
	private static final int BAO_LAI = 5 * 60 * 20;
	private static final Comparator<String> ABC = Collator.getInstance(Locale.forLanguageTag("vi"))::compare;

	/** Cho bài thử: màn dựng gần nhất, số lần dựng và lời nói gần nhất. */
	static String jsonCuoi = "";
	static int lanMan;
	static String loiCuoi = "";

	/** Vụ người này đang xem. */
	static final Map<UUID, String> XEM = new HashMap<>();
	/** Bản nháp lời luận: người -> mã vụ -> vế -> mã lựa chọn. Chỉ ở RAM. */
	static final Map<UUID, Map<String, Map<String, String>>> NHAP = new HashMap<>();
	/** Lãnh thổ người này đang đứng, và lần báo gần nhất theo "người|nước". */
	private static final Map<UUID, Set<String>> TRONG = new HashMap<>();
	private static final Map<String, Integer> DA_BAO = new HashMap<>();

	private ManCoSu() {}

	static void dangKy() {
		ManHinh.dangKy("cosu", (p, n) -> bam(p, "cosu", n), p -> ghiLai(man(p)));
		ManHinh.dangKy("cosuvu", (p, n) -> bam(p, "cosuvu", n), p -> ghiLai(manVu(p)));
		ManHinh.dangKy("cosuluan", (p, n) -> bam(p, "cosuluan", n), p -> ghiLai(manLuan(p, false)));
		ManHinh.dangKy("cosusotay", (p, n) -> bam(p, "cosusotay", n), p -> ghiLai(manSoTay()));
		ManHinh.dangKy("cosuluat", (p, n) -> bam(p, "cosuluat", n), p -> ghiLai(manLuat(p)));
		LenhChoi.dang("cosu", ManCoSu::lenh, () -> CongTac.bat("cosu"));
		ServerTickEvents.END_SERVER_TICK.register(ManCoSu::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			XEM.clear();
			NHAP.clear();
			TRONG.clear();
			DA_BAO.clear();
		});
	}

	/** Nút "Cổ Sử" ở phím G: sử đã viết, và có công ở một vụ chưa khép hoặc đang gần một hố chưa đào hết. */
	static boolean hienNut(ServerPlayer p) {
		if (!CongTac.bat("cosu") || SoSu.so.ngung || SoSu.so.vu.isEmpty()) return false;
		if (SoSu.so.vu.stream().anyMatch(v -> v.tt != SoSu.TrangThai.XONG && v.cong.contains(p.getUUID()))) return true;
		SoSu.DiTich d = hoGan(p);
		return d != null && cachBinh(p, d) <= (double) CauHinh.nutXa * CauHinh.nutXa;
	}

	// ---------- Chung ----------
	private static Man ghiLai(Man m) {
		lanMan++;
		jsonCuoi = m.json();
		return m;
	}

	/** Hệ tắt hay sổ hỏng: chỉ một dòng. */
	private static boolean dongLai(Man m) {
		if (!CongTac.bat("cosu")) m.them(Khoi.dong("Cổ Sử đang tắt."));
		else if (SoSu.so.ngung) m.them(Khoi.dong("Sổ Cổ Sử đang hỏng, báo quản trị."));
		else return false;
		return true;
	}

	private static double[] cho(SoSu.DiTich d) {
		BlockPos h = d.hoKhai;
		return h == null ? new double[] {d.mx + 0.5, d.mz + 0.5} : new double[] {h.getX() + 0.5, h.getZ() + 0.5};
	}

	private static double cachBinh(ServerPlayer p, SoSu.DiTich d) {
		double[] c = cho(d);
		double dx = c[0] - p.getX(), dz = c[1] - p.getZ();
		return dx * dx + dz * dz;
	}

	/** Hố chưa đào hết gần nhất; null nếu không còn hoặc không ở Overworld. */
	private static SoSu.@Nullable DiTich hoGan(ServerPlayer p) {
		if (p.level().dimension() != Level.OVERWORLD) return null;
		SoSu.DiTich gan = null;
		for (SoSu.DiTich d : SoSu.so.di.values()) {
			if ((gan == null || cachBinh(p, d) < cachBinh(p, gan)) && HoKhai.lopCon(d) > 0) gan = d;
		}
		return gan;
	}

	/** "hướng đông, khoảng 250 khối": khoảng cách làm tròn 50. */
	private static String duong(ServerPlayer p, SoSu.DiTich d) {
		double[] c = cho(d);
		long xa = Math.round(Math.sqrt(cachBinh(p, d)) / 50) * 50;
		return "hướng " + DqCoSu.huong(c[0] - p.getX(), c[1] - p.getZ()) + ", " + (xa == 0 ? "dưới 25 khối" : "khoảng " + xa + " khối");
	}

	private static String hoa(String s) {
		return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	private static String tenNoi(SoSu.Vu v, String vai) {
		String t = v.loi.get(vai);
		if (t != null) return t;
		SoSu.DiTich d = SoSu.so.di.get(v.noi.get(vai));
		return d == null ? vai : d.ten;
	}

	private static long soMauCo(SoSu.Vu v, KichBan.Bo b) {
		return b.mau().stream().filter(m -> v.tim.containsKey(m.ma())).count();
	}

	private static boolean daLuan(SoSu.Vu v) {
		return v.tt == SoSu.TrangThai.LUAN || v.tt == SoSu.TrangThai.XONG;
	}

	// ---------- Niên Biểu ----------
	private static Man man(ServerPlayer p) {
		Man m = new Man("cosu", "Cổ Sử");
		if (dongLai(m)) return m;
		if (SoSu.so.vu.isEmpty()) {
			int n = QuetDiTich.dungDuoc().size();
			if (n < CauHinh.toiThieu && QuetDiTich.kho.xong) m.them(Khoi.dong("Mới thấy " + n + "/" + CauHinh.toiThieu + " phế tích. Đi xa thêm."));
			else if (!QuetDiTich.kho.xong) m.them(Khoi.dong("Đang dò phế tích ở những vùng đã đi qua. Quay lại sau ít phút."));
			else m.them(Khoi.dong("Sử đang được chép. Quay lại sau ít phút."));
			return m.nut("sotay", "Sổ tay");
		}
		int tong = Math.max(KichBan.tatCa().size(), SoSu.so.vu.size());
		long khep = SoSu.so.vu.stream().filter(v -> v.tt == SoSu.TrangThai.XONG).count();
		m.them(Khoi.thanh("Đã khép " + khep + "/" + tong + " vụ", (double) khep / tong).mau("gold"));
		SoSu.DiTich gan = hoGan(p);
		if (gan != null) m.them(Khoi.dong("Hố khai chưa đào hết gần nhất: " + gan.ten + ", " + duong(p, gan) + "."));
		for (SoSu.Vu v : SoSu.so.vu) {
			KichBan.Bo b = KichBan.bo(v.ma);
			if (v.tim.isEmpty()) {
				m.them(Khoi.muc("Vụ chưa ai biết").mau("gray"));
			} else if (b == null) {
				m.them(Khoi.muc("Trang này thuộc tập chưa mở").mau("gray"));
			} else {
				String them = v.tt == SoSu.TrangThai.XONG ? " · đã khép" : v.tt == SoSu.TrangThai.LUAN ? " · đã luận, chờ mở hòm" : "";
				m.them(Khoi.muc("«" + b.ten() + "» · " + soMauCo(v, b) + "/" + b.mau().size() + " mẩu" + them).nut("xem:" + v.ma, "Xem"));
			}
		}
		m.nut("sotay", "Sổ tay").nut("luat", "Cổ Pháp");
		if (SoSu.so.vu.stream().anyMatch(v -> v.tt == SoSu.TrangThai.LUAN)) m.nut("dao", "Đào thử ở đây");
		return m;
	}

	// ---------- Một vụ ----------
	private static Man manVu(ServerPlayer p) {
		Man m = new Man("cosuvu", "Hồ sơ vụ án");
		if (dongLai(m)) return m;
		SoSu.Vu v = SoSu.vu(XEM.getOrDefault(p.getUUID(), ""));
		if (v == null) return m.them(Khoi.dong("Chọn một vụ ở Niên Biểu.")).nut("cosu", "Quay về");
		KichBan.Bo b = KichBan.bo(v.ma);
		if (b == null) return m.them(Khoi.dong("Trang này thuộc tập chưa mở.")).nut("cosu", "Quay về");
		if (v.tim.isEmpty()) return m.them(Khoi.dong("Vụ chưa ai biết.")).nut("cosu", "Quay về");
		m.them(Khoi.the("«" + b.ten() + "». " + KichBan.rap(b.mo(), v, null)).mau("gold"));
		// mẩu và nơi còn thiếu xếp theo tên nơi: thứ tự trong kịch bản đi theo vai
		List<KichBan.Mau> mau = new ArrayList<>(b.mau());
		mau.sort(Comparator.comparing((KichBan.Mau x) -> tenNoi(v, x.o()), ABC));
		for (KichBan.Mau x : mau) {
			if (v.tim.containsKey(x.ma())) m.them(Khoi.muc("Tìm ở " + tenNoi(v, x.o()) + ": " + KichBan.rap(x.chu(), v, x.ma())));
		}
		if (v.tt == SoSu.TrangThai.LUAN || v.tt == SoSu.TrangThai.XONG) {
			m.them(Khoi.the("Lời luận: " + KichBan.rap(b.luan(), v, null)).mau("green"));
			m.them(Khoi.the("Lời Để Lại: " + KichBan.rap(b.loi(), v, null)).mau("aqua"));
		}
		m.them(Khoi.dong("Các nơi có tên trong vụ:"));
		List<String> vai = new ArrayList<>(v.noi.keySet());
		vai.sort(Comparator.comparing((String x) -> tenNoi(v, x), ABC));
		for (String x : vai) {
			SoSu.DiTich d = SoSu.so.di.get(v.noi.get(x));
			if (d != null) m.them(Khoi.muc(tenNoi(v, x) + ": x " + d.mx + ", z " + d.mz));
		}
		for (String x : vai) {
			long thieu = b.mau().stream().filter(y -> y.o().equals(x) && !v.tim.containsKey(y.ma())).count();
			SoSu.DiTich d = SoSu.so.di.get(v.noi.get(x));
			// vụ đã khép thì không mời đi đào tiếp
			if (thieu == 0 || d == null || v.tt == SoSu.TrangThai.XONG) continue;
			m.them(Khoi.dong("Còn " + thieu + " mẩu ở " + tenNoi(v, x) + (p.level().dimension() == Level.OVERWORLD ? ": " + duong(p, d) : "") + ".").mau("gray"));
		}
		if (!daLuan(v)) {
			long con = v.khoaToi - SoSu.so.phut;
			m.nut(new Nut("luan:" + v.ma, con > 0 ? "Luận (còn " + con + " phút)" : "Luận", !Luan.moDuoc(v) || con > 0));
		}
		return m.nut("cosu", "Quay về");
	}

	// ---------- Luận ----------
	private static String cauHoi(String kieu, String ve) {
		return switch (ve) {
			case "nuoc" -> kieu.equals("thutu") ? "Nơi tắt sau cùng thuộc nước nào?" : "Nơi này thuộc nước nào?";
			case "co" -> kieu.equals("thutu") ? "Nơi tắt sau cùng mất vì cớ gì?" : "Vì cớ gì?";
			case "thoi" -> "Vào thời nào?";
			case "thutu" -> "Nơi nào tắt trước, giữa, sau?";
			case "di" -> "Đi từ đâu?";
			case "den" -> "Tới đâu?";
			case "phan" -> "Gãy ở phần nào của quãng đường?";
			case "nguoi" -> "Ai nói sai?";
			case "noi" -> "Chuyện xảy ra ở đâu?";
			default -> ve;
		};
	}

	/** Chữ của một lựa chọn. */
	private static String nhan(SoSu.Vu v, KichBan.Bo b, String ve, String ma) {
		KichBan.Chung ch = KichBan.chung();
		return switch (ve) {
			case "nuoc" -> ch.nuoc().stream().filter(x -> x.ma().equals(ma)).map(KichBan.Nuoc::ten).findFirst().orElse(ma);
			case "co" -> hoa(ch.co().stream().filter(x -> x.ma().equals(ma)).map(KichBan.Co::chu).findFirst().orElse(ma));
			case "thoi" -> ch.thoi().stream().filter(x -> x.ma().equals(ma)).map(KichBan.Thoi::ten).findFirst().orElse(ma);
			case "thutu" -> String.join(", rồi ", ma.chars().mapToObj(c -> tenNoi(v, String.valueOf((char) c))).toList());
			case "di", "den", "noi" -> tenNoi(v, ma);
			case "phan" -> ma + " quãng đường";
			case "nguoi" -> {
				for (int i = 0; i < b.mau().size() && i < b.nhan().size(); i++) if (b.mau().get(i).ma().equals(ma)) yield b.nhan().get(i);
				yield ma;
			}
			default -> ma;
		};
	}

	/** Chỉ số trong v.luaChon theo thứ tự hiện: nơi và người theo tên, phần đường từ nhỏ tới lớn, còn lại như đã xáo trong sổ. */
	private static List<Integer> thuTu(SoSu.Vu v, KichBan.Bo b, String ve) {
		List<String> ds = v.luaChon.get(ve);
		List<Integer> ra = new ArrayList<>();
		for (int i = 0; i < ds.size(); i++) ra.add(i);
		switch (ve) {
			case "di", "den", "noi", "nguoi", "thutu" -> ra.sort(Comparator.comparing((Integer i) -> nhan(v, b, ve, ds.get(i)), ABC));
			case "phan" -> ra.sort(Comparator.comparingDouble(i -> {
				String[] s = ds.get(i).split("/");
				return Double.parseDouble(s[0]) / Double.parseDouble(s[1]);
			}));
			default -> {}
		}
		return ra;
	}

	private static Map<String, String> nhap(ServerPlayer p, String ma) {
		return NHAP.getOrDefault(p.getUUID(), Map.of()).getOrDefault(ma, Map.of());
	}

	private static Man manLuan(ServerPlayer p, boolean xacNhan) {
		Man m = new Man("cosuluan", "Lời luận");
		if (dongLai(m)) return m;
		SoSu.Vu v = SoSu.vu(XEM.getOrDefault(p.getUUID(), ""));
		KichBan.Bo b = v == null ? null : KichBan.bo(v.ma);
		if (b == null || !Luan.moDuoc(v)) {
			String vi = v == null ? "Chọn một vụ ở Niên Biểu." : Luan.lyDo(p, v);
			return m.them(Khoi.dong(vi == null ? "Chưa luận được." : vi)).nut("cosu", "Quay về");
		}
		m.them(Khoi.dong("«" + b.ten() + "». Chọn đủ ba câu rồi nộp. Sai thì vụ này khoá một lúc."));
		Map<String, String> chon = nhap(p, v.ma);
		int k = 0;
		for (String ve : v.luaChon.keySet()) {
			Khoi khoi = Khoi.the(cauHoi(v.kieu, ve));
			for (int i : thuTu(v, b, ve)) {
				String ma = v.luaChon.get(ve).get(i);
				khoi.nut("chon:" + v.ma + ":" + k + ":" + i, (ma.equals(chon.get(ve)) ? "● " : "") + nhan(v, b, ve, ma));
			}
			m.them(khoi);
			k++;
		}
		String loi = Luan.lyDo(p, v);
		if (loi != null) m.them(Khoi.dong(loi).mau("red"));
		boolean du = loi == null && chon.keySet().equals(v.that.keySet());
		if (xacNhan && du) m.nut("nopx:" + v.ma, "Bấm lần nữa để nộp");
		else m.nut(new Nut("nop:" + v.ma, "Nộp", !du));
		return m.nut("vu", "Quay về");
	}

	// ---------- Sổ tay ----------
	private static Man manSoTay() {
		Man m = new Man("cosusotay", "Sổ tay");
		if (dongLai(m)) return m;
		KichBan.Chung ch = KichBan.chung();
		m.them(Khoi.dong("Dấu thợ của bốn nước:"));
		for (KichBan.Nuoc n : ch.nuoc()) m.them(Khoi.muc(n.ten() + ": " + String.join("; ", n.dau()) + "."));
		m.them(Khoi.dong("Mỗi vết hợp với hai cớ. Hai vết kề nhau mới chỉ ra một cớ."));
		for (int i = 0; i < ch.vet().size(); i++) {
			m.them(Khoi.muc(hoa(String.join("; hoặc ", ch.vet().get(i))) + ". Hợp với: " + ch.co().get(i).chu() + ", " + ch.co().get((i + 1) % ch.co().size()).chu() + "."));
		}
		m.them(Khoi.dong("Sáu thời, mỗi thời 200 năm:"));
		for (int i = 0; i < ch.thoi().size(); i++) m.them(Khoi.muc(ch.thoi().get(i).ten() + ": năm " + i * 200 + " tới " + (i * 200 + 199) + "."));
		m.them(Khoi.dong("Một bước là một khối. Một ngày đường là 200 khối."));
		return m.nut("cosu", "Quay về");
	}

	// ---------- Cổ Pháp ----------
	/** Các nơi chính của vụ đã khép thuộc nước này (tâm lãnh thổ). */
	private static List<SoSu.DiTich> dat(String nuoc) {
		List<SoSu.DiTich> ra = new ArrayList<>();
		for (SoSu.Vu v : SoSu.so.vu) {
			SoSu.DiTich d = v.tt == SoSu.TrangThai.XONG ? SoSu.so.di.get(v.noi.get("A")) : null;
			if (d != null && nuoc.equals(d.nuoc)) ra.add(d);
		}
		return ra;
	}

	/** Luật đang chạy của nước có soVu vụ đã khép: từ 3 vụ là cả hai. */
	private static List<String> dangChay(KichBan.Nuoc n, int soVu) {
		if (soVu >= 3) return n.luat().keySet().stream().sorted().toList();
		SoSu.LuatNuoc l = SoSu.so.luat.get(n.ma());
		return soVu == 0 || l == null || l.chon == null ? List.of() : List.of(l.chon);
	}

	private static String tenLuat(KichBan.Nuoc n, List<String> ds) {
		return String.join(", ", ds.stream().map(x -> n.luat().get(x).ten()).toList());
	}

	private static Man manLuat(ServerPlayer p) {
		Man m = new Man("cosuluat", "Cổ Pháp");
		if (dongLai(m)) return m;
		if (!CongTac.bat("cosu.phap")) return m.them(Khoi.dong("Cổ Pháp đang tắt.")).nut("cosu", "Quay về");
		m.them(Khoi.dong("Khép một vụ thì " + CauHinh.banKinhDat + " khối quanh nơi ấy theo luật của nước xưa. Đủ 3 vụ một nước: cả hai luật, " + CauHinh.banKinhDat3 + " khối."));
		m.them(Khoi.dong("Đất Lặng chỉ chặn quái ở chỗ thấy trời: farm lộ thiên trong đất ấy sẽ ra ít hơn.").mau("gray"));
		for (KichBan.Nuoc n : KichBan.chung().nuoc()) {
			List<SoSu.DiTich> dat = dat(n.ma());
			List<String> chay = dangChay(n, dat.size());
			String t = n.ten() + ": đã khép " + dat.size() + " vụ. Đang chạy: " + (chay.isEmpty() ? "chưa có" : tenLuat(n, chay)) + ".";
			if (!dat.isEmpty()) {
				t += " Lãnh thổ quanh " + String.join(", ", dat.stream().map(d -> d.ten).sorted(ABC).toList()) + ".";
			}
			m.them(Khoi.the(t));
			boolean coCong = SoSu.so.vu.stream().anyMatch(v -> {
				SoSu.DiTich d = v.tt == SoSu.TrangThai.XONG ? SoSu.so.di.get(v.noi.get("A")) : null;
				return d != null && n.ma().equals(d.nuoc) && v.cong.contains(p.getUUID());
			});
			boolean daChon = SoSu.so.luat.containsKey(n.ma());
			for (String ma : n.luat().keySet().stream().sorted().toList()) {
				KichBan.Luat l = n.luat().get(ma);
				String nut = daChon ? "Đổi (" + CauHinh.giaDoiLuat + " Tàn Tinh)" : "Chọn";
				m.them(Khoi.muc(l.ten() + ": " + l.mo()).nut(new Nut("luat:" + n.ma() + ":" + ma, nut, !coCong || dat.size() >= 3 || chay.contains(ma))));
			}
		}
		return m.nut("cosu", "Quay về");
	}

	// ---------- Nút và lệnh ----------
	/** Một nút của màn man; điều kiện kiểm lại theo trạng thái hiện tại. */
	static void bam(ServerPlayer p, String man, String nut) {
		if (!CongTac.bat("cosu")) {
			noi(p, "Nút này cũ rồi, mở lại màn hình nhé.");
			return;
		}
		String[] a = nut.split(":");
		switch (a[0]) {
			case "cosu" -> ManHinh.mo(p, "cosu");
			case "vu" -> ManHinh.mo(p, "cosuvu");
			case "sotay" -> ManHinh.mo(p, "cosusotay");
			case "xem" -> {
				XEM.put(p.getUUID(), a[1]);
				ManHinh.mo(p, "cosuvu");
			}
			case "luan" -> {
				XEM.put(p.getUUID(), a[1]);
				ManHinh.mo(p, "cosuluan");
			}
			case "chon" -> chon(p, a[1], Integer.parseInt(a[2]), Integer.parseInt(a[3]));
			case "nop" -> xinNop(p, a[1]);
			case "nopx" -> nop(p, a[1]);
			case "dao" -> {
				dao(p);
				ManHinh.mo(p, "cosu");
			}
			case "luat" -> {
				if (a.length == 3) {
					String loi = CoPhap.chon(p, a[1], a[2]);
					noi(p, loi != null ? loi : "Đã đổi Cổ Pháp.");
				}
				ManHinh.mo(p, "cosuluat");
			}
			default -> {}
		}
	}

	private static void chon(ServerPlayer p, String ma, int k, int i) {
		SoSu.Vu v = SoSu.vu(ma);
		String loi = v == null ? "Không còn vụ đó." : Luan.lyDo(p, v);
		if (loi != null) {
			noi(p, loi);
			return;
		}
		List<String> ve = List.copyOf(v.luaChon.keySet());
		if (k < 0 || k >= ve.size() || i < 0 || i >= v.luaChon.get(ve.get(k)).size()) return;
		NHAP.computeIfAbsent(p.getUUID(), x -> new HashMap<>()).computeIfAbsent(ma, x -> new LinkedHashMap<>()).put(ve.get(k), v.luaChon.get(ve.get(k)).get(i));
		XEM.put(p.getUUID(), ma);
		ManHinh.mo(p, "cosuluan");
	}

	/** Lần bấm đầu chỉ gửi màn có nút xác nhận. */
	private static void xinNop(ServerPlayer p, String ma) {
		SoSu.Vu v = SoSu.vu(ma);
		String loi = v == null ? "Không còn vụ đó." : Luan.lyDo(p, v);
		if (loi != null) {
			noi(p, loi);
			return;
		}
		XEM.put(p.getUUID(), ma);
		ManHinh.gui(p, ghiLai(manLuan(p, true)));
	}

	private static void nop(ServerPlayer p, String ma) {
		SoSu.Vu v = SoSu.vu(ma);
		if (v == null) {
			noi(p, "Không còn vụ đó.");
			return;
		}
		Luan.KetQua kq = Luan.nop(p, v, nhap(p, ma));
		if (kq == null) {
			String loi = Luan.lyDo(p, v);
			noi(p, loi != null ? loi : "Câu trả lời chưa đủ, chọn lại nhé.");
			return;
		}
		if (kq.dung()) {
			NHAP.getOrDefault(p.getUUID(), new HashMap<>()).remove(ma);
			noi(p, "Đúng rồi. Mở hồ sơ để đọc Lời Để Lại.");
		} else {
			noi(p, Luan.cauSai(v, kq));
		}
		XEM.put(p.getUUID(), ma);
		ManHinh.mo(p, "cosuvu");
	}

	private static void dao(ServerPlayer p) {
		String t = Hom.daoThu(p);
		if (t != null) noi(p, t);
	}

	private static void lenh(ServerPlayer p, String[] a) {
		if (a.length == 0) ManHinh.mo(p, "cosu");
		else if (a.length == 1 && a[0].equals("dao")) dao(p);
		else noi(p, "Gõ /cosu hoặc /cosu dao.");
	}

	private static void noi(ServerPlayer p, String t) {
		loiCuoi = t;
		p.sendSystemMessage(Component.literal(t).withStyle(x -> x.withInsertion("qt:hien")));
	}

	// ---------- Vào lãnh thổ ----------
	private record LanhTho(KichBan.Nuoc nuoc, List<SoSu.DiTich> dat, List<String> chay) {}

	private static List<LanhTho> lanhTho() {
		List<LanhTho> ra = new ArrayList<>();
		if (!CongTac.bat("cosu") || !CongTac.bat("cosu.phap") || SoSu.so.ngung || SoSu.so.vu.isEmpty()) return ra;
		for (KichBan.Nuoc n : KichBan.chung().nuoc()) {
			List<SoSu.DiTich> dat = dat(n.ma());
			List<String> chay = dangChay(n, dat.size());
			if (!chay.isEmpty()) ra.add(new LanhTho(n, dat, chay));
		}
		return ra;
	}

	/** Mỗi lần bước vào một lãnh thổ đang có luật thì báo một dòng, cách nhau 5 phút. */
	private static void tick(MinecraftServer s) {
		if (s.getTickCount() % 20 != 0 || DqCoSu.may == null) return;
		try (var d = DemMs.do_("cosu")) {
			List<LanhTho> ds = lanhTho();
			if (ds.isEmpty()) {
				TRONG.clear();
				return;
			}
			int now = s.getTickCount();
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				Set<String> trong = new LinkedHashSet<>();
				if (p.level().dimension() == Level.OVERWORLD) {
					for (LanhTho l : ds) {
						String ma = l.nuoc().ma();
						double r = l.dat().size() >= 3 ? CauHinh.banKinhDat3 : CauHinh.banKinhDat;
						if (l.dat().stream().noneMatch(x -> Math.hypot(p.getX() - x.mx, p.getZ() - x.mz) <= r)) continue;
						trong.add(ma);
						String k = p.getUUID() + "|" + ma;
						Integer truoc = DA_BAO.get(k);
						if (TRONG.getOrDefault(p.getUUID(), Set.of()).contains(ma) || truoc != null && now - truoc < BAO_LAI) continue;
						DA_BAO.put(k, now);
						p.sendOverlayMessage(Component.literal("Đất " + l.nuoc().ten() + " · " + tenLuat(l.nuoc(), l.chay())));
					}
				}
				TRONG.put(p.getUUID(), trong);
			}
		}
	}
}
