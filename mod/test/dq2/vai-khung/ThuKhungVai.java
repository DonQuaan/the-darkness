package dq2vai;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.LopDon;
import dq2nen.loi.HoiChieu;
import dq2raid.MoRaid;
import dq2vai.ChieuVai.Nut;
import dq2vai.SoVai.Ban;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** Luật của khung vai: cùng vai, vạch, đổi vai, chọn chiêu theo dáng, bậc, nhánh, hiệu quả, và chịu lỗi của lớp vai. */
public class ThuKhungVai {
	/** Lớp vai tối thiểu, đứng thay lớp thật để thử việc nối lớp. */
	static final class VaiMau implements Vai {
		@Override
		public boolean chieu(Luot l, String ma) {
			return true;
		}

		@Override
		public boolean tuyetKy(Luot l) {
			return true;
		}
	}

	/** Lớp vai có thật nhưng hỏng lúc dựng. */
	static final class VaiHong implements Vai {
		VaiHong() {
			throw new IllegalStateException("co y");
		}

		@Override
		public boolean chieu(Luot l, String ma) {
			return false;
		}

		@Override
		public boolean tuyetKy(Luot l) {
			return false;
		}
	}

	static Ban ban(String vai, int bac, int so, double cong, double song) {
		return new Ban(vai, bac, new UUID(0, so), cong, song);
	}

	public static void main(String[] a) throws Exception {
		cungVai();
		vach();
		doiVai();
		chonChieu();
		lopVai();
		duLieu();
		motMinh();
		phanChoDoi();
		Kiem.moGame();
		ServerPlayer p = nguoiGia();
		mienHoi(p);
		diemTro(p);
		Kiem.xong();
	}

	static void cungVai() {
		Kiem.dung("phan theo thu tu", SoVai.phan(0) == 1 && SoVai.phan(1) == 0.45 && SoVai.phan(2) == 0.30 && SoVai.phan(3) == 0.25 && SoVai.phan(6) == 0.25, "");
		List<Ban> bon = new ArrayList<>();
		for (int i = 0; i < 4; i++) bon.add(ban("te_tu", 5, i, 0.035, 0.2));
		double[] g = SoVai.gop("hiep_si", bon);
		Kiem.gan("bon te tu: cong", g[0], 0.035 * 2, 1e-9);
		Kiem.gan("bon te tu: song", g[1], 0.2 * 2, 1e-9);
		Kiem.dung("ban cung vai voi minh khong cho gi", SoVai.gop("te_tu", bon)[1] == 0, "");
		Kiem.gan("chua nhan vai van duoc ban giup", SoVai.gop("", bon.subList(0, 1))[1], 0.2, 1e-9);
		double[] khac = SoVai.gop("hiep_si", List.of(ban("te_tu", 5, 1, 0.035, 0.2), ban("trong_tran", 5, 2, 0.11, 0.085)));
		Kiem.gan("hai ban khac vai thi cong du", khac[0], 0.145, 1e-9);
		// món bậc cao đứng đầu nhóm dù xếp sau trong danh sách
		double[] bac = SoVai.gop("hiep_si", List.of(ban("te_tu", 3, 1, 0, 0.1), ban("te_tu", 9, 2, 0, 0.2)));
		Kiem.gan("bac cao duoc phan day", bac[1], 0.2 + 0.1 * 0.45, 1e-9);
		List<Ban> nguoc = new ArrayList<>(bon);
		java.util.Collections.reverse(nguoc);
		Kiem.dung("thu tu khong phu thuoc cach dem", SoVai.THU_TU.compare(bon.get(0), bon.get(1)) < 0 && SoVai.gop("x", nguoc)[1] == SoVai.gop("x", bon)[1], "");
		var d = SoVai.heDoi(0, 0.9, 5, false);
		Kiem.dung("tran doi 35 % cong, giam 31 %", d.cong() == 1.35 && d.chiu() == 0.69, d);
		Kiem.gan("song them 25 % la nhan 80 %", SoVai.heDoi(0, 0, 0.25, false).chiu(), 0.8, 1e-9);
		Kiem.dung("khong ban thi khong doi", SoVai.heDoi(0, 0, 0, true).cong() == 1 && SoVai.heDoi(0, 0, 0, true).chiu() == 1, "");
		Kiem.gan("he nhat thoi bi ep 1,6", SoVai.heVai(1.42, 9), 1.42 * 1.6, 1e-9);
		Kiem.gan("he nhat thoi bi ep 0,5", SoVai.heVai(0.88, 0), 0.44, 1e-9);
		Kiem.gan("he la so la thi bo qua", SoVai.heVai(0.88, Double.NaN), 0.88, 1e-9);
	}

	static void vach() {
		double v = 0;
		int don = 0;
		while (v < SoVai.VACH_DAY) {
			v = SoVai.congVach(v, 2, 1);
			don++;
		}
		Kiem.dung("moi don 3 diem thi 34 don day vach, khong vuot 100", don == 34 && v == 100, don + " don, " + v);
		Kiem.dung("lop vai tru duoc vach nhung khong am", SoVai.congVach(5, 2, -50) == 0, "");
		Kiem.dung("so la khong lam hong vach", SoVai.congVach(40, 2, Double.NaN) == 42 && SoVai.congVach(40, 2, Double.POSITIVE_INFINITY) == 42, "");
		Kiem.dung("diem am trong tep bi bo", SoVai.congVach(40, -9, 0) == 40, "");
		Kiem.dung("thanh", SoVai.thanh(4).equals("■■■■□□□□□□") && SoVai.thanh(12).length() == 10, SoVai.thanh(4));
		Kiem.dung("chi ve khi qua nac", !SoVai.nenVe(3, 3, 999) && SoVai.nenVe(3, 4, 40) && !SoVai.nenVe(3, 4, 10), "");
		Kiem.dung("vua day thi bao ngay, con day thi 5 giay nhac mot lan", SoVai.nenVe(9, 10, 1) && !SoVai.nenVe(10, 10, 99) && SoVai.nenVe(10, 10, 100), "");
	}

	static void doiVai() {
		Kiem.dung("vua danh thi doi 30 giay", DqVai.choDoi(0) == 600 && ChieuVai.giay(DqVai.choDoi(0)) == 30, "");
		Kiem.dung("599 chua duoc, 600 thi duoc", DqVai.choDoi(599) == 1 && DqVai.choDoi(600) == 0, "");
		Kiem.dung("chua danh lan nao thi duoc ngay", DqVai.choDoi(Integer.MAX_VALUE) == 0, "");
		Kiem.dung("ten go kieu nao cung ra ma", DqVai.thanhMa("Hiệp Sĩ").equals("hiep_si") && DqVai.thanhMa(" HIEP_SI ").equals("hiep_si")
			&& DqVai.thanhMa("Hoả Khí Sư").equals("hoa_khi_su") && DqVai.thanhMa("đ").equals("d") && DqVai.thanhMa("!!").isEmpty(), DqVai.thanhMa("Hoả Khí Sư"));
		Kiem.dung("/vai <ten nhieu tu>", "hiep_si".equals(DqVai.docVai(new String[] {"Hiệp", "Sĩ"})), "");
		Kiem.dung("/vai thoi, /vai Thôi la bo vai", "".equals(DqVai.docVai(new String[] {"thoi"})) && "".equals(DqVai.docVai(new String[] {"Thôi"})), "");
		Kiem.dung("go toan dau thi khong bi mat vai", DqVai.docVai(new String[] {"!!", "?"}) == null, "");
	}

	static void chonChieu() {
		Kiem.dung("dung F la nhanh a", ChieuVai.chonNut(false, 0, 0, 7) == Nut.A, "");
		Kiem.dung("ngoi F la nhanh b", ChieuVai.chonNut(true, 0, 0, 7) == Nut.B, "");
		Kiem.dung("vach day, nhin len la tuyet ky", ChieuVai.chonNut(false, -61, 100, 5) == Nut.CUOI, "");
		Kiem.dung("dung 60 do thi chua", ChieuVai.chonNut(false, -60, 100, 8) == Nut.A, "");
		Kiem.dung("nhin xuong thi khong", ChieuVai.chonNut(false, 80, 100, 8) == Nut.A, "");
		Kiem.dung("vach chua day thi khong", ChieuVai.chonNut(false, -80, 99.9, 8) == Nut.A, "");
		Kiem.dung("bac IV chua co tuyet ky", ChieuVai.chonNut(false, -80, 100, 4) == Nut.A, "");
		Kiem.dung("ngoi ma nhin len van la nhanh b", ChieuVai.chonNut(true, -80, 100, 9) == Nut.B, "");
		Kiem.dung("truoc bac VII dung ca hai voi 0,7", ChieuVai.hieuQua(1, "", "a") == 0.7 && ChieuVai.hieuQua(6, "", "b") == 0.7, "");
		Kiem.dung("bac VII chi nhanh cua mon", ChieuVai.hieuQua(7, "a", "a") == 1 && ChieuVai.hieuQua(7, "a", "b") == 0 && ChieuVai.hieuQua(11, "b", "a") == 0, "");
		Kiem.dung("bac XII ca hai du suc", ChieuVai.hieuQua(12, "hop", "a") == 1 && ChieuVai.hieuQua(12, "a", "b") == 1, "");
		Kiem.dung("mon doc ban khong nhanh giu 0,7", ChieuVai.hieuQua(9, "", "a") == 0.7 && ChieuVai.hieuQua(9, "", "b") == 0.7, "");
		Kiem.dung("mon hop dung duoc ca hai tu bac VII", ChieuVai.hieuQua(7, "hop", "a") == 1 && ChieuVai.hieuQua(7, "hop", "b") == 1, "");
		Kiem.dung("mon thieu bac coi nhu bac thap", ChieuVai.hieuQua(0, "b", "a") == 0.7 && ChieuVai.chonNut(false, -90, 100, 0) == Nut.A && ChieuVai.laMa(-1).equals("0") && ChieuVai.laMa(99).equals("XII"), "");
		Kiem.dung("go /vai chieu cuối co dau cung duoc", ChieuVai.docNut(DqVai.thanhMa("Cuối")) == Nut.CUOI && DqVai.thanhMa("Chiêu").equals("chieu"), "");
		Kiem.dung("lenh chieu", ChieuVai.docNut("1") == Nut.A && ChieuVai.docNut("2") == Nut.B && ChieuVai.docNut("cuoi") == Nut.CUOI && ChieuVai.docNut("") == null, "");
		Kiem.dung("hoi co he so, co san, bo so la", ChieuVai.hoi(480, 0.9) == 432 && ChieuVai.hoi(480, 0) == 240 && ChieuVai.hoi(1, 1) == 10 && ChieuVai.hoi(480, Double.NaN) == 480, "");
		Kiem.dung("giay khong am", ChieuVai.giay(0) == 0 && ChieuVai.giay(-30) == 0, "");
		Kiem.dung("giay lam tron len", ChieuVai.giay(1) == 1 && ChieuVai.giay(20) == 1 && ChieuVai.giay(21) == 2, "");
	}

	static void lopVai() {
		JsonObject co = JsonParser.parseString("{\"lop\":\"dq2vai.ThuKhungVai$VaiMau\"}").getAsJsonObject();
		Kiem.dung("noi duoc lop vai", DqVai.moLop("mau", co) instanceof VaiMau, "");
		Kiem.dung("lop chua viet thi chi mat chieu", DqVai.moLop("mau", JsonParser.parseString("{\"lop\":\"dq2vai.KhongCo\"}").getAsJsonObject()) == null, "");
		Kiem.dung("lop chua viet khong bi ghi la hong", Khoi2.HONG.isEmpty(), Khoi2.HONG);
		Kiem.dung("lop co ma dung hong thi mat chieu va ghi dung loi goc", DqVai.moLop("hong_dung", JsonParser.parseString("{\"lop\":\"dq2vai.ThuKhungVai$VaiHong\"}").getAsJsonObject()) == null
			&& Khoi2.HONG.getOrDefault("vai hong_dung", "").contains("co y"), Khoi2.HONG);
		Kiem.dung("lop khong phai Vai thi bo", DqVai.moLop("mau", JsonParser.parseString("{\"lop\":\"java.lang.Object\"}").getAsJsonObject()) == null, "");
		Kiem.dung("tep thieu lop thi bo", DqVai.moLop("mau", new JsonObject()) == null, "");
		Vai v = new VaiMau();
		Kiem.dung("lop toi thieu khong doi he so", v.he((ServerPlayer) null, (LopDon.Don) null) == 1, "");
		for (int i = 1; i <= 5; i++) {
			boolean truoc = DqVai.ngat("hong");
			double r = DqVai.goi("hong", "thu", 7.0, () -> {
				throw new IllegalStateException("co y");
			});
			if (i == 1 || i == 5) Kiem.dung("lop vai nem loi lan " + i + ": tra mac dinh", r == 7 && !truoc, r);
		}
		Kiem.dung("loi nam lan thi ngat, vai khac khong sao", DqVai.ngat("hong") && !DqVai.ngat("mau"), "");
	}

	static void duLieu() {
		Kiem.moKho();
		Kiem.dung("co tep vai", !Kho2.tatCa("vai").isEmpty(), Kho2.tatCa("vai").keySet());
		Kho2.tatCa("vai").forEach((ma, o) -> {
			JsonObject x = ChieuVai.chieu(o, "a"), y = ChieuVai.chieu(o, "b");
			Kiem.dung(ma + ": hai nhanh hai chieu khac nhau", x != null && y != null && !x.get("ma").equals(y.get("ma")), "");
			Kiem.dung(ma + ": ten go lai ra dung ma", DqVai.thanhMa(o.get("ten").getAsString()).equals(ma), o.get("ten"));
			double danh = SoVai.diem(o, "danh"), bi = SoVai.diem(o, "bi_danh");
			Kiem.dung(ma + ": vach tu nap duoc", danh > 0 && bi > 0 && !ChieuVai.tenTuyetKy(o).isEmpty(), danh + ", " + bi);
		});
		Kiem.dung("khong co nhanh la", ChieuVai.chieu(Kho2.tatCa("vai").values().iterator().next(), "c") == null, "");
	}

	/** Phần bù khi đi một mình: đúng số đã cân, hết khi có bạn, và vai nào lớp đã tự bù thì tệp không được khai thêm. */
	static void motMinh() {
		Map<String, double[]> can = Map.of("hiep_si", new double[] {1.08, 0.95}, "cuong_chien", new double[] {1, 0.98}, "thuong_ky", new double[] {1.03, 0.96},
			"anh_sat", new double[] {1, 0.90}, "tien_thu", new double[] {1, 0.95}, "chu_su", new double[] {1.03, 0.90}, "te_tu", new double[] {1, 0.80});
		Kho2.tatCa("vai").forEach((ma, o) -> {
			double gay = o.get("gay").getAsDouble(), chiu = o.get("chiu").getAsDouble();
			double[] bu = can.getOrDefault(ma, new double[] {1, 1});
			Kiem.gan(ma + ": mot minh gay", SoVai.nen(o, true, true), gay * bu[0], 1e-9);
			Kiem.gan(ma + ": mot minh chiu", SoVai.nen(o, false, true), chiu * bu[1], 1e-9);
			Kiem.dung(ma + ": co ban thi het bu", SoVai.nen(o, true, false) == gay && SoVai.nen(o, false, false) == chiu, "");
			Kiem.dung(ma + ": lop tu bu thi tep khong khai", o.has("mot_minh") == can.containsKey(ma), o.get("mot_minh"));
		});
		Kiem.gan("Te Tu: phan gay chi nam trong lop, khong nhan hai lan", SoVai.heVai(SoVai.nen(Kho2.mot("vai", "te_tu"), true, true), VaiTeTu.heDanh(true, true)), 0.72 * 1.32, 1e-9);
		Kiem.gan("so go nham bi ep", SoVai.nen(JsonParser.parseString("{\"chiu\":1,\"mot_minh\":{\"chiu\":0}}").getAsJsonObject(), false, true), 0.5, 1e-9);
	}

	/** Hai vai cho đội bằng ấn và khúc nhạc thì không có phần cố định, kẻo cộng hai lần. */
	static void phanChoDoi() {
		Kiem.dung("hai vai tu cho", SoVai.TU_CHO.equals(Set.of("phong_an_su", "trong_tran")), SoVai.TU_CHO);
		Kho2.tatCa("vai").forEach((ma, o) -> {
			double[] v = SoVai.phanBan(ma, o);
			double cong = o.get("ban_cong").getAsDouble(), song = o.get("ban_song").getAsDouble();
			if (SoVai.TU_CHO.contains(ma)) Kiem.dung(ma + ": phan co dinh bang 0, so trong tep van con de can", v[0] == 0 && v[1] == 0 && cong > 0 && song > 0, cong + ", " + song);
			else Kiem.dung(ma + ": phan cho doi nhu tep", v[0] == cong && v[1] == song, v[0] + ", " + v[1]);
		});
	}

	/** Người chơi rỗng, chỉ có mã người: đủ cho phần sổ sách, không gọi gì tới thế giới. */
	static ServerPlayer nguoiGia() throws Exception {
		var f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		ServerPlayer p = (ServerPlayer) ((sun.misc.Unsafe) f.get(null)).allocateInstance(ServerPlayer.class);
		p.setUUID(new UUID(3, 9));
		return p;
	}

	/** Chiêu xin miễn hồi: vẫn là đã ra và được đếm, nhưng không bắt đầu hồi; cờ không dây sang lần sau. */
	static void mienHoi(ServerPlayer p) {
		List<String> dem = new ArrayList<>();
		ChieuVai.DaDung nghe = (q, vai, chieu) -> dem.add(chieu);
		ChieuVai.DA_DUNG.add(nghe);
		String vai = "anh_sat", ma = VaiAnhSat.KET_LIEU;
		boolean ra = ChieuVai.raChieu(p, vai, ma, 240, () -> {
			ChieuVai.mienHoi(p);
			return true;
		});
		Kiem.dung("ha duoc: da ra chieu, duoc dem, khong co hoi", ra && dem.equals(List.of(ma)) && ChieuVai.conHoi(p, vai, ma) == 0, dem + ", con " + ChieuVai.conHoi(p, vai, ma));
		ra = ChieuVai.raChieu(p, vai, ma, 240, () -> {
			ChieuVai.mienHoi(p);
			return false;
		});
		Kiem.dung("khong ra duoc thi khong dem", !ra && dem.size() == 1, dem);
		ChieuVai.raChieu(p, "vai_nem", ma, 240, () -> {
			ChieuVai.mienHoi(p);
			throw new IllegalStateException("co y");
		});
		ra = ChieuVai.raChieu(p, vai, ma, 240, () -> true);
		Kiem.dung("co mien cua lan hong khong day sang lan sau: lan nay hoi du", ra && dem.size() == 2 && ChieuVai.conHoi(p, vai, ma) == 240, ChieuVai.conHoi(p, vai, ma));
		Kiem.dung("rut 40 % phan hoi dang chay", ChieuVai.botHoi(p, vai, 0.40) == 96 && ChieuVai.conHoi(p, vai, ma) == 144, ChieuVai.conHoi(p, vai, ma));
		Kiem.dung("vai khac hay vai la thi khong rut gi", ChieuVai.botHoi(p, "te_tu", 0.40) == 0 && ChieuVai.botHoi(p, "khong_co", 0.40) == 0, "");
		HoiChieu hoi = new HoiChieu();
		hoi.dung("thu", 1000, 500);
		Kiem.dung("con 400 rut 40 % la 160", ChieuVai.bot(hoi, "thu", 1100, 0.40) == 160 && hoi.con("thu", 1100) == 240, hoi.con("thu", 1100));
		Kiem.dung("chieu da hoi xong thi khong rut gi", ChieuVai.bot(hoi, "la", 1100, 0.40) == 0, "");
		ChieuVai.DA_DUNG.remove(nghe);
		ChieuVai.xoa();
	}

	/** Máu bù cho bạn vào điểm trợ của raid; ngoài raid hay raid hỏng thì chiêu không sao. */
	static void diemTro(ServerPlayer p) {
		var cu = MoRaid.cua;
		MoRaid.Diem diem = new MoRaid.Diem();
		List<ServerPlayer> trongSan = new java.util.ArrayList<>(List.of(p));
		MoRaid.Tran tran = (MoRaid.Tran) java.lang.reflect.Proxy.newProxyInstance(ThuKhungVai.class.getClassLoader(), new Class<?>[] {MoRaid.Tran.class},
			(o, m, a) -> m.getName().equals("diem") && a[0].equals(p.getUUID()) ? diem : m.getName().equals("nguoi") ? List.copyOf(trongSan) : null);
		MoRaid.cua = u -> u.equals(p.getUUID()) ? tran : null;
		SoVai.ghiTro(p, 3.5);
		SoVai.ghiTro(p, 0);
		SoVai.ghiTro(p, -2);
		SoVai.ghiTro(p, Double.NaN);
		Kiem.gan("chi cong mau bu that", diem.tro, 3.5, 1e-9);
		trongSan.clear();
		SoVai.ghiTro(p, 5);
		Kiem.gan("co ten trong doi ma dang o ngoai san thi khong cong", diem.tro, 3.5, 1e-9);
		MoRaid.cua = u -> null;
		SoVai.ghiTro(p, 5);
		MoRaid.cua = u -> {
			throw new IllegalStateException("co y");
		};
		SoVai.ghiTro(p, 5);
		Kiem.gan("ngoai raid hoac raid hong thi thoi, khong nem", diem.tro, 3.5, 1e-9);
		MoRaid.cua = cu;
	}
}
