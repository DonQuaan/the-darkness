package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Cuồng phong: sau vách hay ngồi thấp thì không mất máu, đứng trơ thì trúng, ở mọi mức tham số; vách dựng đủ gần để một người kịp chạy tới. */
public class ThuCuongPhong {
	private static final int[][] HUONG = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
	/** Đi bộ thường: 4,317 khối mỗi giây. */
	private static final double DI = 4.317 / 20;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "cuong_phong");

		for (int[] h : HUONG) {
			int gx = h[0], gz = h[1];
			String ten = MdCuongPhong.tenHuong(gx, gz);
			Kiem.dung(ten + ": sau vach 1 toi 3 khoi thi duoc che", nup(gx, gz, 1, 0) && nup(gx, gz, 2, 0) && nup(gx, gz, 3, 0), 3);
			Kiem.dung(ten + ": lui ra qua 3 khoi thi tro", !nup(gx, gz, 4, 0), 4);
			Kiem.dung(ten + ": dung phia don gio thi tro", !nup(gx, gz, -1, 0), -1);
			Kiem.dung(ten + ": lech khoi dau vach thi tro", !nup(gx, gz, 1, 2) && !nup(gx, gz, 1, -2), 2);
			for (int ben : new int[] {1, -1}) {
				double xaNhat = 0;
				boolean deLen = false;
				for (int[] c : MdCuongPhong.choVach(gx, gz, ben)) {
					xaNhat = Math.max(xaNhat, Math.hypot(c[0] + gx, c[1] + gz)); // chỗ núp ngay sau ô giữa
					for (int[] o : MdCuongPhong.oVach(gx, gz)) if (c[0] + o[0] == 0 && c[1] + o[2] == 0) deLen = true;
				}
				Kiem.dung(ten + " ben " + ben + ": vach khong de len nguoi", !deLen, ben);
				Kiem.dung(ten + " ben " + ben + ": di bo kip toi cho nup trong luc bao ngan nhat", xaNhat <= DI * 24, xaNhat);
			}
		}

		for (String muc : new String[] {"tu", "mac", "den"}) {
			double luc = khai.getAsJsonObject("so").getAsJsonObject("luc").get(muc).getAsDouble();
			int lau = khai.getAsJsonObject("so").getAsJsonObject("lau").get(muc).getAsInt();
			MdCuongPhong.Don tro = MdCuongPhong.don(false, false, luc), ngoi = MdCuongPhong.don(false, true, luc);
			MdCuongPhong.Don che = MdCuongPhong.don(true, false, luc), caHai = MdCuongPhong.don(true, true, luc);
			Kiem.dung(muc + ": dung tro thi bi thoi va mat mau", tro.day() == luc && tro.phan() == 0.2, tro);
			Kiem.dung(muc + ": ngoi thap thi khong mat mau, chi xo 0,3 lan", ngoi.phan() == 0 && Math.abs(ngoi.day() - luc * 0.3) < 1e-9, ngoi);
			Kiem.dung(muc + ": sau vat thi yen han", che.day() == 0 && che.phan() == 0 && caHai.day() == 0 && caHai.phan() == 0, che);
			int so = 0;
			for (int k = -40; k < lau + 40; k++) if (MdCuongPhong.nhip(k, lau)) so++;
			Kiem.dung(muc + ": moi 10 tick mot nhip, chi trong luc gio thoi", so == (lau + 9) / 10, so);
		}

		Kiem.dung("ngoi tren dat thi khong bi nhac len (con phanh mep vuc)", MdCuongPhong.dayDoc(true, true, 0) == 0, MdCuongPhong.dayDoc(true, true, 0));
		Kiem.dung("dung tren dat thi bi hat nhe cho troi", MdCuongPhong.dayDoc(false, true, 0) == 0.1, MdCuongPhong.dayDoc(false, true, 0));
		Kiem.dung("dang roi thi roi tiep, dang nhay len thi gio khong nang them",
			MdCuongPhong.dayDoc(false, false, -0.6) == -0.6 && MdCuongPhong.dayDoc(true, false, -0.6) == -0.6 && MdCuongPhong.dayDoc(false, false, 0.4) == 0, -0.6);
		Kiem.dung("gio dai 0 tick thi khong co nhip, truoc khi noi gio cung khong", !MdCuongPhong.nhip(0, 0) && !MdCuongPhong.nhip(-10, 60) && !MdCuongPhong.nhip(60, 60), 0);

		Kiem.dung("bon huong co ten khac nhau", List.of("đông", "tây", "nam", "bắc").equals(java.util.Arrays.stream(HUONG).map(h -> MdCuongPhong.tenHuong(h[0], h[1])).toList()), 4);
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":10,\"so\":{\"lau\":80,\"luc\":0.7}}").getAsJsonObject(), He.cua("tro"));
		Kiem.dung("tham so vao luot chieu", l.p.nguyen("lau") == 80 && l.p.so("luc") == 0.7 && l.st == 10 && l.bao >= 24, l.bao);
		Kiem.xong();
	}

	/** Vách đặt ở ô gốc; người đứng cách d khối về phía khuất gió, lệch ngang khối so với ô giữa. Dò đúng tia mà khuôn dùng. */
	private static boolean nup(int gx, int gz, int d, int ngang) {
		Vec3 nguc = new Vec3(0.5 + gx * d - gz * ngang, MdCuongPhong.NGUC, 0.5 + gz * d + gx * ngang);
		Vec3 dau = MdCuongPhong.dauTia(nguc, gx, gz);
		for (int[] o : MdCuongPhong.oVach(gx, gz)) if (new AABB(o[0], o[1], o[2], o[0] + 1, o[1] + 1, o[2] + 1).clip(nguc, dau).isPresent()) return true;
		return false;
	}
}
