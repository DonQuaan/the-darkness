package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import net.minecraft.world.phys.Vec3;

/** Gương người: bóng đối xứng qua tâm sân, chép đúng véc tơ bước; đứng yên cho luồng kéo thì trúng, đi ngược lại thì thoát, ở mọi mức tham số. */
public class ThuGuongNguoi {
	/** Sức chân mỗi tick khi đi bộ (đứng vững thì ra 0,216 khối mỗi tick) và khi đang lơ lửng. */
	private static final double CHAN_DAT = 0.098, CHAN_KHONG = 0.0196;
	/** Vận tốc ngang còn lại sau mỗi tick: trên đất, trên không. */
	private static final double MA_SAT = 0.546, MA_SAT_KHONG = 0.91;
	private static final Vec3 TAM = new Vec3(100, 64, -40);

	/** Hướng phím đang bấm ở tick k (dài tối đa 1), biết bóng còn cách tâm vòng (dx, dz). */
	private interface Chan {
		double[] di(int k, double dx, double dz);
	}

	/**
	 * Diễn lại một lượt bằng chính các hàm của khuôn; phần vật lý theo cách game tính: luồng kéo thay hẳn vận tốc (nửa vận tốc cũ cộng lực) và nhấc
	 * chân 0,06 nên có vài tick lơ lửng, lúc ấy trượt xa hơn và bấm phím ít ăn thua hơn. h: hướng từ bóng tới vòng. Trả bóng cuối trừ tâm vòng.
	 */
	private static double[] dien(int lau, double keo, double gocDo, Chan chan) {
		Vec3 p = TAM.add(5, 0, 3), dang = Vec3.ZERO;
		double vx = 0, vy = 0, vz = 0;
		boolean dat = true;
		double[] o = MdGuongNguoi.doiXung(TAM.x, TAM.z, p.x, p.z, 1);
		double hx = Math.cos(Math.toRadians(gocDo)), hz = Math.sin(Math.toRadians(gocDo));
		Vec3 bong = new Vec3(o[0], 64, o[1]), vong = bong.add(hx * MdGuongNguoi.CACH, 0, hz * MdGuongNguoi.CACH);
		for (int k = 0; k < lau; k++) {
			if (k % MdGuongNguoi.NHIP_KEO == 0 && keo > 0 && MdGuongNguoi.conKeo(k, lau, MdGuongNguoi.conLai(vong.x - bong.x, vong.z - bong.z, hx, hz))) {
				vx = dang.x * 0.5 + hx * keo;
				vz = dang.z * 0.5 + hz * keo;
				vy = dat ? 0.06 : dang.y;
			}
			double[] c = chan.di(k, vong.x - bong.x, vong.z - bong.z);
			double suc = dat ? CHAN_DAT : CHAN_KHONG, ma = dat ? MA_SAT : MA_SAT_KHONG;
			vx += c[0] * suc;
			vz += c[1] * suc;
			double y = Math.max(TAM.y, p.y + vy);
			dat = vy <= 0 && y == TAM.y;
			Vec3 nay = new Vec3(p.x + vx, y, p.z + vz);
			dang = nay.subtract(p);
			bong = MdGuongNguoi.buoc(bong, p, nay);
			p = nay;
			vx *= ma;
			vz *= ma;
			vy = ((dat ? 0 : vy) - 0.08) * 0.98;
		}
		return new double[] {bong.x - vong.x, bong.z - vong.z};
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "guong_nguoi");
		JsonObject so = khai.getAsJsonObject("so");

		double[] o = MdGuongNguoi.doiXung(TAM.x, TAM.z, TAM.x + 7, TAM.z - 3, 1);
		Kiem.dung("bong doi xung qua tam san", o[0] == TAM.x - 7 && o[1] == TAM.z + 3, o[0] + " " + o[1]);
		o = MdGuongNguoi.doiXung(0, 0, 60, 0, 1);
		Kiem.gan("nguoi o xa thi bong khong qua xa tam", o[0], -MdGuongNguoi.XA_TAM, 1e-9);
		o = MdGuongNguoi.doiXung(0, 0, 8, 0, 0.5);
		Kiem.gan("cho xau thi bong lui ve tam", o[0], -4, 1e-9);

		for (double[] d : new double[][] {{0, 0}, {0.0005, 0}, {0.4, -0.3}, {-1, 1}, {2.9, 0}}) {
			o = MdGuongNguoi.doiXung(50, 50, 50 + d[0], 50 + d[1], 1);
			Kiem.dung("dung sat tam (" + d[0] + ", " + d[1] + ") thi bong khong trum len nguoi", Math.hypot(o[0] - 50 - d[0], o[1] - 50 - d[1]) > 2.9, o[0] + " " + o[1]);
			Kiem.dung("dung sat tam (" + d[0] + ", " + d[1] + ") thi bong van o phia ben kia", (o[0] - 50) * d[0] + (o[1] - 50) * d[1] <= 0, o[0] + " " + o[1]);
		}

		Vec3 p = new Vec3(3, 64, 3), dau = p, bong = new Vec3(-3, 70, -3);
		java.util.Random rnd = new java.util.Random(7);
		for (int i = 0; i < 200; i++) {
			Vec3 nay = p.add(rnd.nextDouble() - 0.5, rnd.nextDouble() - 0.5, rnd.nextDouble() - 0.5);
			bong = MdGuongNguoi.buoc(bong, p, nay);
			p = nay;
		}
		Kiem.gan("di vong veo: bong doi dung bang nguoi (x)", bong.x + 3, p.x - dau.x, 1e-9);
		Kiem.gan("di vong veo: bong doi dung bang nguoi (z)", bong.z + 3, p.z - dau.z, 1e-9);
		Kiem.dung("nguoi nhay thi bong khong nhay theo", bong.y == 70, bong.y);

		for (String muc : new String[] {"tu", "mac", "den"}) {
			double r = so.getAsJsonObject("ban_kinh").get(muc).getAsDouble();
			int lau = (int) so.getAsJsonObject("lau").get(muc).getAsDouble();
			double keoMac = so.getAsJsonObject("keo").get("mac").getAsDouble(), keoDen = so.getAsJsonObject("keo").get("den").getAsDouble();
			Kiem.dung(muc + ": luc dau bong o ngoai vong", !MdGuongNguoi.trung(MdGuongNguoi.CACH, 0, r), r);
			Kiem.dung(muc + ": sat trong mep thi trung, sat ngoai mep thi yen", MdGuongNguoi.trung(0, r - 0.05, r) && !MdGuongNguoi.trung(r + 0.05, 0, r), r);
			for (double keo : new double[] {keoMac, keoDen}) for (int g = 0; g < 360; g += 45) {
				double hx = Math.cos(Math.toRadians(g)), hz = Math.sin(Math.toRadians(g));
				String ten = muc + " keo " + keo + " goc " + g;
				double[] c = dien(lau, keo, g, (k, x, z) -> new double[] {0, 0});
				Kiem.dung(ten + ": dung yen thi trung", MdGuongNguoi.trung(c[0], c[1], r), Math.hypot(c[0], c[1]));
				c = dien(lau, keo, g, (k, x, z) -> new double[] {-hx, -hz});
				Kiem.dung(ten + ": di nguoc huong keo thi thoat", !MdGuongNguoi.trung(c[0], c[1], r), Math.hypot(c[0], c[1]));
				// người phản ứng chậm: chỉ bắt đầu đi khi luồng kéo đã hết, và chỉ đi bộ
				c = dien(lau, keo, g, (k, x, z) -> k < lau * MdGuongNguoi.PHAN_KEO + 10 ? new double[] {0, 0} : new double[] {-hx, -hz});
				Kiem.dung(ten + ": phan ung cham 10 tick van thoat", !MdGuongNguoi.trung(c[0], c[1], r), Math.hypot(c[0], c[1]));
			}
			double[] c = dien(lau, 0, 90, (k, x, z) -> new double[] {0, 0});
			Kiem.dung(muc + ": khong keo ma dung yen thi yen", !MdGuongNguoi.trung(c[0], c[1], r), Math.hypot(c[0], c[1]));
			c = dien(lau, 0, 90, (k, x, z) -> k < 19 ? new double[] {0, 1} : new double[] {0, 0});
			Kiem.dung(muc + ": tu dua bong vao vong thi trung", MdGuongNguoi.trung(c[0], c[1], r), Math.hypot(c[0], c[1]));
		}

		Kiem.dung("bong toi tam vong thi thoi keo", !MdGuongNguoi.conKeo(0, 100, 0.4) && MdGuongNguoi.conKeo(0, 100, 4), 0.5);
		Kiem.dung("het phan dau luot thi thoi keo", !MdGuongNguoi.conKeo(40, 100, 4) && MdGuongNguoi.conKeo(39, 100, 4), 40);
		Kiem.dung("bong lac ngang khong tinh la toi gan", MdGuongNguoi.conLai(4, 9, 1, 0) == 4, 4);
		Kiem.dung("keo len duoc nua khoi, khong len noi ca khoi", MdGuongNguoi.buocVua(0.5) && !MdGuongNguoi.buocVua(1), "");
		Kiem.dung("keo xuong duoc mot khoi, khong keo xuong vuc", MdGuongNguoi.buocVua(-1) && !MdGuongNguoi.buocVua(-2), "");
		Kiem.dung("dang dung hay di nguoc thi nhin truoc 1,5 khoi", MdGuongNguoi.nhinXa(0) == 1.5 && MdGuongNguoi.nhinXa(-0.3) == 1.5, MdGuongNguoi.nhinXa(0));
		Kiem.dung("truot nhanh tren bang thi nhin xa hon, co tran", MdGuongNguoi.nhinXa(0.35) > 3 && MdGuongNguoi.nhinXa(9) == 4.5, MdGuongNguoi.nhinXa(0.35));
		Kiem.dung("chon goc: lay goc dau tien dung duoc", MdGuongNguoi.chonGoc(10, x -> x > 90) == 100, 100);
		Kiem.dung("chon goc: khong co thi NaN", Double.isNaN(MdGuongNguoi.chonGoc(10, x -> false)), "NaN");

		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":9,\"so\":{\"lau\":9999,\"ban_kinh\":3}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("luot chieu doc dung, lau bi ep ve bien", l.st == 9 && l.p.nguyen("lau") == 160 && l.p.so("ban_kinh") == 3 && l.p.co("keo") && l.bao >= 24, l.p.nguyen("lau"));
		Kiem.xong();
	}
}
