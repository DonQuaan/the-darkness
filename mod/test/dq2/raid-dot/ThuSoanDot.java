package dq2raid;

import chung.Kiem;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

public class ThuSoanDot {
	record SanGia(String ma) implements Noi.San {
		public ServerLevel w() { return null; }
		public Vec3 tam() { return Vec3.ZERO; }
		public boolean xong() { return true; }
		public List<Vec3> cua() { return List.of(); }
		public List<Vec3> be() { return List.of(); }
		public void tra() {}
	}

	record TranGia(MoRaid.DeBai de, int so, int tang, Map<String, Object> nho) implements MoRaid.Tran {
		public UUID id() { return new UUID(1, 1); }
		public ServerLevel w() { return null; }
		public Noi.San san() { return new SanGia(de.sanMa()); }
		public List<ServerPlayer> nguoi() { return Collections.nCopies(so, null); }
		public Set<UUID> doi() { return Set.of(); }
		public int dot() { return 1; }
		public int soDot() { return de.soDot(); }
		public String chienDich() { return de.chienDich(); }
		public String he() { return de.he(); }
		public List<String> khe() { return new ArrayList<>(); }
		public int conSong() { return 0; }
		public Mob tha(String ma, int cua) { return null; }
		public void nhanHe(double mau, double st) {}
		public MoRaid.Diem diem(UUID ai) { return new MoRaid.Diem(); }
		public void dung(MoRaid.KetQua kq, String lyDo) {}
		public void bao(String chu) {}
	}

	/** Tám chiến dịch và sáu sân do gói khác viết: dựng kho riêng có đủ để thử việc rút, không phụ thuộc họ đã viết xong hay chưa. */
	static void deBai() throws Exception {
		Path goc = Files.createTempDirectory(Path.of("."), "kho");
		Files.createDirectories(goc.resolve("raid"));
		Files.createDirectories(goc.resolve("bang"));
		for (int i = 0; i < 8; i++) Files.writeString(goc.resolve("raid/cd_" + i + ".json"), "{\"ma\": \"cd_" + i + "\", \"ten\": \"x\"}");
		Files.writeString(goc.resolve("raid/ph_a.json"), "{\"ma\": \"ph_a\", \"ten\": \"x\"}");
		Files.writeString(goc.resolve("bang/san.json"), "{\"ma\": \"san\", \"muc\": {\"a\": {}, \"b\": {}, \"c\": {}, \"d\": {}, \"e\": {}, \"f\": {}}}");
		Kho2.nap(goc);
		SoTG.so(SoanDot.SO).entrySet().clear();
		SoanDot s = new SoanDot(new Random(6), List::of);
		s.dangKy();
		List<MoRaid.DeBai> ra = new ArrayList<>();
		int trung = 0;
		for (int i = 0; i < 300; i++) {
			MoRaid.DeBai d = s.deBai(2, 1);
			s.deBai(2, 1); // soạn mà không mở trận: không được làm hỏng trí nhớ
			for (MoRaid.DeBai c : ra.subList(Math.max(0, ra.size() - 3), ra.size())) if (c.chienDich().equals(d.chienDich()) || c.sanMa().equals(d.sanMa()) || c.he().equals(d.he())) trung++;
			s.batDau(new TranGia(d, 2, 1, new HashMap<>()));
			ra.add(d);
		}
		Set<String> cd = new HashSet<>(), san = new HashSet<>();
		for (MoRaid.DeBai d : ra) {
			cd.add(d.chienDich());
			san.add(d.sanMa());
		}
		Kiem.dung("300 trận: chiến dịch, sân, hệ không trùng ba trận gần nhất", trung == 0, trung);
		Kiem.dung("đủ tám chiến dịch, sáu sân, không lẫn mục khác", cd.size() == 8 && cd.stream().allMatch(x -> x.startsWith("cd_")) && san.equals(Set.of("a", "b", "c", "d", "e", "f")), cd + " " + san);
		TranGia la = new TranGia(new MoRaid.DeBai("cd_la", "tro", 5, "a"), 1, 1, new HashMap<>());
		MoRaid.soan = null;
		s.batDau(la);
		s.moDot(la, 1);
		Kiem.dung("trận của bộ soạn khác thì không ghi sổ, không báo", !SoanDot.nho("chien_dich").contains("cd_la") && la.nho().isEmpty(), "");
		Kiem.dung("chưa có dữ liệu quái, boss thì trả đợt rỗng, không ném lỗi", s.dot(new TranGia(ra.getFirst(), 1, 1, new HashMap<>()), 9).equals(new MoRaid.Dot(List.of(), "")), "");
	}

	static String quai(String ma, String khoa) {
		return Json2.chu(Kho2.mot("quai", ma), khoa, "");
	}

	/** Tính điểm lại từ dữ liệu gốc, không dùng hàm của mã đang thử. */
	static int diem(List<String> ds) {
		return ds.stream().mapToInt(m -> quai(m, "loai").equals("tinh_anh") ? 4 : 1).sum();
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		tui();
		so();
		chuDe();
		tran();
		trum();
		loiDan();
		deBai();
		Kiem.xong();
	}

	static MoRaid.Tran tranGia(int so, int tang) {
		return new TranGia(new MoRaid.DeBai("", "tro", 5, ""), so, tang, new HashMap<>());
	}

	/** Boss đã làm xong và đứng được trên sân khô, đọc thẳng từ tệp. */
	static boolean bossDung(String ma) {
		var b = Kho2.mot("boss", ma);
		return b != null && !Json2.chu(b, "kieu", "").equals("BOI") && !Json2.co(b, "nhap", false);
	}

	/** Hạng phải ra khi cần hạng h mà dữ liệu mới xong tới đâu đó: đúng hạng, không có thì hạng gần nhất. */
	static String hangPhai(String h) {
		Set<String> co = new HashSet<>();
		Kho2.tatCa("boss").forEach((ma, o) -> {
			if (bossDung(ma)) co.add(Json2.chu(o, "hang", ""));
		});
		for (String x : h.equals("S") ? List.of("S", "A", "B") : h.equals("A") ? List.of("A", "B", "S") : List.of("B", "A", "S")) if (co.contains(x)) return x;
		return "";
	}

	/** Chọn trùm trên danh sách dựng riêng đủ ba hạng, không phụ thuộc boss nào đã làm xong. */
	static void trum() {
		List<SoanDot.Trum> ds = new ArrayList<>();
		for (String h : List.of("B", "A", "S")) for (int i = 0; i < 8; i++) ds.add(new SoanDot.Trum(h + i, h, He.TAM_HE.get(i)));
		Random r = new Random(9);
		List<String> nho = new ArrayList<>();
		int sai = 0, trung = 0, s = 0, sau = 0, cungHe = 0;
		for (int i = 0; i < 3000; i++) {
			int tang = 1 + i % 12;
			String he = He.TAM_HE.get(r.nextInt(8)), x = SoanDot.chonTrum(ds, SoanDot.hang(tang, r.nextDouble()), he, nho, r);
			if (!(tang <= 2 ? "B" : tang <= 5 ? "A" : "AS").contains(x.substring(0, 1))) sai++;
			if (nho.subList(Math.max(0, nho.size() - 5), nho.size()).contains(x)) trung++;
			if (tang >= 6) sau++;
			if (x.startsWith("S")) s++;
			if (He.TAM_HE.get(x.charAt(1) - '0').equals(he)) cungHe++;
			nho.add(x);
		}
		Kiem.dung("hạng trùm đúng tầng, từ tầng 6 có cả A lẫn S", sai == 0 && s > sau / 4 && s < sau * 3 / 4, s + "/" + sau);
		Kiem.dung("túi tám trùm mỗi hạng vẫn không lặp trong năm trận", trung == 0, trung);
		Kiem.dung("trùm hay cùng hệ với trận nhưng không luôn luôn", cungHe > 900 && cungHe < 2400, cungHe);
		List<SoanDot.Trum> thieuS = ds.stream().filter(b -> !b.hang().equals("S")).toList(), thieuB = ds.stream().filter(b -> !b.hang().equals("B")).toList();
		boolean gan = true;
		for (int i = 0; i < 200; i++) gan &= SoanDot.chonTrum(thieuS, "S", "tro", List.of(), r).startsWith("A") && SoanDot.chonTrum(thieuB, "B", "tro", List.of(), r).startsWith("A");
		Kiem.dung("thiếu hạng S hay B thì lấy A, không nhảy hai bậc", gan, "");
		Kiem.dung("không có trùm nào thì rỗng, có một con thì cứ con ấy", SoanDot.chonTrum(List.of(), "B", "tro", List.of("x"), r).isEmpty()
			&& SoanDot.chonTrum(List.of(ds.getFirst()), "S", "loi", List.of("B0", "B0"), r).equals("B0"), "");
	}

	static void loiDan() {
		Set<String> mot = new HashSet<>();
		List<String> sai = new ArrayList<>();
		for (var c : SoanDot.CHU_DE) {
			mot.add(c.loiMot());
			// đi một mình thì không được dặn việc cần tới người thứ hai; cột chỉ có ở một sân
			for (String x : List.of("nhau", "cả đội", "chia người", "một người", "mỗi người", "người kia", "đồng đội")) if (c.loiMot().toLowerCase().contains(x)) sai.add(c.ma() + ": " + x);
			if ((c.loi() + c.loiMot()).contains("cột")) sai.add(c.ma() + ": cột");
			if ((c.loi() + c.loiMot()).contains("|") || c.loiMot().isBlank()) sai.add(c.ma() + ": dấu tách");
		}
		Kiem.dung("lời dặn khi đi một mình không cần đồng đội, không câu nào lặp", sai.isEmpty() && mot.size() == SoanDot.CHU_DE.size(), sai);
		var c = SoanDot.CHU_DE.stream().filter(x -> x.ma().equals("giap_lung")).findFirst().orElseThrow();
		Kiem.dung("lời báo đổi theo số người", SoanDot.loiBao(c, 1, 2, 6, "").contains(c.loiMot()) && SoanDot.loiBao(c, 2, 2, 6, "").contains(c.loi()) && !c.loi().equals(c.loiMot()), SoanDot.loiBao(c, 1, 2, 6, ""));
		// soạn hỏng: lỗi phải ra tới khung trận để khung dựng đợt thay, và lời báo không được nổ theo
		SoanDot hong = new SoanDot(new Random(7), () -> { throw new IllegalStateException("so boss hong"); });
		MoRaid.soan = hong;
		MoRaid.Tran t = tranGia(1, 1);
		Kiem.nem("sổ boss hỏng thì báo lỗi ra khung trận, không lặng lẽ bỏ trùm", () -> hong.dot(t, 5));
		hong.moDot(t, 5);
		Kiem.dung("đợt soạn hỏng không để lại kế hoạch dở", SoanDot.keHoach(t).dot.isEmpty() && SoanDot.keHoach(t).chuDe.isEmpty(), "");
	}

	static void tui() {
		Random r = new Random(1);
		List<String> tam = He.TAM_HE, nho = new ArrayList<>(), hai = new ArrayList<>();
		boolean ba = true, lien = true;
		for (int i = 0; i < 2000; i++) {
			String x = SoanDot.rut(tam, nho, 3, r), y = SoanDot.rut(List.of("5", "6", "7"), hai, 3, r);
			ba &= !nho.subList(Math.max(0, nho.size() - 3), nho.size()).contains(x);
			lien &= hai.isEmpty() || !hai.getLast().equals(y);
			nho.add(x);
			hai.add(y);
		}
		Kiem.dung("túi tám món không trùng ba lần gần nhất", ba && new HashSet<>(nho).size() == 8, new HashSet<>(nho).size());
		Kiem.dung("túi ba món không trùng liền và không xoay vòng cứng", lien && java.util.stream.IntStream.range(2, 2000).anyMatch(i -> hai.get(i).equals(hai.get(i - 2))), "");
		Kiem.dung("túi rỗng trả rỗng, túi một món trả món ấy", SoanDot.rut(List.of(), List.of("x"), 3, r).isEmpty() && SoanDot.rut(List.of("x"), List.of("x", "x"), 3, r).equals("x"), "");
		Kiem.dung("trộn hàng xen đều", SoanDot.xen(List.of(List.of("a", "a"), List.of("b", "b", "b", "b"))).equals(List.of("b", "a", "b", "b", "a", "b")), SoanDot.xen(List.of(List.of("a", "a"), List.of("b", "b", "b", "b"))));
	}

	static void so() {
		Kiem.dung("một mình đợt 1 tầng 1 là 12 điểm", SoanDot.nganSach(1, 1, 1, false) == 12, SoanDot.nganSach(1, 1, 1, false));
		Kiem.dung("đợt trùm chỉ bốn phần mười", SoanDot.nganSach(1, 1, 1, true) == 5, SoanDot.nganSach(1, 1, 1, true));
		boolean tang = true, tran = true;
		for (int n = 1; n < 15; n++) for (int d = 1; d < 8; d++) for (int t = 1; t < 40; t++) {
			int x = SoanDot.nganSach(n, d, t, false);
			tang &= SoanDot.nganSach(n + 1, d, t, false) >= x && SoanDot.nganSach(n, d + 1, t, false) >= x && SoanDot.nganSach(n, d, t + 1, false) >= x;
			tran &= x <= 90;
		}
		Kiem.dung("thêm người, đợt, tầng thì điểm không giảm", tang, "");
		Kiem.dung("điểm có trần 90", tran, "");
		Kiem.dung("hạng trùm theo tầng", SoanDot.hang(2, 0).equals("B") && SoanDot.hang(3, 0).equals("A") && SoanDot.hang(5, 0).equals("A") && SoanDot.hang(6, 0).equals("S") && SoanDot.hang(6, 0.9).equals("A"), "");
	}

	static void chuDe() {
		SoanDot s = new SoanDot(new Random(2), List::of);
		Set<String> ma = new HashSet<>(), ten = new HashSet<>(), loi = new HashSet<>();
		boolean phan = true;
		for (var c : SoanDot.CHU_DE) {
			ma.add(c.ma());
			ten.add(c.ten());
			loi.add(c.loi());
			phan &= Math.abs(c.mang().stream().mapToDouble(SoanDot.Mang::phan).sum() - 1) < 1e-9;
		}
		int n = SoanDot.CHU_DE.size();
		Kiem.dung("ít nhất 24 chủ đề, mã, tên, lời riêng", n >= 24 && ma.size() == n && ten.size() == n && loi.size() == n, n);
		Kiem.dung("các mảng của chủ đề cộng lại là 1", phan, "");
		// nhãn gõ sai thì không loài nào có: mọi nhãn phải là nết hoặc thân có thật
		Set<String> la = new HashSet<>();
		for (var c : SoanDot.CHU_DE) for (var m : c.mang()) la.addAll(m.nhan());
		la.remove("tinh_anh");
		la.removeAll(Kho2.tatCa("net").keySet());
		la.removeIf(x -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(net.minecraft.resources.Identifier.withDefaultNamespace(x)));
		Kiem.dung("mọi nhãn là nết hoặc thân có thật", la.isEmpty(), la);
		for (String he : He.TAM_HE) {
			var hop = SoanDot.CHU_DE.stream().filter(c -> SoanDot.hopHe(c, he, s.loai())).toList();
			long cach = hop.stream().map(SoanDot.ChuDe::cach).distinct().count();
			Kiem.dung("hệ " + he + " đủ chủ đề cho một trận bảy đợt", hop.size() >= 9 && cach >= 4, hop.size() + " chủ đề, " + cach + " cách đánh");
		}
	}

	static void tran() {
		SoanDot s = new SoanDot(new Random(3), List::of);
		s.dangKy();
		Kiem.dung("đã cắm vào raid", MoRaid.soan == s && MoRaid.NGHE.contains(s), "");
		int coSan = 0, xau = 0, saiDiem = 0, saiHang = 0, baCach = 0, trungChuDe = 0, saiHop = 0, dotSo = 0, trungHe = 0, trungCd = 0, trungDot = 0, trungTrum = 0, trungGoi = 0, dau = 0;
		double phanHe = 0, thapNhat = 1;
		List<String> he = new ArrayList<>(), cd = new ArrayList<>(), trum = new ArrayList<>();
		Set<Integer> soDot = new HashSet<>();
		Set<String> chuDe = new HashSet<>(), loai = new HashSet<>();
		int truoc = 0;
		for (int i = 0; i < 300; i++) {
			// giữa chừng dựng lại từ đầu như server vừa mở lại: trí nhớ phải nằm trong sổ
			if (i == 150) {
				MoRaid.NGHE.clear();
				s = new SoanDot(new Random(4), List::of);
				s.dangKy();
			}
			int so = 1 + i % 8, tang = 1 + i % 11;
			MoRaid.DeBai de = MoRaid.soan.deBai(so, tang);
			TranGia t = new TranGia(de, so, tang, new HashMap<>());
			MoRaid.phat(x -> x.batDau(t));
			if (!he.isEmpty() && he.getLast().equals(de.he())) trungHe++;
			if (!cd.isEmpty() && !de.chienDich().isEmpty() && cd.getLast().equals(de.chienDich())) trungCd++;
			if (de.soDot() == truoc) trungDot++;
			truoc = de.soDot();
			soDot.add(truoc);
			if (!He.TAM_HE.contains(de.he()) || !de.chienDich().isEmpty() && Kho2.mot("raid", de.chienDich()) == null) xau++;
			if (!de.sanMa().isEmpty()) coSan++;
			he.add(de.he());
			cd.add(de.chienDich());
			List<String> cach = new ArrayList<>();
			Set<String> cua = new HashSet<>();
			for (int d = 1; d <= de.soDot(); d++) {
				MoRaid.Dot x = MoRaid.soan.dot(t, d);
				if (MoRaid.soan.dot(t, d) != x) trungGoi++;
				boolean cuoi = d == de.soDot();
				dotSo++;
				for (String q : x.quai()) if (Kho2.mot("quai", q) == null || !Set.of("thu_dich", "tinh_anh").contains(quai(q, "loai")) || Json2.co(Kho2.mot("quai", q), "nhap", false) || quai(q, "than").contains("nautilus")) xau++;
				if (diem(x.quai()) != SoanDot.nganSach(so, d, tang, cuoi)) saiDiem++;
				if (d == 1 && x.quai().stream().anyMatch(q -> quai(q, "loai").equals("tinh_anh"))) dau++;
				loai.addAll(x.quai());
				double ph = (double) diem(x.quai().stream().filter(q -> quai(q, "he").equals(de.he())).toList()) / diem(x.quai());
				phanHe += ph;
				thapNhat = Math.min(thapNhat, ph);
				var c = SoanDot.keHoach(t).chuDe.get(d);
				if (!cua.add(c.ma())) trungChuDe++;
				chuDe.add(c.ma());
				cach.add(c.cach());
				int n = cach.size();
				if (n > 2 && cach.get(n - 1).equals(cach.get(n - 2)) && cach.get(n - 2).equals(cach.get(n - 3))) baCach++;
				// loài trong đợt phải mang nhãn của chủ đề
				for (String q : x.quai()) {
					Set<String> nhan = new HashSet<>(Set.of(quai(q, "than"), quai(q, "loai")));
					Json2.ds(Kho2.mot("quai", q), "net").forEach(o -> nhan.add(o.get("ma").getAsString()));
					if (c.mang().stream().allMatch(m -> Collections.disjoint(m.nhan(), nhan))) saiHop++;
				}
				if (cuoi == x.boss().isEmpty()) xau++;
				if (!cuoi) continue;
				var b = Kho2.mot("boss", x.boss());
				if (!bossDung(x.boss())) {
					xau++;
					continue;
				}
				String hang = Json2.chu(b, "hang", "");
				if (tang <= 2 ? !hang.equals(hangPhai("B")) : tang <= 5 ? !hang.equals(hangPhai("A")) : !List.of(hangPhai("A"), hangPhai("S")).contains(hang)) saiHang++;
				if (trum.subList(Math.max(0, trum.size() - 5), trum.size()).contains(x.boss())) trungTrum++;
				trum.add(x.boss());
			}
		}
		Kiem.dung("300 trận: không hai trận liền trùng hệ", trungHe == 0 && new HashSet<>(he).size() == 8, trungHe);
		Kiem.dung("dữ liệu thật: không hai trận liền trùng chiến dịch", trungCd == 0, trungCd + ", dữ liệu có " + Kho2.tatCa("raid").keySet().stream().filter(m -> m.startsWith("cd_")).count() + " chiến dịch");
		Kiem.dung("không hai trận liền cùng số đợt, đủ 5 6 7", trungDot == 0 && soDot.equals(Set.of(5, 6, 7)), soDot);
		Kiem.dung("trùm không lặp trong năm trận, qua cả lần mở lại server", trungTrum == 0 && trum.size() == 300, new HashSet<>(trum).size() + " con khác nhau");
		Kiem.dung("mọi mã trả về có thật, không bản nháp, không loài bơi, trùm chỉ ở đợt cuối", xau == 0, xau);
		Kiem.dung("mọi đợt tiêu đúng ngân sách", saiDiem == 0, saiDiem + "/" + dotSo);
		Kiem.dung("dữ liệu thật: hạng trùm đúng tầng, thiếu hạng thì lấy hạng gần nhất", saiHang == 0, saiHang);
		Kiem.dung("không ba đợt liền cùng cách đánh", baCach == 0, baCach);
		Kiem.dung("trong một trận không lặp chủ đề", trungChuDe == 0, trungChuDe);
		Kiem.dung("mọi chủ đề đều được dùng", chuDe.size() == SoanDot.CHU_DE.size(), chuDe.size());
		Kiem.dung("mọi con đều hợp chủ đề của đợt", saiHop == 0, saiHop);
		Kiem.gan("hệ chủ đạo chừng 60 %", phanHe / dotSo, 0.6, 0.08);
		Kiem.dung("đợt ít nhất vẫn hơn ba phần mười là hệ chủ đạo", thapNhat > 0.3, thapNhat);
		Kiem.dung("đợt 1 chưa có tinh anh", dau == 0, dau);
		Kiem.dung("gọi lại cùng một đợt thì không đổi", trungGoi == 0, trungGoi);
		Kiem.dung("sổ không phình", SoTG.so(SoanDot.SO).getAsJsonArray("chu_de").size() <= 24, SoTG.so(SoanDot.SO).getAsJsonArray("chu_de").size());
		Kiem.dung("dùng nhiều loài", loai.size() > 150, loai.size() + " loài, sân có mã ở " + coSan + " trận");
		// chỉ hai boss đang bật: vẫn ra trùm, và luân phiên
		List<String> bat = Kho2.tatCa("boss").values().stream().filter(o -> Json2.chu(o, "hang", "").equals("B") && bossDung(Json2.chu(o, "ma", ""))).limit(2).map(o -> Json2.chu(o, "ma", "")).toList();
		SoanDot it = new SoanDot(new Random(5), () -> bat);
		List<String> ra = new ArrayList<>();
		for (int i = 0; i < 8; i++) ra.add(it.dot(new TranGia(new MoRaid.DeBai("", "tro", 5, ""), 1, 1, new HashMap<>()), 5).boss());
		boolean doi = true;
		for (int i = 1; i < 8; i++) doi &= !ra.get(i).equals(ra.get(i - 1));
		Kiem.dung("chỉ lấy boss đang bật, còn hai con thì thay phiên", bat.containsAll(ra) && doi, ra);
		Kiem.dung("hạng cần không có con nào bật thì lấy hạng khác, không bỏ trống trùm", bat.contains(it.dot(new TranGia(new MoRaid.DeBai("", "tro", 5, ""), 1, 4, new HashMap<>()), 5).boss()), "");
		SoTG.so(SoanDot.SO).addProperty("he", "hỏng");
		Kiem.dung("sổ sai kiểu thì coi như chưa nhớ gì", He.TAM_HE.contains(it.deBai(1, 1).he()), "");
		Kiem.dung("trận thiếu hệ vẫn soạn được", !it.dot(new TranGia(new MoRaid.DeBai("", null, 5, ""), 0, 0, new HashMap<>()), 1).quai().isEmpty(), "");
		var c = SoanDot.CHU_DE.getFirst();
		Kiem.dung("lời báo", SoanDot.loiBao(c, 2, 2, 6, "").startsWith("Đợt 2/6: Cung Sau Hàng Khiên. "), SoanDot.loiBao(c, 2, 6, 6, "Vua Muối"));
	}
}
