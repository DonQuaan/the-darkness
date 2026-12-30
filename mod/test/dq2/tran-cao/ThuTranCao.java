package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2coche.CcHoTongXeHangCuaPhe.XeHang;
import dqchung.TranCao;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.stream.Stream;

/** Trần xây của thế giới thường lên y 1023: phần tính độ cao của ba cơ chế ngoài đồng, và dữ liệu chiều của gói trancao với hai chiều 2.0. */
public class ThuTranCao {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		xeHang();
		chuaVung();
		chieu();
		Kiem.xong();
	}

	/** Dò từ y trên một cột mà dat(i) là ô đặc. */
	private static int mat(int y, IntPredicate dat) {
		return XeHang.matTu(y, XeHang.LECH, i -> !dat.test(i) && !dat.test(i + 1), dat);
	}

	private static void xeHang() {
		int k = XeHang.LECH, khong = Integer.MIN_VALUE;
		Kiem.dung("mat duong ngang tam xe thi lay dung cho ay", mat(70, y -> y < 70) == 70, mat(70, y -> y < 70));
		Kiem.dung("duong doc: len toi mat doc, xuong toi chan doc", mat(70, y -> y < 73) == 73 && mat(70, y -> y < 68) == 68, "");
		Kiem.dung("suon doi co hang ngay duoi tam xe: van len mat doi", mat(70, y -> y < 73 && y != 68 && y != 69) == 73, mat(70, y -> y < 73 && y != 68 && y != 69));
		Kiem.dung("dat thap hon 5 khoi, tang tren cao hon 3 khoi: xuong dat", mat(70, y -> y < 65 || y == 72) == 65, mat(70, y -> y < 65 || y == 72));
		Kiem.dung("can cu y 600 tren dau, dat o y 71: cuop ra o y 71", mat(70, y -> y < 71 || y == 599) == 71, "");
		Kiem.dung("xe tren can cu y 600, dat o y 70: khong ra duoi day", mat(600, y -> y < 70) == khong, "");
		Kiem.dung("dung bien tam tim", mat(600, y -> y < 600 - k) == 600 - k && mat(600, y -> y < 599 - k) == khong && mat(600, y -> y < 600 + k) == 600 + k && mat(600, y -> y < 601 + k) == khong, k);
	}

	private static void chuaVung() {
		Kiem.dung("mat cot toi dinh dat game sinh ra thi con la dat, cao hon la cong trinh", !CcChuaVungSongNgoaiSan.nguoiXay(TranCao.GOC + 1) && CcChuaVungSongNgoaiSan.nguoiXay(TranCao.GOC + 2)
			&& CcChuaVungSongNgoaiSan.nguoiXay(600) && !CcChuaVungSongNgoaiSan.nguoiXay(70), TranCao.GOC);
		Kiem.dung("ngang tam thi cau chi duong nhu cu", CcChuaVungSongNgoaiSan.chenhCao(32).isEmpty() && CcChuaVungSongNgoaiSan.chenhCao(-32).isEmpty(), "");
		String thap = CcChuaVungSongNgoaiSan.chenhCao(70 - 600), cao = CcChuaVungSongNgoaiSan.chenhCao(40);
		Kiem.dung("chenh nhieu thi noi ro cao thap", thap.equals(", thấp hơn bạn khoảng 530 khối") && cao.equals(", cao hơn bạn khoảng 40 khối"), thap + cao);
	}

	private static JsonObject doc(Path p) throws Exception {
		return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
	}

	private static void chieu() throws Exception {
		Path mod = Path.of(System.getProperty("dq2.res")).getParent().getParent(), goi = mod.getParent().resolve("datapacks/trancao");
		Path doi = goi.resolve("data/minecraft/dimension_type/overworld.json");
		List<Path> tep;
		try (Stream<Path> s = Files.walk(goi.resolve("data"))) {
			tep = s.filter(Files::isRegularFile).toList();
		}
		Kiem.dung("goi trancao chi doi dimension_type cua the gioi thuong", tep.equals(List.of(doi)), tep.size() + " tep");
		JsonObject t = doc(doi);
		Kiem.dung("the gioi thuong: y -64 toi 1023", t.get("min_y").getAsInt() == -64 && t.get("height").getAsInt() == 1088 && t.get("logical_height").getAsInt() == 1088, t.get("height"));
		for (String c : List.of("mien", "san")) {
			JsonObject d = doc(mod.resolve("res/data/thapdem/dimension/" + c + ".json")), l = doc(mod.resolve("res/data/thapdem/dimension_type/" + c + ".json"));
			boolean mien = c.equals("mien");
			Kiem.dung("thapdem:" + c + " dung kieu chieu rieng, do cao giu nguyen", d.get("type").getAsString().equals("thapdem:" + c) && l.get("min_y").getAsInt() == (mien ? -64 : 0) && l.get("height").getAsInt() == (mien ? 384 : 256),
				d.get("type") + ", " + l.get("min_y") + ", " + l.get("height"));
		}
	}
}
