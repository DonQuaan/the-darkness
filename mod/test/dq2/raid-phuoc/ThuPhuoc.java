package dq2raid;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Noi;
import dq2raid.PhuocLuat.Muc;
import dq2raid.PhuocLuat.Nguoi;
import dq2raid.PhuocLuat.Tinh;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

public class ThuPhuoc {
	/** Trận giả: chỉ có đội và ngăn nhớ, đủ cho sổ phước. */
	record TranGia(Set<UUID> doi, Map<String, Object> nho) implements MoRaid.Tran {
		public UUID id() { return new UUID(1, 1); }
		public ServerLevel w() { return null; }
		public Noi.San san() { return null; }
		public List<ServerPlayer> nguoi() { return List.of(); }
		public int dot() { return 1; }
		public int soDot() { return 6; }
		public int tang() { return 1; }
		public String chienDich() { return ""; }
		public String he() { return "tro"; }
		public List<String> khe() { return List.of(); }
		public int conSong() { return 0; }
		public Mob tha(String ma, int cua) { return null; }
		public void nhanHe(double mau, double st) {}
		public MoRaid.Diem diem(UUID ai) { return new MoRaid.Diem(); }
		public void dung(MoRaid.KetQua kq, String lyDo) {}
		public void bao(String chu) {}
	}

	static List<Muc> kho;
	static final UUID A = new UUID(0, 1), B = new UUID(0, 2);

	static Muc m(String ma) {
		return kho.stream().filter(x -> x.ma().equals(ma)).findFirst().orElseThrow(() -> new AssertionError("khong co " + ma));
	}

	static TranGia tran(UUID... ai) {
		return new TranGia(new LinkedHashSet<>(List.of(ai)), new HashMap<>());
	}

	static Tinh tinh(double mauMinh, double mauDoi, double cach, boolean roi, boolean chay, boolean khom, boolean nga, boolean ban, int chuoi, boolean doiCon) {
		return new Tinh(mauMinh, mauDoi, cach, roi, chay, khom, nga, ban, chuoi, doiCon);
	}

	static void duLieu() {
		long tep = Kho2.tatCa("raid").values().stream().filter(o -> o.has("kieu") && o.get("kieu").getAsString().equals("phuoc")).count();
		Kiem.dung("co 24 phuoc", tep == 24 && kho.size() == 24, tep + " tep, " + kho.size() + " doc duoc");
		long doiCach = kho.stream().filter(x -> !x.luat().equals("chi_so")).count();
		Kiem.dung("it nhat 12 phuoc doi cach danh", doiCach >= 12, doiCach);
		Kiem.dung("ten khong trung", kho.stream().map(Muc::ten).distinct().count() == kho.size(), "ten");
		Kiem.dung("mo ta gon", kho.stream().allMatch(x -> x.moTa().length() >= 30 && x.moTa().length() <= 110 && !x.moTa().contains("\u2014")),
			kho.stream().mapToInt(x -> x.moTa().length()).max().orElse(0));
		for (Muc x : kho) {
			if (x.luat().equals("chi_so")) { // cộng số thì phải có cả được lẫn mất
				List<Boolean> loi = new ArrayList<>();
				x.so().entrySet().stream().filter(e -> !e.getKey().equals("toi_da_chong")).forEach(e -> loi.add(switch (e.getKey()) {
					case "chiu", "hoi" -> e.getValue() < 1;
					case "mau", "toc", "toc_danh", "gay", "loc" -> e.getValue() > 1;
					default -> e.getValue() > 0;
				}));
				Kiem.dung(x.ma() + " co gia phai tra", loi.contains(true) && loi.contains(false), x.so());
			} else Kiem.dung(x.ma() + " du so cho luat " + x.luat(), doSo(x), x.so());
		}
	}

	/** Phước đổi cách đánh phải thật sự làm gì đó: hoặc đổi hệ số trong một tình huống, hoặc có đủ số cho việc nó làm trong game. */
	static boolean doSo(Muc x) {
		List<String> can = switch (x.luat()) {
			case "no_lan" -> List.of("moi", "he", "ban_kinh");
			case "khien_dung" -> List.of("giay", "lau", "hoi");
			case "tra_khien" -> List.of("he", "nhip");
			case "day_lui" -> List.of("nguong", "ban_kinh", "cham", "hoi");
			case "ha_hoi" -> List.of("mau_hoi");
			default -> List.of();
		};
		if (!can.isEmpty()) return x.so().keySet().containsAll(can);
		for (int i = 0; i < 64; i++) {
			Tinh t = tinh((i & 1) == 0 ? 1 : 0.2, (i & 2) == 0 ? 1 : 0.1, (i & 4) == 0 ? 2 : 12, (i & 8) != 0, (i & 8) != 0, (i & 16) != 0,
				(i & 32) != 0, (i & 32) != 0, (i & 16) == 0 ? 0 : 3, (i & 4) != 0 && (i & 16) == 0);
			if (PhuocLuat.gay(List.of(x), t) != 1 || PhuocLuat.chiu(List.of(x), t) != 1) return true;
		}
		return false;
	}

	static void rut() {
		Random r = new Random(7);
		boolean dung = true, coDoi = false, coVai = false;
		Set<String> gap = new HashSet<>();
		for (int i = 0; i < 3000; i++) {
			List<Muc> daCo = List.of(m("ph_don_thu_nam"), m("ph_nanh_sac"));
			List<Muc> ra = PhuocLuat.rut(kho, daCo, 1, false, r);
			dung &= ra.size() == 3 && ra.stream().map(Muc::loai).distinct().count() == 3 && !ra.contains(m("ph_don_thu_nam"))
				&& ra.stream().noneMatch(x -> x.canDoi() || x.canVai());
			ra.forEach(x -> gap.add(x.ma()));
			List<Muc> doi = PhuocLuat.rut(kho, List.of(), 4, true, r);
			coDoi |= doi.stream().anyMatch(Muc::canDoi);
			coVai |= doi.stream().anyMatch(Muc::canVai);
		}
		Kiem.dung("ba phuoc khac loai, khong lap, di mot minh khong ra phuoc dong doi hay phuoc vai", dung, "3000 luot");
		Kiem.dung("phuoc chong duoc thi van ra lai", gap.contains("ph_nanh_sac"), gap.size());
		Muc nanh = m("ph_nanh_sac"), tay = m("ph_tay_nhanh");
		boolean thoi = true, van = false;
		for (int i = 0; i < 1000; i++) {
			List<Muc> ra = PhuocLuat.rut(kho, List.of(nanh, nanh, tay, tay, tay), 1, false, r);
			thoi &= !ra.contains(nanh);
			van |= ra.contains(tay);
		}
		Kiem.dung("Nanh Sac du hai lan thi thoi ra, phuoc khong ghi tran thi van chong", thoi && van, nanh.so());
		Kiem.dung("hai lan Nanh Sac con duoi tran lop don", PhuocLuat.gay(List.of(nanh, nanh), Tinh.THUONG) < 1.35 && PhuocLuat.chiu(List.of(nanh, nanh), Tinh.THUONG) < 1.3
			&& PhuocLuat.gay(List.of(nanh, nanh, nanh), Tinh.THUONG) > 1.35, "1,35 va 1,30");
		Kiem.dung("di doi va co vai thi ra du loai ay", coDoi && coVai, coDoi + " " + coVai);
		Kiem.dung("kho rong khong treo", PhuocLuat.rut(List.of(), List.of(), 1, true, r).isEmpty(), "rong");
		// mỗi trận tối đa sáu lần chọn: đường nào cũng còn đủ ba
		boolean du = true;
		for (int i = 0; i < 500; i++) {
			List<Muc> co = new ArrayList<>();
			for (int k = 0; k < 11; k++) {
				List<Muc> ra = PhuocLuat.rut(kho, co, 1, false, r);
				du &= ra.size() == 3;
				co.add(ra.get(r.nextInt(ra.size())));
			}
		}
		Kiem.dung("chon 11 lan van con du ba", du, "500 duong");
	}

	static void chon() {
		Random r = new Random(3);
		TranGia t = tran(A, B);
		PhuocLuat.moi(t, 1, List.of(A, B), kho, 400, u -> true, r);
		Nguoi a = PhuocLuat.cua(t, A), b = PhuocLuat.cua(t, B);
		Kiem.dung("moi nguoi duoc ba phuoc rieng", a.moi.size() == 3 && b.moi.size() == 3, a.moi.size() + " " + b.moi.size());
		Kiem.dung("chua chon thi chua xong", !PhuocLuat.xong(t, List.of(A, B)), "cho");
		Kiem.dung("sai dot, sai so thu tu thi bo", PhuocLuat.chon(a, 2, 0) == null && PhuocLuat.chon(a, 1, 3) == null && PhuocLuat.chon(a, 1, -1) == null, a.co.size());
		Muc lay = a.moi.get(1);
		Kiem.dung("chon dung thi nhan", PhuocLuat.chon(a, 1, 1) == lay && a.co.equals(List.of(lay)), lay.ma());
		Kiem.dung("khong chon hai lan", PhuocLuat.chon(a, 1, 0) == null && a.co.size() == 1, a.co.size());
		Kiem.dung("mot nguoi con cho thi ca doi chua xong", !PhuocLuat.xong(t, List.of(A, B)) && PhuocLuat.xong(t, List.of(A)), "B");
		boolean som = true;
		for (int i = 0; i < 39; i++) som &= PhuocLuat.troi(t, 10, r).isEmpty();
		Kiem.dung("chua du 20 giay thi chua boc", som && b.co.isEmpty(), b.conCho);
		Map<UUID, Muc> boc = PhuocLuat.troi(t, 10, r);
		Kiem.dung("du 20 giay thi boc giup", boc.size() == 1 && b.co.size() == 1 && boc.get(B) == b.co.getFirst() && PhuocLuat.xong(t, List.of(A, B)), boc.keySet());
		PhuocLuat.moi(t, 2, List.of(A), kho, 400, u -> true, r);
		PhuocLuat.moi(t, 3, List.of(A), kho, 400, u -> true, r);
		Kiem.dung("luot treo duoc boc truoc khi phat luot moi", a.co.size() == 2 && a.dot == 3 && a.moi.size() == 3, a.co.size());
		PhuocLuat.troi(t, Integer.MAX_VALUE, r);
		Kiem.dung("mo dot moi thi ep het", a.co.size() == 3 && a.moi.isEmpty(), a.co.size());
		Kiem.dung("nguoi ngoai khong co so", PhuocLuat.cua(t, new UUID(9, 9)) == null && PhuocLuat.xong(t, List.of(new UUID(9, 9))), "ngoai");
		a.soDon = 4;
		a.mucTieu = B;
		a.quen();
		Kiem.dung("thoat thi quen so dem, giu phuoc", a.soDon == 0 && a.mucTieu == null && a.co.size() == 3, a.co.size());
	}

	/** Các móc trận của Phuoc với trận giả (không có thế giới): phần sổ vẫn phải chạy đúng. */
	static void phatTran() {
		Phuoc p = new Phuoc();
		TranGia t = tran(A, B);
		Kiem.dung("tran khong con ai thi khong giu gio nghi", p.nghiXong(t), "rong");
		PhuocLuat.moi(t, 1, List.of(A), kho, 400, u -> true, new Random(1));
		Nguoi a = PhuocLuat.cua(t, A);
		for (int i = 1; i < 40; i++) p.nhip(t, i * 10);
		Kiem.dung("39 nhip tran chua boc", a.co.isEmpty() && a.moi.size() == 3, a.conCho);
		p.nhip(t, 400);
		Kiem.dung("nhip thu 40 boc giup", a.co.size() == 1 && a.moi.isEmpty(), a.co.size());
		PhuocLuat.moi(t, 2, List.of(A), kho, 400, u -> true, new Random(2));
		p.moDot(t, 3);
		Kiem.dung("dot moi mo thi khong con ai treo", a.co.size() == 2 && a.moi.isEmpty(), a.co.size());
		p.don(t);
		Kiem.dung("don tran la xoa so", t.nho().isEmpty() && PhuocLuat.cua(t, A) == null, t.nho().size());
	}

	static void demDon() {
		Nguoi n = new Nguoi();
		PhuocLuat.ghiDon(n, A, 100);
		PhuocLuat.ghiDon(n, A, 112);
		Kiem.dung("danh cung con thi noi chuoi", n.chuoi == 2 && n.soDon == 2, n.chuoi);
		Kiem.dung("don quet cung nhip khong tinh", !PhuocLuat.ghiDon(n, B, 112) && n.soDon == 2 && A.equals(n.mucTieu) && n.chuoi == 2, n.soDon);
		Kiem.dung("doi con o nhip khac thi chuoi lai tu dau", PhuocLuat.ghiDon(n, B, 124) && n.chuoi == 1 && B.equals(n.mucTieu) && n.soDon == 3, n.chuoi);
	}

	static void heSo() {
		Tinh thuong = Tinh.THUONG;
		for (Muc x : kho) if (!x.luat().equals("chi_so") && !List.of("mo_hang", "xa", "roi", "chay", "tua_lung").contains(x.luat()))
			Kiem.dung(x.ma() + " khong doi he so o tinh huong thuong", PhuocLuat.gay(List.of(x), thuong) == 1 && PhuocLuat.chiu(List.of(x), thuong) == 1, x.luat());
		Kiem.gan("roi thi manh", PhuocLuat.gay(List.of(m("ph_bo_tu_tren")), tinh(1, 0.7, 2, true, false, false, false, false, 0, false)), 1.3, 1e-9);
		Kiem.gan("dung dat thi yeu", PhuocLuat.gay(List.of(m("ph_bo_tu_tren")), thuong), 0.9, 1e-9);
		List<Muc> xa = List.of(m("ph_giu_khoang_cach"));
		Kiem.gan("xa thi manh", PhuocLuat.gay(xa, tinh(1, 1, 12, false, false, false, false, false, 0, false)), 1.3, 1e-9);
		Kiem.gan("sat qua thi yeu", PhuocLuat.gay(xa, tinh(1, 1, 2, false, false, false, false, false, 0, false)), 0.85, 1e-9);
		Kiem.gan("khoang giua giu nguyen", PhuocLuat.gay(xa, thuong), 1, 1e-9);
		List<Muc> don = List.of(m("ph_don_mot_con"));
		Kiem.gan("don ba don", PhuocLuat.gay(don, tinh(1, 0.7, 2, false, false, false, false, false, 3, false)), 1.21, 1e-9);
		Kiem.gan("don khong qua nam nac", PhuocLuat.gay(don, tinh(1, 0.7, 2, false, false, false, false, false, 20, false)), 1.35, 1e-9);
		List<Muc> chuyen = List.of(m("ph_chuyen_moi"));
		Kiem.gan("sang con khac thi manh", PhuocLuat.gay(chuyen, tinh(1, 1, 2, false, false, false, false, false, 0, true)), 1.22, 1e-9);
		Kiem.gan("danh lai con cu thi yeu", PhuocLuat.gay(chuyen, tinh(1, 1, 2, false, false, false, false, false, 2, false)), 0.9, 1e-9);
		List<Muc> mo = List.of(m("ph_mo_hang"));
		Kiem.gan("con day mau", PhuocLuat.gay(mo, tinh(1, 1, 2, false, false, false, false, false, 0, false)), 1.35, 1e-9);
		Kiem.gan("con sut mau", PhuocLuat.gay(mo, thuong), 0.95, 1e-9);
		List<Muc> gon = List.of(m("ph_ket_thuc_gon"));
		Kiem.gan("con hap hoi", PhuocLuat.gay(gon, tinh(1, 0.2, 2, false, false, false, false, false, 0, false)), 1.35, 1e-9);
		Kiem.gan("con nguyen", PhuocLuat.gay(gon, tinh(1, 1, 2, false, false, false, false, false, 0, false)), 0.9, 1e-9);
		Tinh khom = tinh(1, 0.7, 2, false, false, true, false, false, 0, false), chay = tinh(1, 0.7, 2, false, true, false, false, false, 0, false);
		Kiem.gan("khom thi do", PhuocLuat.chiu(List.of(m("ph_the_khom")), khom), 0.7, 1e-9);
		Kiem.gan("khom thi danh yeu", PhuocLuat.gay(List.of(m("ph_the_khom")), khom), 0.85, 1e-9);
		Kiem.gan("chay thi do", PhuocLuat.chiu(List.of(m("ph_chan_khong_nghi")), chay), 0.72, 1e-9);
		Kiem.gan("dung lai thi dau", PhuocLuat.chiu(List.of(m("ph_chan_khong_nghi")), thuong), 1.1, 1e-9);
		Tinh nga = tinh(1, 0.7, 2, false, false, false, true, false, 0, false), ban = tinh(1, 0.7, 2, false, false, false, false, true, 0, false);
		Kiem.gan("ban nga thi manh", PhuocLuat.gay(List.of(m("ph_thay_phan_ban")), nga), 1.3, 1e-9);
		Kiem.gan("ban nga thi do", PhuocLuat.chiu(List.of(m("ph_thay_phan_ban")), nga), 0.8, 1e-9);
		Kiem.gan("co ban canh ben", PhuocLuat.chiu(List.of(m("ph_tua_lung")), ban), 0.82, 1e-9);
		Kiem.gan("dung le", PhuocLuat.chiu(List.of(m("ph_tua_lung")), thuong), 1.1, 1e-9);
		List<Muc> lieu = List.of(m("ph_lieu_mang"));
		Kiem.gan("mau thap danh manh", PhuocLuat.gay(lieu, tinh(0.3, 0.7, 2, false, false, false, false, false, 0, false)), 1.15, 1e-9);
		Kiem.dung("mau thap moi hoi nhanh", PhuocLuat.hoi(lieu, 0.3) == 0.6 && PhuocLuat.hoi(lieu, 0.9) == 1, PhuocLuat.hoi(lieu, 0.3));
		List<Muc> chong = List.of(m("ph_nanh_sac"), m("ph_nanh_sac"), m("ph_tay_nhanh"), m("ph_tay_nhanh"));
		Kiem.gan("chong thi nhan don", PhuocLuat.gay(chong, thuong), 1.15 * 1.15, 1e-9);
		Kiem.gan("chong toc danh", PhuocLuat.nhan(chong, "toc_danh"), 1.18 * 1.18, 1e-9);
		Kiem.gan("chong mau tru", PhuocLuat.cong(chong, "mau_them"), -8, 1e-9);
		Kiem.gan("doi mau", PhuocLuat.nhan(List.of(m("ph_mau_doi_tay")), "mau"), 0.8, 1e-9);
		Kiem.gan("doi mau hoi nhanh", PhuocLuat.hoi(List.of(m("ph_mau_doi_tay")), 1), 0.67, 1e-9);
		Kiem.gan("tham loc", PhuocLuat.loc(List.of(m("ph_tham_loc"))), 1.3, 1e-9);
		List<Boolean> nhip = new ArrayList<>();
		for (int i = 1; i <= 10; i++) nhip.add(PhuocLuat.dungNhip(i, 5));
		Kiem.dung("don thu nam va thu muoi", nhip.indexOf(true) == 4 && nhip.lastIndexOf(true) == 9 && nhip.stream().filter(x -> x).count() == 2, nhip);
		Kiem.dung("nhip so la thi thoi", !PhuocLuat.dungNhip(5, 0) && !PhuocLuat.dungNhip(0, 5), "0");
	}

	/** Một phước đứng riêng không được hứa quá trần của lớp cơ chế, nếu không mô tả nói một đằng game tính một nẻo. */
	static void trongTran() {
		for (Muc x : kho) {
			double cao = 1, thap = 1, nang = 1;
			for (int i = 0; i < 64; i++) {
				Tinh t = tinh((i & 1) == 0 ? 1 : 0.2, (i & 2) == 0 ? 1 : 0.1, (i & 4) == 0 ? 2 : 12, (i & 8) != 0, (i & 8) != 0, (i & 16) != 0,
					(i & 32) != 0, (i & 32) != 0, (i & 16) == 0 ? 0 : 20, (i & 4) != 0 && (i & 16) == 0);
				cao = Math.max(cao, PhuocLuat.gay(List.of(x), t));
				thap = Math.min(thap, PhuocLuat.chiu(List.of(x), t));
				nang = Math.max(nang, PhuocLuat.chiu(List.of(x), t));
			}
			Kiem.dung(x.ma() + " nam trong tran co che", cao <= 1.35 + 1e-9 && thap >= 0.7 - 1e-9 && nang <= 1.3 + 1e-9, cao + " " + thap + " " + nang);
		}
	}

	static void dongDoiVaDonChiu() {
		Kiem.dung("ban dung trong san thi khong tinh nga", !PhuocLuat.nga(true, false, true, false) && !PhuocLuat.nga(true, false, true, true), "trong");
		Kiem.dung("ban rut lui ra ngoai khong tinh nga", !PhuocLuat.nga(true, false, false, false), "rut");
		Kiem.dung("ban guc, dang chet, chet roi nam ngoai san la nga",
			PhuocLuat.nga(true, true, true, false) && PhuocLuat.nga(false, false, true, false) && PhuocLuat.nga(true, false, false, true), "nga");
		Kiem.gan("mat mau that", PhuocLuat.mat(20, 14.5), 5.5, 1e-9);
		Kiem.gan("do tron thi khong mat gi", PhuocLuat.mat(-1, 20), 0, 1e-9);
		Kiem.gan("hoi nhieu hon mat thi la 0", PhuocLuat.mat(10, 12), 0, 1e-9);
		Kiem.dung("so moi chua ghi mau", new Nguoi().mauTruoc < 0, "moi");
	}

	static void docTep() {
		JsonObject o = new JsonObject();
		o.addProperty("ma", "ph_thu");
		o.addProperty("kieu", "phuoc");
		o.addProperty("luat", "khong_co_luat_nay");
		Kiem.dung("luat la thi bo", PhuocLuat.doc(o) == null, "luat");
		o.addProperty("luat", "chi_so");
		Kiem.dung("thieu so van doc duoc", PhuocLuat.doc(o) instanceof Muc x && x.so().isEmpty() && !x.chong() && x.so("gay", 1) == 1, "rong");
		o.addProperty("kieu", "nga_re");
		Kiem.dung("tep khac kieu thi bo", PhuocLuat.doc(o) == null, "kieu");
	}

	public static void main(String[] args) {
		Kiem.moKho();
		kho = PhuocLuat.kho(Kho2.tatCa("raid").values());
		duLieu();
		rut();
		chon();
		phatTran();
		demDon();
		heSo();
		trongTran();
		dongDoiVaDonChiu();
		docTep();
		Kiem.xong();
	}
}
