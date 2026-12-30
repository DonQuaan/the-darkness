package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;

/** Sóng khép: đứng trên sàn thì bị quét ở mọi chỗ trong vành, nhảy đúng lúc thì thoát, nhảy sớm hay muộn thì trúng, ở mọi mức tham số. */
public class ThuSongKhep {
	private static final String[] MUC = {"tu", "mac", "den"};

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "song_khep");

		Kiem.dung("chua het bao thi chua co vanh", MdSongKhep.vanh(-1, 16, 0.5) < 0, MdSongKhep.vanh(-1, 16, 0.5));
		Kiem.dung("vanh sinh o ria", MdSongKhep.vanh(0, 16, 0.5) == 16, MdSongKhep.vanh(0, 16, 0.5));
		Kiem.dung("vanh chay vao trong", MdSongKhep.vanh(10, 16, 0.5) == 11, MdSongKhep.vanh(10, 16, 0.5));
		Kiem.dung("toi ban kinh 1 thi tan", MdSongKhep.vanh(30, 16, 0.5) < 0 && MdSongKhep.vanh(29, 16, 0.5) == 1.5, MdSongKhep.vanh(30, 16, 0.5));
		Kiem.dung("sat vanh thi trung", MdSongKhep.trung(8.59, 0, 8) && MdSongKhep.trung(7.41, 0, 8), 8);
		Kiem.dung("cach vanh 0,6 thi yen", !MdSongKhep.trung(8.61, 0, 8) && !MdSongKhep.trung(7.39, 0, 8), 8);
		Kiem.dung("chan duoi 0,7 thi trung", MdSongKhep.trung(8, 0.69, 8), 0.69);
		Kiem.dung("chan tu 0,7 thi yen", !MdSongKhep.trung(8, 0.7, 8), 0.7);
		Kiem.dung("vanh da tan thi yen", !MdSongKhep.trung(0, 0, -1), -1);

		for (String mucTam : MUC) {
			for (String mucToc : MUC) {
				double tam = so(khai, "tam", mucTam), toc = so(khai, "toc", mucToc);
				String ten = "tam " + tam + ", toc " + toc;
				boolean dungYen = true, ngoai = true, som = true, muon = true, chayRa = true;
				int itNhat = 99;
				for (double xa = 1.5; xa <= tam; xa += 0.1) {
					int toi = toi(xa, tam, toc);
					if (toi < 0) {
						dungYen = false;
						continue;
					}
					int thoat = 0;
					for (int bam = toi - 14; bam <= toi + 2; bam++) if (!trungKhiNhay(xa, tam, toc, bam)) thoat++;
					itNhat = Math.min(itNhat, thoat);
					som &= trungKhiNhay(xa, tam, toc, toi - 20);
					muon &= trungKhiNhay(xa, tam, toc, toi);
					chayRa &= trungKhiChayRa(xa, tam, toc);
				}
				for (double xa = tam + 0.65; xa < tam + 8; xa += 0.5) ngoai &= toi(xa, tam, toc) < 0;
				Kiem.dung(ten + ": dung tren san thi trung", dungYen, dungYen);
				Kiem.dung(ten + ": chay nguoc ra khong lot qua giua hai tick", chayRa, chayRa);
				Kiem.dung(ten + ": nhay dung luc thi thoat, du rong tay", itNhat >= 4, itNhat);
				Kiem.dung(ten + ": nhay qua som thi trung", som, som);
				Kiem.dung(ten + ": nhay khi vanh da toi thi trung", muon, muon);
				Kiem.dung(ten + ": dung ngoai ria thi yen", ngoai, ngoai);
				Kiem.dung(ten + ": dung giua tam thi yen", toi(0.3, tam, toc) < 0, tam);
			}
		}

		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":9,\"so\":{\"tam\":12,\"toc\":0.6}}").getAsJsonObject(), He.cua("tro"));
		Kiem.dung("luot chieu doc dung", l.st == 9 && l.p.so("tam") == 12 && l.p.so("toc") == 0.6 && l.bao >= 24, l.bao);
		Kiem.xong();
	}

	private static double so(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	/** Tick đầu tiên vành quét trúng người đứng trên sàn cách tâm xa khối; -1 nếu không bao giờ. */
	private static int toi(double xa, double tam, double toc) {
		for (int k = 0; k < 200; k++) if (MdSongKhep.trung(xa, 0, MdSongKhep.vanh(k, tam, toc))) return k;
		return -1;
	}

	/** Người chạy nước rút (0,2806 khối mỗi tick) từ chỗ cách tâm xa khối ra phía rìa, chân trên sàn, có bị vành quét không. */
	private static boolean trungKhiChayRa(double xa, double tam, double toc) {
		for (int k = 0; k < 200; k++) if (MdSongKhep.trung(xa + 0.2806 * k, 0, MdSongKhep.vanh(k, tam, toc))) return true;
		return false;
	}

	/** Người đứng cách tâm xa khối, bắt đầu một cú nhảy thường ở tick bam, có bị vành quét không. */
	private static boolean trungKhiNhay(double xa, double tam, double toc, int bam) {
		for (int k = 0; k < 200; k++) if (MdSongKhep.trung(xa, doCao(k - bam), MdSongKhep.vanh(k, tam, toc))) return true;
		return false;
	}

	/** Độ cao chân sau n tick kể từ lúc bật nhảy (vận tốc đầu 0,42, trọng lực của game). */
	private static double doCao(int n) {
		double y = 0, v = 0.42;
		for (int i = 0; i < n; i++) {
			y = Math.max(0, y + v);
			if (y == 0) return 0;
			v = (v - 0.08) * 0.98;
		}
		return y;
	}
}
