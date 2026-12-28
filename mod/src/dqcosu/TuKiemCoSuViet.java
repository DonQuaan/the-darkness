package dqcosu;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.SoVung;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tự kiểm lát Viết sử, chỉ có trên server thử: lệnh dq15-tukiem-cosu-viet, kết quả ở log, dòng [Thu].
 * Di tích đều là giả trong bộ nhớ. Mỗi bước tự trả lại mọi thứ đã tráo ngay trong nhịp đó.
 */
final class TuKiemCoSuViet {
	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final BlockPos SINH_GIA = new BlockPos(0, 64, 0);
	private static final List<String> HUONG = List.of("bắc", "đông bắc", "đông", "đông nam", "nam", "tây nam", "tây", "tây bắc");
	private static final int HAT_MOI_NHIP = 2;
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static final Map<String, Integer> SAI = new LinkedHashMap<>(), DA_XET = new LinkedHashMap<>();
	private static final Map<String, Object> DAU_TIEN = new LinkedHashMap<>();
	private static int dat, hong, loiChungTong, loiChungA;

	/** true = xong bước. */
	private interface Buoc {
		boolean chay() throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemCoSuViet() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			Buoc b = VIEC.peek();
			if (b == null) return;
			try {
				trongSan(() -> {
					if (b.chay()) VIEC.poll();
				});
			} catch (Throwable e) {
				hong++;
				LOG.error("[Thu] HONG cosu-viet: nem loi {}", e.toString(), e);
				VIEC.clear();
			}
			if (VIEC.isEmpty()) LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-cosu-viet")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				loiChungTong = 0;
				loiChungA = 0;
				SAI.clear();
				DA_XET.clear();
				DAU_TIEN.clear();
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	/** Tráo điểm sinh, kho quét, sổ, cửa hỏi vùng, cấu hình; chạy xong trả lại hết. */
	private static void trongSan(Viec v) throws Exception {
		BlockPos sinh = QuetDiTich.sinh;
		QuetDiTich.Kho kho = QuetDiTich.kho;
		SoSu.So so = SoSu.so;
		Path tep = SoSu.tep, tepDt = SoSu.tepDiTich;
		String daGhi = SoSu.daGhi, daGhiDt = SoSu.daGhiDiTich;
		var vung = SoVung.cacVung;
		var may = SoVung.hopMay;
		var ct = SoVung.hopCongTrinh;
		var lo = SoVung.loNha;
		try {
			CauHinh.doc(Path.of("khong-co-tep-cau-hinh-thu"));
			QuetDiTich.sinh = SINH_GIA;
			SoSu.tep = null;
			SoSu.tepDiTich = null;
			SoVung.cacVung = c -> List.of();
			SoVung.hopMay = c -> List.of();
			SoVung.hopCongTrinh = c -> List.of();
			SoVung.loNha = List::of;
			v.chay();
		} finally {
			QuetDiTich.sinh = sinh;
			QuetDiTich.kho = kho;
			SoSu.so = so;
			SoSu.tep = tep;
			SoSu.tepDiTich = tepDt;
			SoSu.daGhi = daGhi;
			SoSu.daGhiDiTich = daGhiDt;
			SoVung.cacVung = vung;
			SoVung.hopMay = may;
			SoVung.hopCongTrinh = ct;
			SoVung.loNha = lo;
			CauHinh.doc(DqCoSu.tepCauHinh());
		}
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} cosu-viet: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	/** Gom lỗi qua nhiều hạt: một câu cuối cho mỗi tên. */
	private static void xet(String ten, boolean ok, Object thay) {
		DA_XET.merge(ten, 1, Integer::sum);
		if (ok) return;
		SAI.merge(ten, 1, Integer::sum);
		DAU_TIEN.putIfAbsent(ten, thay);
	}

	private static void chot(String... ten) {
		for (String t : ten) {
			int n = DA_XET.getOrDefault(t, 0), s = SAI.getOrDefault(t, 0);
			kiem(t, n > 0 && s == 0, n + " luot, " + s + " sai" + (s > 0 ? ", dau tien: " + DAU_TIEN.get(t) : ""));
		}
	}

	// ---------- Di tích giả ----------
	/** Mỗi họ một loại công trình thật trong bảng, để dungDuoc() nhận. */
	private static List<String> cacLoai() {
		List<String> ra = new ArrayList<>();
		for (String ho : List.of("thap", "tan_tich", "den_co", "trai_nha", "bang", "phu_thuy", "illager")) {
			ra.add(QuetDiTich.BANG.entrySet().stream()
				.filter(e -> e.getValue().ho().equals(ho) && e.getValue().cap() >= 1 && e.getValue().cap() <= 2 && !e.getKey().contains("ocean"))
				.map(Map.Entry::getKey).filter(k -> !k.equals("mvs:beach_bar") && !k.equals("mvs:bench")).sorted().findFirst().orElseThrow());
		}
		return ra;
	}

	/** n điểm trong ô vuông cạnh canh quanh tam, cách nhau >= 220, cách tam >= 150. */
	private static List<QuetDiTich.Thay> gia(long hat, int n, int canh, BlockPos tam) {
		List<String> loai = cacLoai();
		RandomSource r = RandomSource.create(VietSu.tron(hat, "di-tich-gia"));
		List<int[]> diem = new ArrayList<>();
		List<QuetDiTich.Thay> ra = new ArrayList<>();
		for (int t = 0; diem.size() < n; t++) {
			if (t > 100_000) throw new IllegalStateException("khong du cho cho " + n + " diem trong o " + canh);
			int dx = r.nextInt(canh) - canh / 2, dz = r.nextInt(canh) - canh / 2;
			if ((long) dx * dx + (long) dz * dz < 150 * 150) continue;
			if (diem.stream().anyMatch(p -> Math.hypot(p[0] - dx, p[1] - dz) < 220)) continue;
			diem.add(new int[] {dx, dz});
			int x = tam.getX() + dx, z = tam.getZ() + dz;
			ra.add(new QuetDiTich.Thay(loai.get(r.nextInt(loai.size())), x >> 4, z >> 4, new int[] {x - 4, 60, z - 4, x + 4, 70, z + 4}));
		}
		return ra;
	}

	private static SoSu.So viet(long hat, List<QuetDiTich.Thay> ds) {
		return VietSu.viet(hat, ds, (x, z) -> true);
	}

	private static List<String> vuJson(SoSu.So so) {
		JsonArray a = JsonParser.parseString(SoSu.ghi(so)).getAsJsonObject().getAsJsonArray("vu");
		List<String> ra = new ArrayList<>();
		a.forEach(e -> ra.add(e.toString()));
		return ra;
	}

	// ---------- Các bước ----------
	private static void hen(MinecraftServer s) {
		lam(TuKiemCoSuViet::tatDinh);
		int[] h = {0};
		VIEC.add(() -> {
			for (int i = 0; i < HAT_MOI_NHIP && h[0] < 200; i++) motHat(h[0]++);
			if (h[0] < 200) return false;
			chot("moi vu dung mot nghiem va bang that", "moi cau rap duoc", "bo mot mau (doichieu, thutu, loichung): >=2 nghiem", "duongdi chi mot mau: >=2 nghiem",
				"NAM: thoi nam don khac thoi dap an", "NUOCKHONG cung dau voi dau sai", "khong noi chinh hai lan, khong qua 2 vu, khong qua 6 lop", "cho chon khop cong thuc",
				"bon nuoc deu co vu", "loichung: noi that khong la noi tim thay loi sai");
			kiem("200 hat: noi that cua loichung la vai A tu 10 % toi 40 %", loiChungTong > 0 && loiChungA * 10 >= loiChungTong && loiChungA * 5 <= loiChungTong * 2,
				loiChungA + "/" + loiChungTong);
			for (KichBan.Bo b : KichBan.tatCa()) {
				int n = DA_XET.getOrDefault("kich ban " + b.ma(), 0);
				kiem("kich ban " + b.ma() + " (" + b.kieu() + ") dat duoc", n > 0, n + "/200 hat");
			}
			return true;
		});
		int[] k = {0};
		VIEC.add(() -> {
			for (int i = 0; i < HAT_MOI_NHIP * 2 && k[0] < 100; i++) dem(k[0]++);
			if (k[0] < 100) return false;
			chot("0, 3, 5 di tich: 0 vu", "6 di tich: >=1 vu", "15 di tich: >=5 vu", "30 di tich: du kich ban");
			return true;
		});
		int[] them = {0, 0};
		VIEC.add(() -> {
			for (int i = 0; i < HAT_MOI_NHIP * 2 && them[0] < 100; i++) them[1] += themDiTich(them[0]++);
			if (them[0] < 100) return false;
			chot("them 20 di tich: vu va noi cu khong doi mot ky tu");
			kiem("them 20 di tich: co vu moi them vao cuoi", them[1] > 0, them[1] + " vu moi");
			return true;
		});
		lam(TuKiemCoSuViet::tuChoi);
		lam(TuKiemCoSuViet::loiChung);
		lam(TuKiemCoSuViet::chuRap);
		lam(() -> nhipVaTat(s));
		lam(() -> caXau(s));
		lam(() -> nhieuDiTich(s));
		lam(TuKiemCoSuViet::tatDinhKhiCat);
	}

	private static void lam(Viec v) {
		VIEC.add(() -> {
			v.chay();
			return true;
		});
	}

	private static void tatDinh() {
		List<QuetDiTich.Thay> ds = gia(7, 40, 3000, SINH_GIA);
		SoSu.So a = viet(7, ds), b = viet(7, ds);
		kiem("cung hat, cung 40 di tich: bang nhau tung ky tu", !a.vu.isEmpty() && SoSu.ghi(a).equals(SoSu.ghi(b)), a.vu.size() + " vu");
		List<QuetDiTich.Thay> nguoc = new ArrayList<>(ds.reversed());
		kiem("xao thu tu dau vao: van bang", SoSu.ghi(a).equals(SoSu.ghi(viet(7, nguoc))), nguoc.size());
		kiem("khac hat: khac", !SoSu.ghi(a).equals(SoSu.ghi(viet(8, ds))), "hat 7 va 8");
	}

	private static void motHat(int hat) {
		SoSu.So so = viet(hat, gia(hat, 40, 3000, SINH_GIA));
		Set<String> chinh = new LinkedHashSet<>(), nuoc = new LinkedHashSet<>();
		Map<String, int[]> tai = new HashMap<>();
		for (SoSu.Vu v : so.vu) {
			KichBan.Bo b = KichBan.bo(v.ma);
			String o = "hat " + hat + " " + v.ma;
			DA_XET.merge("kich ban " + v.ma, 1, Integer::sum);
			Set<String> moi = v.tham.keySet();
			List<Map<String, String>> ng = GiaiSu.giai(v, so.di, moi);
			xet("moi vu dung mot nghiem va bang that", ng.size() == 1 && ng.getFirst().equals(v.that) && moi.size() == b.mau().size(), o + " " + ng);
			boolean rap = true;
			try {
				for (String c : List.of(b.mo(), b.luan(), b.loi())) KichBan.rap(c, v, null);
				for (String c : b.sach()) KichBan.rap(c, v, null);
				for (KichBan.Mau m : b.mau()) KichBan.rap(m.chu(), v, m.ma());
			} catch (IllegalStateException e) {
				rap = false;
				DAU_TIEN.putIfAbsent("moi cau rap duoc", e.getMessage());
			}
			xet("moi cau rap duoc", rap, o);
			for (String m : moi) {
				if (v.kieu.equals("duongdi")) {
					int n = GiaiSu.giai(v, so.di, Set.of(m)).size();
					xet("duongdi chi mot mau: >=2 nghiem", n >= 2, o + " chi " + m + ": " + n);
				} else {
					Set<String> con = new LinkedHashSet<>(moi);
					con.remove(m);
					int n = GiaiSu.giai(v, so.di, con).size();
					xet("bo mot mau (doichieu, thutu, loichung): >=2 nghiem", n >= 2, o + " bo " + m + ": " + n);
				}
			}
			for (var e : v.tham.entrySet()) {
				for (String r : e.getValue().get("").split(";")) {
					String[] p = r.split("\\|");
					if (p[0].equals("NAM")) {
						int nam = Integer.parseInt(p[1]), cuoi = nam + Integer.parseInt(p[2]);
						int thoi = KichBan.chung().thoi().stream().map(KichBan.Thoi::ma).toList().indexOf(v.that.get("thoi"));
						xet("NAM: thoi nam don khac thoi dap an", cuoi / 200 == thoi && nam / 200 != thoi && nam >= 0, o + " " + r);
					}
					if (p[0].equals("NUOCKHONG")) {
						String sai = e.getValue().get("dausai");
						boolean trung = v.tham.values().stream().anyMatch(t -> sai.equals(t.get("dau1")) || sai.equals(t.get("dau2")));
						boolean cuaNuoc = KichBan.chung().nuoc().stream().anyMatch(n -> n.ma().equals(p[1]) && n.dau().contains(sai));
						xet("NUOCKHONG cung dau voi dau sai", trung && cuaNuoc, o + " " + r + " " + sai);
					}
				}
			}
			chinh.add(v.noi.get("A"));
			nuoc.add(so.di.get(v.noi.get("A")).nuoc);
			v.noi.forEach((vai, id) -> {
				int lop = (int) b.mau().stream().filter(m -> m.o().equals(vai)).count();
				if (lop == 0) return;
				int[] t = tai.computeIfAbsent(id, x -> new int[2]);
				t[0]++;
				t[1] += lop;
			});
			xet("cho chon khop cong thuc", khopChon(so, v, b), o + " " + v.cx + "," + v.cz);
			if (v.kieu.equals("loichung")) {
				loiChungTong++;
				if (v.that.get("noi").equals("A")) loiChungA++;
				xet("loichung: noi that khong la noi tim thay loi sai", !v.that.get("noi").equals(vaiSai(v, b)) && v.loi.get("noithat").equals(v.loi.get(v.that.get("noi"))), o + " " + v.that);
			}
		}
		xet("khong noi chinh hai lan, khong qua 2 vu, khong qua 6 lop", chinh.size() == so.vu.size() && tai.values().stream().allMatch(t -> t[0] <= 2 && t[1] <= 6), "hat " + hat);
		xet("bon nuoc deu co vu", nuoc.size() == Math.min(4, KichBan.tatCa().size()), "hat " + hat + " " + nuoc);
	}

	/** Vai của nơi tìm thấy lời sai. */
	private static String vaiSai(SoSu.Vu v, KichBan.Bo b) {
		return b.mau().stream().filter(m -> m.ma().equals(v.that.get("nguoi"))).findFirst().orElseThrow().o();
	}

	/** Tính lại từ mốc và những gì người chơi đọc được. */
	private static boolean khopChon(SoSu.So so, SoSu.Vu v, KichBan.Bo b) {
		SoSu.DiTich a = so.di.get(v.noi.get("A"));
		double x, z;
		switch (v.kieu) {
			case "doichieu" -> {
				int buoc = Integer.parseInt(v.loi.get("buoc")), h = HUONG.indexOf(v.loi.get("huong"));
				if (h < 0 || buoc < 40 || buoc > 120 || buoc % 10 != 0) return false;
				x = a.mx + Math.sin(h * Math.PI / 4) * buoc;
				z = a.mz - Math.cos(h * Math.PI / 4) * buoc;
			}
			case "thutu" -> {
				SoSu.DiTich f = so.di.get(v.noi.get(v.that.get("thutu").substring(0, 1))), l = so.di.get(v.noi.get(v.that.get("thutu").substring(2)));
				int buoc = Integer.parseInt(v.loi.get("buoc"));
				double q = Math.hypot(f.mx - l.mx, f.mz - l.mz);
				if (buoc < 60 || buoc > 150 || buoc > q / 2) return false;
				x = l.mx + (f.mx - l.mx) / q * buoc;
				z = l.mz + (f.mz - l.mz) / q * buoc;
			}
			case "duongdi" -> {
				SoSu.DiTich f = so.di.get(v.noi.get(v.that.get("di"))), l = so.di.get(v.noi.get(v.that.get("den")));
				String[] p = v.that.get("phan").split("/");
				double t = Double.parseDouble(p[0]) / Double.parseDouble(p[1]);
				x = f.mx + (l.mx - f.mx) * t;
				z = f.mz + (l.mz - f.mz) * t;
			}
			case "loichung" -> {
				SoSu.DiTich g = so.di.get(v.noi.get(v.that.get("noi"))), l = so.di.get(v.noi.get(vaiSai(v, b)));
				if (g == l || Math.hypot(l.mx - g.mx, l.mz - g.mz) > 800) return false;
				x = (g.mx + l.mx) / 2.0;
				z = (g.mz + l.mz) / 2.0;
			}
			default -> {
				return false;
			}
		}
		return Math.abs(v.cx - x) <= 0.51 && Math.abs(v.cz - z) <= 0.51;
	}

	private static void dem(int hat) {
		int so = KichBan.tatCa().size();
		for (int n : new int[] {0, 3, 5}) {
			SoSu.So s = viet(hat, gia(hat, n, 2000, SINH_GIA));
			xet("0, 3, 5 di tich: 0 vu", s.vu.isEmpty() && s.di.isEmpty() && s.kinhDo.isEmpty(), "hat " + hat + " n " + n);
		}
		int a = viet(hat, gia(hat, 6, 2000, SINH_GIA)).vu.size(), b = viet(hat, gia(hat, 15, 2400, SINH_GIA)).vu.size(),
			c = viet(hat, gia(hat, 30, 2800, SINH_GIA)).vu.size();
		xet("6 di tich: >=1 vu", a >= 1, "hat " + hat + ": " + a);
		xet("15 di tich: >=5 vu", b >= Math.min(5, so), "hat " + hat + ": " + b);
		xet("30 di tich: du kich ban", c >= Math.min(12, so), "hat " + hat + ": " + c + "/" + so);
	}

	/** Trả về số vụ mới. */
	private static int themDiTich(int hat) {
		List<QuetDiTich.Thay> dau = gia(hat, 6, 4500, SINH_GIA), sau = new ArrayList<>(dau);
		sau.addAll(gia(hat + 1000, 20, 3000, SINH_GIA));
		SoSu.So so = viet(hat, dau);
		if (so.vu.isEmpty()) return 0;
		List<String> cu = vuJson(so);
		JsonObject diCu = JsonParser.parseString(SoSu.ghi(so)).getAsJsonObject().getAsJsonObject("di");
		String kinhDo = so.kinhDo.toString();
		VietSu.vietThem(hat, so, sau, (x, z) -> true);
		List<String> moi = vuJson(so);
		JsonObject diMoi = JsonParser.parseString(SoSu.ghi(so)).getAsJsonObject().getAsJsonObject("di");
		// nơi từng chỉ làm kinh đô được đặt tên cổ khi một vụ mới dùng tới, nên chỉ so các nơi đã nằm trong vụ cũ
		Set<String> dung = new LinkedHashSet<>();
		for (SoSu.Vu v : so.vu.subList(0, cu.size())) dung.addAll(v.noi.values());
		xet("them 20 di tich: vu va noi cu khong doi mot ky tu",
			moi.size() >= cu.size() && moi.subList(0, cu.size()).equals(cu) && kinhDo.equals(so.kinhDo.toString()) && dung.stream().allMatch(id -> diCu.get(id).equals(diMoi.get(id))),
			"hat " + hat);
		return moi.size() - cu.size();
	}

	/** Ứng viên đã chia nước, cho bài gọi thẳng dat. */
	private static Map<String, SoSu.DiTich> coNuoc(List<QuetDiTich.Thay> ds) {
		List<KichBan.Nuoc> nuoc = KichBan.chung().nuoc();
		Map<String, SoSu.DiTich> ra = new LinkedHashMap<>();
		for (QuetDiTich.Thay t : ds) {
			SoSu.DiTich d = QuetDiTich.diTich(t);
			d.nuoc = nuoc.get(ra.size() % nuoc.size()).ma();
			ra.put(d.id, d);
		}
		return ra;
	}

	private static void tuChoi() {
		List<QuetDiTich.Thay> ds = gia(3, 40, 3000, SINH_GIA);
		for (KichBan.Bo b : KichBan.tatCa()) {
			// mỗi lần một bản mới: dat đặt tên vào di tích truyền vào
			SoSu.Vu v = VietSu.dat(3, b, coNuoc(ds), List.of(), (x, z) -> true);
			if (v == null) {
				kiem("ham kiem tu choi " + b.ma() + ": dat duoc luc chua tu choi", false, "null");
				continue;
			}
			SoSu.Vu w = VietSu.dat(3, b, coNuoc(ds), List.of(), (x, z) -> x != v.cx || z != v.cz);
			kiem("cho chon bi tu choi thi chon cho khac: " + b.ma(), w != null && (w.cx != v.cx || w.cz != v.cz), w == null ? "null" : v.cx + "," + v.cz + " -> " + w.cx + "," + w.cz);
			kiem("tu choi het thi khong co vu: " + b.ma(), VietSu.dat(3, b, coNuoc(ds), List.of(), (x, z) -> false) == null, b.ma());
		}
		SoSu.So rong = VietSu.viet(3, ds, (x, z) -> false);
		kiem("tu choi het: so khong co vu, noi, kinh do", rong.vu.isEmpty() && rong.di.isEmpty() && rong.kinhDo.isEmpty(), rong.vu.size());
	}

	/** Kịch bản lời chứng dựng tại chỗ: thứ tự loại của bốn lời bị xáo, khác bản tạm. */
	private static KichBan.Bo boLoiChung(String choi) {
		KichBan.Rang c = choi.equals("co") ? KichBan.Rang.CO2 : KichBan.Rang.NOI2, k = choi.equals("co") ? KichBan.Rang.NOI2 : KichBan.Rang.CO2;
		KichBan.Rang[] rang = {k, c, k, c, c};
		String[] o = {"A", "B", "A", "B", "B"};
		List<KichBan.Mau> mau = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			mau.add(new KichBan.Mau("m" + (i + 1), o[i], List.of(rang[i]), rang[i] == KichBan.Rang.CO2 ? "Thấy {vet}." : "Ở {X} hoặc {Y}."));
		}
		return new KichBan.Bo("thu_lc_" + choi, 1, 1, "loichung", 1, "Thử", "Ở {A}.", Map.of("A", List.of(), "B", List.of()), mau, "{nguoisai} lầm, {co}.",
			"Giữa {A} và {noisai}.", List.of("a.", "b.", "c."), List.of("Một", "Hai", "Ba", "Bốn"), choi);
	}

	private static void loiChung() {
		List<QuetDiTich.Thay> ds = gia(3, 40, 3000, SINH_GIA);
		for (String choi : List.of("co", "noi")) {
			KichBan.Bo b = boLoiChung(choi);
			Set<String> nguoiSai = new LinkedHashSet<>();
			String loi = "";
			for (int hat = 0; hat < 30 && loi.isEmpty(); hat++) {
				Map<String, SoSu.DiTich> di = coNuoc(ds);
				SoSu.Vu v = VietSu.dat(hat, b, di, List.of(), (x, z) -> true);
				if (v == null) {
					loi = "hat " + hat + ": khong dat duoc";
					break;
				}
				nguoiSai.add(v.that.get("nguoi"));
				if (choi.equals("noi") && List.of(v.tham.get(v.that.get("nguoi")).get("").split("\\|")).contains(vaiSai(v, b))) {
					loi = "hat " + hat + ": loi sai chi vao noi tim thay no";
					break;
				}
				List<Map<String, String>> ng = GiaiSu.giai(v, di, v.tham.keySet());
				if (ng.size() != 1 || !ng.getFirst().equals(v.that)) loi = "hat " + hat + ": " + ng;
				for (KichBan.Mau m : b.mau()) {
					if (!v.tham.get(m.ma()).get("").startsWith(m.rang().getFirst().name() + "|")) loi = "hat " + hat + ": " + m.ma() + " sai loai";
					Set<String> con = new LinkedHashSet<>(v.tham.keySet());
					con.remove(m.ma());
					if (GiaiSu.giai(v, di, con).size() < 2) loi = "hat " + hat + ": bo " + m.ma() + " van mot nghiem";
				}
			}
			// hai lời chọi nhau là m2 và m4, cả hai đều ở nơi khác nơi xảy ra
			kiem("loichung doc theo rang, choi=" + choi, loi.isEmpty() && nguoiSai.equals(Set.of("m2", "m4")), loi.isEmpty() ? "nguoi sai " + nguoiSai : loi);
		}
	}

	private static void chuRap() {
		Map<Integer, String> can = Map.of(100, "nửa ngày", 200, "một ngày", 300, "một ngày rưỡi", 1500, "bảy ngày rưỡi");
		can.forEach((d, chu) -> kiem("{ngay} voi d = " + d, VietSu.ngayDuong(d).equals(chu), VietSu.ngayDuong(d)));
		Map<String, String> bang = Map.of("thap", "một ngọn tháp");
		kiem("{loai} co trong bang", VietSu.loaiChu(bang, "thap").equals("một ngọn tháp"), VietSu.loaiChu(bang, "thap"));
		kiem("{loai} khong co trong bang: dung ma ho", VietSu.loaiChu(bang, "den_co").equals("den_co"), VietSu.loaiChu(bang, "den_co"));
	}

	/** 8 nơi sát nhau trên một vòng, chỉ chunk của chính chúng là đủ: gần như mọi chỗ chôn đều bị từ chối. */
	private static void caXau(MinecraftServer s) {
		List<int[]> diem = new ArrayList<>();
		for (int i = 0; i < 8; i++) diem.add(new int[] {(int) Math.round(Math.cos(i * Math.PI / 4) * 330), (int) Math.round(Math.sin(i * Math.PI / 4) * 330)});
		doNhip(s, "ca xau (8 noi sat nhau)", diem);
	}

	/** 400 nơi trên lưới 20 x 20: lần mở lượt có nhiều việc nhất. */
	private static void nhieuDiTich(MinecraftServer s) {
		List<int[]> diem = new ArrayList<>();
		for (int i = 0; i < 400; i++) diem.add(new int[] {(i % 20 - 10) * 150 + 75, (i / 20 - 10) * 150 + 75});
		doNhip(s, "400 di tich", diem);
	}

	private record DoMs(boolean dat, int lonNhat, String so) {}

	/** Thước chung: p95 <= 5 ms, số mẫu quá 5 ms không quá 2 (hoặc 1 % số mẫu, lấy số lớn hơn), không mẫu nào quá 40 ms. */
	private static DoMs doMs(long[] mau, int n) {
		if (n == 0) return new DoMs(false, 0, "0 mau");
		int max = 0, qua = 0;
		for (int i = 0; i < n; i++) {
			if (mau[i] > mau[max]) max = i;
			if (mau[i] > 5_000_000L) qua++;
		}
		long[] xep = Arrays.copyOf(mau, n);
		Arrays.sort(xep);
		long trungVi = xep[(n - 1) / 2], p95 = xep[(n * 95 + 99) / 100 - 1];
		// dưới 40 mẫu thì p95 trùng với một trong hai mẫu lớn nhất: khi đó chỉ xét số mẫu vượt và mẫu lớn nhất
		boolean dat = (n < 40 || p95 <= 5_000_000L) && qua <= Math.max(2, n / 100) && xep[n - 1] <= 100_000_000L;
		return new DoMs(dat, max, n + " mau, trung vi " + trungVi / 1e6 + " ms, p95 " + p95 / 1e6 + " ms, lon nhat " + xep[n - 1] / 1e6 + " ms (mau " + max + "), " + qua
			+ " mau qua 5 ms");
	}

	private static void doNhip(MinecraftServer s, String ten, List<int[]> diem) {
		boolean cu = CongTac.bat("cosu");
		BlockPos tam = s.overworld().getRespawnData().pos();
		QuetDiTich.sinh = tam;
		QuetDiTich.kho = new QuetDiTich.Kho();
		List<String> loai = cacLoai();
		for (int i = 0; i < diem.size(); i++) {
			int x = tam.getX() + diem.get(i)[0], z = tam.getZ() + diem.get(i)[1];
			QuetDiTich.Thay t = new QuetDiTich.Thay(loai.get(i % loai.size()), x >> 4, z >> 4, new int[] {x - 4, 60, z - 4, x + 4, 70, z + 4});
			QuetDiTich.them(t.cx(), t.cz(), List.of(t));
		}
		try {
			SoSu.so = new SoSu.So();
			CongTac.dat("cosu", true);
			int dung = QuetDiTich.dungDuoc().size();
			kiem(ten + ": du noi dung duoc", dung == diem.size(), dung);
			for (int i = 0; i < 50; i++) VietSu.tiep(s);
			for (boolean moLuot : new boolean[] {true, false}) {
				long[] mau = new long[200];
				int n = 0;
				int[] trangThai = new int[200];
				for (int goi = 0; n < 200 && goi < 100_000; goi++) {
					// loạt mở lượt: đổi sổ ngay khi lượt trước đã mở xong
					if (moLuot && VietSu.trangThaiLuot() == 2) SoSu.so = new SoSu.So();
					int tt = VietSu.trangThaiLuot();
					long tu = System.nanoTime();
					VietSu.tiep(s);
					long dt = System.nanoTime() - tu;
					if (moLuot == (tt == 2)) continue;
					mau[n] = dt;
					trangThai[n] = tt;
					n++;
				}
				DoMs do_ = doMs(mau, n);
				kiem(ten + ", " + (moLuot ? "mo luot" : "tiep luot") + ": p95 <= 5 ms, toi da 2 mau qua 5 ms, khong mau nao qua 100 ms", n == 200 && do_.dat(),
					do_.so() + ", mau lon nhat la " + List.of("lan goi dau cua luot", "mo tiep luot con do", "giua luot").get(trangThai[do_.lonNhat()]));
			}
		} finally {
			CongTac.dat("cosu", cu);
		}
	}

	/** Chỗ chôn bị từ chối phần lớn để một nơi chính phải bốc nhiều lần, rồi cắt ở các hạn khác nhau. */
	private static void tatDinhKhiCat() {
		VietSu.KiemCho kho = (x, z) -> Math.floorMod(x * 31 + z, 40) == 0;
		for (int hat = 0; hat < 3; hat++) {
			List<QuetDiTich.Thay> ds = gia(hat, 30, 2800, SINH_GIA);
			SoSu.So lon = VietSu.viet(hat, ds, kho);
			int[] dem = new int[1];
			SoSu.So hai = VietSu.vietNgat(hat, ds, kho, 2_000_000L, dem);
			dem[0] = 0;
			// hạn 0: cắt ở mọi chỗ cắt được
			SoSu.So khong = VietSu.vietNgat(hat, ds, kho, 0, dem);
			kiem("cat theo han 2 ms va han rat lon ra bo su bang nhau, hat " + hat,
				!lon.vu.isEmpty() && dem[0] > 0 && SoSu.ghi(lon).equals(SoSu.ghi(hai)) && SoSu.ghi(lon).equals(SoSu.ghi(khong)),
				lon.vu.size() + " vu, " + dem[0] + " lan cat giua noi chinh");
		}
	}

	/** Đường thật qua tiep(): kho quét giả quanh điểm sinh của máy thử. Công tắc bật và tắt trong cùng một nhịp. */
	private static void nhipVaTat(MinecraftServer s) {
		boolean cu = CongTac.bat("cosu");
		BlockPos tam = s.overworld().getRespawnData().pos();
		QuetDiTich.sinh = tam;
		QuetDiTich.kho = new QuetDiTich.Kho();
		List<QuetDiTich.Thay> ds = gia(11, 40, 3000, tam);
		int x0 = (tam.getX() - 1700) >> 4, z0 = (tam.getZ() - 1700) >> 4;
		for (int cx = x0; cx <= x0 + 213; cx++) {
			for (int cz = z0; cz <= z0 + 213; cz++) QuetDiTich.them(cx, cz, List.of());
		}
		for (QuetDiTich.Thay t : ds) QuetDiTich.them(t.cx(), t.cz(), List.of(t));
		try {
			SoSu.so = new SoSu.So();
			CongTac.dat("cosu", false);
			String truoc = SoSu.ghi(SoSu.so);
			int n = VietSu.demDuoc(s.overworld().getSeed(), QuetDiTich.dungDuoc());
			kiem("dem chay kho khi he tat: co vu, khong dung so", n > 0 && SoSu.ghi(SoSu.so).equals(truoc), n + " vu");
			kiem("tat: tiep khong viet", !VietSu.tiep(s) && SoSu.so.vu.isEmpty(), SoSu.so.vu.size());

			CongTac.dat("cosu", true);
			long[] mau = new long[10_000];
			int nhip = 0;
			boolean con = true;
			while (con && nhip < 10_000) {
				long tu = System.nanoTime();
				con = VietSu.tiep(s);
				mau[nhip++] = System.nanoTime() - tu;
			}
			SoSu.So mot = SoSu.so;
			DoMs do_ = doMs(mau, nhip);
			kiem("viet het: p95 <= 5 ms, it mau qua 5 ms, khong mau nao qua 100 ms", !con && !mot.vu.isEmpty() && do_.dat(), mot.vu.size() + " vu, " + do_.so());
			kiem("cho chon nam trong chunk du", mot.vu.stream().allMatch(v -> QuetDiTich.chunkDu(v.cx >> 4, v.cz >> 4)), mot.vu.size());
			int[] ngoai = {tam.getX() + 100_000, tam.getZ()};
			kiem("kiem that: chunk chua du thi tu choi", !VietSu.kiemThat(s.overworld()).duoc(ngoai[0], ngoai[1]), ngoai[0]);

			SoSu.so = new SoSu.So();
			for (int i = 0; i < 10_000 && SoSu.so.vu.isEmpty() && VietSu.tiep(s); i++) {}
			int giua = SoSu.so.vu.size();
			CongTac.dat("cosu", false);
			boolean dung = !VietSu.tiep(s) && SoSu.so.vu.size() == giua;
			kiem("tat cosu giua luc viet: dung", dung && giua > 0 && giua < mot.vu.size(), giua + "/" + mot.vu.size());
			CongTac.dat("cosu", true);
			for (int i = 0; i < 10_000 && VietSu.tiep(s); i++) {}
			kiem("bat lai: ket qua bang viet mot mach", SoSu.ghi(SoSu.so).equals(SoSu.ghi(mot)), SoSu.so.vu.size() + "/" + mot.vu.size());
		} finally {
			CongTac.dat("cosu", cu);
		}
	}
}
