package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;

/** Ngụm Nước Sau Cùng: nóng, uống, vòng suối, vòng trào; và chạy thử cả chiêu với một người liều, một người thận trọng, một người đứng im. */
public class ThuChuSuoi {
	/** Lội nước chậm và chạy trên cạn, khối mỗi tick. */
	private static final double LOI = 0.14, CHAY = 0.24;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_sa_mac_chu_suoi"), so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt();
		nongVaUong();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int nhip = (int) lay(so, "nhip", muc);
			double nong = lay(so, "nong", muc), nuoc = lay(so, "nuoc", muc), rong = lay(so, "rong", muc), trao = lay(so, "trao", muc);
			int dai = bao + MdKySaMacChuSuoi.DOT * nhip + MdKySaMacChuSuoi.KET + 1;
			Kiem.dung(muc + ": ca chieu 8 toi 14 giay", dai >= 160 && dai <= 280, dai);
			for (double phan : new double[] {0, 0.3, 1}) {
				double r = MdKySaMacChuSuoi.rongSuoi(phan, rong), n = MdKySaMacChuSuoi.rongTrao(phan, trao);
				Kiem.dung(muc + ": suoi con " + phan + ", trong vong thi hoi toi, buoc ra thi yen", MdKySaMacChuSuoi.trung(r * 0.7, r * 0.7, r) && !MdKySaMacChuSuoi.trung(0, r + 0.1, r), r);
				Kiem.dung(muc + ": nuoc trao trung trong vong, ngoai vong thi yen", MdKySaMacChuSuoi.trung(n - 0.1, 0, n) && !MdKySaMacChuSuoi.trung(n * 0.8, n * 0.8, n), n);
			}
			Kiem.dung(muc + ": tu giua suoi van loi kip ra", rong / LOI <= MdKySaMacChuSuoi.KHOA, rong / LOI);
			Kiem.dung(muc + ": sat than boss (2,3 khoi) van loi kip khoi vong trao rong nhat", (trao - 2.3) / LOI <= MdKySaMacChuSuoi.KET, (trao - 2.3) / LOI);
			for (int dong : new int[] {4, 8}) for (double toc : new double[] {LOI, CHAY}) {
				double[] doi = chay(nhip, nong, MdKySaMacChuSuoi.sucNuoc(nuoc, dong) / dong, rong, toc, 1);
				Kiem.dung(muc + ", toc " + toc + ": doi " + dong + " nguoi chia deu nuoc thi suoi can (o muc den it nhat boss cung hut hoi)", doi[0] <= (muc.equals("den") ? MdKySaMacChuSuoi.HUT_HOI : 0) && doi[1] == 0 && doi[2] == 0, "nuoc " + doi[0] + ", dot " + doi[3]);
			}
			for (double toc : new double[] {LOI, CHAY}) {
				double[] lieu = chay(nhip, nong, nuoc, rong, toc, 1), can = chay(nhip, nong, nuoc, rong, toc, 0);
				Kiem.dung(muc + ", toc " + toc + ": mot minh cho do ruc moi uong thi can suoi, khong trung don nao", lieu[0] <= 0 && lieu[1] == 0 && lieu[2] == 0, "nuoc " + lieu[0] + ", chay " + lieu[1] + ", hoi " + lieu[2] + ", dot " + lieu[3]);
				Kiem.dung(muc + ", toc " + toc + ": uong som tung chut thi song yen nhung suoi con nuoc", can[0] > 0 && can[0] < 1 && can[1] == 0 && can[2] == 0, "nuoc " + can[0]);
			}
			double[] im = chay(nhip, nong, nuoc, rong, 0, 0);
			Kiem.dung(muc + ": dung ngoai khong uong thi boc chay, suoi day", im[0] == 1 && im[1] >= 1 && im[1] <= 3, im[1]);
			double[] ngam = chay(nhip, nong, nuoc, rong, 0, 2);
			Kiem.dung(muc + ": ngam lien trong suoi thi trung moi dot hoi, suoi gan nhu khong can", ngam[2] == MdKySaMacChuSuoi.DOT && ngam[0] > 0.9, ngam[2] + " dot, con " + ngam[0]);
		}
		int thang = 0, tong = 0, dinh = 0;
		double nhieu = 0;
		for (String n : new String[] {"tu", "den"}) for (String g : new String[] {"tu", "den"}) for (String w : new String[] {"tu", "den"}) for (String r : new String[] {"tu", "den"}) for (double toc : new double[] {LOI, CHAY}) {
			double[] k = chay((int) lay(so, "nhip", n), lay(so, "nong", g), lay(so, "nuoc", w), lay(so, "rong", r), toc, 1);
			tong++;
			if (k[0] <= 0) thang++;
			nhieu = Math.max(nhieu, k[0]);
			dinh += (int) (k[1] + k[2]);
		}
		Kiem.dung("moi cach ghep tham so: nguoi lieu khong trung don, suoi con nhieu nhat du de boss hut hoi", dinh == 0 && nhieu <= MdKySaMacChuSuoi.HUT_HOI, thang + "/" + tong + " luot can han, con nhieu nhat " + nhieu);
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Cuối\",\"st\":13,\"so\":{}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("tep khai doc duoc, bao tu 30", l.bao >= 30 && l.p.nguyen("nhip") == 46 && l.p.so("nuoc") == 180, l.bao);
		Kiem.dung("chu ky cua dung con", "sa_mac_chu_suoi".equals(khai.get("rieng").getAsString()), khai.get("rieng"));
		Kiem.xong();
	}

	private static double lay(JsonObject so, String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static void nongVaUong() {
		MdKySaMacChuSuoi.Nong nho = new MdKySaMacChuSuoi.Nong(), lon = new MdKySaMacChuSuoi.Nong(), chay = new MdKySaMacChuSuoi.Nong();
		double a = uongHet(nho, 50), b = uongHet(lon, 80);
		Kiem.gan("chua do ruc thi uong mot duoc mot", a, 50, 1e-6);
		Kiem.gan("do ruc thi ca lan uong rut gap doi, ke ca khi da nguoi xuong duoi nguong", b, 160, 1e-6);
		Kiem.dung("het nong thi dung trong suoi khong rut them nuoc", nho.nhiet == 0 && nho.buoc(true, 1) == 0, nho.nhiet);
		int lan = 0;
		for (int i = 0; i < 100; i++) {
			chay.buoc(false, 1);
			if (chay.bocChay()) lan++;
		}
		Kiem.dung("du 100 thi boc chay dung mot lan roi ve 40", lan == 1 && chay.nhiet == MdKySaMacChuSuoi.SAU_CHAY, chay.nhiet);
		Kiem.dung("dong nguoi thi suoi sau hon nhung moi nguoi nhe hon", MdKySaMacChuSuoi.sucNuoc(200, 0) == 200 && MdKySaMacChuSuoi.sucNuoc(200, 4) > 200 && MdKySaMacChuSuoi.sucNuoc(200, 4) < 800 && MdKySaMacChuSuoi.sucNuoc(200, 40) == MdKySaMacChuSuoi.sucNuoc(200, 8), MdKySaMacChuSuoi.sucNuoc(200, 4));
		Kiem.dung("boss lon khi suoi day, nho khi suoi can", MdKySaMacChuSuoi.coBoss(1, 1.15) == 1.15 && MdKySaMacChuSuoi.coBoss(0, 1.15) < 0.6, MdKySaMacChuSuoi.coBoss(0, 1.15));
		Kiem.dung("boss kho quat lon lai dan, xong truoc khi no day", MdKySaMacChuSuoi.coHoi(0.55, 0) == 0.55 && MdKySaMacChuSuoi.coHoi(0.55, 25) > 0.7 && MdKySaMacChuSuoi.coHoi(0.55, 25) < 0.8 && MdKySaMacChuSuoi.coHoi(0.55, 999) == 1 && MdKySaMacChuSuoi.HOI_CO < MdKySaMacChuSuoi.tickGuc(0), MdKySaMacChuSuoi.coHoi(0.55, 25));
		Kiem.dung("nam vach nuoc roi dan", MdKySaMacChuSuoi.vach(1) == 5 && MdKySaMacChuSuoi.vach(0.41) == 3 && MdKySaMacChuSuoi.vach(0) == 0, MdKySaMacChuSuoi.vach(0.41));
		Kiem.dung("can som thi nam lau, co tran", MdKySaMacChuSuoi.tickGuc(2) > MdKySaMacChuSuoi.tickGuc(0) && MdKySaMacChuSuoi.tickGuc(9) == 120, MdKySaMacChuSuoi.tickGuc(2));
	}

	private static double uongHet(MdKySaMacChuSuoi.Nong n, int nong) {
		double ra = 0;
		for (int i = 0; i < nong; i++) n.buoc(false, 1);
		for (int i = 0; i < 40; i++) ra += n.buoc(true, 1);
		return ra;
	}

	/** kieu: 0 thận trọng (cứ rảnh là uống), 1 liều (chờ thật nóng rồi mới uống), 2 ngâm luôn trong suối. Trả {phần nước còn, số lần cháy, số lần trúng hơi, đợt cạn}. */
	private static double[] chay(int nhip, double nong, double nuoc, double rong, double toc, int kieu) {
		MdKySaMacChuSuoi.Nong n = new MdKySaMacChuSuoi.Nong();
		double x = kieu == 2 ? 0 : toc == 0 ? 8 : rong + 0.5, con = nuoc;
		int chay = 0, hoi = 0;
		boolean vao = false;
		for (int k = 0; k < MdKySaMacChuSuoi.DOT * nhip; k++) {
			int m = k % nhip;
			double r = MdKySaMacChuSuoi.rongSuoi(con / nuoc, rong);
			if (toc > 0) {
				int conLai = nhip - 1 - m;
				boolean phaiRa = conLai <= Math.max(0, r + 0.3 - x) / toc + 3; // đủ giờ lội ra, dư ba tick phản xạ
				boolean kip = conLai > n.nhiet / MdKySaMacChuSuoi.HA_MOI_TICK + 2 * 0.5 / toc + 4;
				boolean them = n.nhiet + nong * (conLai + 6) >= 97; // đợi qua lần phun này thì cháy mất
				if (vao && (phaiRa || n.nhiet == 0)) vao = false;
				else if (!vao && !phaiRa && (kieu == 0 ? n.nhiet >= 10 : n.nhiet >= MdKySaMacChuSuoi.DO_RUC && (kip || them))) vao = true;
				double dich = vao ? r - 0.3 : r + 0.4;
				x += Math.clamp(dich - x, -toc, toc);
			}
			con -= n.buoc(MdKySaMacChuSuoi.trung(x, 0, r), nong);
			if (n.bocChay()) {
				chay++;
				con = Math.min(nuoc, con + nuoc * MdKySaMacChuSuoi.TRA_LAI);
			}
			if (con <= 0) return new double[] {0, chay, hoi, k / nhip + 1};
			if (m == nhip - 1 && MdKySaMacChuSuoi.trung(x, 0, MdKySaMacChuSuoi.rongSuoi(con / nuoc, rong))) hoi++;
		}
		return new double[] {con / nuoc, chay, hoi, 0};
	}
}
