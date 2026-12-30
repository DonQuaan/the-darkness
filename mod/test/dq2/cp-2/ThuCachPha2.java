package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.ThamSo;
import net.minecraft.world.phys.Vec3;

/** Phần tính của bốn cách phá: khai trong dữ liệu, lượt nghe, hệ khắc, hướng thân và lõi, đếm nến, nhịp mở lại. */
public class ThuCachPha2 {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		khai();
		nhip();
		imLang();
		khacHe();
		loLoi();
		nenTat();
		Kiem.xong();
	}

	/** Lớp ghi trong tệp dựng được, nhận tham số của chính tệp ấy, mỗi trận một đối tượng riêng. */
	private static void khai() throws Exception {
		for (String ma : new String[] {"im_lang", "khac_he", "lo_loi", "nen_tat"}) {
			JsonObject k = Kho2.mot("cachpha", ma);
			CachPha c = (CachPha) Khoi2.dung(k.get("lop").getAsString());
			ThamSo p = new ThamSo(k, new JsonObject(), 0);
			CachPha.Dang x = c.dung(null, p), y = c.dung(null, p);
			Kiem.dung(ma + ": moi tran mot doi tuong", x != y, x.getClass().getSimpleName());
			Kiem.dung(ma + ": choang trong khoang 3 toi 6 giay", p.nguyen("choang") >= 60 && p.nguyen("choang") <= 120, p.nguyen("choang"));
		}
		for (var e : Kho2.tatCa("boss").entrySet()) {
			if (!e.getValue().has("cach_pha")) continue;
			for (var x : e.getValue().getAsJsonArray("cach_pha")) {
				JsonObject o = x.getAsJsonObject();
				if (!o.get("ma").getAsString().equals("khac_he")) continue;
				String he = e.getValue().get("he").getAsString();
				Kiem.dung(e.getKey() + ": co he khac duoc boss", CpKhacHe.heKhac(he) != null, he);
			}
		}
	}

	private static void nhip() {
		int[] chuKy = {CpImLang.CHU_KY, CpKhacHe.CHU_KY, CpLoLoi.CHU_KY, CpNenTat.CHU_KY};
		int[] dung = {40 * 20, 35 * 20, 30 * 20, 45 * 20};
		for (int i = 0; i < chuKy.length; i++) Kiem.dung("chu ky mo " + dung[i] / 20 + " giay", chuKy[i] == dung[i], chuKy[i]);

		var s = new CpCanDu.SoPha(CpLoLoi.CHU_KY);
		Kiem.dung("chua du chu ky thi chua mo", !s.duoc(599, 0) && s.duoc(600, 0), 600);
		s.hoan(600, CpLoLoi.CHU_KY);
		Kiem.dung("lo luot thi lan sau cach dung mot chu ky", !s.duoc(1199, 0) && s.duoc(1200, 0), 1200);
		s.ghi(1250, true, 1200 + CpLoLoi.CHU_KY - 1250);
		Kiem.dung("pha som: van giu nhip chu ky", !s.duoc(1799, 0) && s.duoc(1800, 0), 1800);
		s.ghi(2290, true, 1800 + CpLoLoi.CHU_KY - 2290);
		Kiem.dung("pha sat cuoi chu ky: van nghi du 25 giay", !s.duoc(2789, 0) && s.duoc(2790, 0), 2790);
		s.ghi(2800, true, 100);
		Kiem.dung("pha du ba lan thi thoi", s.het() && !s.duoc(1_000_000, 0), 3);
	}

	private static void imLang() {
		var l = new CpImLang.Luot(CpImLang.BAO, 100);
		int nghe = 0, tick = 0;
		Kiem.dung("dang bao thi chua tinh don", !l.dangNghe() && !l.du(), 0);
		while (!l.du() && tick < 1000) {
			l.tick();
			tick++;
			if (l.dangNghe()) nghe++;
		}
		Kiem.dung("bao 30 tick roi nghe dung 100 tick", tick == 130 && nghe == 100, tick + " / " + nghe);
		Kiem.dung("im du roi thi don khong con lam hong", !l.dangNghe(), tick);
		Kiem.dung("tieng gam hat trong 5 khoi", CpImLang.trongGam(3, 4) && !CpImLang.trongGam(3.6, 3.6), CpImLang.TAM_GAM);
	}

	private static void khacHe() {
		for (String ma : He.TAM_HE) {
			String k = CpKhacHe.heKhac(ma);
			Kiem.dung("he khac " + ma, k != null && He.cua(k).nhan(ma) > 1, k);
		}
		Kiem.dung("he la thi khong co he khac", CpKhacHe.heKhac("khong_co") == null, "null");
		Kiem.gan("dung he khac tinh du", CpKhacHe.diem(true, true, false, 10), 10, 1e-9);
		Kiem.gan("sai he khong tinh, ke ca chi mang", CpKhacHe.diem(true, false, true, 10), 0, 1e-9);
		Kiem.gan("khong he ma chi mang tinh nua", CpKhacHe.diem(false, false, true, 10), 5, 1e-9);
		Kiem.gan("khong he, don thuong khong tinh", CpKhacHe.diem(false, false, false, 10), 0, 1e-9);
		Kiem.dung("phan tram", CpKhacHe.phanTram(30, 60) == 50 && CpKhacHe.phanTram(90, 60) == 100 && CpKhacHe.phanTram(59.9, 60) == 99 && CpKhacHe.phanTram(1, 0) == 0, CpKhacHe.phanTram(59.9, 60));
		String can = CpKhacHe.cauNhac("Huyết", false), nuoc = CpKhacHe.cauNhac("Huyết", true);
		Kiem.dung("tren can bao nhay len chem", can.contains("Huyết") && can.contains("nhảy lên chém"), can);
		Kiem.dung("duoi nuoc bao lan xuong chem", nuoc.contains("lặn xuống chém") && !nuoc.contains("nhảy"), nuoc);
	}

	private static void loLoi() {
		Kiem.gan("xoay toi da 3 do", CpLoLoi.xoay(0, 90, CpLoLoi.XOAY), 3, 1e-5);
		Kiem.gan("xoay chieu nguoc", CpLoLoi.xoay(10, -90, CpLoLoi.XOAY), 7, 1e-5);
		Kiem.gan("con gan thi dung dung huong", CpLoLoi.xoay(10, 11, CpLoLoi.XOAY), 11, 1e-5);
		Kiem.gan("qua moc 180 di duong ngan", CpLoLoi.xoay(179, -179, CpLoLoi.XOAY), -179, 1e-4);
		Kiem.dung("yaw 0 nhin +z: dung o -z la sau lung", CpLoLoi.sauLung(0, -3, 0) && !CpLoLoi.sauLung(0, 3, 0), 0);
		Kiem.dung("yaw 90 nhin -x: dung o +x la sau lung", CpLoLoi.sauLung(3, 0, 90) && !CpLoLoi.sauLung(-3, 0, 90), 90);
		for (float yaw : new float[] {0, 45, 90, -135}) {
			Vec3 c = CpLoLoi.lung(yaw, 1.2, 2.4);
			Kiem.dung("loi nam sau lung, yaw " + yaw, CpLoLoi.sauLung(c.x, c.z, yaw) && Math.abs(c.horizontalDistance() - 0.85) < 1e-6 && c.y > 1, c);
		}
		// lúc lõi mở người chơi đứng ngay trước mặt: chạy nước rút sát boss phải ra được sau lưng trong lần mở ngắn nhất (60 tick)
		double goc = 0;
		float than = 0;
		int tick = 0;
		while (tick < 60) {
			goc += 0.28 / 2.5;
			if (CpLoLoi.sauLung(-Math.sin(goc) * 2.5, Math.cos(goc) * 2.5, than)) break;
			than = CpLoLoi.xoay(than, (float) Math.toDegrees(goc), CpLoLoi.XOAY);
			tick++;
		}
		Kiem.dung("mot minh chay vong sat boss thi ra duoc sau lung", tick < 60, tick + " tick");
	}

	private static void nenTat() {
		var d = new CpNenTat.Dem(4);
		Kiem.dung("dau tran sang het", d.du() && d.soSang() == 4, d.soSang());
		Kiem.dung("dang sang thi khong thap duoc", !d.thap(0), 0);
		d.thoi();
		Kiem.dung("thoi tat het", d.soSang() == 0 && !d.du(), d.soSang());
		Kiem.dung("thap mot cay", d.thap(2) && d.sang(2) && d.soSang() == 1, d.soSang());
		Kiem.dung("thap lai cay da sang khong dem them", !d.thap(2) && d.soSang() == 1, d.soSang());
		Kiem.dung("so thu tu sai thi bo qua", !d.thap(-1) && !d.thap(4), 4);
		d.thap(0);
		d.thap(1);
		Kiem.dung("con thieu mot cay", !d.du() && d.soSang() == 3, d.soSang());
		d.thap(3);
		Kiem.dung("du bon cay", d.du(), d.soSang());
	}
}
