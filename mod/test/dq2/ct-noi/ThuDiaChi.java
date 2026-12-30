package dq2congtrinh;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.Vung;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Phần thuần của Sổ Địa Chí: vào và rời, sổ thế giới, giới hạn tìm, mốc thưởng. */
public class ThuDiaChi {
	public static void main(String[] a) {
		vaoRoi();
		soTheGioi();
		gioiHanTim();
		moc();
		chu();
		duLieuThat();
		Kiem.xong();
	}

	/** Đi một đường qua hai công trình, chép lại những gì được báo như nhịp thật làm. */
	private static void vaoRoi() {
		Map<String, BoundingBox> ct = new LinkedHashMap<>();
		ct.put("A", new BoundingBox(0, 60, 0, 46, 77, 46));
		ct.put("B", new BoundingBox(60, 60, 0, 80, 70, 20));
		int[][] duong = {{-9, 64, 5}, {3, 64, 5}, {20, 64, 5}, {48, 64, 5}, {46, 64, 5}, {49, 64, 5}, {50, 64, 5}, {61, 64, 5}, {5, 64, 5}, {5, 90, 5}};
		List<String> bao = new ArrayList<>();
		String cu = null;
		for (int[] o : duong) {
			boolean con = cu != null && ChiMuc.conTrong(ct.get(cu), o[0], o[1], o[2]);
			String moi = con ? null : ct.entrySet().stream().filter(e -> e.getValue().isInside(o[0], o[1], o[2])).map(Map.Entry::getKey).findFirst().orElse(null);
			int v = ChiMuc.chuyen(cu, con, moi);
			if ((v & ChiMuc.RA) != 0) {
				bao.add("ra " + cu);
				cu = null;
			}
			if ((v & ChiMuc.VAO) != 0) bao.add("vao " + (cu = moi));
		}
		Kiem.dung("vao mot lan, roi mot lan, dung mep khong bao lai", bao.equals(List.of("vao A", "ra A", "vao B", "ra B", "vao A", "ra A")), bao);
		Kiem.dung("cung khoa thi khong bao lai", ChiMuc.chuyen("k", false, "k") == 0, ChiMuc.chuyen("k", false, "k"));
		Kiem.dung("khoa rieng theo goc nho nhat", ChiMuc.khoa("thapdem:mien", -12, 63, 400).equals("thapdem:mien|-12|63|400"), ChiMuc.khoa("thapdem:mien", -12, 63, 400));

		// số lần quay phải khớp cách KieuViec.doi đổi mốc: so với phép quay của chính game
		boolean khop = true;
		StringBuilder thay = new StringBuilder();
		int dai = 7, rong = 4, x = 5, z = 1;
		for (Rotation r : Rotation.values()) {
			var goc0 = new net.minecraft.core.BlockPos(0, 0, 0).rotate(r);
			var goc1 = new net.minecraft.core.BlockPos(dai - 1, 0, rong - 1).rotate(r);
			var o = new net.minecraft.core.BlockPos(x, 0, z).rotate(r);
			int gx = o.getX() - Math.min(goc0.getX(), goc1.getX()), gz = o.getZ() - Math.min(goc0.getZ(), goc1.getZ());
			double[] v = KieuViec.doi(x, z, dai, rong, ChiMuc.quay(r));
			khop &= v[0] == gx && v[1] == gz;
			thay.append(r).append('=').append(ChiMuc.quay(r)).append(' ');
		}
		Kiem.dung("bon huong quay khop phep quay cua game", khop, thay.toString().strip());
		Kiem.dung("manh khong co huong thi coi nhu khong quay", ChiMuc.quay(null) == 0, ChiMuc.quay(null));
	}

	private static void soTheGioi() {
		JsonObject noi = new JsonObject(), dau = new JsonObject();
		String m = ChiMuc.MIEN;
		Kiem.dung("noi moi duoc ghi", ChiMuc.ghiNoi(noi, "k1", "o01_1", m, 100, 70, 0, 12, "An", "id1"), noi.size());
		Kiem.dung("noi cu giu nguoi tim ra truoc", !ChiMuc.ghiNoi(noi, "k1", "o01_1", m, 100, 70, 0, 15, "Binh", "id2") && noi.getAsJsonObject("k1").get("ai").getAsString().equals("An"), noi);
		ChiMuc.ghiNoi(noi, "k2", "o01_1", m, -40, 70, 30, 13, "Binh", "id2");
		ChiMuc.ghiNoi(noi, "k3", "t02_3", m, 5, 70, 5, 13, "Binh", "id2");
		ChiMuc.ghiNoi(noi, "k4", "o01_1", "minecraft:overworld", 1, 70, 1, 13, "Binh", "id2");
		noi.addProperty("hong", 3);
		JsonObject g = ChiMuc.ganNhat(noi, m, 0, 0, Double.MAX_VALUE, "o01_1"::equals);
		Kiem.dung("gan nhat dung ma, dung chieu, bo muc hong", g != null && g.get("x").getAsInt() == -40, g);
		Kiem.dung("xa qua gioi han thi khong co", ChiMuc.ganNhat(noi, m, 0, 0, 49, "o01_1"::equals) == null, "49 khoi, noi gan nhat cach 50");
		Kiem.dung("dung gioi han thi co", ChiMuc.ganNhat(noi, m, 0, 0, 50, "o01_1"::equals) != null, "50 khoi");
		Kiem.dung("ma la thi khong co", ChiMuc.ganNhat(noi, m, 0, 0, Double.MAX_VALUE, "x99_9"::equals) == null, "null");
		boolean lan1 = ChiMuc.ghiDau(dau, "o01_1", 12, "An", "id1"), lan2 = ChiMuc.ghiDau(dau, "o01_1", 12, "Binh", "id2");
		Kiem.dung("chi mot nguoi dau tien cua server", lan1 && !lan2 && dau.getAsJsonObject("o01_1").get("ai").getAsString().equals("An"), dau);
	}

	private static void gioiHanTim() {
		Kiem.dung("lan dau tim duoc", ChiMuc.duocTim(null, 5, 20), "20 ms");
		Kiem.dung("trong 60 giay thi khong", !ChiMuc.duocTim(100, 1299, 20) && ChiMuc.duocTim(100, 1300, 20), "tu tick 100, cho toi 1300");
		Kiem.dung("server qua 25 ms thi khong", !ChiMuc.duocTim(null, 5, 25.1) && ChiMuc.duocTim(null, 5, 25), "25 duoc, 25,1 khong");
		Kiem.dung("32 chunk la hai vong o dat", ChiMuc.soVong(32, 20) == 2 && ChiMuc.soVong(20, 20) == 1 && ChiMuc.soVong(21, 20) == 2, ChiMuc.soVong(32, 20));
		UUID a = new UUID(1, 1), b = new UUID(2, 2);
		UUID ngoai = ChiMuc.nguoiHoi(List.of(new ChiMuc.Gan(a, 90, true), new ChiMuc.Gan(b, 0, false)));
		Kiem.dung("nguoi dung ngoai mien hoi vao mien thi tinh cho chinh nguoi ay", b.equals(ngoai), ngoai);
		UUID bang = ChiMuc.nguoiHoi(List.of(new ChiMuc.Gan(b, 5, false), new ChiMuc.Gan(a, 5, true)));
		Kiem.dung("gan bang nhau thi lay nguoi trong mien", a.equals(bang), bang);
		Kiem.dung("khong ai trong 128 khoi thi khong tinh cho ai", ChiMuc.nguoiHoi(List.of(new ChiMuc.Gan(a, 128.5, true))) == null && ChiMuc.nguoiHoi(List.of()) == null
			&& a.equals(ChiMuc.nguoiHoi(List.of(new ChiMuc.Gan(a, 128, true)))), "128 duoc, 128,5 khong");
	}

	private static void moc() {
		Kiem.dung("can may noi trong 21", DiaChi.can(10, 21) == 3 && DiaChi.can(25, 21) == 6 && DiaChi.can(50, 21) == 11 && DiaChi.can(75, 21) == 16 && DiaChi.can(100, 21) == 21,
			DiaChi.can(10, 21) + " " + DiaChi.can(25, 21) + " " + DiaChi.can(50, 21) + " " + DiaChi.can(75, 21) + " " + DiaChi.can(100, 21));
		Kiem.dung("vung trong khong co moc", DiaChi.soMoc(0, 0) == 0 && DiaChi.soMoc(5, 0) == 0, DiaChi.soMoc(5, 0));
		Kiem.dung("chua tim gi thi khong co moc", DiaChi.soMoc(0, 21) == 0, DiaChi.soMoc(0, 21));
		int sai = 0;
		for (int tong = 1; tong <= 60; tong++) {
			Map<Integer, Integer> nhan = new HashMap<>();
			long da = 0;
			for (int tim = 1; tim <= tong; tim++) {
				for (int hoi = 0; hoi < 3; hoi++) for (int i : DiaChi.mocMoi(da, tim, tong)) { // hỏi lại nhiều lần ở cùng một số
					if (tim * 100 < DiaChi.MOC[i] * tong || (tim - 1) * 100 >= DiaChi.MOC[i] * tong) sai++; // đúng lúc vừa đủ, không sớm không muộn
					nhan.merge(i, 1, Integer::sum);
					da = i + 1;
				}
			}
			if (nhan.size() != 5 || nhan.values().stream().anyMatch(n -> n != 1)) sai++;
			if (!DiaChi.mocMoi(da, tong, tong + 30).isEmpty() || !DiaChi.mocMoi(da, tong + 30, tong + 30).isEmpty()) sai++; // thêm công trình về sau không trao lại
		}
		Kiem.dung("vung 1 toi 60 noi: moi moc dung mot lan, dung luc", sai == 0, sai + " cho sai");
		Kiem.dung("vung mot noi: nhan ca nam moc mot luot", DiaChi.mocMoi(0, 1, 1).equals(List.of(0, 1, 2, 3, 4)), DiaChi.mocMoi(0, 1, 1));
		Kiem.dung("so moc da nhan bi hong thi khong nem loi", DiaChi.mocMoi(99, 21, 21).isEmpty() && DiaChi.mocMoi(-3, 3, 21).equals(List.of(0)), DiaChi.mocMoi(-3, 3, 21));

		Map<String, JsonObject> ct = new LinkedHashMap<>();
		ct.put("o01_1", o("{\"vung\":\"sa_mac\"}"));
		ct.put("o01_2", o("{\"vung\":\"bai_trieu\"}"));
		ct.put("o01_3", o("{\"vung\":\"sa_mac\",\"nhap\":true}"));
		ct.put("o01_4", o("{\"vung\":\"cho_la\"}"));
		ct.put("o01_5", o("{\"vung\":\"sa_mac\"}"));
		var v = DiaChi.theoVung(ct);
		Kiem.dung("chia theo vung, bo ban nhap va vung la", v.toString().equals("{bai_trieu=[o01_2], sa_mac=[o01_1, o01_5]}"), v);
	}

	private static void chu() {
		String su = "Khán đài này từng ngồi kín người. Cát lấp dần từ hàng ghế thấp nhất, và không ai đứng dậy ra về.";
		Kiem.dung("ngan roi thi giu nguyen", DiaChi.ngan(su, 150).equals(su), DiaChi.ngan(su, 150));
		Kiem.dung("dai thi dung o cuoi cau", DiaChi.ngan(su, 60).equals("Khán đài này từng ngồi kín người."), DiaChi.ngan(su, 60));
		String mot = DiaChi.ngan("Một câu rất dài không có chỗ dừng nào cả nên phải cắt ở khoảng trắng", 30);
		Kiem.dung("khong co cuoi cau thi cat o khoang trang", mot.length() <= 30 && mot.endsWith("...") && !mot.contains(" ..."), mot);
		Kiem.dung("mot chu dinh lien van khong qua dai", DiaChi.ngan("a".repeat(200), 30).length() == 30, DiaChi.ngan("a".repeat(200), 30));
	}

	/** Mọi công trình đang có: vùng thuộc 13 vùng, kiểu có tên, và có mặt đúng một lần trong sổ khi hết nháp. */
	private static void duLieuThat() {
		Kiem.moKho();
		var tat = Kho2.tatCa("congtrinh");
		List<String> hong = new ArrayList<>();
		tat.forEach((ma, o) -> {
			if (!Vung.TAT.contains(o.get("vung").getAsString()) || DiaChi.tenKieu(o.get("kieu").getAsString()).equals("phế tích") || !ma.matches("[a-z0-9_]{1,40}")) hong.add(ma);
		});
		Kiem.dung("cong trinh trong kho dung vung, dung kieu", !tat.isEmpty() && hong.isEmpty(), tat.size() + " tep, sai " + hong);
		Map<String, JsonObject> xong = new LinkedHashMap<>();
		tat.forEach((ma, o) -> {
			JsonObject c = o.deepCopy();
			c.remove("nhap");
			xong.put(ma, c);
		});
		int dem = DiaChi.theoVung(xong).values().stream().mapToInt(List::size).sum();
		Kiem.dung("het nhap thi vao so du", dem == tat.size(), dem + " tren " + tat.size());
		JsonObject nl = Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc");
		boolean quaDung = DiaChi.QUA.length == DiaChi.MOC.length && DiaChi.SO_QUA.length == DiaChi.MOC.length && nl.has("dau_dia_chi");
		for (int i = 0; i < DiaChi.QUA.length; i++) quaDung &= nl.has(DiaChi.QUA[i]) && DiaChi.SO_QUA[i] > 0;
		Kiem.dung("moi moc co mot mon qua co that", quaDung, String.join(" ", DiaChi.QUA));
		JsonObject dk = Kho2.mot("dangky", "ct-noi");
		Kiem.dung("tep dang ky neu du hai lop", dk != null && dk.getAsJsonArray("lop").size() == 2, dk);
		boolean dung = true;
		for (var l : dk.getAsJsonArray("lop")) {
			try {
				dung &= dq2nen.Khoi2.dung(l.getAsString()) instanceof dq2nen.Goi2;
			} catch (ReflectiveOperationException e) {
				dung = false;
			}
		}
		Kiem.dung("hai lop dung duoc", dung, dk.get("lop"));
	}

	private static JsonObject o(String s) {
		return JsonParser.parseString(s).getAsJsonObject();
	}
}
