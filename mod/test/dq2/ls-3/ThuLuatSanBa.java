package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.loi.ThamSo;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Nước Dâng, Bàn Cờ, Sân Thu Hẹp, Trôi Đêm: mực nước, gò đá, chia ô, vành khép, nhịp đêm và trả tốc độ. */
public class ThuLuatSanBa {
	private static final String[] MUC = {"tu", "mac", "den"};

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		khai();
		nuoc();
		go();
		banCo();
		vanh();
		dem();
		Kiem.xong();
	}

	private static double muc(String ma, String ten, String muc) {
		return Kho2.mot("luatsan", ma).getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static void khai() throws Exception {
		String[][] can = {{"nuoc_dang", "cao"}, {"o_co", "o", "nhip"}, {"san_thu_hep", "con"}, {"troi_dem", "nhip", "lau"}};
		for (String[] c : can) {
			JsonObject k = Kho2.mot("luatsan", c[0]);
			Kiem.dung(c[0] + ": dung duoc lop", Khoi2.dung(k.get("lop").getAsString()) instanceof LuatSan, k.get("lop"));
			ThamSo p = new ThamSo(k, new JsonObject(), 0);
			for (int i = 1; i < c.length; i++) Kiem.dung(c[0] + ": co tham so " + c[i], p.co(c[i]), c[i]);
		}
		for (String id : new String[] {"mossy_cobblestone", "stone_brick_wall", "shroomlight", "redstone_lamp"})
			Kiem.dung("co khoi " + id, BuiltInRegistries.BLOCK.containsKey(Identifier.withDefaultNamespace(id)), id);
	}

	private static void nuoc() {
		Kiem.gan("giai doan cuoi du cao", LsNuocDang.muc(2, 3, 3), 2, 1e-9);
		Kiem.gan("giai doan dau mot phan", LsNuocDang.muc(3, 1, 3), 1, 1e-9);
		boolean tang = true;
		for (int g = 2; g <= 4; g++) tang &= LsNuocDang.muc(2, g, 4) > LsNuocDang.muc(2, g - 1, 4);
		Kiem.dung("moi giai doan cao them", tang, "");
		Kiem.gan("giai doan ngoai khoang bi kep", LsNuocDang.muc(2, 9, 3), 2, 1e-9);
		Kiem.gan("dang dan: nua duong", LsNuocDang.dang(1, 2, LsNuocDang.DANG / 2), 1.5, 1e-9);
		Kiem.gan("dang xong thi dung", LsNuocDang.dang(1, 2, 500), 2, 1e-9);
		Kiem.dung("chan duoi muc thi uot", LsNuocDang.uot(64, 64, 0.5), "");
		Kiem.dung("tren muc thi kho", !LsNuocDang.uot(65, 64, 0.5), "");
		Kiem.dung("chan ngang muc thi kho", !LsNuocDang.uot(65, 64, 1), "");
	}

	private static void go() {
		for (String m : MUC) {
			double cao = muc("nuoc_dang", "cao", m);
			int h = LsNuocDang.caoGo(cao);
			Kiem.dung("cao " + cao + ": go nho khoi muc", h > cao && !LsNuocDang.uot(64 + h, 64, cao), h);
			List<int[]> ds = LsNuocDang.cot(h, 1, 0);
			Set<String> o = new HashSet<>();
			int khoi = 0, dinh = 0;
			for (int[] k : ds) {
				o.add(k[0] + " " + k[1]);
				khoi += k[2];
				if (k[2] == h) dinh++;
			}
			Kiem.dung("cao " + cao + ": khong cot nao trung o", o.size() == ds.size(), ds.size());
			Kiem.dung("cao " + cao + ": dinh bon o", dinh == 4, dinh);
			Kiem.dung("cao " + cao + ": bon go duoi 120 khoi tam", khoi * LsNuocDang.GO <= 120, khoi * LsNuocDang.GO);
			boolean bac = true;
			for (int a = 1; a < h; a++) {
				int can = h - a, x = a;
				bac &= ds.stream().anyMatch(k -> k[0] == x && k[1] == 0 && k[2] == can);
			}
			Kiem.dung("cao " + cao + ": moi bac thap hon mot khoi", bac, h);
		}
		for (String m : MUC) {
			double cao = muc("nuoc_dang", "cao", m);
			for (double day : new double[] {63, 63.5, 64, 66}) {
				int h = LsNuocDang.caoGo(cao, 64, day), khoi = 0;
				for (int[] k : LsNuocDang.cot(h, 1, 0)) khoi += k[2];
				Kiem.dung("cao " + cao + " day " + day + ": dinh go van kho", h > 0 && !LsNuocDang.uot(day + h, 64, cao), h);
				Kiem.dung("cao " + cao + " day " + day + ": bon go khong qua 120 khoi", khoi * LsNuocDang.GO <= 120, khoi * LsNuocDang.GO);
			}
			Kiem.dung("cao " + cao + ": cho trung qua mot khoi thi bo", LsNuocDang.caoGo(cao, 64, 62) == 0, LsNuocDang.caoGo(cao, 64, 62));
		}
		int[] h = LsNuocDang.truc(-9, 2), v = LsNuocDang.truc(1, 7);
		Kiem.dung("bac huong ve tam theo truc ngang", h[0] == -1 && h[1] == 0, h[0] + " " + h[1]);
		Kiem.dung("bac huong ve tam theo truc doc", v[0] == 0 && v[1] == 1, v[0] + " " + v[1]);
		Set<String> quay = new HashSet<>();
		for (int[] k : LsNuocDang.cot(3, 0, -1)) quay.add(k[0] + " " + k[1] + " " + k[2]);
		Kiem.dung("xoay huong thi bac xoay theo", quay.contains("0 -1 2") && quay.contains("0 -2 1"), quay);
	}

	private static void banCo() {
		int[] giua = LsOCo.oCua(1.9, -1.9, 4), ke = LsOCo.oCua(2.1, -2.1, 4);
		Kiem.dung("o giua om tam san", giua[0] == 0 && giua[1] == 0, giua[0] + " " + giua[1]);
		Kiem.dung("qua mep la sang o ben", ke[0] == 1 && ke[1] == -1, ke[0] + " " + ke[1]);
		Kiem.dung("trong dung o", LsOCo.trongO(5, 0, new int[] {1, 0}, 4) && !LsOCo.trongO(1, 0, new int[] {1, 0}, 4), "");
		Random r = new Random(7);
		for (String m : MUC) {
			int canh = (int) muc("o_co", "o", m);
			List<int[]> ds = LsOCo.cacO(canh, LsOCo.TAM);
			boolean trong = ds.stream().allMatch(k -> Math.hypot(Math.abs(k[0]) * canh + canh / 2.0, Math.abs(k[1]) * canh + canh / 2.0) <= LsOCo.TAM);
			Kiem.dung("canh " + canh + ": du o va o nam tron trong tam", ds.size() >= LsOCo.SO_O && trong, ds.size());
			boolean dung = true;
			for (int lan = 0; lan < 200; lan++) {
				List<int[]> c = LsOCo.chon(ds, LsOCo.SO_O, r::nextInt);
				dung &= c.size() == LsOCo.SO_O;
				for (int i = 0; i < c.size(); i++) for (int j = i + 1; j < c.size(); j++)
					dung &= Math.max(Math.abs(c.get(i)[0] - c.get(j)[0]), Math.abs(c.get(i)[1] - c.get(j)[1])) >= 1;
			}
			Kiem.dung("canh " + canh + ": luon chon 3 o khac nhau", dung, "");
		}
		List<int[]> roi = LsOCo.chon(LsOCo.cacO(3, LsOCo.TAM), 3, n -> 0);
		boolean xaNhau = Math.max(Math.abs(roi.get(0)[0] - roi.get(1)[0]), Math.abs(roi.get(0)[1] - roi.get(1)[1])) >= 2;
		Kiem.dung("con cho thi cac o khong cham nhau", xaNhau, "");
		Kiem.dung("it o thi lay het", LsOCo.chon(List.of(new int[] {0, 0}, new int[] {0, 1}), 3, n -> 0).size() == 2, "");
		for (String m : MUC) {
			int nhip = (int) muc("o_co", "nhip", m), bao = 0, sang = 0;
			for (int d = LsOCo.DAU; d < LsOCo.DAU + nhip; d++) {
				LsOCo.Pha p = LsOCo.pha(d, nhip);
				if (p == LsOCo.Pha.BAO) bao++;
				if (p == LsOCo.Pha.SANG) sang++;
			}
			Kiem.dung("nhip " + nhip + ": bao 40, sang 160", bao == 40 && sang == 160, bao + " " + sang);
		}
		Kiem.dung("truoc dot dau thi nghi", LsOCo.pha(1, 300) == LsOCo.Pha.NGHI && LsOCo.pha(LsOCo.DAU, 300) == LsOCo.Pha.BAO, "");
	}

	private static void vanh() {
		Kiem.gan("giai doan 1 rong ca san", LsSanThuHep.anToan(48, 0.65, 1), 48, 1e-9);
		Kiem.gan("qua 1 giai doan", LsSanThuHep.anToan(48, 0.65, 2), 31.2, 1e-9);
		Kiem.gan("qua 2 giai doan", LsSanThuHep.anToan(48, 0.65, 3), 20.28, 1e-9);
		Kiem.gan("khong duoi 7", LsSanThuHep.anToan(24, 0.6, 4), 7, 1e-9);
		Kiem.gan("khep nua duong", LsSanThuHep.khep(48, 32, 50), 40, 1e-9);
		Kiem.gan("het 100 tick thi toi noi", LsSanThuHep.khep(48, 32, 100), 32, 1e-9);
		Kiem.gan("tick am thi chua khep", LsSanThuHep.khep(48, 32, -5), 48, 1e-9);
		Kiem.dung("ngoai vanh thi mat mau", LsSanThuHep.ngoai(32, 31.2, 48), "");
		Kiem.dung("trong vanh thi khong", !LsSanThuHep.ngoai(31, 31.2, 48), "");
		Kiem.dung("vanh chua thu thi ra xa khong sao", !LsSanThuHep.ngoai(60, 48, 48), "");
		double[] g = LsSanThuHep.cung(20, 1, 9, 1.2);
		Kiem.gan("cung nam giua nguoi", g[4], 1, 1e-9);
		Kiem.gan("diem cach nhau deu tren vong", (g[1] - g[0]) * 20, 1.2, 1e-9);
		Kiem.gan("he so lon van dung mot mau", LsSanThuHep.mauMat(2.5), 1, 1e-9);
		Kiem.gan("he so nho van dung mot mau", LsSanThuHep.mauMat(0.3), 1, 1e-9);
		Kiem.gan("he so 0 thi khong danh", LsSanThuHep.mauMat(0), 0, 1e-9);
		Kiem.gan("he so am thi khong danh", LsSanThuHep.mauMat(-1), 0, 1e-9);
	}

	private static void dem() {
		for (String m : MUC) for (String n : MUC) {
			int nhip = (int) muc("troi_dem", "nhip", m), lau = (int) muc("troi_dem", "lau", n);
			int toi = 0, baoDem = 0, baoSang = 0;
			for (int d = nhip; d < nhip * 2; d++) {
				LsTroiDem.Pha p = LsTroiDem.pha(d, nhip, lau);
				if (LsTroiDem.laDem(p)) toi++;
				if (p == LsTroiDem.Pha.BAO_DEM) baoDem++;
				if (p == LsTroiDem.Pha.BAO_SANG) baoSang++;
			}
			Kiem.dung(nhip + "/" + lau + ": dem dung lau, bao 40 truoc moi lan doi", toi == lau && baoDem == 40 && baoSang == 40, toi + " " + baoDem + " " + baoSang);
		}
		Kiem.dung("vao tran la ngay", LsTroiDem.pha(1, 900, 240) == LsTroiDem.Pha.NGAY, "");
		Kiem.dung("bao truoc roi moi toi", LsTroiDem.pha(659, 900, 240) == LsTroiDem.Pha.BAO_DEM && LsTroiDem.pha(660, 900, 240) == LsTroiDem.Pha.DEM, "");
		Vec3 buoc = LsTroiDem.them(Vec3.ZERO, new Vec3(0.3, -0.1, 0.4));
		Kiem.gan("boss bay di them 15 %", buoc.length(), new Vec3(0.3, -0.1, 0.4).length() * 0.15, 1e-9);
		Kiem.gan("dung yen thi khong day", LsTroiDem.them(buoc, buoc).length(), 0, 1e-12);
		Kiem.gan("vua dich chuyen thi khong day", LsTroiDem.them(Vec3.ZERO, new Vec3(12, 0, 0)).length(), 0, 1e-12);
		Kiem.gan("so van la so minh dat thi giu goc", LsTroiDem.gocToc(0.345, 0.3, 0.345), 0.3, 1e-12);
		Kiem.gan("cho khac dat lai thi lay so moi", LsTroiDem.gocToc(0.2, 0.3, 0.345), 0.2, 1e-12);
	}
}
