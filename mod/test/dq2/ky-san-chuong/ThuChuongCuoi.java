package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;

/** Giờ Tận: chỉ vòng đúng số tiếng là yên, một mình đi bộ vẫn né hết mọi chuỗi tiếng, và gõ trả chuông phải đúng số mới cướp được lượt. */
public class ThuChuongCuoi {
	private static final double DI = 0.2, CHAY = 0.26;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_san_chuong_chuong_cuoi"), so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int nhip = (int) lay(so, "nhip", muc);
			double rong = lay(so, "rong", muc);
			lich(muc, bao, nhip);
			vong(muc, rong);
			Kiem.dung(muc + ": mot minh di bo, dem dung thi ne het", chayThu(bao, nhip, rong, DI) == 0, chayThu(bao, nhip, rong, DI) + " lan trung");
			goTra(muc, nhip);
		}
		int ghep = 0;
		for (String n : new String[] {"tu", "den"}) for (String r : new String[] {"tu", "den"}) ghep += chayThu(bao, (int) lay(so, "nhip", n), lay(so, "rong", r), CHAY);
		Kiem.dung("ghep cheo tham so van ne het", ghep == 0, ghep);
		dungLi();
		nhipVang();
		aiBiTinh(bao, so);
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Câm\",\"st\":13,\"so\":{\"rong\":9}}").getAsJsonObject(), He.cua("tich"));
		Kiem.dung("tep khai doc duoc, so qua tay bi ep ve bien", l.bao >= 30 && l.p.so("rong") == lay(so, "rong", "den"), l.p.so("rong"));
		Kiem.dung("chu ky cua dung con", "san_chuong_chuong_cuoi".equals(khai.get("rieng").getAsString()), khai.get("rieng"));
		Kiem.dung("choang tu hai luot cuop tro len", MdKySanChuongChuongCuoi.tickChoang(1) == 0 && MdKySanChuongChuongCuoi.tickChoang(2) == 60 && MdKySanChuongChuongCuoi.tickChoang(4) == 100, 60);
		Kiem.xong();
	}

	private static double lay(JsonObject so, String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static void lich(String muc, int bao, int nhip) {
		int tong = MdKySanChuongChuongCuoi.tong(bao, nhip);
		Kiem.dung(muc + ": ca chieu 8 toi 14 giay", tong >= 160 && tong <= 280, tong);
		boolean thuTu = true;
		for (int k = 0; k < 4; k++) {
			int go = MdKySanChuongChuongCuoi.lucGo(k, bao, nhip), no = MdKySanChuongChuongCuoi.lucNo(k, bao, nhip), mo = MdKySanChuongChuongCuoi.lucMo(k, bao, nhip);
			thuTu &= go + MdKySanChuongChuongCuoi.DAI_GO <= mo && no - mo >= 24;
			if (k == 1 || k == 2) thuTu &= go >= MdKySanChuongChuongCuoi.lucNo(k - 1, bao, nhip) + 8; // nổ xong phải lặng rồi mới gõ, kẻo lấp nhát đầu
		}
		Kiem.dung(muc + ": go xong moi mo cua, con tu 24 tick moi no", thuTu, nhip);
		Kiem.dung(muc + ": hai luot cuoi go lien, cach nhau mot quang im, no theo thu tu", MdKySanChuongChuongCuoi.lucGo(3, bao, nhip) - MdKySanChuongChuongCuoi.lucGo(2, bao, nhip) == MdKySanChuongChuongCuoi.DAI_GO + MdKySanChuongChuongCuoi.NGHI
			&& MdKySanChuongChuongCuoi.lucMo(3, bao, nhip) == MdKySanChuongChuongCuoi.lucNo(2, bao, nhip), MdKySanChuongChuongCuoi.NGHI);
	}

	private static void vong(String muc, double rong) {
		for (int so = 1; so <= 3; so++) {
			boolean dung = !MdKySanChuongChuongCuoi.trung((so - 0.5) * rong, rong, so), sai = true;
			for (int v = 1; v <= 5; v++) if (v != so) sai &= MdKySanChuongChuongCuoi.trung((v - 0.5) * rong, rong, so);
			Kiem.dung(muc + ": " + so + " tieng thi vong " + so + " yen, vong khac va ngoai san trung", dung && sai, rong);
		}
		Kiem.dung(muc + ": go chuong la dung vong mot", MdKySanChuongChuongCuoi.vong(2.6, rong) == 1 && MdKySanChuongChuongCuoi.vong(rong * 3 + 1, rong) == 4, rong);
	}

	/** Đi bộ: tick 14 đọc xong lời nhắc mới vào sân từ chỗ xa nhất còn bị tính, đợi ở giữa vòng hai, đếm xong 6 tick mới nhấc chân; hai lượt cuối đứng sẵn ở mép vòng đầu gần vòng sau. Chạy hết 24 chuỗi tiếng. */
	private static int chayThu(int bao, int nhip, double rong, double toc) {
		int trung = 0;
		for (int m = 0; m < 24; m++) {
			int[] so = chuoi(m);
			double x = MdKySanChuongChuongCuoi.TAM;
			for (int i = 0; i <= MdKySanChuongChuongCuoi.lucNo(3, bao, nhip); i++) {
				for (int k = 0; k < 4; k++) if (i == MdKySanChuongChuongCuoi.lucNo(k, bao, nhip) && MdKySanChuongChuongCuoi.trung(x, rong, so[k])) trung++;
				double toi = i < 14 ? x : 1.5 * rong;
				for (int k = 0; k < 4; k++) {
					int nghi = k == 3 ? 1 : 6;
					if (i < MdKySanChuongChuongCuoi.lucMo(k, bao, nhip) + nghi || i >= MdKySanChuongChuongCuoi.lucNo(k, bao, nhip)) continue;
					toi = k != 2 ? Math.clamp(x, (so[k] - 1) * rong + 0.1, so[k] * rong - 0.1) : so[3] > so[2] ? so[2] * rong - 0.1 : (so[2] - 1) * rong + 0.1;
				}
				if (i == MdKySanChuongChuongCuoi.lucNo(2, bao, nhip)) toi = x;
				x += Math.clamp(toi - x, -toc, toc);
			}
		}
		return trung;
	}

	private static int[] chuoi(int m) {
		return MdKySanChuongChuongCuoi.boc(m / 8, m / 4 % 2, m / 2 % 2, m % 2);
	}

	private static void dungLi() {
		boolean khac = true, du = true;
		java.util.Set<Integer> ma = new java.util.HashSet<>();
		int it = 9;
		double itTb = 9;
		for (int m = 0; m < 24; m++) {
			int[] s = chuoi(m);
			ma.add(s[0] * 1000 + s[1] * 100 + s[2] * 10 + s[3]);
			for (int k = 0; k < 4; k++) {
				du &= s[k] >= 1 && s[k] <= 3;
				if (k > 0) khac &= s[k] != s[k - 1];
			}
			for (int v = 1; v <= 4; v++) {
				int n = 0;
				for (int x : s) if (MdKySanChuongChuongCuoi.trung((v - 0.5) * 4, 4, x)) n++;
				it = Math.min(it, n);
			}
		}
		for (double xa = 0; xa < 20; xa += 0.05) {
			int n = 0;
			for (int m = 0; m < 24; m++) for (int x : chuoi(m)) if (MdKySanChuongChuongCuoi.trung(xa, 4, x)) n++;
			itTb = Math.min(itTb, n / 24.0);
		}
		Kiem.dung("24 chuoi tieng khac nhau, hai luot lien nhau khong trung so", khac && du && ma.size() == 24, ma.size());
		Kiem.dung("dung li mot vong thi luon trung tu hai luot", it >= 2, it);
		Kiem.dung("dung tren vach cung khong thoat", itTb > 1.2, itTb);
	}

	private static void nhipVang() {
		boolean dem = true, cam = true;
		for (int so = 1; so <= 3; so++) for (int b = 0; b < 3; b++) for (boolean c : new boolean[] {false, true}) {
			int v = MdKySanChuongChuongCuoi.nhipVang(so, c, b);
			dem &= Integer.bitCount(v) == so && v < 8;
		}
		for (int so = 1; so <= 2; so++) cam &= MdKySanChuongChuongCuoi.nhipVang(so, true, 0) != MdKySanChuongChuongCuoi.nhipVang(so, true, 1);
		Kiem.dung("so tieng vang luon dung bang so can dem", dem, 3);
		Kiem.dung("nhat cam doi cho moi luot", cam, 2);
	}

	private static void aiBiTinh(int bao, JsonObject so) {
		int no = MdKySanChuongChuongCuoi.lucNo(0, bao, (int) lay(so, "nhip", "tu"));
		Kiem.dung("co mat tu dau thi bi tinh ngay luot mot", MdKySanChuongChuongCuoi.tinh(0, no), no);
		Kiem.dung("chua tung toi gan, hay vua toi, thi khong bi tinh", !MdKySanChuongChuongCuoi.tinh(null, no) && !MdKySanChuongChuongCuoi.tinh(no - MdKySanChuongChuongCuoi.DU + 1, no), no);
		boolean kip = true, tron = true, gan = true;
		for (String r : new String[] {"tu", "mac", "den"}) {
			double rong = lay(so, "rong", r);
			kip &= (MdKySanChuongChuongCuoi.TAM - rong) / 0.2158 <= MdKySanChuongChuongCuoi.DU;
			for (int s : new int[] {24, 48, 96}) for (double xa = 0; xa <= s; xa += 0.5) {
				double treo = MdKySanChuongChuongCuoi.choTreo(xa, s, rong);
				tron &= treo >= 0 && treo + 3 * rong <= s;
				if (xa <= MdKySanChuongChuongCuoi.GAN_GIUA) tron &= treo == 0;
				gan &= xa - treo <= 3 * rong + 0.01;
			}
		}
		Kiem.dung("bi tinh thi di bo du gio vao vong mot", kip, MdKySanChuongChuongCuoi.DU);
		Kiem.dung("ba vong nam tron trong san, lao o gan giua thi chuong giua san", tron, 0);
		Kiem.dung("danh nhau o dau thi chuong cung khong xa lao qua ba vong", gan, 0);
	}

	private static void goTra(String muc, int nhip) {
		boolean dung = true, thieu = true, thua = true, bam = true;
		for (int can = 1; can <= 3; can++) {
			dung &= go(can, can, 6, 8, nhip) == 1;
			if (can > 1) thieu &= go(can, can - 1, 6, 8, nhip) == 0;
			thua &= go(can, can + 1, 5, 8, nhip) == 0; // nhát thừa vẫn rơi trước lúc nổ ở mọi mức nhip
			for (int cach = 1; cach <= 4; cach++) bam &= go(can, 99, cach, 8, nhip) == 0;
		}
		Kiem.dung(muc + ": go tra dung so nhat thi cuop duoc, dung mot lan", dung, nhip);
		Kiem.dung(muc + ": go thieu hay go thua deu khong an thua", thieu && thua, nhip);
		Kiem.dung(muc + ": bam lia lia thi qua tay", bam, nhip);
	}

	/** Gõ nhat nhát cách nhau cach tick, bắt đầu từ tick tre của cửa sổ; trả số lần cướp được. */
	private static int go(int can, int nhat, int cach, int tre, int nhip) {
		MdKySanChuongChuongCuoi.SoGo s = new MdKySanChuongChuongCuoi.SoGo();
		s.moi(can);
		int cuop = 0;
		for (int i = 100; i <= 100 + nhip; i++) {
			int j = i - 100 - tre;
			if (i < 100 + nhip && j >= 0 && j % cach == 0 && j / cach < nhat) s.go(i);
			if (s.chot(i, i == 100 + nhip)) cuop++;
		}
		return cuop;
	}
}
