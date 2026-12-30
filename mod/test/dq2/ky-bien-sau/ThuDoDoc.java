package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import net.minecraft.world.phys.Vec3;

/** Boong nghiêng: mạn cao thì khô, mạn chúc và đường đạn thì trúng, luôn kịp né, và người chơi lái được pháo vào boss. */
public class ThuDoDoc {
	private static final int[] BEN = {-1, 1};
	/** Số tick từ lúc hình đổi tới lúc người chơi bắt đầu chạy (nhìn ra, cộng trễ mạng). */
	private static final int GIAT_MINH = 7;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_bien_sau_do_doc");
		JsonObject so = khai.getAsJsonObject("so");
		for (String muc : new String[] {"tu", "mac", "den"}) {
			double ban = so(so, "ban", muc), luc = so(so, "luc", muc), sau = -0.6 * ban;
			int nhip = (int) so(so, "nhip", muc), dot = (int) so(so, "dot", muc), bao = khai.get("bao").getAsInt();
			boolean kho = true, uot = true, dan = true, sauPhao = true;
			for (int ben : BEN) for (int ray = -2; ray <= 2; ray++) {
				double x = -ben * 6; // mạn cao, giữa hai ray 1 và 2
				kho &= !MdKyBienSauDoDoc.trung(x, 0, ben, ray, sau, ban) && !MdKyBienSauDoDoc.trung(x, ban * 0.8, ben, ray, sau, ban);
				for (double u : new double[] {1.2, 3, ban * 0.6, ban}) uot &= MdKyBienSauDoDoc.trung(ben * u, 1, ben, ray, sau, ban);
				dan &= MdKyBienSauDoDoc.trongHong(ray * 4 + 1.5, 5, ray, sau, ban, 0.3) && !MdKyBienSauDoDoc.trongHong(ray * 4 + 1.7, 5, ray, sau, ban, 0.3);
				sauPhao &= !MdKyBienSauDoDoc.trongHong(ray * 4, sau - 0.5, ray, sau, ban, 0.3);
			}
			Kiem.dung(muc + ": man cao ngoai duong dan thi kho", kho, ban);
			Kiem.dung(muc + ": man chuc thi trung", uot, ban);
			Kiem.dung(muc + ": dung ria duong dan", dan, MdKyBienSauDoDoc.NUA);
			Kiem.dung(muc + ": sau khau phao thi yen", sauPhao, sau);
			Kiem.dung(muc + ": man cao ma dung truoc hong phao van trung", MdKyBienSauDoDoc.trung(-4, 3, 1, -1, sau, ban), "ray -1");

			// Bị bạn bẻ lái đúng tick cuối trước khi kẹt: người đang đánh boss đứng trong 4 khối quanh sống tàu, từ mọi chỗ đều phải chạy kịp.
			boolean kip = true;
			String hong = "kip het";
			for (int ben : BEN) for (int cu = -2; cu <= 2; cu++) {
				if (cu == 0) continue;
				int ray = MdKyBienSauDoDoc.truot(cu, ben);
				for (double x = -4; x <= 4; x += 0.25) {
					boolean duoc = false;
					for (int di = -1; di <= 1; di++) duoc |= !MdKyBienSauDoDoc.trung(chay(x, di, ben, ray, luc, sau, ban), 0, ben, ray, sau, ban);
					if (!duoc) hong = "ben " + ben + ", ray " + ray + ", x " + x;
					kip &= duoc;
				}
			}
			Kiem.dung(muc + ": be lai sat nut van kip ne, ke ca giat minh " + GIAT_MINH + " tick", kip, hong);
			double troi = chay(-3, 0, 1, 2, luc, sau, ban);
			Kiem.dung(muc + ": dung yen o x = -3 thi bi keo nhung khong xuong nuoc", troi > -3 && !MdKyBienSauDoDoc.ngap(troi, 0, 1, ban), troi);
			Kiem.dung(muc + ": du thoi gian be lai", nhip - MdKyBienSauDoDoc.KHOA >= 20, nhip - MdKyBienSauDoDoc.KHOA);
			int dai = bao + dot * nhip;
			Kiem.dung(muc + ": dai 8 toi 14 giay", dai >= 160 && dai <= 280, dai);
			Kiem.dung(muc + ": lai dung thi ban trung boss truoc khi het dot", Math.max(soDotThang(true), soDotThang(false)) <= dot, soDotThang(true));
		}

		boolean khongTu = true;
		for (int ray = -2; ray <= 2; ray++) for (boolean phai : new boolean[] {true, false}) if (ray != 0) khongTu &= MdKyBienSauDoDoc.truot(ray, MdKyBienSauDoDoc.benMacDinh(ray, phai)) != 0;
		Kiem.dung("khong ai lai thi phao khong tu ve giua", khongTu, "ray");
		Kiem.dung("phao khong truot khoi ray", MdKyBienSauDoDoc.truot(2, 1) == 2 && MdKyBienSauDoDoc.truot(-2, -1) == -2 && MdKyBienSauDoDoc.truot(1, -1) == 0, 2);
		Kiem.dung("ray giua trung boss, ray ben canh thi khong", MdKyBienSauDoDoc.trongHong(0.8, 0, 0, -12, 20, 0.72) && !MdKyBienSauDoDoc.trongHong(0.8, 0, 1, -12, 20, 0.72) && !MdKyBienSauDoDoc.trongHong(-0.8, 0, -1, -12, 20, 0.72), 0);

		Kiem.dung("mep nuoc va mep boong", !MdKyBienSauDoDoc.ngap(1, 0, 1, 20) && MdKyBienSauDoDoc.ngap(1.01, 0, 1, 20) && MdKyBienSauDoDoc.ngap(20, 20, 1, 20) && !MdKyBienSauDoDoc.ngap(20.1, 0, 1, 20) && !MdKyBienSauDoDoc.ngap(5, -20.1, 1, 20), 1);
		int soKeo = 0;
		for (int k = 0; k < MdKyBienSauDoDoc.KHOA; k++) if (MdKyBienSauDoDoc.coKeo(k)) soKeo++;
		Kiem.dung("nua dau chua keo, nua sau co keo", !MdKyBienSauDoDoc.coKeo(0) && !MdKyBienSauDoDoc.coKeo(MdKyBienSauDoDoc.KHOA / 2 - 1) && soKeo >= 3, soKeo);
		Kiem.gan("tru mau binh thuong", MdKyBienSauDoDoc.mauSau(500, 1000, 0.04, 0), 460, 1e-6);
		Kiem.gan("khong giet boss", MdKyBienSauDoDoc.mauSau(20, 1000, 0.04, 0), 1, 1e-6);
		Kiem.gan("khong nhay qua moc giai doan", MdKyBienSauDoDoc.mauSau(510, 1000, 0.04, 0.5), 501, 1e-6);
		Kiem.gan("khong bao gio hoi mau", MdKyBienSauDoDoc.mauSau(0.5, 1000, 0.04, 0), 0.5, 1e-6);
		Kiem.dung("lat keo som thi choang lau hon", MdKyBienSauDoDoc.tickQuy(2) > MdKyBienSauDoDoc.tickQuy(0) && MdKyBienSauDoDoc.tickQuy(9) == 120 && MdKyBienSauDoDoc.tickQuy(-1) == 80, MdKyBienSauDoDoc.tickQuy(2));

		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Ma\",\"st\":13,\"so\":{\"dot\":3}}").getAsJsonObject(), He.cua("tich"));
		Kiem.dung("tep khai vao dung luot chieu", l.st == 13 && l.bao >= 30 && l.p.nguyen("dot") == 3 && "bien_sau_do_doc".equals(khai.get("rieng").getAsString()), l.bao);
		Kiem.xong();
	}

	/**
	 * Chạy nước rút trên đất về phía di (0 là đứng yên) từ x suốt lúc boong nghiêng, gặp chỗ yên thì dừng. Đi bộ của game: mỗi tick thêm gia tốc rồi mới nhân
	 * ma sát 0,546; mỗi nhịp kéo đặt lại vận tốc như máy chủ gửi. Trả x lúc nước ập.
	 */
	private static double chay(double x, int di, int ben, int ray, double luc, double sau, double ban) {
		double da = 0;
		for (int k = 0; k < MdKyBienSauDoDoc.KHOA; k++) {
			boolean yen = !MdKyBienSauDoDoc.trung(x + ben * 0.5, 0, ben, ray, sau, ban) && !MdKyBienSauDoDoc.trung(x, 0, ben, ray, sau, ban);
			double buoc = da + (k >= GIAT_MINH && !yen ? di * 0.127 : 0);
			x += buoc;
			da = MdKyBienSauDoDoc.coKeo(k) ? MdKyBienSauDoDoc.keo(new Vec3(buoc, 0, 0), new Vec3(ben, 0, 0), luc).x : buoc * 0.546;
		}
		return x;
	}

	/** Boong luôn tự nghiêng về một phía cho trước, người chơi chỉ bẻ lái khi pháo không trượt lại gần giữa (đúng lời nhắc trên màn hình). */
	private static int soDotThang(boolean phai) {
		int ray = 2, dot = 0;
		while (ray != 0 && dot < 20) {
			int ben = MdKyBienSauDoDoc.benMacDinh(ray, phai);
			if (Math.abs(MdKyBienSauDoDoc.truot(ray, ben)) >= Math.abs(ray)) ben = -ben;
			ray = MdKyBienSauDoDoc.truot(ray, ben);
			dot++;
		}
		return dot;
	}

	private static double so(JsonObject so, String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}
}
