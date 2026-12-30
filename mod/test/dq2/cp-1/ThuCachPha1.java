package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.ThamSo;
import java.util.UUID;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Phần tính của bốn cách phá: sổ mở và nghỉ, đẩy đe, đếm đỡ khiên, hộp đụng tường, hồi máu qua xích. */
public class ThuCachPha1 {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		khai();
		so();
		can();
		khien();
		tuong();
		xich();
		Kiem.xong();
	}

	/** Lớp ghi trong tệp dựng được, nhận tham số của chính tệp ấy, mỗi trận một đối tượng riêng. */
	private static void khai() throws Exception {
		for (String ma : new String[] {"can_du", "do_khien_dung", "du_tuong", "dut_xich"}) {
			JsonObject k = Kho2.mot("cachpha", ma);
			CachPha c = (CachPha) Khoi2.dung(k.get("lop").getAsString());
			ThamSo p = new ThamSo(k, new JsonObject(), 0);
			CachPha.Dang x = c.dung(null, p), y = c.dung(null, p);
			Kiem.dung(ma + ": moi tran mot doi tuong", x != y, x.getClass().getSimpleName());
			Kiem.dung(ma + ": choang trong khoang 3 toi 6 giay", p.nguyen("choang") >= 60 && p.nguyen("choang") <= 120, p.nguyen("choang"));
		}
	}

	private static void so() {
		var s = new CpCanDu.SoPha(100);
		Kiem.dung("chua toi gio thi chua mo", !s.duoc(99, 0) && s.duoc(100, 0), 100);
		Kiem.dung("con mien choang thi chua mo", !s.duoc(100, 1), 1);
		Kiem.dung("pha duoc thi khep", s.ghi(200, true, 0), 200);
		Kiem.dung("nghi du 25 giay", !s.duoc(699, 0) && s.duoc(700, 0), 700);
		int doi = 1;
		while (!s.ghi(700 + doi, false, 0)) doi++;
		Kiem.dung("boss dang choang vi chuyen khac: doi roi bo luot", doi == CpCanDu.SoPha.DOI && !s.duoc(700 + doi + 499, 0) && s.duoc(700 + doi + 500, 0), doi);
		s.xong(2000, 900);
		Kiem.dung("nghi dai hon khi cach pha doi", !s.duoc(2899, 0) && s.duoc(2900, 0), 900);
		Kiem.dung("bo luot khong tinh vao ba lan", !s.het(), "2 lan");
		s.xong(4000, 0);
		Kiem.dung("ba lan la het", s.het() && !s.duoc(1_000_000, 0), 3);
	}

	private static void can() {
		Vec3 tam = new Vec3(100, 64, -40);
		for (int so = 2; so <= 3; so++) {
			double nganNhat = 99;
			for (int i = 0; i < so; i++) {
				Vec3 c = CpCanDu.choVong(tam, i, so, 0.7, CpCanDu.CACH);
				Kiem.gan(so + " o, o " + i + " cach boss 7", c.distanceTo(tam), 7, 1e-6);
				nganNhat = Math.min(nganNhat, c.distanceTo(CpCanDu.choVong(tam, (i + 1) % so, so, 0.7, CpCanDu.CACH)));
			}
			Kiem.dung(so + " o: khong ai dung hai o mot luc", nganNhat > CpCanDu.BAN_KINH * 2 + 1, nganNhat);
		}
		Kiem.dung("mep o", CpCanDu.trongO(1.59, 0) && !CpCanDu.trongO(1.2, 1.2), CpCanDu.BAN_KINH);
		double[] d = CpCanDu.day(0, 0, 0.2, 0, 0.8, 0.1);
		Kiem.dung("di vao de thi de truot theo huong di", d != null && Math.abs(d[0] - 0.12) < 1e-9 && d[1] == 0, d == null ? null : d[0]);
		Kiem.dung("di ra xa, dung im, dung xa, vua dich chuyen thi khong day", CpCanDu.day(0, 0, -0.2, 0, 0.8, 0) == null && CpCanDu.day(0, 0, 0, 0, 0.8, 0) == null
			&& CpCanDu.day(0, 0, 0.2, 0, 1.2, 0) == null && CpCanDu.day(0, 0, 5, 0, 0.8, 0) == null, "null");

		// một người đi bộ, vượt qua đe thì vòng lại: phải đưa được đe từ chỗ đặt vào ô
		double de = CpCanDu.CACH_DE, nguoi = de + 1.5;
		int tick = 0;
		while (!CpCanDu.trongO(de, 0) && tick < 600) {
			double buoc = nguoi > de - 0.4 ? -0.216 : 1.5 + de - nguoi;
			nguoi += buoc;
			double[] x = CpCanDu.day(nguoi, 0, buoc, 0, de, 0);
			if (x != null && buoc < 0) de += x[0];
			tick++;
		}
		Kiem.dung("mot nguoi day duoc de vao o duoi 5 giay", tick < 100, tick + " tick, de con cach " + de);

		int dem = 0;
		for (int i = 0; i < 39; i++) dem = CpCanDu.demGiu(dem, 2, 2);
		int lau = CpCanDu.DOI_CHO + 1;
		Kiem.dung("lau khong ai lam thi doi o; dang co o du nang thi giu, tru khi san chat", CpCanDu.boCuoc(lau, 0, false) && !CpCanDu.boCuoc(lau, 1, false) && CpCanDu.boCuoc(lau, 1, true)
			&& !CpCanDu.boCuoc(lau - 1, 0, true), lau);
		Kiem.dung("giu lien tuc moi cong", dem == 39 && CpCanDu.demGiu(dem, 1, 2) == 0 && CpCanDu.demGiu(dem, 2, 2) == 40, dem);
	}

	private static void khien() {
		var d = new CpDoKhienDung.Dem();
		UUID an = UUID.randomUUID(), binh = UUID.randomUUID();
		d.cong();
		d.cong();
		Kiem.dung("an don khong do thi ve 0", d.truot(100) && d.dem() == 0, d.dem());
		d.cong();
		Kiem.dung("20 tick chi xoa mot lan", !d.truot(119) && d.dem() == 1 && d.truot(120) && d.dem() == 0, d.dem());
		Kiem.dung("chua co chieu thi danh khong tinh", !d.danhSom(an, 0), 0);
		d.moChieu(200);
		Kiem.dung("trong 10 tick dau thi tinh, moi nguoi mot lan", d.danhSom(an, 200) && !d.danhSom(an, 203) && d.danhSom(binh, 209), 209);
		d.moChieu(300);
		Kiem.dung("chieu sau lai tinh, qua 10 tick thi thoi", d.danhSom(an, 305) && !d.danhSom(binh, 310), 310);
		Vec3 nam = CpDoKhienDung.tay(0, 1, 2), bac = CpDoKhienDung.tay(180, 1, 2);
		Kiem.dung("tay phai: nhin nam thi o phia tay, nhin bac thi o phia dong", nam.x < -0.5 && nam.z > 0 && bac.x > 0.5 && bac.z < 0, nam + " " + bac);

		var n = new CpDoKhienDung.Dem();
		for (int i = 0; i < 4; i++) if (CpDoKhienDung.laDoNhip("do_khien", n.dem(), 3)) n.cong();
		Kiem.dung("ba lan do dung nhip la du so, lan thu tu khong cong them", n.dem() == 3, n.dem());
		Kiem.dung("viec khac khong phai do khien", !CpDoKhienDung.laDoNhip("tra_dan", 0, 3) && !CpDoKhienDung.laDoNhip("vo_khien", 0, 3), "viec");
		String chu = (CpDoKhienDung.cauNhac(true, 3) + CpDoKhienDung.cauNhac(false, 3) + CpDoKhienDung.cauDem(1, 3) + CpDoKhienDung.cauVo("Ngạc Công")).toLowerCase(java.util.Locale.ROOT);
		Kiem.dung("cau chu dung cho ca boss thu khong cam vu khi", java.util.stream.Stream.of("đao", "kiếm", "vũ khí", "gãy", "\u2014").noneMatch(chu::contains) && chu.contains("1/3"), chu);
		Kiem.dung("do muon (an nua don) van xoa dem", n.truot(900) && n.dem() == 0, n.dem());
	}

	private static void tuong() {
		AABB b = new AABB(-0.5, 64, -0.5, 0.5, 67, 0.5);
		AABB cot = new AABB(0.8, 64, -0.5, 1.8, 65, 0.5);
		Kiem.dung("cach 0,3 truoc mat thi cham", CpDuTuong.noi(b, new Vec3(1, 0, 0)).intersects(cot), 0.3);
		Kiem.dung("tuong o ben canh hay sau lung thi khong", !CpDuTuong.noi(b, new Vec3(0, 0, 1)).intersects(cot) && !CpDuTuong.noi(b, new Vec3(-1, 0, 0)).intersects(cot), "ngang");
		Kiem.dung("lao thang xuong khong keo hop xuong san", CpDuTuong.noi(b, new Vec3(0, -2, 0)).equals(b), "y");
		Kiem.dung("khoi day, cot cao la tuong", CpDuTuong.laTuong(64, 65, 64, 3) && CpDuTuong.laTuong(65, 66, 64, 3), 1);
		Kiem.dung("nua khoi, tham, mat san khong phai tuong", !CpDuTuong.laTuong(64, 64.5, 64, 3) && !CpDuTuong.laTuong(63, 64, 64, 3), 0.5);
		Kiem.dung("tran nha tren dau khong phai tuong", !CpDuTuong.laTuong(67, 68, 64, 3), 67);
		Kiem.dung("san trong thi dung cot", CpDuTuong.thieuTuong(0) && !CpDuTuong.thieuTuong(24), CpDuTuong.IT_NHAT);

		double[] day = {0, 1};
		Kiem.gan("cot ba khoi tinh toi dinh", CpDuTuong.dinhChong(64, k -> k < 3 ? day : null), 67, 1e-9);
		Kiem.gan("mot khoi don van la mot khoi", CpDuTuong.dinhChong(64, k -> k == 0 ? day : null), 65, 1e-9);
		Kiem.gan("tam nua khoi treo ben tren khong noi vao chong", CpDuTuong.dinhChong(64, k -> k == 0 ? day : new double[] {0.5, 1}), 65, 1e-9);
		Kiem.gan("khoi thap co khe o tren thi dung lai", CpDuTuong.dinhChong(64, k -> k == 0 ? new double[] {0, 0.5} : day), 64.5, 1e-9);
		// boss bay than cao nua khoi, chan lung chung 64,3: chi mot lop khoi nam trong than
		Kiem.dung("boss bay thap cham giua cot van la dam tuong", CpDuTuong.laTuong(64, CpDuTuong.dinhChong(64, k -> k < 3 ? day : null), 64.3, 0.5), 67);
		Kiem.dung("bac them don duoi boss bay thi khong", !CpDuTuong.laTuong(64, CpDuTuong.dinhChong(64, k -> k == 0 ? day : null), 64.3, 0.5), 65);

		JsonObject o = JsonParser.parseString("{\"chieu\":[{\"modun\":\"song\",\"gd\":1},{\"modun\":\"lao\",\"gd\":2}]}").getAsJsonObject();
		Kiem.dung("lao mo o giai doan 2 thi giai doan 1 phai tu huc", !CpDuTuong.coLao(o, 1) && CpDuTuong.coLao(o, 2), "gd");
		Kiem.dung("bo nhao trong chieu ghep cung tinh", CpDuTuong.coLao(JsonParser.parseString("{\"chieu\":[{\"ghep\":[\"song\",\"bo_nhao\"]}]}").getAsJsonObject(), 1), "ghep");
		Kiem.dung("boss la thi coi nhu khong co", !CpDuTuong.coLao(null, 3), "null");
		int co = 0, khong = 0;
		for (JsonObject x : Kho2.tatCa("boss").values()) if (CpDuTuong.coLao(x, 9)) co++;
		else khong++;
		Kiem.dung("du lieu that co ca hai loai boss", co > 0 && khong > 0, co + " co lao, " + khong + " tu huc");
	}

	private static void xich() {
		Kiem.gan("ba xich hoi 0,3 phan tram moi giay", CpDutXich.hoi(500, 1000, 3, 1), 503, 1e-3);
		Kiem.gan("khong vuot tran giai doan", CpDutXich.hoi(499, 1000, 4, 0.5f), 500, 1e-3);
		Kiem.gan("dang tren tran thi khong keo xuong", CpDutXich.hoi(600, 1000, 4, 0.5f), 600, 1e-3);
		Kiem.gan("het xich thi het hoi", CpDutXich.hoi(500, 1000, 0, 1), 500, 1e-3);
		Kiem.gan("boss da chet thi khong song lai", CpDutXich.hoi(0, 1000, 3, 1), 0, 1e-3);
		double con = 4;
		int day = 0;
		while (!CpDutXich.dut(con)) {
			con -= VatCham.nhat(1);
			day++;
		}
		con = 4;
		int voi = 0;
		while (!CpDutXich.dut(con)) {
			con -= VatCham.nhat(0.2);
			voi++;
		}
		Kiem.dung("4 nhat day luc hoac 12 nhat bam voi", day == 4 && voi == 12, day + " " + voi);
		Kiem.dung("mat xich luon trong tam voi", CpDutXich.cao(66, 75, 64) == 65.5 && CpDutXich.cao(66, 60, 64) == 64.8 && CpDutXich.cao(66.2, 64, 64) > 65, CpDutXich.cao(66, 75, 64));
		Kiem.dung("mo tu giai doan 2; boss mot giai doan mo theo gio", !CpDutXich.denLuc(1, 3, 9999) && CpDutXich.denLuc(2, 3, 1) && !CpDutXich.denLuc(1, 1, 599) && CpDutXich.denLuc(1, 1, 600), 600);
	}
}
