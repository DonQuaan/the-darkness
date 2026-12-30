package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import net.minecraft.world.phys.Vec3;

/** Đạn đuổi: chạy khỏi tầm bay thì không bị nhắm, còn trong tầm thì bị; chỗ treo đạn không chồng nhau, không nằm trong thân boss. */
public class ThuDanDuoi {
	public static void main(String[] a) {
		Kiem.moKho();
		JsonObject so = Kho2.mot("modun", "dan_duoi").getAsJsonObject("so");
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int n = so.getAsJsonObject("so").get(muc).getAsInt();
			int song = so.getAsJsonObject("song").get(muc).getAsInt();
			double toc = so.getAsJsonObject("toc").get(muc).getAsDouble();
			double tam = toc * song;
			Kiem.dung(muc + ": trong tam thi bi nham", MdDanDuoi.trongTam(tam - 1, toc, song), tam);
			Kiem.dung(muc + ": ngoai tam thi yen", !MdDanDuoi.trongTam(tam + 1, toc, song), tam);
			double ban = 2, gan = Double.MAX_VALUE, trong = Double.MAX_VALUE;
			for (int i = 0; i < n; i++) {
				Vec3 v = MdDanDuoi.cho(i, n, ban, 0.4);
				trong = Math.min(trong, v.horizontalDistance());
				for (int j = i + 1; j < n; j++) gan = Math.min(gan, v.distanceTo(MdDanDuoi.cho(j, n, ban, 0.4)));
			}
			Kiem.dung(muc + ": treo ngoai than boss", trong > ban - 0.01, trong);
			Kiem.dung(muc + ": cac vien khong chong nhau", gan > 1, gan);
			Kiem.dung(muc + ": duoi 40 vat mot chieu", n * 2 < 40, n);
		}
		Kiem.xong();
	}
}
