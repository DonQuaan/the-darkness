package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Trả đạn: đứng yên thì trúng, chạy ngang muộn hay giơ khiên đúng phía thì không; cầu đuổi không quá 3 độ mỗi tick; đánh trả thì tới được boss
 * và chỉ lấy đúng phần máu đã khai. Chạy ở cả ba mức tham số.
 */
public class ThuTraDan {
	/** Tốc chạy của người chơi, khối mỗi tick. Đi bộ không đủ tránh quả cầu nhanh nhất. */
	private static final double CHAY = 0.28;

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "tra_dan");
		for (String muc : new String[] {"tu", "mac", "den"}) {
			double toc = muc(khai, "toc", muc), mauBoss = muc(khai, "mau_boss", muc);
			int so = (int) muc(khai, "so", muc);
			Kiem.dung(muc + ": dung yen thi trung", bay(toc, 0), toc);
			Kiem.dung(muc + ": chay ngang khi cau con 3 khoi thi truot", !bay(toc, CHAY), toc);
			chamNguoi(muc, toc);
			khien(muc, toc);
			duongVe(muc, toc);
			mau(muc, mauBoss);
			xoe(muc, so);
		}
		nhipKhien();
		baoDoKhien();
		doiHuong();
		caBien();
		treo(muc(khai, "toc", "tu"));
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":9,\"so\":{\"so\":2,\"toc\":0.35}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("luot chieu doc dung", l.st == 9 && l.p.nguyen("so") == 2 && l.p.so("toc") == 0.35 && l.bao >= 24, l.bao);
		Kiem.xong();
	}

	private static double muc(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static AABB nguoi(double x, double z) {
		return new AABB(x - 0.3, 0, z - 0.3, x + 0.3, 1.8, z + 0.3);
	}

	/** Cầu bay tới người cách 12 khối; ne: người chạy ngang chừng ấy mỗi tick kể từ lúc cầu còn 3 khối. Chỉ xét lượt áp sát đầu. */
	private static boolean bay(double toc, double ne) {
		double x = 0, z = 12;
		Vec3 p = new Vec3(0, 2.5, 0);
		Vec3 v = new Vec3(x, 0.9, z).subtract(p).normalize().scale(toc);
		boolean buoc = false;
		for (int i = 0; i < MdTraDan.SONG && p.z < 13; i++) {
			if (p.distanceTo(new Vec3(x, 0.9, z)) <= 3) buoc = true;
			if (buoc) x += ne;
			v = MdTraDan.lai(v, new Vec3(x, 0.9, z).subtract(p), MdTraDan.LAI);
			Vec3 b = p.add(v);
			if (MdTraDan.cham(p, b, nguoi(x, z), MdTraDan.NUA)) return true;
			p = b;
		}
		return false;
	}

	private static void chamNguoi(String muc, double toc) {
		double mep = 0.3 + MdTraDan.NUA;
		Vec3 a = new Vec3(mep - 0.05, 1, -toc / 2), b = a.add(0, 0, toc);
		Kiem.dung(muc + ": sat mep trong thi cham", MdTraDan.cham(a, b, nguoi(0, 0), MdTraDan.NUA), a.x);
		Vec3 c = new Vec3(mep + 0.05, 1, -toc / 2), d = c.add(0, 0, toc);
		Kiem.dung(muc + ": sat mep ngoai thi truot", !MdTraDan.cham(c, d, nguoi(0, 0), MdTraDan.NUA), c.x);
	}

	private static void khien(String muc, double toc) {
		Vec3 bay = new Vec3(0, -0.2, 1).normalize().scale(toc);
		Kiem.dung(muc + ": quay mat vao cau va gio khien thi chan", MdTraDan.chanDuoc(true, new Vec3(0, 0, -1), bay), bay);
		Kiem.dung(muc + ": quay lung thi khien khong chan", !MdTraDan.chanDuoc(true, new Vec3(0, 0, 1), bay), bay);
		Kiem.dung(muc + ": khong gio khien thi khong chan", !MdTraDan.chanDuoc(false, new Vec3(0, 0, -1), bay), bay);
	}

	/** Dấu của Hiệp Sĩ chỉ cho người vừa giơ khiên đón cầu, không cho người đứng giơ khiên cả trận. */
	private static void nhipKhien() {
		Kiem.dung("vua gio khien thi dung nhip", MdTraDan.dungNhip(5, 5) && MdTraDan.dungNhip(9, 5) && MdTraDan.dungNhip(8, 0), "5..9");
		Kiem.dung("khien chua kip do hay gio san tu lau thi khong co dau", !MdTraDan.dungNhip(4, 5) && !MdTraDan.dungNhip(10, 5) && !MdTraDan.dungNhip(200, 5), "4, 10, 200");
		Kiem.dung("khien tre lau van con cua", MdTraDan.dungNhip(20, 20) && MdTraDan.dungNhip(24, 20) && !MdTraDan.dungNhip(25, 20), 20);
	}

	/** Khiên chặn cầu báo cho cách phá đỡ khiên đúng một lần, và nhánh ấy không gây đòn: có đòn thì Tran.danh báo thêm lần nữa thành đếm đôi. */
	private static void baoDoKhien() throws Exception {
		String s = Files.readString(Path.of(System.getProperty("dq2.res")).resolve("../../src/dqboss/MdTraDan.java").normalize());
		int dau = s.indexOf("if (chanDuoc("), cuoi = s.indexOf("} else if (da.add(", dau);
		Kiem.dung("co nhanh khien chan", dau > 0 && cuoi > dau, dau + ".." + cuoi);
		String nhanh = s.substring(dau, cuoi);
		Kiem.dung("khien chan thi bao do_khien dung mot lan", s.split("\"do_khien\"", -1).length == 2 && nhanh.contains("DlNghe.viec(t, \"do_khien\", p);"), "");
		Kiem.dung("nhanh khien chan khong gay don, khong goi baoDo", !nhanh.contains("trung(") && !nhanh.contains("danh(") && !nhanh.contains("baoDo("), "");
		Kiem.dung("ten viec khop voi cach pha dang nghe", "do_khien".equals(CpDoKhienDung.DO_NHIP), CpDoKhienDung.DO_NHIP);
	}

	/** Đánh trả từ xa 20 khối: bay gấp ba, không xuyên qua boss, tới kịp. */
	private static void duongVe(String muc, double toc) {
		AABB boss = new AABB(-0.3, 0, -0.3, 0.3, 1.95, 0.3);
		Vec3 p = new Vec3(0, 1.2, 20), bung = new Vec3(0, 1.17, 0);
		int tick = 0;
		boolean toi = false;
		while (!toi && tick < 100) {
			Vec3 b = p.add(bung.subtract(p).normalize().scale(toc * MdTraDan.NHANH));
			toi = MdTraDan.cham(p, b, boss, MdTraDan.NUA);
			p = b;
			tick++;
		}
		Kiem.dung(muc + ": cau tra ve toi boss", toi && tick <= Math.ceil(20 / (toc * MdTraDan.NHANH)), tick);
	}

	private static void mau(String muc, double phan) {
		Kiem.gan(muc + ": boss mat dung phan mau", MdKyBienSauDoDoc.mauSau(1000, 1000, phan, 0), 1000 - 1000 * phan, 1e-6);
		Kiem.gan(muc + ": khong tut duoi 1", MdKyBienSauDoDoc.mauSau(5, 1000, phan, 0), 1, 1e-9);
	}

	/** Nhiều quả xoè đều quanh đường ngắm, không quả nào lệch quá 20 độ (đuổi 3 độ mỗi tick là chỉnh lại kịp). */
	private static void xoe(String muc, int so) {
		Vec3 tu = new Vec3(0, 1, 0), dich = new Vec3(0, 1, 10);
		double tong = 0, xa = 0;
		for (int k = 0; k < so; k++) {
			Vec3 h = MdTraDan.huongTha(tu, dich, k, so);
			tong += h.x;
			xa = Math.max(xa, Math.toDegrees(Math.acos(Math.min(1, h.z))));
		}
		Kiem.dung(muc + ": xoe can hai ben", Math.abs(tong) < 1e-6 && xa <= 20.01, xa);
	}

	/** Cầu vừa hiện phải đứng yên đủ lâu để người áp sát kịp giơ khiên (5 tick) hay đánh trả; phóng rồi vẫn còn đủ tầm qua hết một sân rộng. */
	private static void treo(double tocCham) {
		int song = MdTraDan.SONG, choTick = 0;
		while (!MdTraDan.daPhong(--song)) choTick++;
		Kiem.dung("cau treo it nhat 5 tick truoc khi cham duoc ai", choTick >= 5, choTick);
		Kiem.dung("treo khong qua 1 giay", choTick <= 20, choTick);
		int bay = 0;
		for (; song > 0; song--) bay++;
		Kiem.dung("phong roi cau cham nhat van bay duoc hon 40 khoi", bay * tocCham > 40, bay * tocCham);
	}

	/** Vận tốc hay đích bằng không, quay ngược theo trục đứng, đoạn bay dài bằng không, mốc giai đoạn. */
	private static void caBien() {
		Vec3 dung = Vec3.ZERO, v = new Vec3(0, 0, 0.45);
		Kiem.dung("van toc bang khong thi giu nguyen", MdTraDan.lai(dung, v, MdTraDan.LAI).equals(dung), dung);
		Kiem.dung("dich trung voi cau thi bay thang", MdTraDan.lai(v, dung, MdTraDan.LAI).equals(v), v);
		Vec3 len = new Vec3(0, 0.45, 0), r = MdTraDan.lai(len, new Vec3(0, -1, 0), MdTraDan.LAI);
		double goc = Math.toDegrees(Math.acos(Math.min(1, r.normalize().y)));
		Kiem.dung("dang bay thang dung ma dich o duoi van quay 3 do, khong ra NaN", Math.abs(goc - 3) < 1e-6 && Math.abs(r.length() - 0.45) < 1e-9, r);
		Kiem.dung("cau dung yen trong nguoi thi cham", MdTraDan.cham(new Vec3(0, 1, 0), new Vec3(0, 1, 0), nguoi(0, 0), MdTraDan.NUA), 0);
		Kiem.dung("cau dung yen ngoai nguoi thi truot", !MdTraDan.cham(new Vec3(3, 1, 0), new Vec3(3, 1, 0), nguoi(0, 0), MdTraDan.NUA), 3);
		Kiem.dung("cau bay nhanh nhay qua nguoi van cham", MdTraDan.cham(new Vec3(0, 1, -2), new Vec3(0, 1, 2), nguoi(0, 0), MdTraDan.NUA), 4);
		Kiem.gan("giai doan chua cuoi khong nhay qua moc", MdKyBienSauDoDoc.mauSau(510, 1000, 0.04, 0.5), 501, 1e-9);
		Kiem.gan("mau da duoi moc thi khong duoc hoi len", MdKyBienSauDoDoc.mauSau(400, 1000, 0.04, 0.5), 400, 1e-9);
	}

	private static void doiHuong() {
		Vec3 v = new Vec3(0, 0, 0.45);
		for (Vec3 muon : new Vec3[] {new Vec3(1, 0, 0), new Vec3(0, 0, -5), new Vec3(0, -3, 1)}) {
			Vec3 r = MdTraDan.lai(v, muon, MdTraDan.LAI);
			double goc = Math.toDegrees(Math.acos(Math.min(1, v.normalize().dot(r.normalize()))));
			Kiem.dung("doi huong khong qua 3 do, giu toc (" + muon + ")", goc <= 3.001 && goc > 2.99 && Math.abs(r.length() - 0.45) < 1e-9, goc);
		}
		Vec3 gan = new Vec3(0.01, 0, 1);
		Kiem.dung("lech it thi ngam thang", MdTraDan.lai(v, gan, MdTraDan.LAI).distanceTo(gan.normalize().scale(0.45)) < 1e-9, gan);
	}
}
