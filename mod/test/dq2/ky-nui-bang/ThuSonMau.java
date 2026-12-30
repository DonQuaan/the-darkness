package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.Arrays;

/** Tuyết lở: đứng dải khuất sau đá thì yên, đứng trước, bên cạnh hay quá xa đá thì trúng; đi bộ kịp tới chỗ khuất, kể cả khi đã mất một tảng. */
public class ThuSonMau {
	private static final double DI_BO = 0.2158, CHAY = 0.2806;

	private static double so(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	/** Quãng đi ngắn nhất từ (x, z) tới một chỗ khuất, đo bằng khoảng cách tới hình chữ nhật khuất của từng tảng. */
	private static double toiKhuat(double x, double z, double[][] da, int[] ben, double hx, double hz, double che) {
		double ra = 99;
		for (int k = 0; k < da.length; k++) {
			if (ben[k] <= 0) continue;
			double dx = x - da[k][0], dz = z - da[k][1], d = dx * hx + dz * hz, n = Math.abs(dx * hz - dz * hx);
			ra = Math.min(ra, Math.hypot(Math.max(0, Math.max(-d, d - MdKyNuiBangSonMau.DAI_KHUAT)), Math.max(0, n - che)));
		}
		return ra;
	}

	private static double xaNhat(double[][] da, int[] ben, double hx, double hz, double che, double r) {
		double ra = 0;
		for (double x = -r; x <= r; x += 0.5) for (double z = -r; z <= r; z += 0.5) if (Math.hypot(x, z) <= r) ra = Math.max(ra, toiKhuat(x, z, da, ben, hx, hz, che));
		return ra;
	}

	/** Tick sớm nhất tuyết quét tới mà người ấy chạy chưa kịp vào dải khuất hay ra khỏi vệt báo; trả số tick thiếu nhiều nhất trong cả vệt. */
	private static double thieu(double[][] da, int[] ben, double hx, double hz, double che, int bao) {
		double ra = -99;
		for (double x = -34; x <= 34; x++) for (double z = -34; z <= 34; z++) {
			if (!MdKyNuiBangSonMau.trongVet(x, z, hx, hz)) continue;
			double d = MdKyNuiBangSonMau.doc(x, z, hx, hz), ngang = Math.abs(x * hz - z * hx);
			double ngoai = Math.min(MdKyNuiBangSonMau.NGANG - ngang, Math.min(d - MdKyNuiBangSonMau.TU, MdKyNuiBangSonMau.TOI - d));
			double toi = bao + (d - MdKyNuiBangSonMau.TU) / MdKyNuiBangSonMau.TOC;
			ra = Math.max(ra, Math.min(ngoai, toiKhuat(x, z, da, ben, hx, hz, che)) / CHAY - toi);
		}
		return ra;
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_nui_bang_son_mau");
		int bao = khai.get("bao").getAsInt();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			double che = so(khai, "che", muc), xaDa = so(khai, "xa_da", muc);
			int nhip = (int) so(khai, "nhip", muc), n = (int) so(khai, "da", muc);
			boolean sau = true, truoc = true, canh = true, xa = true, vo = true;
			double lauDau = 0, lauSau = 0, thieu = -99;
			for (double goc = 0; goc < Math.PI * 2; goc += 0.3) {
				double[][] da = new double[n][];
				for (int k = 0; k < n; k++) da[k] = MdKyNuiBangSonMau.choVong(k, n, goc, xaDa);
				int[] ben = new int[n];
				Arrays.fill(ben, MdKyNuiBangSonMau.BEN_DA);
				for (int s = 0; s < 3; s++) {
					double[] c = MdKyNuiBangSonMau.choVong(s, 3, goc + 0.5, 1);
					double hx = -c[0], hz = -c[1];
					double[][] mot = {da[0]}; // một tảng đứng riêng để tảng khác không che hộ
					int[] nguyen = {2};
					sau &= MdKyNuiBangSonMau.nup(da[0][0] + hx * 2, da[0][1] + hz * 2, mot, nguyen, hx, hz, che) == 0
						&& MdKyNuiBangSonMau.nup(da[0][0] + hx * 4.5 - hz * che, da[0][1] + hz * 4.5 + hx * che, mot, nguyen, hx, hz, che) == 0;
					truoc &= MdKyNuiBangSonMau.nup(da[0][0] - hx * 1.5, da[0][1] - hz * 1.5, mot, nguyen, hx, hz, che) == -1;
					canh &= MdKyNuiBangSonMau.nup(da[0][0] + hx * 2 - hz * (che + 0.6), da[0][1] + hz * 2 + hx * (che + 0.6), mot, nguyen, hx, hz, che) == -1;
					xa &= MdKyNuiBangSonMau.nup(da[0][0] + hx * 6, da[0][1] + hz * 6, mot, nguyen, hx, hz, che) == -1;
					vo &= MdKyNuiBangSonMau.nup(da[0][0] + hx * 2, da[0][1] + hz * 2, mot, new int[] {0}, hx, hz, che) == -1;
					thieu = Math.max(thieu, thieu(da, ben, hx, hz, che, bao - MdKyNuiBangSonMau.DUNG_XONG));
					lauDau = Math.max(lauDau, xaNhat(da, ben, hx, hz, che, 8));
					for (int mat = 0; mat < n; mat++) {
						int[] con = ben.clone();
						con[mat] = 0;
						lauSau = Math.max(lauSau, xaNhat(da, con, hx, hz, che, 10));
					}
				}
			}
			Kiem.dung(muc + ": sau da thi yen", sau, che);
			Kiem.dung(muc + ": truoc mat da thi trung", truoc, che);
			Kiem.dung(muc + ": lech sang canh da thi trung", canh, che + 0.6);
			Kiem.dung(muc + ": qua dai khuat thi trung", xa, 6);
			Kiem.dung(muc + ": da vo roi thi khong con che", vo, 0);
			int kip = bao - MdKyNuiBangSonMau.DUNG_XONG;
			Kiem.dung(muc + ": dot dau di bo kip tu 8 khoi quanh ba", lauDau / DI_BO <= kip, lauDau / DI_BO + " tick, co " + kip);
			Kiem.dung(muc + ": dot sau mat mot tang van di bo kip", lauSau / DI_BO <= nhip, lauSau / DI_BO + " tick, co " + nhip);
			Kiem.dung(muc + ": dung dau trong vet bao cung chay kip vao cho khuat hoac ra ngoai vet", thieu <= 0, thieu);
			double xaCoc = so(khai, "xa_coc", muc), ben = so(khai, "ben", muc);
			double gay = (2 * xaCoc * Math.sin(Math.PI / 3) - 3) / CHAY + (ben - 1) * 13;
			// cọc trước gãy ở tick cuối thì tuyết trút vào bà rồi mới tới đợt kế: cả quãng ấy đều chạy được vì cọc kế đã sáng xanh từ trước
			int quang = MdKyNuiBangSonMau.BAY + 1 + nhip;
			if (!muc.equals("den")) Kiem.dung(muc + ": mot minh gay coc nay roi chay sang coc ke van kip", gay <= quang, gay + " tick, co " + quang);
			else Kiem.dung(muc + ": mot minh gay coc dau, nup dot hai, van kip gay coc cuoi", gay <= quang + nhip + MdKyNuiBangSonMau.lauLo(), gay + " tick, co " + (quang + nhip + MdKyNuiBangSonMau.lauLo()));
			int tong = MdKyNuiBangSonMau.tong(bao, nhip), it = 3 * MdKyNuiBangSonMau.lauLo() + bao + 2 * nhip;
			Kiem.dung(muc + ": dai 8 toi 14 giay", it >= 160 && tong <= 280, it + " toi " + tong + " tick");
		}
		Kiem.dung("mat tuyet quet tu dau toi cuoi san", MdKyNuiBangSonMau.matTuyet(0) == MdKyNuiBangSonMau.TU && MdKyNuiBangSonMau.matTuyet(MdKyNuiBangSonMau.lauLo()) == MdKyNuiBangSonMau.TOI, MdKyNuiBangSonMau.lauLo());
		Kiem.dung("tuyet chua toi thi chua xet, toi roi thi xet", !MdKyNuiBangSonMau.toi(0, -2) && MdKyNuiBangSonMau.toi(0, 0.4) && !MdKyNuiBangSonMau.toi(25, MdKyNuiBangSonMau.TOI), 0);
		Kiem.dung("ngoai vet bao thi tuyet khong toi", MdKyNuiBangSonMau.trongVet(10, -20, 1, 0) && !MdKyNuiBangSonMau.trongVet(0, 25, 1, 0) && !MdKyNuiBangSonMau.trongVet(-25, 0, 1, 0) && !MdKyNuiBangSonMau.trongVet(25, 0, 1, 0), MdKyNuiBangSonMau.NGANG);
		int[] m = MdKyNuiBangSonMau.mon(new int[] {2, 1, 2, 0}, new boolean[] {true, true, false, false});
		Kiem.dung("da che nguoi thi mon, da khong che thi nguyen", Arrays.equals(m, new int[] {1, 0, 2, 0}), Arrays.toString(m));
		int[] cuoi = MdKyNuiBangSonMau.mon(new int[] {1, 1, 0, 1}, new boolean[] {true, true, false, true});
		Kiem.dung("ca doi nup het moi tang thi van con dung mot tang", Arrays.stream(cuoi).sum() == 1, Arrays.toString(cuoi));
		boolean du = true;
		java.util.Set<String> khac = new java.util.HashSet<>();
		for (int i = 0; i < 6; i++) {
			int[] t = MdKyNuiBangSonMau.thuTu(i);
			khac.add(Arrays.toString(t));
			int[] x = t.clone();
			Arrays.sort(x);
			du &= Arrays.equals(x, new int[] {0, 1, 2});
		}
		Kiem.dung("moi suon lo dung mot lan, du sau thu tu", du && khac.size() == 6, khac);
		Kiem.dung("gay luc nui am thi dau gap doi", MdKyNuiBangSonMau.heSo(MdKyNuiBangSonMau.AM) == 2 && MdKyNuiBangSonMau.heSo(MdKyNuiBangSonMau.AM + 1) == 1, 2);
		Kiem.dung("di dong thi coc lau gay hon", MdKyNuiBangSonMau.suc(1) == 1 && MdKyNuiBangSonMau.suc(4) < 0.5 && MdKyNuiBangSonMau.suc(0) == 1, MdKyNuiBangSonMau.suc(4));
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Tuyết\",\"st\":13,\"so\":{\"che\":9}}").getAsJsonObject(), He.cua("suong"));
		Kiem.dung("luot chieu doc dung, so qua tay bi ep", l.st == 13 && l.p.so("che") == 2 && l.bao == bao && l.phep, l.p.so("che"));
		Kiem.xong();
	}
}
