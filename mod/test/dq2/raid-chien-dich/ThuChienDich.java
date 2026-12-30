package dq2raid;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Noi;
import dq2raid.LuatCD.Canh;
import dq2raid.LuatCD.Cho;
import dq2raid.LuatCD.Kq;
import dq2raid.LuatCD.Nguoi;
import dq2raid.LuatCD.Quai;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Tám luật chiến dịch với số thật trong dq2/raid: thắng, hỏng đúng lúc, một mình chơi được, không luật nào treo trận; rồi chạy qua Tran giả. */
public class ThuChienDich {
	static final Cho TAM = new Cho(0, 64, 0);
	static final List<Cho> CUA = List.of(new Cho(40, 64, 0), new Cho(0, 64, 38), new Cho(-40, 64, 0), new Cho(0, 64, -38));

	/** Sân giả: người và quái là các điểm, bước 0,5 giây như trận thật. */
	static final class San {
		final LuatCD l;
		final Map<UUID, Nguoi> nguoi = new HashMap<>();
		final Map<UUID, Cho> quai = new HashMap<>();
		double gio;

		San(String ma, int n, int dot) {
			JsonObject o = Kho2.mot("raid", ma);
			l = LuatCD.tao(ma, o.getAsJsonObject("so"), new Random(7));
			for (int i = 0; i < n; i++) dung(new UUID(1, i), TAM, false);
			l.mo(canh(), n, dot);
		}

		void dung(UUID u, Cho o, boolean cui) {
			nguoi.put(u, new Nguoi(u, o, cui));
		}

		UUID tha(int i, Cho o) {
			UUID u = new UUID(2, i);
			quai.put(u, o);
			l.sinh(u);
			return u;
		}

		void ha(UUID u) {
			Cho o = quai.remove(u);
			l.ha(u, o);
		}

		Canh canh() {
			List<Quai> q = new ArrayList<>();
			quai.forEach((u, o) -> q.add(new Quai(u, o)));
			return new Canh(new ArrayList<>(nguoi.values()), q, TAM, CUA);
		}

		Kq buoc() {
			gio += 0.5;
			return l.nhip(canh(), 0.5);
		}

		/** Chạy tới khi có kết quả hoặc hết giây. */
		Kq chay(double giay) {
			Kq k = Kq.DANG;
			for (double t = 0; t < giay && k == Kq.DANG; t += 0.5) k = buoc();
			return k;
		}
	}

	static final UUID MINH = new UUID(1, 0), BAN = new UUID(1, 1);

	public static void main(String[] a) throws ReflectiveOperationException {
		Kiem.moGame();
		Kiem.moKho();
		giuThanh();
		hoTong();
		sanTuong();
		thuTro();
		demDai();
		haiCua();
		imLang();
		lienTram();
		khongTreo();
		doiXac();
		tranGia();
		moc();
		Kiem.xong();
	}

	static void giuThanh() {
		San s = new San("cd_giu_thanh", 1, 1);
		s.tha(0, new Cho(30, 64, 0));
		Kiem.dung("giữ thành: hết giờ lõi còn thì thắng dù quái còn", s.chay(200) == Kq.THANG && s.gio == 100, s.gio);
		s = new San("cd_giu_thanh", 1, 1);
		for (int i = 0; i < 5; i++) s.tha(i, new Cho(2, 64, 1));
		Kiem.dung("giữ thành: năm con gặm thì vỡ sau khoảng 20 giây", s.chay(200) == Kq.HONG && s.gio >= 18 && s.gio <= 22, s.gio);
		s = new San("cd_giu_thanh", 1, 1);
		for (int i = 0; i < 20; i++) s.tha(i, new Cho(2, 64, 1));
		Kiem.dung("giữ thành: hai mươi con ập vào cũng còn ít nhất 18 giây để về cứu", s.chay(200) == Kq.HONG && s.gio >= 18, s.gio);
		s.quai.keySet().removeIf(u -> u.getLeastSignificantBits() >= 5);
		s.l.mo(s.canh(), 1, 2);
		LuatCD.GiuThanh g = (LuatCD.GiuThanh) s.l;
		Kiem.dung("giữ thành: lõi vỡ thì đợt sau dựng lại đủ máu", g.mau == g.day && g.day > 0, g.mau);
		s.chay(8);
		double thap = g.mau;
		s.quai.clear();
		s.chay(6);
		Kiem.dung("giữ thành: vắng quái, đứng sát lõi thì vá được", g.mau > thap, g.mau - thap);
		Kiem.dung("giữ thành: quái bị kéo về tâm", TAM.equals(g.dich()), g.dich());
	}

	static void hoTong() {
		San s = new San("cd_ho_tong", 1, 1);
		LuatCD.HoTong h = (LuatCD.HoTong) s.l;
		s.tha(0, new Cho(0, 64, 30));
		Kiem.dung("hộ tống: xe đi giữa hai cửa xa nhau nhất", h.tu.xa(h.den) > 70, h.tu.xa(h.den));
		s.dung(MINH, new Cho(0, 64, 30), false);
		s.chay(10);
		Kiem.dung("hộ tống: không ai đi kèm thì xe đứng", h.tienDo == 0 && h.ket == 1, h.tienDo);
		s.dung(MINH, h.xe(), false);
		UUID chan = s.tha(1, h.xe());
		s.chay(5);
		Kiem.dung("hộ tống: quái chắn thì xe đứng", h.tienDo == 0 && h.ket == 2, h.tienDo);
		s.quai.remove(chan);
		Kq k = Kq.DANG;
		double tu = s.gio;
		while (k == Kq.DANG && s.gio < 300) {
			s.dung(MINH, h.xe(), false);
			k = s.buoc();
		}
		Kiem.dung("hộ tống: một mình đi kèm thì xe tới nơi sau 70 giây", k == Kq.THANG && Math.abs(s.gio - tu - 70) <= 1, s.gio - tu);
		s = new San("cd_ho_tong", 1, 2);
		Kiem.dung("hộ tống: đợt sau đi chiều ngược lại", ((LuatCD.HoTong) s.l).tu.equals(h.den), "");
		Kiem.dung("hộ tống: hết quái mà xe chưa tới thì chưa xong", s.l.hetQuai(s.canh()) == Kq.DANG, "");
		s.dung(MINH, TAM, false);
		s.tha(0, new Cho(20, 64, 20));
		s.nguoi.clear();
		Kiem.dung("hộ tống: bỏ xe thì hết giờ là hỏng", s.chay(400) == Kq.HONG && s.gio == 240, s.gio);
	}

	static void sanTuong() {
		San s = new San("cd_san_tuong", 1, 1);
		LuatCD.SanTuong t = (LuatCD.SanTuong) s.l;
		for (int i = 0; i < 12; i++) s.tha(i, new Cho(i, 64, 5));
		s.chay(4);
		Kiem.dung("săn tướng: chưa chọn khi bầy đang vào", t.tuong.isEmpty(), t.tuong.size());
		s.chay(3);
		Kiem.dung("săn tướng: đủ ba tướng khác nhau trong bầy", t.tuong.size() == 3 && s.quai.keySet().containsAll(t.tuong) && t.moi.size() == 3, t.tuong.size());
		UUID linh = s.quai.keySet().stream().filter(u -> !t.tuong.contains(u)).findFirst().orElseThrow();
		s.ha(linh);
		Kiem.dung("săn tướng: hạ nhầm lính thì tướng hồi máu", t.hoi == 1, t.hoi);
		int lo = 0;
		for (int i = 0; i < 40; i++) {
			s.buoc();
			if (t.lo) lo++;
		}
		Kiem.dung("săn tướng: 20 giây lộ dấu 5 lần", lo == 5, lo);
		Kq k = Kq.DANG;
		for (UUID u : List.copyOf(t.tuong)) {
			Kiem.dung("săn tướng: chưa đủ thì chưa xong", k == Kq.DANG, k);
			s.ha(u);
			k = s.buoc();
		}
		Kiem.dung("săn tướng: đủ ba thì thắng khi còn tám lính", k == Kq.THANG && s.quai.size() == 8 && t.hoi == 1, s.quai.size());
		Set<Integer> dau = new HashSet<>();
		for (int d = 1; d <= 4; d++) dau.add(((LuatCD.SanTuong) new San("cd_san_tuong", 1, d).l).dauHieu());
		Kiem.dung("săn tướng: bốn đợt bốn dấu hiệu", dau.size() == 4, dau);
	}

	static void thuTro() {
		San s = new San("cd_thu_tro", 1, 1);
		LuatCD.ThuTro t = (LuatCD.ThuTro) s.l;
		Cho xa = new Cho(20, 64, 0);
		s.dung(MINH, xa, false);
		for (int i = 0; i < 12; i++) s.tha(i, xa);
		for (int i = 0; i < 6; i++) s.ha(new UUID(2, i));
		s.buoc();
		Kiem.dung("thu tro: mang tối đa bốn, còn lại nằm đất", t.mang.get(MINH) == 4 && t.dat.size() == 2, t.mang);
		s.nguoi.remove(MINH);
		s.buoc();
		int roi = t.dat.stream().mapToInt(d -> d.so).sum();
		Kiem.dung("thu tro: ngã thì tro rơi lại đúng chỗ", t.mang.isEmpty() && roi == 6 && t.dat.stream().allMatch(d -> d.o.equals(xa)), roi);
		Kq k = Kq.DANG;
		for (int i = 6; i < 9; i++) s.ha(new UUID(2, i));
		for (int vong = 0; vong < 3 && k == Kq.DANG; vong++) {
			s.dung(MINH, xa, false);
			s.buoc();
			s.dung(MINH, TAM, false);
			k = s.buoc();
		}
		Kiem.dung("thu tro: hai chuyến đủ tám là thắng khi quái còn", k == Kq.THANG && t.nop == 8 && s.quai.size() == 3, t.nop);

		s = new San("cd_thu_tro", 1, 1);
		t = (LuatCD.ThuTro) s.l;
		s.dung(MINH, xa, false);
		for (int i = 0; i < 3; i++) s.ha(s.tha(i, xa));
		Kiem.dung("thu tro: hết quái, tro còn nằm đất thì chưa xong", s.l.hetQuai(s.canh()) == Kq.DANG, "");
		s.buoc();
		s.dung(MINH, TAM, false);
		s.buoc();
		Kiem.dung("thu tro: đợt chỉ có ba con thì ba nắm là đủ", s.l.hetQuai(s.canh()) == Kq.THANG && t.nop == 3, t.nop);
		s = new San("cd_thu_tro", 1, 1);
		for (int i = 0; i < 6; i++) s.ha(s.tha(i, xa));
		s.chay(31);
		Kiem.dung("thu tro: bỏ mặc tro nguội hết thì hỏng", s.l.hetQuai(s.canh()) == Kq.HONG, "");
		s = new San("cd_thu_tro", 1, 1);
		s.dung(MINH, xa, false);
		for (int i = 0; i < 3; i++) s.ha(s.tha(i, xa));
		s.chay(35);
		Kiem.dung("thu tro: đang mang tro thì được chờ thêm", s.l.hetQuai(s.canh()) == Kq.DANG && ((LuatCD.ThuTro) s.l).mang.get(MINH) == 3, "");
		s.chay(10);
		Kiem.dung("thu tro: người mang tro đứng yên thì không giữ cả đội mãi", s.l.hetQuai(s.canh()) == Kq.HONG, "");
		s = new San("cd_thu_tro", 1, 1);
		Kiem.dung("thu tro: đợt không con nào để lại tro thì không treo, không hỏng", s.l.hetQuai(s.canh()) == Kq.THANG, "");
	}

	static void demDai() {
		San s = new San("cd_dem_dai", 1, 1);
		LuatCD.DemDai d = (LuatCD.DemDai) s.l;
		s.tha(0, new Cho(10, 64, 0));
		s.buoc();
		Kiem.dung("đêm dài: đứng cạnh đuốc thì cầm lên", MINH.equals(d.duoc.getFirst().ai), d.duoc.size());
		s.dung(MINH, new Cho(15, 64, 0), false);
		s.buoc();
		Kiem.dung("đêm dài: đuốc đi theo người cầm", d.duoc.getFirst().o.x() == 15 && d.trongSang(new Cho(20, 64, 0)) && !d.trongSang(TAM), "");
		s.chay(20);
		Kiem.dung("đêm dài: cầm quá lâu thì phải bỏ xuống", d.duoc.getFirst().ai == null, "");
		s.chay(3);
		Kiem.dung("đêm dài: chưa hết nghỉ tay thì chưa nhặt lại được, đuốc co sáng", d.duoc.getFirst().ai == null && d.duoc.getFirst().sang < 7, d.duoc.getFirst().sang);
		s.chay(3);
		Kiem.dung("đêm dài: một mình nghỉ tay xong thì cầm lại", MINH.equals(d.duoc.getFirst().ai), "");
		s.dung(MINH, new Cho(-30, 64, 0), false);
		d.duoc.getFirst().ai = null;
		d.duoc.getFirst().o = TAM;
		s.chay(1);
		boolean som = d.toi.contains(MINH);
		s.chay(3);
		Kiem.dung("đêm dài: ra ngoài sáng quá hai giây mới mất máu", !som && d.toi.contains(MINH), d.toi.size());
		s.dung(MINH, TAM, false);
		s.buoc();
		Kiem.dung("đêm dài: về vùng sáng là thôi", d.toi.isEmpty(), "");

		s = new San("cd_dem_dai", 2, 1);
		d = (LuatCD.DemDai) s.l;
		s.tha(0, new Cho(10, 64, 0));
		s.dung(BAN, new Cho(4, 64, 0), false);
		s.chay(3);
		s.dung(MINH, TAM, true);
		s.dung(BAN, new Cho(1, 64, 0), false);
		s.chay(1);
		Kiem.dung("đêm dài: cúi người thì đuốc sang tay bạn", BAN.equals(d.duoc.getFirst().ai), "");
		Kiem.dung("đêm dài: sống đủ 90 giây là thắng dù quái còn", s.chay(200) == Kq.THANG && s.gio == 90, s.gio);
		s = new San("cd_dem_dai", 1, 1);
		Kiem.dung("đêm dài: hết quái thì trời sáng nhanh gấp ba", s.l.hetQuai(s.canh()) == Kq.DANG && s.chay(200) == Kq.THANG && s.gio == 30, s.gio);
		Kiem.dung("đêm dài: số đuốc theo số người", LuatCD.DemDai.soDuoc(1) == 1 && LuatCD.DemDai.soDuoc(2) == 1 && LuatCD.DemDai.soDuoc(3) == 2 && LuatCD.DemDai.soDuoc(8) == 4, "");
	}

	static void haiCua() {
		San s = new San("cd_hai_cua", 1, 1);
		LuatCD.HaiCua h = (LuatCD.HaiCua) s.l;
		for (int i = 0; i < 10; i++) s.tha(i, TAM);
		Kiem.dung("hai cửa: chia đều hai bầy", h.phia.values().stream().filter(p -> p == 0).count() == 5, h.phia.size());
		Kiem.dung("hai cửa: hai bầy ra hai cửa đối nhau", s.l.sinh(new UUID(3, 0)) == 0 && s.l.sinh(new UUID(3, 1)) == 2, "");
		s.chay(5);
		haMotBen(s, h, 0);
		s.chay(19);
		Kiem.dung("hai cửa: trong 20 giây chưa gọi thêm", h.goi.isEmpty(), h.goi);
		s.chay(2);
		Kiem.dung("hai cửa: chậm thì cửa đã dọn nhả thêm ba con", h.goi.equals(List.of(0, 0, 0)), h.goi);
		h.goi.clear();
		for (int i = 20; i < 23; i++) s.tha(i, TAM);
		Kiem.dung("hai cửa: quái gọi thêm về đúng bên trống", h.phia.values().stream().filter(p -> p == 0).count() == 3, "");
		s.chay(5);
		haMotBen(s, h, 0);
		s.buoc();
		haMotBen(s, h, 1);
		s.buoc();
		Kiem.dung("hai cửa: hạ khớp thì được thưởng", h.khop, "");
		s = new San("cd_hai_cua", 1, 1);
		h = (LuatCD.HaiCua) s.l;
		for (int i = 0; i < 4; i++) s.tha(i, TAM);
		s.buoc();
		haMotBen(s, h, 0);
		Kiem.dung("hai cửa: lệch quá hai lần thì hỏng, không gọi quái mãi", s.chay(300) == Kq.HONG && h.goi.size() == 6, h.goi.size());
		Kiem.gan("hai cửa: tám người thì cửa sổ hẹp còn mười giây", ((LuatCD.HaiCua) new San("cd_hai_cua", 8, 1).l).cuaSo(), 10, 0);
	}

	static void haMotBen(San s, LuatCD.HaiCua h, int ben) {
		for (UUID u : List.copyOf(s.quai.keySet())) if (h.phia.getOrDefault(u, 0) == ben) s.ha(u);
	}

	static void imLang() {
		San s = new San("cd_im_lang", 1, 1);
		LuatCD.ImLang i = (LuatCD.ImLang) s.l;
		s.tha(0, TAM);
		i.danh(MINH, 1, false);
		double mot = i.on;
		i.danh(MINH, 1, false);
		Kiem.dung("im lặng: chiêu quét nhiều con cùng lúc chỉ là một tiếng", i.on == mot && mot == 5, mot);
		i.danh(MINH, 2, true);
		Kiem.dung("im lặng: cúi người đánh thì ồn một nửa", i.on == 7.5, i.on);
		for (int k = 3; k < 60 && i.goi.isEmpty(); k++) {
			i.danh(MINH, k, false);
			if (k % 2 == 0) s.buoc();
		}
		Kiem.dung("im lặng: đánh dồn dập thì gọi thêm quái, thanh tụt lại", i.goi.equals(List.of(-1, -1)) && i.on < 60, i.goi);
		int goi = i.goi.size(); // lần gọi thứ nhất
		i.goi.clear();
		for (int k = 100; k < 1000; k++) {
			i.danh(MINH, k, false);
			if (k % 2 == 0) s.buoc();
			goi += i.goi.size();
			i.goi.clear();
		}
		Kiem.dung("im lặng: ồn mãi cũng chỉ gọi tối đa bốn lần, mỗi lần hai con", goi == 8, goi);

		s = new San("cd_im_lang", 1, 1);
		i = (LuatCD.ImLang) s.l;
		s.tha(0, TAM);
		Kq k = Kq.DANG;
		for (int t = 0; k == Kq.DANG && t < 400; t++) {
			if (t % 5 == 0) i.danh(MINH, t, false);
			k = s.buoc();
		}
		Kiem.dung("im lặng: đánh thưa một mình thì ru ngủ bầy sau khoảng 40 giây", k == Kq.THANG && s.gio <= 45, s.gio);
		s = new San("cd_im_lang", 1, 1);
		s.tha(0, TAM);
		Kiem.dung("im lặng: trốn không đánh thì không thắng", s.chay(300) == Kq.DANG, "");
	}

	static void lienTram() {
		San s = new San("cd_lien_tram", 1, 1);
		LuatCD.LienTram l = (LuatCD.LienTram) s.l;
		Kiem.dung("liên trảm: chưa có quái thì cát không chảy", s.chay(30) == Kq.DANG && l.cat == 45, l.cat);
		for (int i = 0; i < 20; i++) s.tha(i, TAM);
		Kq k = Kq.DANG;
		for (int i = 0; k == Kq.DANG && i < 20; i++) {
			s.ha(new UUID(2, i));
			k = s.chay(6);
		}
		Kiem.dung("liên trảm: mười con cách nhau sáu giây thì bầy vỡ trận", k == Kq.THANG && s.quai.size() == 10, s.quai.size());
		s = new San("cd_lien_tram", 1, 1);
		l = (LuatCD.LienTram) s.l;
		for (int i = 0; i < 20; i++) s.tha(i, TAM);
		for (int i = 0; i < 4; i++) s.ha(new UUID(2, i));
		s.chay(9);
		Kiem.dung("liên trảm: tám giây không hạ thì đứt chuỗi", l.chuoi == 0, l.chuoi);
		Kiem.dung("liên trảm: đứng nhìn thì cạn cát, hỏng", s.chay(200) == Kq.HONG, s.gio);
		Kiem.dung("liên trảm: chuỗi dài thêm nhiều giây hơn, có trần", l.them(5) > l.them(1) && l.them(50) == l.them(7), l.them(7));
	}

	/** Bỏ mặc hay dọn sạch quái thì mọi đợt đều phải có kết thúc, với một người và tám người. */
	static void khongTreo() {
		for (String ma : Kho2.tatCa("raid").keySet()) if (ma.startsWith("cd_")) for (int n : new int[] {1, 8}) {
			San s = new San(ma, n, 1);
			for (int i = 0; i < 12; i++) s.tha(i, CUA.get(i % 4));
			s.chay(6);
			for (UUID u : List.copyOf(s.quai.keySet())) s.ha(u);
			Kq k = Kq.DANG;
			while (k == Kq.DANG && s.gio < 600) {
				k = s.buoc();
				if (k == Kq.DANG) k = s.l.hetQuai(s.canh());
			}
			Kiem.dung(ma + ", " + n + " người: hạ sạch quái thì đợt có hồi kết", k != Kq.DANG && s.gio < 260, k + " " + s.gio);
			Kiem.dung(ma + ": lời trên thanh đồ đủ ngắn để hiện trọn một dòng", s.l.dong().length() <= 90 && s.l.viSao().length() <= 45, s.l.dong().length());
			Kiem.dung(ma + ": có lời giao việc và dòng tình hình", s.l.viec().length() > 20 && s.l.dong().length() > 8 && !(s.l.viec() + s.l.dong()).contains("null"), s.l.dong());
		}
	}

	// ---------- qua Tran giả ----------
	static final class TranGia implements MoRaid.Tran {
		int boHang;
		final UUID id = UUID.randomUUID();
		final String cd;
		final Map<String, Object> nho = new HashMap<>();
		final List<String> bao = new ArrayList<>();
		double he = 1;
		MoRaid.KetQua kq;
		ServerLevel w;

		TranGia(String cd) {
			this.cd = cd;
		}

		@Override public void boHangCho() { boHang++; }
		@Override public UUID id() { return id; }
		@Override public ServerLevel w() { return w; }
		@Override public Noi.San san() {
			return new Noi.San() {
				@Override public ServerLevel w() { return null; }
				@Override public Vec3 tam() { return new Vec3(0, 64, 0); }
				@Override public String ma() { return ""; }
				@Override public boolean xong() { return true; }
				@Override public List<Vec3> cua() { return CUA.stream().map(c -> new Vec3(c.x(), c.y(), c.z())).toList(); }
				@Override public List<Vec3> be() { return List.of(); }
				@Override public void tra() {}
			};
		}
		@Override public List<ServerPlayer> nguoi() { return List.of(); }
		@Override public Set<UUID> doi() { return Set.of(); }
		@Override public int dot() { return 1; }
		@Override public int soDot() { return 6; }
		@Override public int tang() { return 1; }
		@Override public String chienDich() { return cd; }
		@Override public String he() { return "tro"; }
		@Override public List<String> khe() { return List.of(); }
		@Override public int conSong() { return 0; }
		@Override public Mob tha(String ma, int cua) { return null; }
		@Override public void nhanHe(double m, double s) { he *= m; }
		@Override public MoRaid.Diem diem(UUID ai) { return new MoRaid.Diem(); }
		@Override public void dung(MoRaid.KetQua k, String lyDo) { kq = k; }
		@Override public void bao(String chu) { bao.add(chu); }
		@Override public Map<String, Object> nho() { return nho; }
	}

	/** Chạy một đợt tới khi khung được phép đi tiếp; trả số nhịp. */
	static int motDot(ChienDich c, TranGia t, int dot) {
		c.moDot(t, dot);
		int n = 0;
		while (!c.choXong(t, dot) && n < 2000) c.nhip(t, ++n * 10);
		c.nghi(t, dot);
		return n;
	}

	/** Khung còn gọi nhịp 15 giây sau khi trận ngã ngũ, và cả khi sân trống. */
	static void moc() throws ReflectiveOperationException {
		ChienDich c = new ChienDich();
		TranGia t = new TranGia("cd_ho_tong");
		c.batDau(t);
		c.moDot(t, 1);
		for (int i = 1; i <= 20; i++) c.nhip(t, i * 10);
		c.het(t, MoRaid.KetQua.RUT);
		int cu = t.bao.size();
		for (int i = 21; i <= 1000; i++) c.nhip(t, i * 10);
		Kiem.dung("mốc: trận ngã ngũ thì luật thôi, không báo hay tính hỏng thêm", cu > 0 && t.bao.size() == cu && t.kq == null && t.he == 1, t.bao.size() - cu);

		t = new TranGia("cd_giu_thanh");
		c.batDau(t);
		c.moDot(t, 1);
		c.nhip(t, 10);
		Kiem.dung("mốc: hết quái thì gật nhưng chưa đóng đợt, quân ngã rẽ thả thêm không bị xoá", c.choXong(t, 1) && c.choXong(t, 1) && ChienDich.cuoc(t).dang && !ChienDich.cuoc(t).xong, "");
		c.nghi(t, 1);
		Kiem.dung("mốc: nghỉ thì đóng luật", !ChienDich.cuoc(t).dang, "");

		var f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		c.moDot(t, 2);
		t.w = (ServerLevel) ((sun.misc.Unsafe) f.get(null)).allocateInstance(ServerLevel.class); // chỉ cần khác null, không gọi gì tới nó
		for (int i = 1; i <= 100; i++) c.nhip(t, i * 10);
		Kiem.dung("mốc: sân trống thì đồng hồ của đợt đứng yên", ChienDich.cuoc(t).luat.gio == 0, ChienDich.cuoc(t).luat.gio);
		t.w = null;
		c.nhip(t, 1010);
		Kiem.dung("mốc: có người lại thì chạy tiếp", ChienDich.cuoc(t).luat.gio == 0.5, ChienDich.cuoc(t).luat.gio);
	}

	/** Quái hoá thành con khác giữa đợt không được tính là đã hạ, cũng không đổi phía. */
	static void doiXac() {
		LuatCD.Cho o = new LuatCD.Cho(0, 64, 0);
		UUID a = new UUID(8, 1), b = new UUID(8, 2), a2 = new UUID(8, 3);
		LuatCD.SanTuong s = (LuatCD.SanTuong) LuatCD.tao("cd_san_tuong", new JsonObject(), new Random(1));
		s.mo(new LuatCD.Canh(List.of(), List.of(), o, CUA), 1, 1);
		s.tuong.add(a);
		s.doiXac(a, a2);
		s.doiXac(b, new UUID(8, 4));
		s.nhip(new LuatCD.Canh(List.of(), List.of(new LuatCD.Quai(a2, o)), o, CUA), 0.5);
		Kiem.dung("đổi xác: tướng ẩn vẫn là tướng, không tính là đã hạ", s.daHa == 0 && s.tuong.equals(Set.of(a2)), s.tuong);
		LuatCD.HaiCua h = (LuatCD.HaiCua) LuatCD.tao("cd_hai_cua", new JsonObject(), new Random(1));
		h.mo(new LuatCD.Canh(List.of(), List.of(), o, CUA), 1, 1);
		h.sinh(b);
		h.sinh(a);
		h.doiXac(a, a2);
		h.nhip(new LuatCD.Canh(List.of(), List.of(new LuatCD.Quai(b, o), new LuatCD.Quai(a2, o)), o, CUA), 0.5);
		Kiem.dung("đổi xác: con của bầy xanh vẫn thuộc bầy xanh", h.phia.equals(Map.of(b, 0, a2, 1)), h.phia);
	}

	static void tranGia() {
		ChienDich c = new ChienDich();
		TranGia t = new TranGia("cd_ho_tong");
		c.batDau(t);
		int n = motDot(c, t, 1);
		Kiem.dung("trận: bỏ xe thì đợt 1 kéo tới 240 giây rồi hỏng, quái mạnh lên", n == 480 && Math.abs(t.he - 1.12) < 1e-9 && t.kq == null, n + " nhịp, hệ " + t.he);
		Kiem.dung("trận: phân xử xong thì khung bỏ hàng quái chưa ra, đúng một lần", t.boHang == 1, t.boHang);
		motDot(c, t, 2);
		motDot(c, t, 3);
		Kiem.dung("trận: hỏng ba đợt là thua", t.kq == MoRaid.KetQua.THUA, t.kq);
		Kiem.dung("trận: đợt trùm không áp luật", motDot(c, t, 6) == 0, "");
		c.don(t);
		c.don(t);
		Kiem.dung("trận: dọn xong không còn gì trong ngăn", t.nho.isEmpty(), t.nho);
		t = new TranGia("cd_dem_dai");
		c.batDau(t);
		n = motDot(c, t, 1);
		Kiem.dung("trận: đêm dài không quái thì sáng sau 30 giây", n == 60 && t.kq == null && t.he == 1, n);
		Kiem.dung("trận: có báo tình hình", t.bao.size() > 5 && t.bao.stream().allMatch(x -> x.length() > 5), t.bao.size());
		for (String la : new String[] {"", "cd_khong_co"}) {
			t = new TranGia(la);
			c.batDau(t);
			Kiem.dung("trận: chiến dịch " + (la.isEmpty() ? "rỗng" : "lạ") + " thì đánh thường, không chặn đợt", motDot(c, t, 1) == 0 && t.nho.isEmpty(), "");
		}
		int so = 0;
		for (Map.Entry<String, JsonObject> e : Kho2.tatCa("raid").entrySet()) if (e.getKey().startsWith("cd_")) {
			so++;
			t = new TranGia(e.getKey());
			c.batDau(t);
			Kiem.dung("dữ liệu " + e.getKey() + " có luật trong mã và câu luật đủ đọc", !t.nho.isEmpty() && e.getValue().get("luat").getAsString().length() >= 30, "");
		}
		Kiem.dung("đủ tám chiến dịch", so == 8, so);
	}
}
