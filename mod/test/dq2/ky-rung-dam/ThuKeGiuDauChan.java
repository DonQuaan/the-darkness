package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.IntFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Kẻ Giữ Dấu Chân: chạy thử nhiều kiểu đường đi. Đứng lì, lắc qua lắc lại, vòng quá nhỏ thì đâm vào bóng; đường uốn rộng trong vòng lá thì không. */
public class ThuKeGiuDauChan {
	private static final double DI = 0.2158, CHAY = 0.2806;
	private static JsonObject so;

	private static double so(String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static List<double[]> di(int n, IntFunction<double[]> f) {
		List<double[]> ra = new ArrayList<>();
		for (int i = 0; i < n; i++) ra.add(f.apply(i));
		return ra;
	}

	/** Số bóng đâm trúng chủ khi đi hết đường này. */
	private static int dam(List<double[]> duong, int tre) {
		int ra = 0;
		for (int g = 0; g < MdKyRungDamKeGiuDauChan.SO_BONG; g++) for (int n = 1; n <= duong.size(); n++) {
			int o = MdKyRungDamKeGiuDauChan.cho(n, g, tre);
			if (o >= 0 && MdKyRungDamKeGiuDauChan.dam(duong.get(n - 1), duong.get(o))) {
				ra++;
				break;
			}
		}
		return ra;
	}

	private static double[] tron(double r, double quang) {
		return new double[] {Math.cos(quang / r) * r, Math.sin(quang / r) * r, 64};
	}

	/** Quãng ngắn nhất từ cuối đường tới chỗ yên. */
	private static double toiYen(double x, double z, List<double[][]> dai, double rong) {
		for (double r = 0; r < 20; r += 0.2) for (int i = 0; i < 48; i++)
			if (!MdKyRungDamKeGiuDauChan.trung(x + Math.cos(i * Math.PI / 24) * r, z + Math.sin(i * Math.PI / 24) * r, dai, rong)) return r;
		return 99;
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_rung_dam_ke_giu_dau_chan");
		so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt(), nho = MdKyRungDamKeGiuDauChan.DAI_MOI_NGUOI;
		Random rd = new Random(11);
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int tre = (int) so("tre", muc), lau = (int) so("lau", muc), chot = (int) so("chot", muc), khoa = MdKyRungDamKeGiuDauChan.khoa(tre, lau);
			double vong = so("vong", muc), rong = so("rong", muc);

			Kiem.dung(muc + ": dung li thi ca hai bong dam trung", dam(di(khoa, i -> new double[] {3, 0, 64}), tre) == 2, tre);
			Kiem.dung(muc + ": lac qua lac lai hai khoi van trung", dam(di(khoa, i -> new double[] {3 + Math.abs((i * DI) % 4 - 2), 0, 64}), tre) > 0, 2);
			double nhoXiu = DI * tre / (2 * Math.PI);
			Kiem.dung(muc + ": vong nho dung bang quang tre thi dam vao bong", dam(di(khoa, i -> tron(nhoXiu, i * DI)), tre) == 2, nhoXiu);
			for (double toc : new double[] {DI, CHAY}) {
				List<double[]> d = di(khoa, i -> tron(vong * 0.75, i * toc));
				Kiem.dung(muc + ": luon rong trong vong la voi toc " + toc + " thi khong bong nao cham", dam(d, tre) == 0, vong * 0.75);
				List<double[][]> dai = MdKyRungDamKeGiuDauChan.gon(d, nho);
				double[] c = d.getLast();
				Kiem.dung(muc + ": dung yen tren duong cu thi trung, buoc vao giua vong thi yen", MdKyRungDamKeGiuDauChan.trung(c[0], c[1], dai, rong) && !MdKyRungDamKeGiuDauChan.trung(c[0] * 0.5, c[1] * 0.5, dai, rong), dai.size() + " dai");
			}

			// đường đi lộn xộn kiểu nào trong vòng lá cũng ra khỏi vệt kịp bằng đi bộ
			double te = 0;
			int nhieu = 0;
			for (int lan = 0; lan < 300; lan++) {
				double[] o = {rd.nextDouble() * 6 - 3, rd.nextDouble() * 6 - 3, rd.nextDouble() * 6.28};
				double gat = rd.nextDouble() * 1.2, bk = lan % 2 == 0 ? vong : 4;
				List<double[]> d = di(khoa, i -> {
					o[2] += (rd.nextDouble() - 0.5) * gat;
					double x = o[0] + Math.cos(o[2]) * CHAY, z = o[1] + Math.sin(o[2]) * CHAY;
					if (Math.hypot(x, z) > bk) o[2] += 2;
					else {
						o[0] = x;
						o[1] = z;
					}
					return new double[] {o[0], o[1], 64};
				});
				List<double[][]> dai = MdKyRungDamKeGiuDauChan.gon(d, nho);
				nhieu = Math.max(nhieu, dai.size());
				te = Math.max(te, toiYen(o[0], o[1], dai, rong));
			}
			Kiem.dung(muc + ": 300 duong lon xon, di bo ra cho chua giam kip", te / DI < chot - 8, te / DI + " tick, chot " + chot);
			// chặn trên cho mọi đường: diện tích vệt không phủ nổi hình tròn bán kính này, dù vừa chạy vừa nhảy suốt
			double tren = Math.sqrt((2 * rong * 0.36 * khoa + Math.PI * rong * rong) / Math.PI);
			Kiem.dung(muc + ": duong xau nhat co the van chay kip", tren / CHAY < chot, tren / CHAY + " tick");
			Kiem.dung(muc + ": so dai khong qua muc, ca doi duoi 120 vet", nhieu <= nho && nho * MdKyRungDamKeGiuDauChan.NGUOI_NHIEU_NHAT + 4 * MdKyRungDamKeGiuDauChan.NGUOI_NHIEU_NHAT < 120, nhieu);

			int tong = MdKyRungDamKeGiuDauChan.tong(tre, lau, chot);
			Kiem.dung(muc + ": dai 8 toi 14 giay, bao du truoc bong va truoc luc no", tong >= 160 && tong <= 280 && tre >= bao && chot >= 24, tong / 20.0);
			Kiem.dung(muc + ": bong thu hai kip di mot quang", lau - tre >= 40, lau - tre);
			// người đứng cách boss 24 khối lúc rừng bắt đầu nhớ vẫn chạy kịp vào vòng
			Kiem.dung(muc + ": vong la cho du lau de chay vao tu 24 khoi", (24 - vong) / CHAY < MdKyRungDamKeGiuDauChan.choVong(tre), (24 - vong) / CHAY);

			// một mình: chạy ngang sát thân boss một lượt sớm thì bóng thứ nhất lẫn con đường cũ đều xuyên qua
			double than = 0.75 + 0.8;
			List<double[]> quaNgang = di(khoa, i -> new double[] {-7 + i * CHAY, 1, 64});
			int vao = 0;
			for (int g = 0; g < MdKyRungDamKeGiuDauChan.SO_BONG; g++) if (MdKyRungDamKeGiuDauChan.xuyen(quaNgang.subList(0, Math.max(1, MdKyRungDamKeGiuDauChan.cho(khoa, g, tre) + 1)), 0, 0, than)) vao++;
			Kiem.dung(muc + ": mot minh chay mot luot som qua boss la du de no dung sung", vao + 1 >= MdKyRungDamKeGiuDauChan.can(1), vao + " bong va con duong");
		}

		// hình khớp đòn: mọi điểm trên đường gọn cách đường thật không quá sai số nhỏ khi đường đơn giản; dịch chuyển không bị nối vệt
		List<double[]> gay = new ArrayList<>(di(30, i -> new double[] {i * 0.2, 0, 64}));
		gay.addAll(di(30, i -> new double[] {i * 0.2, 12, 64}));
		List<double[][]> g = MdKyRungDamKeGiuDauChan.gon(gay, 14);
		Kiem.dung("dich chuyen thi vet dut lam hai, giua khong co gi", g.size() == 2 && !MdKyRungDamKeGiuDauChan.trung(3, 6, g, 1.4) && MdKyRungDamKeGiuDauChan.trung(3, 0.5, g, 1.4) && MdKyRungDamKeGiuDauChan.trung(3, 12.5, g, 1.4), g.size());
		List<double[][]> goc = MdKyRungDamKeGiuDauChan.gon(di(60, i -> i < 30 ? new double[] {i * 0.2, 0, 64} : new double[] {5.8, (i - 29) * 0.2, 64}), 14);
		Kiem.dung("duong gap khuc giu dung goc", goc.size() == 2 && MdKyRungDamKeGiuDauChan.trung(5.8, 0, goc, 1) && !MdKyRungDamKeGiuDauChan.trung(3, 3, goc, 1), goc.size());
		Kiem.dung("dich chuyen lien tuc van khong qua so dai", MdKyRungDamKeGiuDauChan.gon(di(100, i -> new double[] {i * 5, 0, 64}), 14).size() == 14, 14);
		List<double[][]> khong = MdKyRungDamKeGiuDauChan.gon(List.of(), 14), mot = MdKyRungDamKeGiuDauChan.gon(List.of(new double[] {1, 2, 64}), 14);
		Kiem.dung("duong rong thi khong co dai, mot diem thi mot dai va chi trung quanh diem ay", khong.isEmpty() && !MdKyRungDamKeGiuDauChan.trung(0, 0, khong, 1.4)
			&& mot.size() == 1 && MdKyRungDamKeGiuDauChan.trung(1, 2, mot, 1.2) && !MdKyRungDamKeGiuDauChan.trung(1, 3.2, mot, 1.2), mot.size());
		// đứng thẳng hàng ngoài đầu đoạn mà trúng thì dưới chân phải có dải
		List<double[][]> thang = MdKyRungDamKeGiuDauChan.gon(di(20, i -> new double[] {i * 0.25, 0, 64}), 14);
		for (double rong : new double[] {so("rong", "tu"), so("rong", "mac"), so("rong", "den")}) {
			double xaNhat = 0;
			for (double x = 0; x < 3; x += 0.01) if (MdKyRungDamKeGiuDauChan.trung(4.75 + x, 0, thang, rong)) xaNhat = x;
			Kiem.dung("rong " + rong + ": dai ve trum het vung no o hai dau", xaNhat > 0.5 && xaNhat <= MdKyRungDamKeGiuDauChan.tho(rong), xaNhat);
		}
		Kiem.dung("dung canh boss tu dau roi di ra thi chua tinh la xuyen", !MdKyRungDamKeGiuDauChan.xuyen(di(60, i -> new double[] {i * 0.2, 0, 64}), 0, 0, 1.5), "mot chieu");
		Kiem.dung("so lan can theo so nguoi", MdKyRungDamKeGiuDauChan.can(1) == 2 && MdKyRungDamKeGiuDauChan.can(3) == 3 && MdKyRungDamKeGiuDauChan.can(6) == 4, "2/3/4");
		for (String k : new String[] {"sculk", "yellow_concrete", "light_blue_concrete", "pink_concrete", "lime_concrete", "orange_concrete", "white_concrete"}) Kiem.dung("co khoi " + k, BuiltInRegistries.BLOCK.containsKey(Identifier.withDefaultNamespace(k)), k);
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Chân\",\"st\":13}").getAsJsonObject(), He.cua("tich"));
		boolean du = l.st == 13 && l.bao >= 30;
		for (String k : new String[] {"tre", "lau", "chot", "vong", "rong", "mau_boss"}) du &= l.p.co(k);
		Kiem.dung("tep khai du moi tham so chieu can", du, l.bao);
		Kiem.xong();
	}
}
