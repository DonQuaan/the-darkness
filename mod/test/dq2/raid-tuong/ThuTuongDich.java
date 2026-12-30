package dq2raid;

import chung.Kiem;
import dq2nen.He;
import dq2nen.Noi;
import dq2nen.SoTG;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

public class ThuTuongDich {
	/** Trận giả: không người, không thế giới; đủ để chạy mốc đợt và sổ cờ. */
	record TranGia(int dot, Map<String, Object> nho, String chienDich) implements MoRaid.Tran {
		TranGia(int dot, Map<String, Object> nho) {
			this(dot, nho, "");
		}

		public UUID id() { return new UUID(2, 2); }
		public ServerLevel w() { return null; }
		public Noi.San san() { return null; }
		public List<ServerPlayer> nguoi() { return List.of(); }
		public Set<UUID> doi() { return Set.of(); }
		public int soDot() { return 7; }
		public int tang() { return 1; }
		public String he() { return "tro"; }
		public List<String> khe() { return new ArrayList<>(); }
		public int conSong() { return 0; }
		public Mob tha(String ma, int cua) { return null; }
		public void nhanHe(double mau, double st) {}
		public MoRaid.Diem diem(UUID ai) { return new MoRaid.Diem(); }
		public void dung(MoRaid.KetQua kq, String lyDo) {}
		public void bao(String chu) {}
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		duLieu();
		thuan();
		moc();
		khongLap();
		Kiem.xong();
	}

	/** Số mà mã đọc của từng cờ: gõ sai tên khoá thì mã lặng lẽ dùng số mặc định, nên phải khớp đúng. */
	static final Map<String, Set<String>> KHOA = Map.ofEntries(Map.entry("tg_hoi_mau", Set.of("tam", "hoi")), Map.entry("tg_vung_chan", Set.of("khang")),
		Map.entry("tg_vung_doc", Set.of("ban", "song")), Map.entry("tg_lech_ten", Set.of("xa", "goc")), Map.entry("tg_hieu_lenh", Set.of("ky", "giu")),
		Map.entry("tg_chieu_quan", Set.of("ky", "so", "toi_da")), Map.entry("tg_dong_long", Set.of("ban", "cum")), Map.entry("tg_san_moi", Set.of("dung")),
		Map.entry("tg_man_dem", Set.of("xa")), Map.entry("tg_an_bong", Set.of("xa")), Map.entry("tg_khat_mau", Set.of("hoi")), Map.entry("tg_gai", Set.of("nang", "muc")));

	static void duLieu() {
		List<String> ds = TuongDich.coDuLieu();
		Kiem.dung("đủ mười hai cờ, tệp nào cũng có mã thi hành", ds.size() == 12 && new HashSet<>(ds).equals(TuongDich.LUAT) && KHOA.keySet().equals(TuongDich.LUAT), ds.size());
		Set<String> ten = new HashSet<>(), loi = new HashSet<>(), mau = new HashSet<>(), co = new HashSet<>();
		List<String> xau = new ArrayList<>();
		for (String ma : ds) {
			var l = TuongDich.doc(ma);
			ten.add(l.ten());
			loi.add(l.moTa());
			mau.add(l.co());
			co.add(String.valueOf(l.rgb()));
			if (!MoRaid.muc(ma).get("kieu").getAsString().equals("tuong")) xau.add(ma + " sai kiểu");
			if (!BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(l.co()))) xau.add(ma + " không có cờ " + l.co());
			if (l.moTa().length() < 70 || l.moTa().length() > 200) xau.add(ma + " mô tả dài " + l.moTa().length());
			if (!l.so().keySet().equals(KHOA.get(ma))) xau.add(ma + " số " + l.so().keySet());
			if (l.so().entrySet().stream().anyMatch(e -> e.getValue().getAsDouble() <= 0)) xau.add(ma + " có số không dương");
		}
		Kiem.dung("tên, lời, cờ, màu đều riêng", ten.size() == 12 && loi.size() == 12 && mau.size() == 12 && co.size() == 12, ten.size() + " " + loi.size() + " " + mau.size() + " " + co.size());
		Kiem.dung("mỗi cờ đúng kiểu, có cờ thật, số khớp mã", xau.isEmpty(), xau);
		Kiem.dung("vùng cờ nằm trong tầm quét cho phép", TuongDich.doc("tg_hoi_mau").so("tam", 0) <= 16 && TuongDich.doc("tg_man_dem").so("xa", 0) <= 16, "");
		Kiem.dung("giây đổi ra tick", TuongDich.doc("tg_hieu_lenh").tick("ky", 0) == 160 && TuongDich.doc("tg_gai").tick("nang", 0) == 60, "");
		Kiem.dung("mã lạ thì không có cờ", TuongDich.doc("tg_khong_co") == null, "");
		Kiem.dung("màu đọc đúng", TuongDich.doc("tg_hoi_mau").rgb() == He.rgb("66BB6A"), TuongDich.doc("tg_hoi_mau").rgb());
	}

	static void thuan() {
		Kiem.dung("đợt 1 chưa có tướng, từ đợt 2 có", !TuongDich.coTuong(1) && TuongDich.coTuong(2) && TuongDich.coTuong(7), "");
		Kiem.dung("tinh anh phong ngay, quái thường chờ ba giây", TuongDich.phongNgay(true, 0) && !TuongDich.phongNgay(false, 50) && TuongDich.phongNgay(false, 60), "");
		TranGia san = new TranGia(2, new HashMap<>(), "cd_san_tuong"), khac = new TranGia(2, new HashMap<>(), "cd_giu_thanh");
		Kiem.dung("chiến dịch Săn Tướng chỉ có tướng mang cờ ở đợt cuối", !TuongDich.coTuong(san, 2) && !TuongDich.coTuong(san, 6) && TuongDich.coTuong(san, 7), "");
		Kiem.dung("chiến dịch khác vẫn có tướng từ đợt 2", !TuongDich.coTuong(khac, 1) && TuongDich.coTuong(khac, 2), "");
		Vec3 goc = Vec3.ZERO;
		Kiem.dung("trong vòng tính theo mặt sàn và một tầng", TuongDich.gan(goc, new Vec3(6, 3, 0), 6) && !TuongDich.gan(goc, new Vec3(6, 0, 1), 6) && !TuongDich.gan(goc, new Vec3(0, 5, 0), 6), "");
		int lan = 0;
		for (int t = 10; t <= 1000; t += 10) if (TuongDich.toiKy(t, 160, 10)) lan++;
		Kiem.dung("kỳ 8 giây nổ đúng 6 lần trong 50 giây", lan == 6 && TuongDich.toiKy(160, 160, 10) && !TuongDich.toiKy(150, 160, 10) && !TuongDich.toiKy(170, 160, 10) && !TuongDich.toiKy(10, 0, 10), lan);
		Vec3 v = new Vec3(2, 0.3, 0), x = TuongDich.lech(v, 25);
		Kiem.gan("lệch giữ độ nhanh", x.length(), v.length(), 1e-9);
		Kiem.gan("lệch đúng góc", Math.toDegrees(Math.atan2(x.z, x.x)), 25, 1e-9);
		Kiem.dung("lệch giữ thành phần đứng, hai phía đối nhau", x.y == v.y && Math.abs(TuongDich.lech(v, -25).z + x.z) < 1e-9, x);
		List<Vec3> cho = List.of(goc, new Vec3(1, 0, 0), new Vec3(0, 0, 3), new Vec3(20, 0, 0));
		Kiem.dung("đếm con đứng cạnh, không tính mình", TuongDich.demQuanh(cho, 0, 4) == 2 && TuongDich.demQuanh(cho, 3, 4) == 0, TuongDich.demQuanh(cho, 0, 4));
		Kiem.dung("đứng yên cộng dồn, nhúc nhích thì tính lại", TuongDich.dungLau(40, 0.1, 10) == 50 && TuongDich.dungLau(40, 2, 10) == 0, "");
		Kiem.dung("gọi tên xoay vòng", TuongDich.denLuot(0, 3) == 0 && TuongDich.denLuot(4, 3) == 1 && TuongDich.denLuot(2, 0) == -1, "");
		Kiem.dung("lính gọi thêm có trần", TuongDich.soGoi(0, 8, 2) == 2 && TuongDich.soGoi(7, 8, 2) == 1 && TuongDich.soGoi(9, 8, 2) == 0, "");
		int con = 0, can = 0;
		for (int tick = 0; tick < 200; tick++) { // nhịp 10 tick nạp độc, mỗi tick game trừ dần và cắn ở bội của 25
			if (tick % 10 == 0 && TuongDich.napLai(con)) con = TuongDich.DOC;
			if (con > 0 && con-- % 25 == 0) can++;
		}
		Kiem.dung("đứng trong vũng thì độc cắn đều, không bị lần nạp lại nuốt mất", can >= 7, can);
		int nhac = 0, danh = 0;
		for (int lau = 0; lau <= 200; lau += 10) {
			if (TuongDich.vuaQua(lau, 40, 10)) nhac++;
			if (TuongDich.vuaQua(lau, 60, 10)) danh++;
		}
		Kiem.dung("săn mồi nhắc một lần rồi đánh dấu một lần", nhac == 1 && danh == 1 && !TuongDich.vuaQua(0, 0, 10) && !TuongDich.vuaQua(0, -20, 10), nhac + " " + danh);
		Kiem.dung("tên đã có chữ Tướng thì không ghép đôi", TuongDich.tenTuong("Xác Khô").equals("Tướng Xác Khô") && TuongDich.tenTuong("Phó Tướng Hở Lưng").equals("Phó Tướng Hở Lưng")
			&& TuongDich.tenTuong("Tướng Cướp Cồn Đỏ").equals("Tướng Cướp Cồn Đỏ"), TuongDich.tenTuong("Tướng Cướp Cồn Đỏ"));
		Random r = new Random(1);
		List<String> tat = List.of("a", "b", "c");
		Kiem.dung("bỏ cờ đã dùng trong trận", TuongDich.chonLuat(tat, Set.of("a", "c"), List.of(), r).equals("b") && TuongDich.chonLuat(tat, Set.of("a", "b", "c"), List.of(), r) == null, "");
		Kiem.dung("cờ vừa gặp thì nhường, hết cờ lạ vẫn ra cờ", TuongDich.chonLuat(tat, Set.of(), List.of("a", "b"), r).equals("c") && tat.contains(TuongDich.chonLuat(tat, Set.of(), tat, r)), "");
	}

	static void moc() {
		TuongDich s = new TuongDich(new Random(2));
		s.dangKy();
		Kiem.dung("đã cắm vào raid", MoRaid.NGHE.contains(s), "");
		Map<String, Object> nho = new HashMap<>();
		TranGia t = new TranGia(1, nho);
		s.nhip(t, 10);
		s.nghi(t, 1);
		s.don(t);
		Kiem.dung("chưa mở đợt thì không giữ gì", nho.isEmpty(), nho.keySet());
		s.moDot(t, 1);
		var st = TuongDich.co(t);
		Kiem.dung("mở đợt thì ghi vào ngăn riêng của trận", st != null && st.dot == 1 && st.dangDot && st.luat == null, "");
		st.choTu = 30;
		st.daPhong = true;
		st.vung.add(new TuongDich.Vung(Vec3.ZERO, 99));
		s.moDot(t, 2);
		Kiem.dung("đợt mới thì tính lại từ đầu", TuongDich.co(t) == st && st.dot == 2 && !st.daPhong && st.choTu == -1 && st.vung.isEmpty(), "");
		for (int tuoi = 20; tuoi <= 400; tuoi += 10) s.nhip(t, tuoi);
		Kiem.dung("không có quái thì không phong ai, không lỗi", !st.daPhong && st.tuong == null && st.tuoi == 400 && st.daDung.isEmpty(), st.tuoi);
		s.nghi(t, 2);
		Kiem.dung("nghỉ giữa đợt thì thôi phong", !st.dangDot, "");
		s.moDot(t, 3);
		s.het(t, MoRaid.KetQua.THANG);
		Kiem.dung("hết trận thì không còn cờ", !st.dangDot && st.luat == null && st.tuong == null, "");
		s.don(t);
		Kiem.dung("dọn trận thì xoá sạch", nho.isEmpty() && TuongDich.co(t) == null, nho.keySet());
		MoRaid.NGHE.remove(s);
	}

	static void khongLap() {
		SoTG.so(TuongDich.SO).remove("luat");
		TuongDich s = new TuongDich(new Random(3));
		List<String> ra = new ArrayList<>();
		boolean trongTran = true;
		for (int tran = 0; tran < 200; tran++) {
			// giữa chừng dựng lại như server vừa mở lại: trí nhớ phải nằm trong sổ
			if (tran == 100) s = new TuongDich(new Random(4));
			TranGia t = new TranGia(1, new HashMap<>());
			Set<String> cua = new HashSet<>();
			for (int d = 2; d <= 7; d++) {
				s.moDot(t, d);
				var l = s.rutLuat(TuongDich.co(t));
				trongTran &= l != null && cua.add(l.ma());
				ra.add(l.ma());
			}
		}
		boolean gan = true;
		for (int i = 0; i < ra.size(); i++) gan &= !ra.subList(Math.max(0, i - TuongDich.NHO_GAN), i).contains(ra.get(i));
		Kiem.dung("trong một trận sáu đợt không lặp cờ", trongTran, ra.size());
		Kiem.dung("qua nhiều trận và cả lần mở lại, sáu cờ liền nhau không trùng", gan && new HashSet<>(ra).size() == 12, new HashSet<>(ra).size());
		Kiem.dung("sổ không phình", TuongDich.nho().size() == 24, TuongDich.nho().size());
		var st = TuongDich.co(new TranGia(1, new HashMap<>(Map.of(TuongDich.GOI, new TuongDich.TrangThai()))));
		st.daDung.addAll(TuongDich.LUAT);
		Kiem.dung("dùng hết cờ thì thôi, không lỗi", s.rutLuat(st) == null, "");
		SoTG.so(TuongDich.SO).addProperty("luat", "hỏng");
		Kiem.dung("sổ sai kiểu thì coi như chưa nhớ gì", TuongDich.nho().isEmpty() && s.rutLuat(new TuongDich.TrangThai()) != null, "");
	}
}
