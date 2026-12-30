package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;

/**
 * Bốn khuôn bọc từ mã có sẵn: đứng sai thì trúng, né đúng cách thì không, một mình né kịp trong thời gian báo, ở tham số tu, mac, den
 * của tệp khai; tên tham số trong tệp khớp với mã.
 */
public class ThuCoSan {
	private static final String[] MUC = {"tu", "mac", "den"};
	/** Đi bộ, khối mỗi tick (không tính chạy nước rút, nên là mức khắt khe). */
	private static final double DI_BO = 0.215;

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		khai("hang_no", "so", "cach", "ban_kinh", "cach_tick", "hang");
		khai("vung", "ban_kinh", "lau", "nhip", "so");
		khai("song", "tam", "toc", "so", "cach");
		khai("lao", "lan", "dai", "rong", "toc");
		hangNo();
		vung();
		song();
		lao();
		bienHangNo();
		bienVanhSong();
		bienLao();
		Kiem.xong();
	}

	/** Đứng yên ở bất cứ tầm nào trong tầm hàng (kể cả sát boss, tầm 0) đều trúng; hàng không bao giờ rỗng và không vượt trần. */
	private static void bienHangNo() {
		boolean tran = true;
		for (int so = 4; so <= 12; so++)
			for (int hang = 1; hang <= 5; hang++) tran &= MdHangNo.soO(so, hang) >= 4 && hang * MdHangNo.soO(so, hang) <= MdHangNo.TOI_DA_O;
		Kiem.dung("hang_no: moi cap so, hang deu trong tran va moi hang it nhat 4 vong", tran, MdHangNo.TOI_DA_O);
		for (String muc : MUC) {
			int so = (int) so("hang_no", "so", muc), hang = (int) so("hang_no", "hang", muc);
			double cach = so("hang_no", "cach", muc), r = so("hang_no", "ban_kinh", muc);
			StringBuilder lot = new StringBuilder();
			for (int i = 0; i * 0.1 <= cach * MdHangNo.soO(so, hang); i++)
				if (!MdHangNo.trung(i * 0.1, 0, i * 0.1, hang, so, cach, r)) lot.append(i * 0.1).append(' ');
			Kiem.dung("hang_no " + muc + ": moi tam trong tam hang, dung nguyen deu trung", lot.isEmpty(), "tam lot: " + lot);
			// sát boss là chỗ các hàng chụm nhau nhất; các đợt nổ cách nhau nên xét theo đúng nhịp, đi bộ, đợt dồn nhanh nhất
			int nhanh = (int) so("hang_no", "cach_tick", "tu");
			StringBuilder ket = new StringBuilder();
			for (double xa = 0; xa <= 3; xa += 0.25)
				if (!coDuongThoat(xa, MdHangNo.soO(so, 5), nhanh, cach, r)) ket.append(xa).append(' ');
			Kiem.dung("hang_no " + muc + ": sat boss, nam hang van di bo thoat kip tung dot", ket.isEmpty(), "tam ket: " + ket);
		}
		Kiem.dung("hang_no: tam 0 van ra goc hang huu han", Math.abs(MdHangNo.gocHang(1, 2, 0)) <= 72, MdHangNo.gocHang(1, 2, 0));
	}

	/** Đi thẳng một hướng rồi dừng ở đâu đó: có cách đi nào mà không đợt nào (trong năm hàng) nổ trúng chỗ đang đứng lúc nó nổ. */
	private static boolean coDuongThoat(double x0, int soDot, int cachTick, double cach, double r) {
		int bao = bao("hang_no");
		for (int g = 0; g < 360; g += 5) {
			for (double dung = 0.25; dung <= 20; dung += 0.25) {
				boolean yen = true;
				for (int i = 1; i <= soDot && yen; i++) {
					double di = Math.min(dung, DI_BO * (bao + (i - 1) * cachTick));
					yen = !MdHangNo.trungDot(x0 + di * Math.cos(Math.toRadians(g)), di * Math.sin(Math.toRadians(g)), x0, 5, i, cach, r);
				}
				if (yen) return true;
			}
		}
		return false;
	}

	/** Lịch vành của bài thử phải khớp lịch thật của Mau.noi: vành thứ k bắt đầu đúng ở tick k x cach. */
	private static void bienVanhSong() {
		for (int cach : new int[] {12, 16, 30}) {
			int[] dau = {-1, -1, -1};
			java.util.List<Chieu.Dien> ds = new java.util.ArrayList<>();
			int[] tick = new int[1];
			for (int k = 0; k < 3; k++) {
				int so = k;
				ds.add(t -> {
					if (t == 0) dau[so] = tick[0];
					return t < 40;
				});
			}
			Chieu.Dien noi = Mau.noi(ds, cach);
			while (noi.tick(tick[0]) && tick[0] < 500) tick[0]++;
			boolean khop = true;
			for (int k = 0; k < 3; k++) khop &= MdSong.vanh(dau[k] + 26, k, cach, 26, 0.6, 18) == 1 && MdSong.vanh(dau[k] + 25, k, cach, 26, 0.6, 18) < 0;
			Kiem.dung("song: lich vanh khop Mau.noi, cach " + cach, khop, dau[0] + " " + dau[1] + " " + dau[2]);
		}
		Kiem.dung("song: vanh chua lan thi khong trung", !MdSong.trung(0, 0, -1), -1);
	}

	/** Boss lao nhanh nhất, vệt hẹp nhất: đứng đúng mép dải vẽ, giữa hai bước của boss, vẫn phải trúng. */
	private static void bienLao() {
		double dai = so("lao", "dai", "den"), rong = so("lao", "rong", "tu"), toc = so("lao", "toc", "den");
		boolean trung = true;
		for (int i = 10; i * 0.05 <= dai; i++) trung &= MdLao.trung(i * 0.05, rong, dai, rong, toc) && MdLao.trung(i * 0.05, -rong, dai, rong, toc);
		Kiem.dung("lao: mep dai ve khong lot khe giua hai buoc", trung, toc);
	}

	private static void khai(String ma, String... ten) throws Exception {
		JsonObject k = Kho2.mot("modun", ma);
		var tao = Class.forName(k.get("lop").getAsString()).getDeclaredConstructor();
		tao.setAccessible(true);
		Kiem.dung(ma + ": lop dung khuon", tao.newInstance() instanceof MoDun, k.get("lop").getAsString());
		LuotChieu l = new LuotChieu(k, JsonParser.parseString("{\"ten\":\"Thử\"}").getAsJsonObject(), He.cua("trieu"));
		boolean du = true;
		for (String x : ten) du &= l.p.co(x);
		Kiem.dung(ma + ": du tham so, bao it nhat 24 tick", du && l.bao >= 24, l.bao);
	}

	private static double so(String ma, String ten, String muc) {
		return Kho2.mot("modun", ma).getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static int bao(String ma) {
		return Math.max(24, Kho2.mot("modun", ma).get("bao").getAsInt());
	}

	private static void hangNo() {
		double tam = DI_BO * bao("hang_no");
		for (String muc : MUC) {
			int so = (int) so("hang_no", "so", muc), hang = (int) so("hang_no", "hang", muc);
			double cach = so("hang_no", "cach", muc), r = so("hang_no", "ban_kinh", muc);
			double dai = cach * MdHangNo.soO(so, hang);
			Kiem.dung("hang_no " + muc + ": tong vong trong tran", hang * MdHangNo.soO(so, hang) <= MdHangNo.TOI_DA_O, hang * MdHangNo.soO(so, hang));
			// nhiều hàng nhất đi với từng mức bán kính: tổ hợp khó nhất boss có thể đặt
			for (int h : new int[] {hang, (int) so("hang_no", "hang", "den")}) {
				StringBuilder dungIm = new StringBuilder(), ketCung = new StringBuilder();
				for (double xa : new double[] {3, 5, 7.3, 8, 11.5, 14, 16}) {
					if (xa <= cach * MdHangNo.soO(so, h) && !MdHangNo.trung(xa, 0, xa, h, so, cach, r)) dungIm.append(xa).append(' ');
					if (!coChoNe(xa, tam, (x, z) -> MdHangNo.trung(x, z, xa, h, so, cach, r))) ketCung.append(xa).append(' ');
				}
				Kiem.dung("hang_no " + muc + " x" + h + " hang: dung nguyen thi trung", dungIm.isEmpty(), "tam lot: " + dungIm);
				Kiem.dung("hang_no " + muc + " x" + h + " hang: di bo kip toi cho yen", ketCung.isEmpty(), "tam ket: " + ketCung);
			}
			double xa = Math.min(dai, 10);
			Kiem.dung("hang_no " + muc + ": mot hang, buoc ngang thi truot", !MdHangNo.trung(xa, r + 0.75, xa, 1, so, cach, r) && !MdHangNo.trung(xa, -(r + 0.75), xa, 1, so, cach, r), r);
		}
		Kiem.dung("hang_no: hang giua ngam thang, hai ben doi xung", MdHangNo.gocHang(0, 2, 10) == 0 && MdHangNo.gocHang(1, 2, 10) == -MdHangNo.gocHang(2, 2, 10)
			&& MdHangNo.gocHang(3, 2, 10) == 2 * MdHangNo.gocHang(1, 2, 10), MdHangNo.gocHang(1, 2, 10));
	}

	private interface Trung {
		boolean o(double x, double z);
	}

	/** Có điểm nào cách chỗ đang đứng (x0, 0) không quá tam khối mà không trúng. */
	private static boolean coChoNe(double x0, double tam, Trung t) {
		for (double r = 0.5; r <= tam; r += 0.25)
			for (int g = 0; g < 360; g += 5) if (!t.o(x0 + r * Math.cos(Math.toRadians(g)), r * Math.sin(Math.toRadians(g)))) return true;
		return false;
	}

	private static void vung() {
		for (String muc : MUC) {
			double r = so("vung", "ban_kinh", muc);
			int so = (int) so("vung", "so", muc);
			Kiem.dung("vung " + muc + ": dung giua thi trung", MdVung.trung(0, 0, r, so, 0) && MdVung.trung(r, 0, r, so, 0), r);
			boolean yen = true;
			for (int dau = 0; dau < 120; dau += 15)
				for (int g = 0; g < 360; g += 5) yen &= !MdVung.trung((r + 0.75) * Math.cos(Math.toRadians(g)), (r + 0.75) * Math.sin(Math.toRadians(g)), r, so, dau);
			Kiem.dung("vung " + muc + ": buoc ra khoi vong giua theo huong nao cung yen", yen, so + " vung");
			Kiem.dung("vung " + muc + ": di bo kip ra trong luc bao", r + 0.25 < DI_BO * bao("vung"), r);
			if (so > 1) {
				double[] d = MdVung.lechBu(0, r, 40);
				Kiem.dung("vung " + muc + ": lan sang vung ben thi trung", MdVung.trung(d[0], d[1], r, so, 40), d[0]);
			}
		}
	}

	private static void song() {
		// độ cao chân theo từng tick của một cú nhảy, tính theo trọng lực của game
		double[] cao = new double[20];
		int dap = 0;
		for (double y = 0, v = 0.42; dap == 0; v = (v - 0.08) * 0.98) {
			int i = 1;
			while (i < cao.length - 1 && cao[i] != 0) i++;
			y += v;
			if (y <= 0) dap = i;
			else cao[i] = y;
		}
		for (String muc : MUC) {
			double tam = so("song", "tam", muc), toc = so("song", "toc", muc);
			int so = (int) so("song", "so", muc), cach = (int) so("song", "cach", muc), bao = bao("song");
			// cả nhịp dày nhất (ba vành cách nhau ít nhất) cũng phải nhảy kịp
			for (int[] n : new int[][] {{so, cach}, {(int) so("song", "so", "den"), (int) so("song", "cach", "tu")}}) {
				boolean dungIm = true, nhay = true;
				for (double xa = 1.5; xa <= tam; xa += 0.5) {
					int tuDo = 0;
					for (int k = 0; k < n[0]; k++) {
						int dau = -1, cuoi = -1;
						for (int i = 0; i < 300; i++) {
							if (!MdSong.trung(xa, 0, MdSong.vanh(i, k, n[1], bao, toc, tam))) continue;
							if (dau < 0) dau = i;
							cuoi = i;
						}
						dungIm &= dau >= 0;
						if (dau < 0) continue;
						int bat = tuDo; // tick bật sớm nhất: phải chạm đất sau cú trước
						while (bat < dau && !quaDuoc(cao, bat, dau, cuoi)) bat++;
						nhay &= quaDuoc(cao, bat, dau, cuoi);
						tuDo = bat + dap;
					}
				}
				Kiem.dung("song " + muc + " " + n[0] + " vanh cach " + n[1] + ": dung im thi trung tung vanh", dungIm, tam);
				Kiem.dung("song " + muc + " " + n[0] + " vanh cach " + n[1] + ": nhay dung luc thi qua het", nhay, toc);
			}
			Kiem.dung("song " + muc + ": ngoai tam lan thi yen", MdSong.vanh(bao + (int) ((tam + 3) / toc), 0, cach, bao, toc, tam) < 0
				&& !MdSong.trung(tam + 3, 0, tam), tam);
			Kiem.dung("song " + muc + ": chua het bao thi chua lan", MdSong.vanh(bao - 1, 0, cach, bao, toc, tam) < 0, bao);
		}
	}

	private static boolean quaDuoc(double[] cao, int bat, int dau, int cuoi) {
		for (int i = dau; i <= cuoi; i++) if (i - bat < 0 || i - bat >= cao.length || cao[i - bat] < MdSong.CAO_NE) return false;
		return true;
	}

	private static void lao() {
		for (String muc : MUC) {
			double dai = so("lao", "dai", muc), rong = so("lao", "rong", muc), toc = so("lao", "toc", muc);
			boolean trenVet = true, ngang = true;
			for (double x = 1; x <= dai; x += 0.25) {
				trenVet &= MdLao.trung(x, 0, dai, rong, toc) && MdLao.trung(x, rong * 0.5, dai, rong, toc);
				ngang &= !MdLao.trung(x, rong + 0.75, dai, rong, toc) && !MdLao.trung(x, -(rong + 0.75), dai, rong, toc);
			}
			Kiem.dung("lao " + muc + ": dung tren vet thi trung", trenVet, rong);
			Kiem.dung("lao " + muc + ": buoc ngang khoi vet thi truot", ngang, rong);
			Kiem.dung("lao " + muc + ": qua cuoi vet thi yen", !MdLao.trung(dai + toc + rong + 0.6, 0, dai, rong, toc), dai);
			Kiem.dung("lao " + muc + ": di bo kip ne trong luc bao", rong + 0.75 < DI_BO * bao("lao"), rong);
		}
	}
}
