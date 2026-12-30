package dq2raid;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Noi;
import dq2nen.loi.TuiRut;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Mười hai ngã rẽ với số thật trong dq2/raid, luật bầu và bốc, rồi chạy cả vòng nghỉ, mở đợt, xong đợt qua một Tran giả. */
public class ThuNgaRe {
	static final Vec3 TAM = new Vec3(0, 64, 0);
	static final List<Vec3> CUA = List.of(new Vec3(40, 64, 0), new Vec3(0, 64, 40), new Vec3(-40, 64, 0), new Vec3(0, 64, -40));
	static final Map<String, NgaRe.Nga> NGA = new LinkedHashMap<>();
	static final UUID A = new UUID(1, 1), B = new UUID(1, 2), C = new UUID(1, 3);

	/** Trận giả: không thế giới, không người; ghi lại hệ số, lời báo và các lần thả quái (lần nào cũng hụt). */
	static final class Tran implements MoRaid.Tran {
		final Map<String, Object> nho = new HashMap<>();
		final List<String> bao = new ArrayList<>(), tha = new ArrayList<>();
		final int soDot;
		double mau = 1, dau = 1;
		int dot = 1, conSong;

		Tran(int soDot) {
			this.soDot = soDot;
		}

		@Override public UUID id() { return A; }
		@Override public ServerLevel w() { return null; }
		@Override public Noi.San san() {
			return new Noi.San() {
				@Override public ServerLevel w() { return null; }
				@Override public Vec3 tam() { return TAM; }
				@Override public String ma() { return "thu"; }
				@Override public boolean xong() { return true; }
				@Override public List<Vec3> cua() { return CUA; }
				@Override public List<Vec3> be() { return List.of(TAM); }
				@Override public void tra() {}
			};
		}
		@Override public List<ServerPlayer> nguoi() { return List.of(); }
		@Override public Set<UUID> doi() { return Set.of(); }
		@Override public int dot() { return dot; }
		@Override public int soDot() { return soDot; }
		@Override public int tang() { return 1; }
		@Override public String chienDich() { return ""; }
		@Override public String he() { return "gai"; }
		@Override public List<String> khe() { return new ArrayList<>(); }
		@Override public int conSong() { return conSong; }
		@Override public Mob tha(String maQuai, int cua) {
			tha.add(maQuai + "@" + cua);
			return null;
		}
		@Override public void nhanHe(double m, double s) {
			mau *= m;
			dau *= s;
		}
		@Override public MoRaid.Diem diem(UUID ai) { return new MoRaid.Diem(); }
		@Override public void dung(MoRaid.KetQua kq, String lyDo) {}
		@Override public void bao(String chu) { bao.add(chu); }
		@Override public Map<String, Object> nho() { return nho; }
	}

	public static void main(String[] args) {
		Kiem.moGame();
		Kiem.moKho();
		Kho2.tatCa("raid").forEach((ma, o) -> {
			if (ma.startsWith("nr_")) NGA.put(ma, NgaRe.Nga.doc(ma, o));
		});
		duLieu();
		rut();
		bau();
		hinhHoc();
		tha();
		tran();
		Kiem.xong();
	}

	// ---------- Dữ liệu ----------
	static boolean coSo(String chu, long so) {
		return Pattern.compile("(?<![0-9])" + so + "(?![0-9])").matcher(chu).find();
	}

	static void duLieu() {
		Kiem.dung("du muoi hai nga re", NGA.size() == 12, NGA.size());
		Set<String> biet = Set.of("mau", "dau", "mau_het", "dau_het", "mau_trum", "dau_trum", "them", "tinh_anh", "tre", "cua", "giau", "han", "phat",
			"khong_guc", "thang", "tro_canh", "dong_an", "than_hon");
		Set<String> dang = new HashSet<>();
		NGA.forEach((ma, n) -> {
			JsonObject o = Kho2.mot("raid", ma), so = o.getAsJsonObject("so");
			Kiem.dung(ma + " dung kieu va du chu", o.get("kieu").getAsString().equals("nga_re") && n.loi().length() > 10 && n.hai().length() > 10 && n.moTa().length() > 20, n.ten());
			Kiem.dung(ma + " khong co so la", biet.containsAll(so.keySet()), so.keySet());
			boolean loi = !n.qua().isEmpty() || Math.min(Math.min(n.mau(), n.dau()), Math.min(n.mauTrum(), n.dauTrum())) < 1;
			boolean hai = n.them() + n.tinhAnh() > 0 || n.khongGuc() || n.han() > 0
				|| Math.max(Math.max(n.mau(), n.dau()), Math.max(n.mauTrum(), n.dauTrum())) > 1 || n.mauHet() > 1;
			Kiem.dung(ma + " vua co loi vua co hai", loi && hai, so);
			String chu = n.loi() + " " + n.hai(), thieu = "";
			for (String k : so.keySet()) {
				double v = so.get(k).getAsDouble();
				if (List.of("them", "tinh_anh", "tre", "han", "tro_canh", "dong_an", "than_hon").contains(k)) {
					if (!coSo(chu, (long) v)) thieu += k + " ";
				} else if (k.startsWith("mau") || k.startsWith("dau") || k.equals("phat")) {
					if (!chu.contains(Math.round(Math.abs(v - 1) * 100) + "%")) thieu += k + " ";
				}
			}
			Kiem.dung(ma + " chu noi dung so", thieu.isEmpty(), thieu);
			// hai cửa cùng bộ trường và cùng chiều tăng giảm thì người chơi làm y như nhau
			List<String> k = so.keySet().stream().map(x -> x + (x.startsWith("mau") || x.startsWith("dau") ? so.get(x).getAsDouble() > 1 ? "+" : "-" : "")).sorted().toList();
			Kiem.dung(ma + " khac cua khac", dang.add(k.toString()), k);
		});
	}

	// ---------- Rút cửa ----------
	static void rut() {
		Random r = new Random(5);
		TuiRut<String> tui = new TuiRut<>(List.copyOf(NGA.keySet()));
		Set<String> thay = new HashSet<>();
		boolean du = true, rieng = true, hopTrum = true;
		for (int tran = 0; tran < 200; tran++) {
			Set<String> daMoi = new HashSet<>();
			List<NgaRe.Nga> mot = NgaRe.rutCua(tui, NGA, 2, false, daMoi, r), hai = NgaRe.rutCua(tui, NGA, 3, true, daMoi, r);
			du &= mot.size() == 2 && hai.size() == 3;
			rieng &= daMoi.size() == 5;
			hopTrum &= hai.stream().allMatch(n -> NgaRe.hop(n, true));
			mot.forEach(n -> thay.add(n.ma()));
			hai.forEach(n -> thay.add(n.ma()));
		}
		Kiem.dung("lan dau hai cua, lan sau ba", du, "200 tran");
		Kiem.dung("mot tran khong moi lai cua cu", rieng, "5 cua moi tran");
		Kiem.dung("truoc trum chi con cua hop", hopTrum, "");
		Kiem.dung("cua nao cung co luc ra", thay.size() == 12, thay.size());
		for (String ma : List.of("nr_dua_chuong", "nr_gong_kim", "nr_phuc_binh", "nr_lang_gio"))
			Kiem.dung(ma + " khong moi truoc trum", !NgaRe.hop(NGA.get(ma), true) && NgaRe.hop(NGA.get(ma), false), "");
		Kiem.dung("tang sau khong moi cua tang tam mau", NgaRe.vuaTran(NGA.get("nr_da_day"), 50) && !NgaRe.vuaTran(NGA.get("nr_da_day"), 51), "");
		Kiem.dung("tang rat sau khong moi cua tang tam don", NgaRe.vuaTran(NGA.get("nr_nanh_sac"), 150) && !NgaRe.vuaTran(NGA.get("nr_nanh_sac"), 151), "");
		Kiem.dung("tang nao cung du ba cua truoc trum", NGA.values().stream().filter(n -> NgaRe.hop(n, true) && NgaRe.vuaTran(n, 9999)).count() >= 5, "");
		Kiem.dung("truoc trum van du ba cua", NGA.values().stream().filter(n -> NgaRe.hop(n, true)).count() >= 6, "");
	}

	// ---------- Bầu ----------
	static NgaRe.Bau bauMoi() {
		return new NgaRe.Bau(2, List.copyOf(NGA.values()).subList(0, 3), 300);
	}

	static void bau() {
		NgaRe.Bau b = bauMoi();
		b.bau(A, 1);
		b.bau(B, 1);
		b.bau(C, 0);
		b.bau(A, 9);
		NgaRe.Chot c = b.chon(List.of(A, B, C), new Random(1));
		Kiem.dung("theo so dong", c.cua() == 1 && !c.boc() && c.phieu() == 2, c);
		Kiem.dung("nguoi di roi khong con phieu", b.chon(List.of(C), new Random(1)).cua() == 0, b.chon(List.of(C), new Random(1)));
		b = bauMoi();
		b.bau(A, 0);
		b.bau(B, 2);
		Set<Integer> ra = new HashSet<>();
		boolean boc = true;
		Random r = new Random(3); // một nguồn chung: hạt giống liền nhau cho ra cùng một số đầu
		for (int i = 0; i < 100; i++) {
			c = b.chon(List.of(A, B), r);
			ra.add(c.cua());
			boc &= c.boc();
		}
		Kiem.dung("hoa thi boc giua hai cua bang phieu", ra.equals(Set.of(0, 2)) && boc, ra);
		ra.clear();
		for (int i = 0; i < 100; i++) ra.add(bauMoi().chon(List.of(A), r).cua());
		Kiem.dung("khong ai bau thi boc ca ba", ra.equals(Set.of(0, 1, 2)), ra);

		b = bauMoi();
		b.dung(A, -1);
		for (int i = 1; i < NgaRe.VAO_O; i++) b.dung(A, 2);
		Kiem.dung("di ngang o khong thanh phieu", b.phieu.isEmpty(), b.phieu);
		b.dung(A, 2);
		Kiem.dung("dung du lau trong o thi thanh phieu", Integer.valueOf(2).equals(b.phieu.get(A)), b.phieu);
		b.bau(A, 0);
		for (int i = 0; i < 10; i++) b.dung(A, 2);
		Kiem.dung("bam bang sau khi dung van doi duoc", Integer.valueOf(0).equals(b.phieu.get(A)), b.phieu);
		b.dung(A, -1);
		for (int i = 0; i < NgaRe.VAO_O; i++) b.dung(A, 2);
		Kiem.dung("buoc ra roi vao lai thi bau lai", Integer.valueOf(2).equals(b.phieu.get(A)), b.phieu);

		b = bauMoi();
		b.bau(A, 1);
		Kiem.dung("con nguoi chua bau thi doi", !b.buoc(Map.of(A, -1, B, -1)), b.phieu);
		b.bau(B, 0);
		Kiem.dung("ai cung bau thi dong luon", b.buoc(Map.of(A, -1, B, -1)), b.con);
		b = bauMoi();
		int nhip = 1;
		while (!b.buoc(Map.of(A, -1))) nhip++;
		Kiem.dung("het 15 giay thi dong", nhip * NgaRe.BUOC == 300, nhip);
		b = bauMoi();
		b.buoc(Map.of(A, -1));
		nhip = 1;
		while (!b.buoc(Map.of(A, 1))) nhip++;
		Kiem.dung("mot minh dung vao o la xong", nhip == NgaRe.VAO_O && b.chon(List.of(A), new Random(1)).cua() == 1, nhip);
		b = bauMoi();
		nhip = 1;
		while (!b.buoc(Map.of(A, 1))) nhip++;
		Kiem.dung("dung san trong o luc mo thi co them gio doc bang", nhip == NgaRe.VAO_O + NgaRe.CHO_DOC && b.chon(List.of(A), new Random(1)).cua() == 1, nhip);
		b = bauMoi();
		b.buoc(Map.of(A, 0));
		b.buoc(Map.of(A, -1));
		nhip = 1;
		while (!b.buoc(Map.of(A, 0))) nhip++;
		Kiem.dung("buoc ra roi vao lai thi het phai cho them", nhip == NgaRe.VAO_O, nhip);
	}

	static void hinhHoc() {
		for (int so = 2; so <= 3; so++) {
			List<Vec3> o = new ArrayList<>();
			for (int i = 0; i < so; i++) {
				double[] d = NgaRe.lech(i, so, 7);
				o.add(TAM.add(d[0], 0, d[1]));
			}
			boolean tach = true;
			for (int i = 0; i < so; i++) for (int j = i + 1; j < so; j++) tach &= o.get(i).distanceTo(o.get(j)) > 2 * NgaRe.BAN_KINH_O + 2;
			Kiem.dung(so + " o khong cham nhau", tach, o);
			Kiem.dung(so + " o chua tam san", NgaRe.oDung(TAM.x, TAM.y, TAM.z, o) == -1, "");
			Kiem.dung(so + " o dung giua o nao ra o ay", NgaRe.oDung(o.get(1).x + 1, o.get(1).y, o.get(1).z - 1, o) == 1, "");
			Kiem.dung(so + " o dung cao tren o khong tinh", NgaRe.oDung(o.get(0).x, o.get(0).y + 6, o.get(0).z, o) == -1, "");
		}
		String huong = "";
		for (Vec3 v : CUA) huong += NgaRe.huong(v.x, v.z) + " ";
		Kiem.dung("goi dung ten bon cua", huong.equals("đông nam tây bắc "), huong);
		Map<String, JsonObject> quai = Kho2.tatCa("quai");
		List<String> tinh = NgaRe.tinhAnh(quai, Set.of(), "gai");
		Kiem.dung("co tinh anh de tha", !tinh.isEmpty() && tinh.stream().allMatch(m -> quai.get(m).get("loai").getAsString().equals("tinh_anh") && !quai.get(m).has("nhap")), tinh.size());
		String vung = quai.get(tinh.getFirst()).get("vung").getAsString();
		List<String> cungVung = NgaRe.tinhAnh(quai, Set.of(tinh.getFirst()), "khong_co");
		Kiem.dung("tinh anh cung vung voi quan da ra", !cungVung.isEmpty() && cungVung.stream().allMatch(m -> quai.get(m).get("vung").getAsString().equals(vung)), cungVung);
	}

	// ---------- Thả quái thêm ----------
	static NgaRe.Trang trang(String ma, int cuaDau) {
		NgaRe.Nga n = NGA.get(ma);
		NgaRe.Trang tr = new NgaRe.Trang();
		tr.dang = n;
		tr.conThem = n.them();
		tr.conTinh = n.tinhAnh();
		tr.choTre = n.tre() * 20;
		tr.cuaDau = cuaDau;
		tr.loaiTran.add("thuong");
		tr.loaiTinh = List.of("tinh");
		return tr;
	}

	/** Chạy các nhịp tới khi thả hết, trả các lần thả dạng loài@cửa; nhipDau nhận nhịp có con đầu tiên. */
	static List<String> thaHet(NgaRe.Trang tr, int[] nhipDau) {
		List<String> ra = new ArrayList<>();
		for (int i = 1; i <= 200 && tr.conNo() > 0; i++) {
			NgaRe.thaThem(tr, 5, (ma, cua) -> ra.add(ma + "@" + cua));
			if (nhipDau[0] == 0 && !ra.isEmpty()) nhipDau[0] = i;
		}
		return ra;
	}

	static void tha() {
		int[] dau = {0};
		List<String> ra = thaHet(trang("nr_bien_nguoi", -1), dau);
		Kiem.dung("bien nguoi tha dung 12 con o cua bat ky", ra.size() == 12 && ra.stream().allMatch("thuong@-1"::equals) && dau[0] == 1, ra.size());
		ra = thaHet(trang("nr_mot_cua", 3), new int[] {0});
		Kiem.dung("don mot cua ra dung mot cua", ra.size() == 10 && ra.stream().allMatch("thuong@3"::equals), ra);
		ra = thaHet(trang("nr_gong_kim", 1), dau = new int[] {0});
		Kiem.dung("gong kim xen ke hai cua doi dien", ra.size() == 10 && ra.stream().filter("thuong@1"::equals).count() == 5 && ra.stream().filter("thuong@3"::equals).count() == 5, ra);
		Kiem.dung("gong kim cho 10 giay", dau[0] * NgaRe.BUOC == 200, dau[0]);
		ra = thaHet(trang("nr_phuc_binh", 0), dau = new int[] {0});
		Kiem.dung("phuc binh cho 30 giay roi moi ra", ra.size() == 14 && dau[0] * NgaRe.BUOC == 600, dau[0]);
		ra = thaHet(trang("nr_dau_dan", -1), new int[] {0});
		Kiem.dung("san dau dan tha hai tinh anh", ra.equals(List.of("tinh@-1", "tinh@-1")), ra);
		NgaRe.Trang tr = trang("nr_bien_nguoi", -1);
		tr.loaiTran.add("qua_to");
		List<String> duoc = new ArrayList<>();
		for (int i = 0; i < 100 && tr.conNo() > 0; i++) NgaRe.thaThem(tr, 0, (ma, cua) -> !ma.equals("qua_to") && duoc.add(ma));
		Kiem.dung("mot loai khong ra duoc khong lam mat ca dam", duoc.size() == 12, duoc.size());
		tr = trang("nr_gong_kim", 1);
		int bao = 0;
		for (int i = 0; i < 40; i++) if (NgaRe.thaThem(tr, 30, (ma, cua) -> true)) bao++;
		Kiem.dung("san dong luc het gio cho thi chua bao quan them", bao == 0 && tr.conNo() == 10, bao);
		for (int i = 0; i < 40; i++) if (NgaRe.thaThem(tr, 0, (ma, cua) -> true)) bao++;
		Kiem.dung("quan them ra that moi bao, mot lan", bao == 1 && tr.conNo() == 0, bao);
		tr = trang("nr_bien_nguoi", -1);
		List<String> goi = new ArrayList<>();
		NgaRe.thaThem(tr, 30, (ma, cua) -> goi.add(ma));
		Kiem.dung("san dong thi chua tha them", goi.isEmpty() && tr.conNo() == 12, goi);
		for (int i = 0; i < NgaRe.HUT_TOI_DA; i++) NgaRe.thaThem(tr, 0, (ma, cua) -> false);
		Kiem.dung("tha hut mai thi bo", tr.conNo() == 0, tr.conNo());
		tr = trang("nr_bien_nguoi", -1);
		tr.loaiTran.clear();
		NgaRe.thaThem(tr, 0, (ma, cua) -> true);
		Kiem.dung("khong biet loai nao thi khong giu dot", tr.conNo() == 0, tr.conNo());
	}

	// ---------- Cả vòng qua trận giả ----------
	static void tran() {
		NgaRe n = new NgaRe();
		Tran t = new Tran(5);
		n.nghi(t, 2);
		Kiem.dung("cong tac tat thi khong co nga re", NgaRe.trang(t).bau == null && n.nghiXong(t), "raid2 chua bat");

		n.mo(t, 2);
		NgaRe.Trang tr = NgaRe.trang(t);
		Kiem.dung("mo bau hai cua, hai o", tr.bau != null && tr.bau.cua.size() == 2 && tr.bau.o.size() == 2, tr.bau.cua.size());
		for (int i = 0; i < 29; i++) n.nhip(t, i);
		Kiem.dung("chua du 15 giay thi khung phai doi", !n.nghiXong(t), tr.bau.con);
		n.nhip(t, 29);
		Kiem.dung("het gio thi chot mot cua", n.nghiXong(t) && tr.cho != null && tr.bau == null, tr.cho == null ? null : tr.cho.ma());
		Set<String> dau = new HashSet<>(tr.daMoi);
		n.moDot(t, 3);
		n.nghi(t, 3);
		n.mo(t, 4);
		Kiem.dung("lan hai ba cua khac lan dau, hop truoc trum",
			tr.bau.cua.size() == 3 && tr.bau.cua.stream().allMatch(x -> !dau.contains(x.ma()) && NgaRe.hop(x, true)), tr.bau.cua.stream().map(NgaRe.Nga::ma).toList());
		n.moDot(t, 5);
		Kiem.dung("khung mo dot som thi tu chot", tr.bau == null && tr.dang != null, tr.dang == null ? null : tr.dang.ma());

		PhuocLuat.Nguoi cho = new PhuocLuat.Nguoi(), xong = new PhuocLuat.Nguoi();
		cho.moi = PhuocLuat.kho(Kho2.tatCa("raid").values()).subList(0, 3);
		PhuocLuat.so(t).put(A, cho);
		PhuocLuat.so(t).put(B, xong);
		Kiem.dung("chot duong xong chi mo lai bang phuoc cho nguoi chua chon", NgaRe.choPhuoc(t, A) && !NgaRe.choPhuoc(t, B) && !NgaRe.choPhuoc(t, C), "");

		for (NgaRe.Nga x : NGA.values()) heSo(n, x);
		quaGio(n);
		giaoKeo(n);
		trum(n);
		themQuai(n);

		t = new Tran(5);
		n.mo(t, 2);
		n.het(t, MoRaid.KetQua.THUA);
		Kiem.dung("thua giua luc bau thi dong bau", n.nghiXong(t) && NgaRe.trang(t).cho == null, "");
		n.don(t);
		Kiem.dung("don het trang thai cua tran", t.nho().isEmpty(), t.nho().keySet());
	}

	static Tran chon(NgaRe n, NgaRe.Nga x, int soDot) {
		Tran t = new Tran(soDot);
		NgaRe.trang(t).loaiTran.add("q_bai_trieu_cam_coc");
		NgaRe.trang(t).cho = x;
		t.dot = 3;
		n.moDot(t, 3);
		return t;
	}

	static void heSo(NgaRe n, NgaRe.Nga x) {
		Tran t = chon(n, x, 5);
		boolean ap = Math.abs(t.mau - x.mau() * x.mauHet()) < 1e-9 && Math.abs(t.dau - x.dau() * x.dauHet()) < 1e-9;
		n.nghi(t, 3);
		boolean tra = Math.abs(t.mau - x.mauHet()) < 1e-9 && Math.abs(t.dau - x.dauHet()) < 1e-9;
		Kiem.dung(x.ma() + " ap vao dot ke roi tra lai", ap && tra, t.mau + " " + t.dau);
	}

	static void quaGio(NgaRe n) {
		NgaRe.Nga x = NGA.get("nr_dua_chuong");
		Kiem.dung("dung gio thi co qua", NgaRe.xetQua(x, x.han() * 20, false) == NgaRe.Thuong.TRAO, "");
		Tran t = chon(n, x, 5);
		for (int i = 0; i <= x.han() * 2; i++) n.nhip(t, i);
		Kiem.dung("sap het gio co nhac", t.bao.stream().filter(s -> s.startsWith("Còn ")).count() == 2, t.bao);
		Kiem.dung("chuong do thi bao ngay mot lan", t.bao.stream().filter(s -> s.startsWith("Chuông đổ")).count() == 1, t.bao);
		n.nghi(t, 3);
		Kiem.dung("qua gio thi quai manh len ca tran", Math.abs(t.mau - x.phat()) < 1e-9 && Math.abs(t.dau - x.phat()) < 1e-9, t.mau);
	}

	static void giaoKeo(NgaRe n) {
		NgaRe.Nga x = NGA.get("nr_dung_vung");
		Tran t = chon(n, x, 5);
		NgaRe.Trang tr = NgaRe.trang(t);
		n.nguoiChet(t, null);
		n.nguoiChet(t, null);
		Kiem.dung("co nguoi nga thi mat qua, bao mot lan", NgaRe.xetQua(x, 100, tr.guc) == NgaRe.Thuong.CO_NGUOI_GUC && t.bao.size() == 1, t.bao);
		n.nghi(t, 3);
		n.moDot(t, 4);
		Kiem.dung("dot sau tinh lai tu dau", !tr.guc && tr.dang == null, "");
		NgaRe.Nga no = NGA.get("nr_no_mau");
		Kiem.dung("no mau cho toi khi thang", NgaRe.xetQua(no, 0, false) == NgaRe.Thuong.CHO_THANG, "");
		t = chon(n, no, 5);
		n.nghi(t, 3);
		Kiem.dung("no mau con giu qua sau dot", NgaRe.trang(t).no.equals(List.of(no)), NgaRe.trang(t).no.size());
		n.het(t, MoRaid.KetQua.RUT);
		Kiem.dung("rut lui thi mat phan no mau", NgaRe.trang(t).no.isEmpty(), "");
	}

	static void trum(NgaRe n) {
		NgaRe.Nga x = NGA.get("nr_lang_gio");
		Tran t = chon(n, x, 5);
		n.nghi(t, 3);
		n.moDot(t, 4);
		Kiem.dung("dot thuong sau do chua dinh he so trum", Math.abs(t.mau - 1) < 1e-9 && Math.abs(t.dau - 1) < 1e-9, t.mau);
		n.nghi(t, 4);
		n.moDot(t, 5);
		Kiem.dung("dot trum nhan he so da hen", Math.abs(t.mau - x.mauTrum()) < 1e-9 && Math.abs(t.dau - x.dauTrum()) < 1e-9, t.mau + " " + t.dau);
	}

	static void themQuai(NgaRe n) {
		Tran t = chon(n, NGA.get("nr_phuc_binh"), 5);
		NgaRe.Trang tr = NgaRe.trang(t);
		n.nhip(t, 0);
		Kiem.dung("phuc binh chua ra ngay", t.tha.isEmpty(), t.tha);
		Kiem.dung("con quan cho thi dot chua xong", !n.choXong(t, 3), tr.conNo());
		n.nhip(t, 10);
		Kiem.dung("san sach som thi phuc binh ra luon", t.tha.size() == 1 && t.tha.getFirst().startsWith("q_bai_trieu_cam_coc@"), t.tha);
		Kiem.dung("phuc binh ra thi bao cua", t.bao.stream().anyMatch(s -> s.contains("cửa ")), t.bao);
		for (int i = 0; i < NgaRe.HUT_TOI_DA; i++) n.nhip(t, 20 + i);
		Kiem.dung("khung khong cho tha thi dot van ket duoc", n.choXong(t, 3), tr.conNo());
		t = chon(n, NGA.get("nr_bien_nguoi"), 3);
		Kiem.dung("dot trum khong giu tran vi quan them", n.choXong(t, 3), NgaRe.trang(t).conNo());
		for (int i = 0; i < 25; i++) n.nhip(t, i);
		Kiem.dung("dot trum thoi tha sau 10 giay", NgaRe.trang(t).conNo() == 0, NgaRe.trang(t).conNo());
	}
}
