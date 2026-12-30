package dq2raid;

import chung.Kiem;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Noi;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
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

/** Tầng sâu: đường cong dưới trần, khế không lặp, mười sáu khế có dữ liệu và luật thật, bảng kỷ lục; chạy qua Tran giả. */
public class ThuTangSau {
	static final UUID MINH = new UUID(1, 0), A = new UUID(2, 1), B = new UUID(2, 2);

	/** Trận giả: không có thế giới, không có người, đủ cho phần luật. */
	static final class Tran implements MoRaid.Tran {
		final List<String> khe = new ArrayList<>();
		final Map<String, Object> nho = new HashMap<>();
		final Set<UUID> doi = new LinkedHashSet<>();
		final int tang;
		double mau = 1, dau = 1;
		int goiHe;

		Tran(int tang) {
			this.tang = tang;
		}

		@Override public UUID id() { return MINH; }
		@Override public ServerLevel w() { return null; }
		@Override public Noi.San san() { return null; }
		@Override public List<ServerPlayer> nguoi() { return List.of(); }
		@Override public Set<UUID> doi() { return doi; }
		@Override public int dot() { return 1; }
		@Override public int soDot() { return 5; }
		@Override public int tang() { return tang; }
		@Override public String chienDich() { return ""; }
		@Override public String he() { return "tro"; }
		@Override public List<String> khe() { return khe; }
		@Override public int conSong() { return 0; }
		@Override public Mob tha(String ma, int cua) { return null; }
		@Override public void nhanHe(double m, double s) { mau *= m; dau *= s; goiHe++; }
		@Override public MoRaid.Diem diem(UUID ai) { return new MoRaid.Diem(); }
		@Override public void dung(MoRaid.KetQua kq, String lyDo) {}
		@Override public void bao(String chu) {}
		@Override public Map<String, Object> nho() { return nho; }
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		duongCong();
		duLieu();
		khongLap();
		tranGia();
		luatDon();
		luatCanh();
		lich();
		conMat();
		kyLuc();
		Kiem.xong();
	}

	static void duongCong() {
		Kiem.gan("tầng 1 không cộng máu", TangSau.heMau(1), 1, 1e-9);
		Kiem.gan("tầng 1 không cộng đau", TangSau.heDau(1), 1, 1e-9);
		Kiem.gan("máu tầng 5 đúng công thức", TangSau.heMau(5), 1 + 0.18 * Math.pow(4, 0.85), 1e-9);
		Kiem.gan("đau tầng 5 đúng công thức", TangSau.heDau(5), 1 + 0.10 * Math.pow(4, 0.8), 1e-9);
		boolean duoiTran = true, tang = true;
		double m = 0, d = 0;
		for (int i = 1; i <= 9999; i++) {
			duoiTran &= TangSau.heMau(i) <= 20 && TangSau.heDau(i) <= 20;
			tang &= TangSau.heMau(i) >= m && TangSau.heDau(i) >= d;
			m = TangSau.heMau(i);
			d = TangSau.heDau(i);
		}
		Kiem.dung("đường cong không quá trần 20 tới tầng 9999", duoiTran, m + " / " + d);
		Kiem.dung("đường cong không đi xuống", tang, "");
		Kiem.gan("rất sâu thì máu chạm trần", TangSau.heMau(9999), 20, 1e-9);
		Kiem.dung("cứ 5 tầng một khế, không quá số khế có", TangSau.soKhe(4, 16) == 0 && TangSau.soKhe(5, 16) == 1 && TangSau.soKhe(14, 16) == 2
			&& TangSau.soKhe(80, 16) == 16 && TangSau.soKhe(9999, 16) == 16, TangSau.soKhe(14, 16));
	}

	static void duLieu() {
		Map<String, JsonObject> khe = TangSau.tatKhe();
		Kiem.dung("đủ mười sáu khế, khớp đúng danh sách luật", khe.size() == 16 && khe.keySet().equals(new HashSet<>(TangSau.LUAT)), khe.size());
		JsonObject nl = Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc");
		Set<String> ten = new HashSet<>();
		List<String> sai = new ArrayList<>();
		khe.forEach((ma, o) -> {
			ten.add(o.get("ten").getAsString());
			JsonObject loi = o.getAsJsonObject("loi");
			boolean qua = loi != null && loi.has("qua") && nl.has(loi.get("qua").getAsString()) && loi.get("so").getAsInt() > 0;
			boolean phuoc = loi != null && loi.has("phuoc") && TangSau.hieuUng(loi.get("phuoc").getAsString()) != null && loi.get("giay").getAsInt() > 0;
			if (qua == phuoc || !o.has("so") || !o.get("mo_ta").getAsString().contains("Lợi:")) sai.add(ma);
		});
		Kiem.dung("khế nào cũng có số, có đúng một lợi và nói lợi ấy ra", sai.isEmpty(), sai);
		Kiem.dung("tên khế không trùng", ten.size() == khe.size(), ten.size());
		Map<String, Integer> qua = TangSau.qua(List.of(khe.get("khe_bay_lua"), khe.get("khe_nhin_mieng"), khe.get("khe_gio_xoay")));
		Kiem.dung("quà cùng loại được cộng dồn, lợi phước không thành quà", qua.equals(Map.of("dong_an", 5)), qua);
	}

	static void khongLap() {
		List<String> tat = new ArrayList<>(TangSau.tatKhe().keySet());
		Random r = new Random(11);
		boolean dung = true;
		for (int i = 0; i < 3000; i++) {
			int can = r.nextInt(20);
			List<String> daCo = List.of(tat.get(r.nextInt(16)));
			List<String> ra = TangSau.boc(tat, daCo, can, r);
			dung &= ra.size() == Math.min(can, 15) && new HashSet<>(ra).size() == ra.size() && !ra.contains(daCo.getFirst());
		}
		Kiem.dung("bốc khế không lặp, không lấy lại khế đang chịu", dung, "3000 lần");
		Set<String> gap = new HashSet<>();
		for (int i = 0; i < 400; i++) gap.addAll(TangSau.boc(tat, List.of(), 1, r));
		Kiem.dung("khế nào cũng có lúc được bốc", gap.size() == 16, gap.size());
	}

	static void tranGia() {
		Map<String, JsonObject> kho = TangSau.tatKhe();
		boolean dung = true;
		for (int tang = 1; tang <= 200; tang++) {
			Tran t = new Tran(tang);
			TangSau.Cuoc c = new TangSau.Cuoc(0);
			TangSau.chuanBi(t, c, true, kho, new Random(tang));
			dung &= t.khe.size() == Math.min(16, tang / 5) && new HashSet<>(t.khe).size() == t.khe.size() && c.khe.keySet().equals(new HashSet<>(t.khe))
				&& Math.abs(t.mau - TangSau.heMau(tang)) < 1e-9 && Math.abs(t.dau - TangSau.heDau(tang)) < 1e-9 && t.goiHe == (tang > 1 ? 1 : 0);
		}
		Kiem.dung("tầng 1 tới 200: đúng số khế, không lặp, đúng hệ số", dung, "200 trận");

		Tran t = new Tran(40);
		TangSau.Cuoc c = new TangSau.Cuoc(0);
		TangSau.chuanBi(t, c, false, kho, new Random(1));
		Kiem.dung("công tắc tầng sâu tắt: đánh như tầng 1", t.khe.isEmpty() && t.goiHe == 0, t.khe);

		t = new Tran(3);
		t.khe.add("khe_no_mau");
		c = new TangSau.Cuoc(0);
		TangSau.chuanBi(t, c, true, kho, new Random(1));
		Kiem.dung("khế do phần khác thêm cũng được thi hành", c.co("khe_no_mau") && c.cuaToi.isEmpty(), c.khe.keySet());

		TangSau sau = new TangSau();
		t = new Tran(20);
		sau.batDau(t);
		Kiem.dung("chưa bật công tắc thì vào trận không đổi gì", t.khe.isEmpty() && t.goiHe == 0 && TangSau.cuoc(t) != null, t.khe);
		c = TangSau.cuoc(t);
		t.khe.add("khe_bay_lua");
		c.cuaToi.add("khe_bay_lua");
		t.khe.add("khe_vo_bay");
		sau.moDot(t, 1);
		Kiem.dung("tắt giữa chừng: khế tầng sâu rút đi, khế của phần khác còn", t.khe.equals(List.of("khe_vo_bay")) && c.co("khe_vo_bay") && !c.co("khe_bay_lua"), t.khe);
		sau.nhip(t, 10);
		sau.nghi(t, 1);
		Kiem.dung("giữa đợt thì luật nghỉ", !c.dang, c.dang);
		t.khe.add("khe_khat_chien");
		boolean truoc = TangSau.camHoi(t);
		sau.moDot(t, 2);
		boolean dang = TangSau.camHoi(t);
		sau.nghi(t, 2);
		Kiem.dung("Khát Chiến chặn thuốc giữa đợt, lúc nghỉ thì uống được", !truoc && dang && !TangSau.camHoi(t) && !TangSau.camHoi(new Tran(1)), "");
		sau.het(t, MoRaid.KetQua.THANG);
		sau.don(t);
		Kiem.dung("hết trận không còn gì treo", c.lua.isEmpty() && c.tro.isEmpty() && c.che.isEmpty(), "");
	}

	static TangSau.Cuoc cuoc(String... ma) {
		TangSau.Cuoc c = new TangSau.Cuoc(0);
		c.nap(List.of(ma), TangSau.tatKhe());
		c.moDot(1, 1000);
		return c;
	}

	static double gay(TangSau.Cuoc c, UUID doi, boolean dan, boolean phep, boolean bo, double khoang, int nay) {
		return c.gay(MINH, doi, false, dan, phep, bo, khoang, nay);
	}

	static void luatDon() {
		TangSau.Cuoc c = cuoc("khe_gio_nguoc");
		Kiem.gan("gió ngược: bắn xa yếu hẳn", gay(c, A, true, false, false, 20, 2000), 0.35, 1e-9);
		Kiem.dung("gió ngược: có nói lý do", !c.lyDo.isEmpty(), c.lyDo);
		Kiem.gan("gió ngược: bắn gần đủ sức", gay(c, A, true, false, false, 5, 2040), 1, 1e-9);
		c = cuoc("khe_giap_day");
		Kiem.gan("giáp dày: đứng đất chém bị cản", gay(c, A, false, false, false, 2, 2000), 0.55, 1e-9);
		Kiem.gan("giáp dày: nhảy bổ xuống đủ sức", gay(c, A, false, false, true, 2, 2040), 1, 1e-9);
		Kiem.gan("giáp dày: tên bay đủ sức", gay(c, A, true, false, false, 2, 2080), 1, 1e-9);
		c = cuoc("khe_tay_nang");
		Kiem.gan("tay nặng: đòn đầu đủ sức", gay(c, A, false, false, false, 2, 2000), 1, 1e-9);
		Kiem.gan("tay nặng: nhát quét cùng tick không bị phạt", gay(c, B, false, false, false, 2, 2000), 1, 1e-9);
		Kiem.gan("tay nặng: đánh dồn thì nhẹ", gay(c, A, false, false, false, 2, 2008), 0.4, 1e-9);
		Kiem.gan("tay nặng: chờ gần một giây thì đủ", gay(c, A, false, false, false, 2, 2030), 1, 1e-9);
		c = cuoc("khe_quen_don");
		double d1 = gay(c, A, false, false, false, 2, 2000), d2 = gay(c, A, false, false, false, 2, 2020), d3 = gay(c, A, false, false, false, 2, 2040);
		Kiem.dung("quen đòn: đánh mãi một con thì yếu dần", d1 == 1 && d2 < d1 && d3 < d2, d1 + " " + d2 + " " + d3);
		Kiem.gan("quen đòn: đổi con thì đủ sức lại", gay(c, B, false, false, false, 2, 2060), 1, 1e-9);
		for (int i = 0; i < 20; i++) gay(c, B, false, false, false, 2, 2080 + i * 20);
		Kiem.gan("quen đòn: có sàn", gay(c, B, false, false, false, 2, 3000), 0.4, 1e-9);
		Kiem.gan("quen đòn: trùm không quen", c.gay(MINH, B, true, false, false, false, 2, 3020), 1, 1e-9);
		c = cuoc("khe_no_mau");
		double n1 = c.chiu(MINH, 2000), n2 = c.chiu(MINH, 2020), n3 = c.chiu(MINH, 2040);
		Kiem.dung("nợ máu: trúng liền thì đau dần", n1 == 1 && n2 > n1 && n3 > n2, n1 + " " + n2 + " " + n3);
		double cuoi = 0;
		for (int i = 0; i < 20; i++) cuoi = c.chiu(MINH, 2060 + i);
		Kiem.gan("nợ máu: dồn tối đa năm nấc", cuoi, 1.6, 1e-9);
		Kiem.gan("nợ máu: yên sáu giây thì hết nợ", c.chiu(MINH, 2300), 1, 1e-9);
		c = cuoc();
		Kiem.dung("không khế thì đòn giữ nguyên", gay(c, A, true, false, false, 30, 2000) == 1 && c.chiu(MINH, 2000) == 1, "");
	}

	static void luatCanh() {
		Map<UUID, Vec3> cho = new LinkedHashMap<>();
		for (int i = 0; i < 4; i++) cho.put(new UUID(3, i), new Vec3(i * 0.5, 64, 0));
		cho.put(A, new Vec3(30, 64, 0));
		Set<UUID> che = TangSau.coBay(cho, 4, 3);
		Kiem.dung("vỏ bầy: bốn con túm tụm được che, con đứng riêng thì không", che.size() == 4 && !che.contains(A), che.size());
		TangSau.Cuoc c = cuoc("khe_vo_bay");
		c.che.add(A);
		Kiem.dung("vỏ bầy: con được che chỉ ăn nửa đòn", gay(c, A, false, false, false, 2, 2000) == 0.5 && gay(c, B, false, false, false, 2, 2020) == 1, "");
		Kiem.gan("khát chiến: hạ quái hồi từ mức đang giữ", TangSau.hoiKhiHa(10, 18, 4, 20), 14, 1e-6);
		Kiem.gan("khát chiến: không quá máu tối đa", TangSau.hoiKhiHa(19, 19, 4, 20), 20, 1e-6);
		Kiem.gan("khát chiến: chưa có mức giữ thì tính từ máu hiện có", TangSau.hoiKhiHa(-1, 6, 4, 20), 10, 1e-6);
		Kiem.dung("đèn tắt: vòng sáng hẹp dần rồi dừng", TangSau.banKinh(1, 32, 4, 12) == 32 && TangSau.banKinh(3, 32, 4, 12) == 24 && TangSau.banKinh(12, 32, 4, 12) == 12, "");
		Kiem.dung("đồng hồ cát: trong hạn không sao, quá hạn lên từng nấc, tối đa ba",
			TangSau.capCat(1490, 1500, 400, 3) == 0 && TangSau.capCat(1500, 1500, 400, 3) == 1 && TangSau.capCat(1900, 1500, 400, 3) == 2 && TangSau.capCat(99999, 1500, 400, 3) == 3, "");
	}

	/** Ba đòn báo trước cùng bật trong một đợt mười phút: không đòn nào chen vào lúc đòn khác đang chờ. */
	static void lich() {
		TangSau.Lich l = new TangSau.Lich();
		int[][] don = {{180, 40, 0}, {280, 40, 0}, {340, 40, 40}};
		String[] ten = {"lua", "gio", "mat"};
		int[] lan = new int[3];
		int ban = 0;
		boolean sach = true;
		for (int t = 10; t <= 12000; t += 10) for (int i = 0; i < 3; i++) {
			if (!l.toi(ten[i], t, don[i][0], don[i][1], don[i][2])) continue;
			sach &= t >= ban;
			ban = t + don[i][1] + don[i][2] + 20;
			lan[i]++;
		}
		Kiem.dung("lịch: không bao giờ hai lệnh ngược nhau cùng lúc", sach, "");
		Kiem.dung("lịch: cả ba đòn đều được tới lượt đều đặn", lan[0] > 20 && lan[1] > 15 && lan[2] > 10, lan[0] + " " + lan[1] + " " + lan[2]);
		TangSau.Lich m = new TangSau.Lich();
		boolean truoc = m.dangBao(0), no = m.toi("mat", 100, 100, 40, 40);
		Kiem.dung("lịch: chỉ trong lúc lệnh còn hiệu lực thì chữ gợi ý mới phải nhường", !truoc && no && m.dangBao(100) && m.dangBao(180) && !m.dangBao(190), "");
	}

	static void conMat() {
		TangSau.Ai a = new TangSau.Ai();
		Vec3 o = new Vec3(0, 64, 0);
		Kiem.dung("con mắt: lần nhìn đầu chỉ lấy mốc", !a.nhucNhich(o, false, 0.6), "");
		Kiem.dung("con mắt: xê dịch nhỏ hay nhảy tại chỗ không tính", !a.nhucNhich(new Vec3(0.5, 66, 0), false, 0.6), "");
		Kiem.dung("con mắt: bị đánh hất lùi không tính là tự đi", !a.nhucNhich(new Vec3(3, 64, 0), true, 0.6), "");
		Kiem.dung("con mắt: hết choáng thì tính từ chỗ bị hất tới", !a.nhucNhich(new Vec3(3.2, 64, 0), false, 0.6), "");
		Kiem.dung("con mắt: tự bước đi là bị bắt, chỉ một lần một lượt",
			a.nhucNhich(new Vec3(5, 64, 0), false, 0.6) && !a.nhucNhich(new Vec3(9, 64, 0), false, 0.6), a.nguoi);
	}

	static void kyLuc() {
		JsonObject so = new JsonObject();
		Map<String, String> doi = new LinkedHashMap<>();
		doi.put("u1", "An");
		doi.put("u2", "Bình");
		TangSau.ghiKyLuc(so, doi, 5, 300, 1);
		TangSau.ghiKyLuc(so, doi, 5, 400, 1);
		JsonArray bang = so.getAsJsonArray("doi");
		Kiem.dung("kỷ lục: cùng đội, chậm hơn thì không ghi đè", bang.size() == 1 && bang.get(0).getAsJsonObject().get("giay").getAsInt() == 300, bang);
		TangSau.ghiKyLuc(so, doi, 5, 250, 1);
		TangSau.ghiKyLuc(so, Map.of("u3", "Chi"), 9, 900, 2);
		bang = so.getAsJsonArray("doi");
		Kiem.dung("kỷ lục: tầng sâu hơn đứng trên, cùng đội giữ lần nhanh nhất",
			bang.size() == 2 && bang.get(0).getAsJsonObject().get("tang").getAsInt() == 9 && bang.get(1).getAsJsonObject().get("giay").getAsInt() == 250, bang);
		TangSau.ghiKyLuc(so, Map.of("u1", "An"), 3, 50, 0);
		JsonObject an = so.getAsJsonObject("nguoi").getAsJsonObject("u1");
		Kiem.dung("kỷ lục cá nhân giữ tầng cao nhất và người đi cùng", an.get("tang").getAsInt() == 5 && an.getAsJsonArray("ai").toString().equals("[\"Bình\"]"), an);
		for (int i = 0; i < 30; i++) TangSau.ghiKyLuc(so, Map.of("x" + i, "N" + i), i + 1, 100, 0);
		Kiem.dung("kỷ lục: bảng giữ mười dòng đầu", so.getAsJsonArray("doi").size() == 10, so.getAsJsonArray("doi").size());
		Kiem.dung("thời gian viết phút giây", TangSau.phut(305).equals("5:05"), TangSau.phut(305));
	}
}
