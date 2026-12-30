package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.phys.Vec3;

/** Khiên phản đòn: dừng tay đúng lúc gương bật thì không ăn lại đòn và boss khựng, đánh lúc ấy thì ăn lại, ở mọi mức tham số. */
public class ThuKhienPhan {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "khien_phan");

		for (String muc : new String[] {"tu", "mac", "den"}) {
			int lau = khai.getAsJsonObject("so").getAsJsonObject("lau").get(muc).getAsInt();
			int bao = khai.get("bao").getAsInt();

			// người chỉ đánh ngoài lúc gương bật thì không lần nào bị phản
			Kiem.dung(muc + ": danh luc dang bao thi khong bi phan", !phan(0, bao, lau) && !phan(bao - 1, bao, lau), bao);
			Kiem.dung(muc + ": danh luc guong bat thi bi phan", phan(bao, bao, lau) && phan(bao + lau / 2, bao, lau) && phan(bao + lau - 1, bao, lau), lau);
			Kiem.dung(muc + ": guong het gio thi danh khong bi phan", !phan(bao + lau, bao, lau) && !phan(bao + lau + 5, bao, lau), bao + lau);
			int soTickPhan = 0;
			for (int i = 0; i < bao + lau + 40; i++) if (phan(i, bao, lau)) soTickPhan++;
			Kiem.dung(muc + ": guong bat dung lau tick", soTickPhan == lau, soTickPhan);

			// khựng chỉ khi không ai đánh, đúng 20 tick ngay sau gương
			Kiem.dung(muc + ": dung tay thi boss khung 20 tick", dem(MdKhienPhan.KHUNG, bao, lau, false) == 20
				&& MdKhienPhan.pha(bao + lau, bao, lau, false) == MdKhienPhan.KHUNG
				&& MdKhienPhan.pha(bao + lau + 20, bao, lau, false) == MdKhienPhan.XONG, dem(MdKhienPhan.KHUNG, bao, lau, false));
			Kiem.dung(muc + ": co nguoi danh thi khong khung", dem(MdKhienPhan.KHUNG, bao, lau, true) == 0
				&& MdKhienPhan.pha(bao + lau, bao, lau, true) == MdKhienPhan.XONG, dem(MdKhienPhan.KHUNG, bao, lau, true));

			// kính phủ dần trong lúc báo
			boolean dan = true;
			for (int i = 1; i < bao; i++) dan &= MdKhienPhan.soKinh(i, bao) >= MdKhienPhan.soKinh(i - 1, bao);
			Kiem.dung(muc + ": kinh phu dan, du o tick bao cuoi", dan && MdKhienPhan.soKinh(0, bao) < MdKhienPhan.SO_KINH / 4
				&& MdKhienPhan.soKinh(bao / 2, bao) < MdKhienPhan.SO_KINH && MdKhienPhan.soKinh(bao - 1, bao) == MdKhienPhan.SO_KINH, MdKhienPhan.soKinh(bao / 2, bao));
		}

		Kiem.dung("duoi 40 vat", MdKhienPhan.SO_KINH < 40 && MdKhienPhan.soKinh(1000, 24) == MdKhienPhan.SO_KINH, MdKhienPhan.SO_KINH);
		double r = 1.5, cao = 2.7;
		Set<String> cho = new HashSet<>();
		boolean quanh = true;
		for (int k = 0; k < MdKhienPhan.SO_KINH; k++) {
			Vec3 v = MdKhienPhan.choKinh(k, r, cao);
			quanh &= Math.abs(Math.hypot(v.x, v.z) - r) < 1e-6 && v.y >= 0 && v.y < cao;
			cho.add(Math.round(v.x * 100) + " " + Math.round(v.y * 100) + " " + Math.round(v.z * 100));
		}
		Kiem.dung("kinh vay quanh boss, khong tam nao chong len nhau", quanh && cho.size() == MdKhienPhan.SO_KINH, cho.size());

		Kiem.dung("lop kinh: chua toi tick dau thi chua co, bao 0 tick van khong tran", MdKhienPhan.soKinh(-1, 24) == 0
			&& MdKhienPhan.soKinh(-50, 24) == 0 && MdKhienPhan.soKinh(0, 0) == MdKhienPhan.SO_KINH, MdKhienPhan.soKinh(-1, 24));

		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":8,\"so\":{\"lau\":70}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("tham so vao luot chieu", l.p.nguyen("lau") == 70 && l.bao >= 24, l.p.nguyen("lau"));
		Kiem.xong();
	}

	/** Một đòn đánh ngay sau tick i của chiêu có bị phản không. */
	private static boolean phan(int i, int bao, int lau) {
		return MdKhienPhan.pha(i, bao, lau, false) == MdKhienPhan.GUONG;
	}

	private static int dem(int doan, int bao, int lau, boolean coDanh) {
		int n = 0;
		for (int i = 0; i < bao + lau + 100; i++) if (MdKhienPhan.pha(i, bao, lau, coDanh) == doan) n++;
		return n;
	}
}
