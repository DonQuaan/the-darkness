package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dq2nen.He;
import dq2nen.Kho2;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;

/** Chịu chung: đủ người trong vòng thì chia đòn, thiếu thì cả sân ăn trọn, một mình có cột đá; ở mọi mức tham số. */
public class ThuChiuChung {
	/** Dựng một lượt nổ từ khoảng cách tới tâm vòng của từng người, trả phần đòn mỗi người chịu. */
	private static double[] no(double r, int nguoi, double... xa) {
		int dong = xa.length, trong = 0;
		boolean cot = MdChiuChung.cot(dong);
		for (double x : xa) if (MdChiuChung.trong(x, 0, 0, r, false)) trong++;
		double[] ra = new double[dong];
		for (int i = 0; i < dong; i++) ra[i] = MdChiuChung.nhan(MdChiuChung.can(nguoi, dong), trong, cot, MdChiuChung.trong(xa[i], 0, 0, r, false));
		return ra;
	}

	private static void so(String y, double[] thay, double... can) {
		boolean du = thay.length == can.length;
		for (int i = 0; du && i < can.length; i++) du = Math.abs(thay[i] - can[i]) < 1e-9;
		Kiem.dung(y, du, java.util.Arrays.toString(thay));
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "chiu_chung");
		JsonObject ks = khai.getAsJsonObject("so");
		for (String muc : new String[] {"tu", "mac", "den"}) {
			double r = ks.getAsJsonObject("ban_kinh").get(muc).getAsDouble();
			int n = ks.getAsJsonObject("nguoi").get(muc).getAsInt();
			double ngoai = r + 1;
			// hình học của vòng
			Kiem.dung(muc + ": giữa vòng, mép vòng là ở trong", MdChiuChung.trong(0, 0, 0, r, false) && MdChiuChung.trong(0, 0, r, r, false) && MdChiuChung.trong(-r * 0.7, 1.2, r * 0.7, r, false), r);
			Kiem.dung(muc + ": quá mép một khối là ở ngoài", !MdChiuChung.trong(ngoai, 0, 0, r, false) && !MdChiuChung.trong(0, 0, -ngoai, r, false), r);
			Kiem.dung(muc + ": đứng tầng trên, tầng dưới không tính", !MdChiuChung.trong(0, 5, 0, r, false) && !MdChiuChung.trong(0, -4, 0, r, false), r);
			Kiem.dung(muc + ": dưới nước là hình cầu", MdChiuChung.trong(0, r * 0.5, 0, r, true) && !MdChiuChung.trong(0, r + 1, 0, r, true) && !MdChiuChung.trong(ngoai, 0, 0, r, true), r);
			// một mình: cột đá là người thứ hai
			so(muc + ": một mình bước vào thì chịu nửa đòn", no(r, n, 0.5), 0.5);
			so(muc + ": một mình đứng ngoài thì ăn trọn", no(r, n, ngoai), 1);
			// đủ quân số khai thì chia đều, người ngoài không dính
			double[] xa = new double[n + 1], can = new double[n + 1], thieu = new double[n + 1], tron = new double[n + 1];
			for (int i = 0; i <= n; i++) {
				xa[i] = i < n ? 1 : ngoai;
				can[i] = i < n ? 1.0 / n : 0;
				thieu[i] = i < n - 1 ? 1 : ngoai;
				tron[i] = 1;
			}
			so(muc + ": đủ " + n + " người thì chia đều, người ngoài yên", no(r, n, xa), can);
			so(muc + ": thiếu một người thì cả sân ăn trọn", no(r, n, thieu), tron);
		}
		so("đòi 4 mà trận có 2 thì 2 là đủ", no(3, 4, 0, 1), 0.5, 0.5);
		so("đòi 4, trận 2 người, một người đứng ngoài thì cả hai ăn trọn", no(3, 4, 0, 9), 1, 1);
		so("đông hơn mức đòi thì chia nhỏ hơn", no(3, 2, 0, 1, 2, 9), 1 / 3.0, 1 / 3.0, 1 / 3.0, 0);
		Kiem.dung("cột đá không tự đủ khi vòng trống", !MdChiuChung.du(MdChiuChung.can(2, 1), 0, true), MdChiuChung.can(2, 1));
		Kiem.dung("một mình: cần 2 trên bảng, 1 người thật", MdChiuChung.can(4, 1) == 2 && MdChiuChung.canNguoi(4, 1) == 1 && MdChiuChung.canNguoi(4, 3) == 3, MdChiuChung.canNguoi(4, 1));
		Kiem.dung("vào sân sát lúc nổ thì chưa bị phạt", !MdChiuChung.kip(40, 50) && MdChiuChung.kip(0, 50) && MdChiuChung.kip(26, 50), 24);

		// đủ thời gian chạy tới vòng
		int bao = khai.get("bao").getAsInt();
		for (double x : new double[] {0, 6, 12, 18, 30, 35}) {
			int b = MdChiuChung.baoDu(bao, x);
			Kiem.dung("cách mép vòng " + x + " khối vẫn chạy kịp", b >= bao && b <= 160 && (b - 10) * 0.25 >= x, b);
		}
		Kiem.dung("ở quá xa thì báo dừng ở 160 tick", MdChiuChung.baoDu(bao, 60) == 160 && MdChiuChung.baoDu(200, 60) == 200, MdChiuChung.baoDu(bao, 60));
		Kiem.dung("chờ người thứ hai gần nhất, không chờ người tít xa", MdChiuChung.xaCan(new double[] {40, 3, 8}, 2) == 8 && MdChiuChung.xaCan(new double[] {5}, 4) == 5 && MdChiuChung.xaCan(new double[0], 2) == 0, 8);
		java.util.Set<Long> goc = new java.util.HashSet<>();
		for (int k = 0; k < 12; k++) goc.add(Math.floorMod(Math.round(MdChiuChung.goc(k)), 360L));
		Kiem.dung("thử đủ 12 hướng, hướng về nhóm trước tiên", goc.size() == 12 && MdChiuChung.goc(0) == 0 && Math.abs(MdChiuChung.goc(1)) == 30, goc);

		// chỗ đặt vòng: thoáng hơn khuất, rộng hơn hẹp, chỉ có một điểm đứng được thì bỏ
		Kiem.dung("chỗ thoáng mà hẹp vẫn hơn chỗ rộng sau tường", MdChiuChung.diem(2, true) > MdChiuChung.diem(5, false) && MdChiuChung.diem(5, true) > MdChiuChung.diem(4, true), MdChiuChung.diem(2, true));
		Kiem.dung("một điểm đứng được thì không nhận, hai điểm sau tường thì nhận", MdChiuChung.diem(1, true) <= 1 && MdChiuChung.diem(1, false) <= 1 && MdChiuChung.diem(2, false) > 1, MdChiuChung.diem(1, true));

		// người gục rồi quay lại sát lúc nổ thì được tính như người mới vào
		java.util.UUID m = new java.util.UUID(0, 1), h = new java.util.UUID(0, 2);
		java.util.Map<java.util.UUID, Integer> thay = new java.util.HashMap<>();
		MdChiuChung.ghiThay(thay, java.util.List.of(m, h), 0);
		MdChiuChung.ghiThay(thay, java.util.List.of(m), 20);
		MdChiuChung.ghiThay(thay, java.util.List.of(m, h), 40);
		Kiem.dung("quay lại sát lúc nổ thì chưa bị phạt, người ở suốt thì có", MdChiuChung.kip(thay.get(m), 50) && !MdChiuChung.kip(thay.get(h), 50), thay);

		// hai người còn một: người thật trong vòng vẫn là 1, cần vẫn là 2, nhưng cột đá mọc lên thì bảng phải đổi sang đủ
		Kiem.dung("cột đá mọc giữa chừng thì chữ trên bảng đổi", !MdChiuChung.bangSo(MdChiuChung.tong(1, false), MdChiuChung.can(2, 2)).equals(MdChiuChung.bangSo(MdChiuChung.tong(1, true), MdChiuChung.can(2, 1)))
			&& MdChiuChung.du(MdChiuChung.can(2, 1), 1, true) && !MdChiuChung.du(MdChiuChung.can(2, 2), 1, false), MdChiuChung.can(2, 1));

		// bảng số đọc được bằng đúng bộ đọc của game
		for (int d = 0; d <= 2; d++) {
			CompoundTag t = TagParser.parseCompoundFully(MdChiuChung.bangSo(d, 2));
			Component chu = ComponentSerialization.CODEC.parse(NbtOps.INSTANCE, t.get("text")).getOrThrow();
			String s = chu.getString();
			Kiem.dung("bảng số " + d + "/2", s.startsWith(d + "/2\n") && s.endsWith(d == 2 ? "Đủ rồi, đứng yên!" : "Vào vòng!"), ComponentSerialization.CODEC.encodeStart(JsonOps.INSTANCE, chu).getOrThrow());
		}

		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":15.3,\"so\":{\"ban_kinh\":9,\"nguoi\":3}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("lượt chiêu đọc đúng, bán kính bị ép vào khoảng", l.st == 15.3 && l.p.so("ban_kinh") == ks.getAsJsonObject("ban_kinh").get("den").getAsDouble() && l.p.nguyen("nguoi") == 3 && l.bao == bao, l.bao);
		Kiem.xong();
	}
}
