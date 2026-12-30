package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import net.minecraft.world.phys.Vec3;

/** Vòng hải lưu: trong dòng thì trúng, ngoài dòng thì yên, luôn kịp bơi ra, xoay đủ ba vây thì vòng khép kín. */
public class ThuNganDong {
	private static final int RA = MdKyBienSauNganDong.RA, NOI = MdKyBienSauNganDong.NOI, VAO = MdKyBienSauNganDong.VAO;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_bien_sau_ngan_dong");
		JsonObject so = khai.getAsJsonObject("so");
		double goc = 37;
		for (String muc : new String[] {"tu", "mac", "den"}) {
			double r = so(so, "r", muc), nua = so(so, "nua", muc), luc = so(so, "luc", muc), dai = MdKyBienSauNganDong.daiDong(r);
			int nhip = (int) so(so, "nhip", muc), dot = MdKyBienSauNganDong.DOT, bao = khai.get("bao").getAsInt();

			boolean trong = true, ngoai = true, tren = true;
			for (int h : new int[] {RA, NOI, VAO}) for (int k = 0; k < 3; k++) {
				int[] hs = {RA, RA, RA};
				hs[k] = h;
				Vec3 v = MdKyBienSauNganDong.huongGoc(goc + 120 * k).scale(r), d = MdKyBienSauNganDong.huongGoc(MdKyBienSauNganDong.gocDong(goc + 120 * k, h));
				Vec3 giua = v.add(d.scale(dai / 2)), sau = v.subtract(d.scale(nua + 0.2));
				trong &= MdKyBienSauNganDong.dongQua(giua.x, 0, giua.z, goc, hs, r, nua) == k;
				ngoai &= MdKyBienSauNganDong.dongQua(sau.x, 0, sau.z, goc, hs, r, nua) != k;
				tren &= MdKyBienSauNganDong.dongQua(giua.x, nua + 0.1, giua.z, goc, hs, r, nua) < 0;
			}
			Kiem.dung(muc + ": giua dong thi trung", trong, nua);
			Kiem.dung(muc + ": nup sau vay thi yen", ngoai, nua);
			Kiem.dung(muc + ": boi len tren dong thi yen", tren, nua);
			Kiem.dung(muc + ": vong khep, dung giua vong thi yen", MdKyBienSauNganDong.dongQua(0, 0, 0, goc, new int[] {NOI, NOI, NOI}, r, nua) < 0, r / 2);

			// Bơi thường chừng 0,12 khối mỗi tick. Mọi kiểu xếp vây, mọi chỗ trong tam giác: tìm chỗ yên gần nhất, tính cả bơi lên.
			double xaNhat = 0;
			for (int x = 0; x < 27; x++) {
				int[] hs = {x % 3, x / 3 % 3, x / 9};
				for (double px = -r; px <= r; px += 0.5) for (double pz = -r; pz <= r; pz += 0.5) xaNhat = Math.max(xaNhat, ganYen(px, pz, goc, hs, r, nua));
			}
			Kiem.dung(muc + ": luc nuoc nin con du thoi gian ra khoi dong", xaNhat < 0.12 * MdKyBienSauNganDong.KHOA, xaNhat);

			int tong = bao + dot * nhip, khepMuon = tong - MdKyBienSauNganDong.KHOA + MdKyBienSauNganDong.CUON;
			Kiem.dung(muc + ": dai 8 toi 14 giay ke ca khep vong sat nut", tong >= 160 && Math.max(tong, khepMuon) <= 280, khepMuon);

			Vec3 d = new Vec3(0, 0, 1), v = MdKyBienSauNganDong.cuon(new Vec3(0.11, 0.05, -0.2), d, luc);
			Kiem.dung(muc + ": dong cuon theo huong chay ma khong giu chan ngang", Math.abs(v.z - luc) < 1e-9 && Math.abs(v.x - 0.11) < 1e-9 && Math.abs(v.y - 0.05) < 1e-9, v);
			Kiem.dung(muc + ": boi xuoi nhanh hon dong thi khong bi ham", MdKyBienSauNganDong.cuon(new Vec3(0, 0, 0.9), d, luc).z == 0.9, luc);
		}

		// Tổ hợp bất lợi nhất của các biên: vây xa nhất, dòng yếu nhất, đợt ngắn nhất, cả ba vây đều lệch hai nấc.
		double rXa = so(so, "r", "den"), lucYeu = so(so, "luc", "tu");
		int nhipNgan = (int) so(so, "nhip", "tu");
		int chem = motMinh(rXa, lucYeu, (int) so(so, "nhat", "mac"), 13, nhipNgan), bam = motMinh(rXa, lucYeu, (int) so(so, "nhat", "den"), 3, nhipNgan);
		Kiem.dung("mot minh, chem dung nhip kiem, van khep kip", chem >= 0, chem);
		Kiem.dung("mot minh, vay nhieu nhat thi bam chuot phai van khep kip", bam >= 0, bam);

		boolean noi = true;
		for (int k = 0; k < 3; k++) {
			Vec3 v = MdKyBienSauNganDong.huongGoc(goc + 120 * k).scale(6), ke = MdKyBienSauNganDong.huongGoc(goc + 120 * (k + 1)).scale(6);
			Vec3 cuoi = v.add(MdKyBienSauNganDong.huongGoc(MdKyBienSauNganDong.gocDong(goc + 120 * k, NOI)).scale(MdKyBienSauNganDong.daiDong(6)));
			noi &= cuoi.distanceTo(ke) < 1e-6;
		}
		Kiem.dung("dong noi chay dung toi vay ke", noi, 6);
		Vec3 vao = MdKyBienSauNganDong.huongGoc(goc).scale(6);
		Kiem.dung("dong vao tam di qua cho boss", MdKyBienSauNganDong.dongQua(0, 0, 0, goc, new int[] {VAO, RA, RA}, 6, 1.3) == 0, vao);
		Kiem.dung("xoay mot nac tu ngoai la noi, tu tam la hai nac", MdKyBienSauNganDong.xoay(RA) == NOI && MdKyBienSauNganDong.xoay(MdKyBienSauNganDong.xoay(VAO)) == NOI, NOI);
		Kiem.dung("du ba moi kin", MdKyBienSauNganDong.kin(new int[] {NOI, NOI, NOI}) && !MdKyBienSauNganDong.kin(new int[] {NOI, VAO, NOI}) && MdKyBienSauNganDong.soNoi(new int[] {NOI, RA, NOI}) == 2, 3);

		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Dòng\",\"st\":13,\"so\":{\"r\":99}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("tep khai vao dung luot chieu, so qua khoang bi ep", l.st == 13 && l.bao >= 30 && l.p.so("r") == 7 && "bien_sau_ngan_dong".equals(khai.get("rieng").getAsString()), l.bao);
		Kiem.xong();
	}

	/** Quãng ngắn nhất ra khỏi mọi dòng: dò theo mặt phẳng, hoặc lên thẳng tới khi cao hơn dòng. */
	private static double ganYen(double x, double z, double goc, int[] hs, double r, double nua) {
		if (MdKyBienSauNganDong.dongQua(x, 0, z, goc, hs, r, nua) < 0) return 0;
		for (double q = 0.1; q < 9; q += 0.1) {
			if (MdKyBienSauNganDong.dongQua(x, q, z, goc, hs, r, nua) < 0) return q;
			for (int g = 0; g < 360; g += 10) {
				Vec3 h = MdKyBienSauNganDong.huongGoc(g).scale(q);
				if (MdKyBienSauNganDong.dongQua(x + h.x, 0, z + h.z, goc, hs, r, nua) < 0) return q;
			}
		}
		return 99;
	}

	/**
	 * Chạy thử từng tick: tới vây đầu trong lúc báo, mỗi nấc nhat nhát, hai nhát cách nhau hoiNhat tick, cưỡi dòng vừa nối sang vây kế (vận tốc trung bình 0,9 lần
	 * sức dòng). Lúc nước nín thì đứng ngoài dòng, không làm gì. Trả tick khép được, -1 là không kịp.
	 */
	private static int motMinh(double r, double luc, int nhat, int hoiNhat, int nhip) {
		int vay = 0, nac = 2 * nhat, hoi = 0;
		double conDi = Math.max(0, r - 2.5 - 0.12 * 40);
		for (int i = 0; i < nhip * MdKyBienSauNganDong.DOT; i++) {
			if (hoi > 0) hoi--;
			if (i % nhip >= nhip - MdKyBienSauNganDong.KHOA) continue;
			if (conDi > 0) {
				conDi -= 0.9 * luc;
				continue;
			}
			if (hoi > 0) continue;
			hoi = hoiNhat;
			if (--nac > 0) continue;
			if (++vay == 3) return i;
			nac = 2 * nhat;
			conDi = MdKyBienSauNganDong.daiDong(r) - 2;
		}
		return -1;
	}

	private static double so(JsonObject so, String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}
}
