package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import net.minecraft.world.phys.Vec3;

/** Phần tính của Phá Tế Đàn và Trả Lễ: số nhát, đỡ đòn, chỗ dựng lại, đếm đạn trả, quả cầu tự thả. */
public class ThuCachPha3 {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		khai();
		nhat();
		che();
		cho();
		nghi();
		traDan();
		qua();
		Kiem.xong();
	}

	/** Lớp ghi trong tệp dựng được, nhận tham số của chính tệp ấy và của mọi boss dùng nó, mỗi trận một đối tượng riêng. */
	private static void khai() throws Exception {
		for (String ma : new String[] {"pha_vat", "tra_dan_du"}) {
			JsonObject k = Kho2.mot("cachpha", ma);
			CachPha c = (CachPha) Khoi2.dung(k.get("lop").getAsString());
			ThamSo p = new ThamSo(k, new JsonObject(), 0);
			CachPha.Dang x = c.dung(null, p), y = c.dung(null, p);
			Kiem.dung(ma + ": moi tran mot doi tuong", x != y, x.getClass().getSimpleName());
			int dung = 0;
			for (JsonObject b : Kho2.tatCa("boss").values()) for (JsonObject m : Json2.ds(b, "cach_pha")) {
				if (!ma.equals(Json2.chu(m, "ma", ""))) continue;
				c.dung(null, new ThamSo(k, m.has("so") ? m.getAsJsonObject("so") : new JsonObject(), 0));
				dung++;
			}
			Kiem.dung(ma + ": moi boss dung no deu dung duoc", dung > 0, dung + " boss");
		}
	}

	private static void nhat() {
		Kiem.dung("mau chia 4 lam tron len", CpPhaVat.soNhat(12) == 3 && CpPhaVat.soNhat(10) == 3 && CpPhaVat.soNhat(9) == 3 && CpPhaVat.soNhat(6) == 2 && CpPhaVat.soNhat(30) == 8,
			CpPhaVat.soNhat(10));
		double con = CpPhaVat.soNhat(12);
		int day = 0;
		while (!CpPhaVat.vo(con)) {
			con -= VatCham.nhat(1);
			day++;
		}
		con = CpPhaVat.soNhat(12);
		int voi = 0;
		while (!CpPhaVat.vo(con)) {
			con -= VatCham.nhat(0.2);
			voi++;
		}
		Kiem.dung("3 nhat day luc hoac 9 nhat bam voi", day == 3 && voi == 9, day + " " + voi);
		Kiem.dung("so nhat it nhat la 1", CpPhaVat.soNhat(0) == 1 && CpPhaVat.soNhat(-4) == 1, CpPhaVat.soNhat(0));
		Kiem.dung("90 giay khong ai danh trung thi doi cho, vua danh thi chua", !CpPhaVat.phaiDoi(1860, 60) && CpPhaVat.phaiDoi(1861, 60) && !CpPhaVat.phaiDoi(1861, 1000),
			CpPhaVat.DOI_CHO);
	}

	private static void che() {
		Kiem.gan("hoi lai 3 phan 10 cua don", CpPhaVat.che(500, 1000, 100, 1), 530, 1e-3);
		Kiem.gan("khong vuot tran giai doan", CpPhaVat.che(490, 1000, 100, 0.5f), 500, 1e-3);
		Kiem.gan("dang tren tran thi khong keo xuong", CpPhaVat.che(600, 1000, 100, 0.5f), 600, 1e-3);
		Kiem.gan("boss da chet thi khong song lai", CpPhaVat.che(0, 1000, 100, 1), 0, 1e-3);
		Kiem.gan("don khong mat mau thi khong hoi", CpPhaVat.che(500, 1000, 0, 1), 500, 1e-3);
	}

	private static void cho() {
		Vec3 tam = new Vec3(10, 64, 10);
		for (int so = 2; so <= 5; so++) {
			double buoc = Math.PI * 2 / so, goc = CpPhaVat.gocThu(Double.NaN, so, 3, 0.5), gan = 99, xa = 0;
			for (int k = 0; k < CpPhaVat.THU; k++) for (double r = 0; r < 1; r += 0.33) {
				double moi = CpPhaVat.gocThu(goc, so, k, r), lech = moi - goc;
				xa = Math.max(xa, Math.abs(lech - buoc / 2));
				for (int i = 0; i < so; i++) for (int j = 0; j < so; j++)
					gan = Math.min(gan, CpCanDu.choVong(tam, i, so, moi, CpPhaVat.CACH).distanceTo(CpCanDu.choVong(tam, j, so, goc, CpPhaVat.CACH)));
			}
			Kiem.dung(so + " te dan: lan sau dung cho khac han cho cu", gan > 2 && xa <= buoc / 4 + 1e-9, gan);
			Kiem.gan(so + " te dan: cach tam 8", CpCanDu.choVong(tam, so - 1, so, goc, CpPhaVat.CACH).distanceTo(tam), 8, 1e-6);
		}
	}

	private static void nghi() {
		var s = new CpCanDu.SoPha(60);
		s.xong(1000, CpPhaVat.DUNG_LAI);
		Kiem.dung("pha het thi 60 giay sau moi dung lai", !s.duoc(2199, 0) && s.duoc(2200, 0), CpPhaVat.DUNG_LAI);
		s.xong(3000, 0);
		Kiem.dung("tra le nghi du 25 giay", !s.duoc(3499, 0) && s.duoc(3500, 0), 3500);
		s.xong(4000, CpPhaVat.DUNG_LAI);
		Kiem.dung("toi da ba lan moi tran", s.het() && !s.duoc(1_000_000, 0), 3);
	}

	private static void traDan() {
		int n = 0;
		n = CpTraDanDu.dem(n, true, 3);
		n = CpTraDanDu.dem(n, false, 3);
		Kiem.dung("luc dong thi qua tra ve khong tinh", n == 1, n);
		for (int i = 0; i < 5; i++) n = CpTraDanDu.dem(n, true, 3);
		Kiem.dung("khong dem qua so can", n == 3, n);
		Kiem.dung("25 giay mot qua", CpTraDanDu.CACH_THA == 500, CpTraDanDu.CACH_THA);
		Kiem.dung("qua dang tu bi bo khi boss choang, dang tho hay dang nghe", CpTraDanDu.phaiBo(true, 0, false) && CpTraDanDu.phaiBo(false, 1, false) && CpTraDanDu.phaiBo(false, 0, true), "bo");
		Kiem.dung("boss tinh va khong nghe thi qua cu tu tiep", !CpTraDanDu.phaiBo(false, 0, false), "giu");

		JsonObject o = JsonParser.parseString("{\"chieu\":[{\"modun\":\"song\",\"gd\":1},{\"modun\":\"tra_dan\",\"gd\":2}]}").getAsJsonObject();
		Kiem.dung("tra dan mo o giai doan 2 thi giai doan 1 phai tu tha", !CpTraDanDu.coTraDan(o, 1) && CpTraDanDu.coTraDan(o, 2), "gd");
		Kiem.dung("tra dan trong chieu ghep cung tinh", CpTraDanDu.coTraDan(JsonParser.parseString("{\"chieu\":[{\"ghep\":[\"song\",\"tra_dan\"]}]}").getAsJsonObject(), 1), "ghep");
		Kiem.dung("boss la thi coi nhu khong co", !CpTraDanDu.coTraDan(null, 3), "null");
		int co = 0, khong = 0;
		for (JsonObject b : Kho2.tatCa("boss").values()) {
			if (Json2.ds(b, "cach_pha").stream().noneMatch(m -> "tra_dan_du".equals(Json2.chu(m, "ma", "")))) continue;
			if (CpTraDanDu.coTraDan(b, 9)) co++;
			else khong++;
		}
		Kiem.dung("du lieu that co ca boss co chieu tra dan lan boss tu tha", co > 0 && khong > 0, co + " co chieu, " + khong + " tu tha");
	}

	private static void qua() {
		JsonObject khai = Kho2.mot("modun", CpTraDanDu.KHUON);
		LuotChieu l = CpTraDanDu.luot(khai, "trieu");
		Kiem.dung("khuon tra_dan dung duoc", DlChieu.khuon(CpTraDanDu.KHUON) instanceof MdTraDan, CpTraDanDu.KHUON);
		Kiem.dung("qua cau tu tha lay tham so mac dinh: mot qua, bao truoc du lau", l.p.nguyen("so") == 1 && l.st == Json2.so(khai, "st", -1) && l.bao >= 24, l.p.nguyen("so") + " " + l.st + " " + l.bao);

		int[] dem = new int[2];
		var q = new CpTraDanDu.Qua(new Chieu.Dien() {
			@Override
			public boolean tick(int t) {
				dem[0]++;
				if (t == 2) throw new IllegalStateException("thu");
				return true;
			}

			@Override
			public void dut() {
				dem[1]++;
			}
		});
		Kiem.dung("chay binh thuong thi con", q.tick(0) && q.tick(1), dem[0]);
		boolean con = q.tick(2);
		q.dut();
		Kiem.dung("loi thi thoi, don dung mot lan, khong chay nua", !con && !q.tick(3) && dem[0] == 3 && dem[1] == 1, dem[0] + " " + dem[1]);

		var nem = new CpTraDanDu.Qua(t -> t < 2);
		boolean dau = nem.dangTu() && nem.tick(0) && nem.tick(1) && nem.dangTu();
		nem.tick(2);
		Kiem.dung("qua da roi tay thi khong con la dang tu", dau && !nem.dangTu(), dau + " " + nem.dangTu());
		var bo = new CpTraDanDu.Qua(t -> true);
		bo.tick(0);
		bo.dut();
		Kiem.dung("bo giua luc tu thi thoi tu va khong chay tiep", !bo.dangTu() && !bo.tick(1), bo.dangTu());
	}
}
