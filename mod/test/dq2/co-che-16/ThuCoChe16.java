package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Mon2;
import dq2nen.Vung;
import java.util.Arrays;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Bài thử phần tính của CC-120 tới CC-123 và dữ liệu của bốn cơ chế. */
public final class ThuCoChe16 {
	// Nhắc tên bốn cơ chế trước: các lớp phụ nằm chung tệp với chúng, javac chỉ thấy sau khi đã mở tệp ấy.
	private static final Class<?>[] LOP = {CcHopDongThamHiem.class, CcSoCongTrinhDaPha.class, CcLaBanLinhCam.class, CcPhongKhoNiemPhong.class};

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		hopDong();
		soCongTrinh();
		laBan();
		phongKho();
		quai();
		duLieu();
		Kiem.xong();
	}

	private static void hopDong() {
		Kiem.gan("hop dong: ngay canh bang", LuatHopDong.thuong(0, 2, 300, 10), 2, 0);
		Kiem.gan("hop dong: moi 300 khoi them 1", LuatHopDong.thuong(899, 2, 300, 10), 4, 0);
		Kiem.gan("hop dong: co tran", LuatHopDong.thuong(1_000_000, 2, 300, 10), 10, 0);
		Kiem.gan("hop dong: cung chieu", LuatHopDong.doXa("minecraft:overworld", 0, 0, "minecraft:overworld", 300, 400), 500, 1e-9);
		Kiem.gan("hop dong: noi den o Nether tinh gap 8", LuatHopDong.doXa("minecraft:overworld", 800, 0, "minecraft:the_nether", 100, 0), 0, 1e-9);
		Kiem.gan("hop dong: bang o Nether tinh gap 8", LuatHopDong.doXa("minecraft:the_nether", 100, 0, "minecraft:overworld", 800, 600), 600, 1e-9);
		Kiem.gan("hop dong: hai cho o Nether tinh khoi that", LuatHopDong.doXa("minecraft:the_nether", 0, 0, "minecraft:the_nether", 30, 40), 50, 1e-9);
		Kiem.gan("hop dong: bang ngoai mien thi tinh tu tam mien", LuatHopDong.doXa("minecraft:overworld", 9000, 9000, "thapdem:mien", 300, 400), 500, 1e-9);
		Kiem.dung("hop dong: chi duong lam tron 50 khoi", LuatHopDong.duong(0, -1234).equals("chừng 1250 khối về phía bắc"), LuatHopDong.duong(0, -1234));
		String huong = String.join(",", LuatHopDong.huong(0, -10), LuatHopDong.huong(10, 0), LuatHopDong.huong(0, 10), LuatHopDong.huong(-10, 0), LuatHopDong.huong(7, -7), LuatHopDong.huong(-10, -1));
		Kiem.dung("hop dong: huong theo la ban", huong.equals("bắc,đông,nam,tây,đông bắc,tây"), huong);
	}

	private static void soCongTrinh() {
		Kiem.gan("so: vung nhieu cong trinh can 5", CongThucVung.canDu(20, 5), 5, 0);
		Kiem.gan("so: vung it thi can het", CongThucVung.canDu(3, 5), 3, 0);
		Kiem.gan("so: vung trong van can it nhat 1", CongThucVung.canDu(0, 5), 1, 0);
		Kiem.dung("so: du 13 vung", CongThucVung.BANG.keySet().containsAll(Vung.TAT) && CongThucVung.BANG.size() == Vung.TAT.size(), CongThucVung.BANG.size());
		String hong = CongThucVung.BANG.values().stream().flatMap(Arrays::stream).flatMap(c -> java.util.stream.Stream.of(c.vao(), c.ra()))
			.filter(id -> !BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(id))).distinct().toList().toString();
		Kiem.dung("so: moi mon trong cong thuc co that", hong.equals("[]"), hong);
		Kiem.dung("so: so mon vao hop ly", CongThucVung.BANG.values().stream().flatMap(Arrays::stream).allMatch(c -> c.soVao() >= 1 && c.soVao() <= 64), "1..64");
		Kiem.dung("so: khoa ho so khong qua 48", Mon2.khoa("cc.so_cong_trinh_da_pha.d." + "x".repeat(40)).length() <= 48, "48");
	}

	private static void laBan() {
		Kiem.gan("la ban: sat ben thi nhanh", LuatLaBan.khoang(0, 16, 10, 50), 10, 0);
		Kiem.gan("la ban: o mep thi cham", LuatLaBan.khoang(16, 16, 10, 50), 50, 0);
		Kiem.gan("la ban: nua duong", LuatLaBan.khoang(8, 16, 10, 50), 30, 0);
		Kiem.gan("la ban: ngoai tam khong cham hon", LuatLaBan.khoang(99, 16, 10, 50), 50, 0);
		String ds = LuatLaBan.them(LuatLaBan.them(LuatLaBan.them("", "a/1", 2), "a/12", 2), "a/3", 2);
		Kiem.dung("la ban: day thi bo muc cu nhat", ds.equals("a/12,a/3"), ds);
		Kiem.dung("la ban: so ca dau chu khong so mot phan", LuatLaBan.co(ds, "a/12") && !LuatLaBan.co(ds, "a/1") && !LuatLaBan.co("", "a/1"), ds);
	}

	private static void phongKho() {
		var hang = LuatPhongKho.HANG;
		Kiem.gan("kho: rut 0 la dong dau", LuatPhongKho.chon(hang, 0), 0, 0);
		Kiem.gan("kho: rut sat 1 la dong cuoi", LuatPhongKho.chon(hang, 0.999999), hang.length - 1, 0);
		Kiem.dung("kho: dong ap chot va dong cuoi la do hiem", hang[hang.length - 2].hiem() && hang[hang.length - 1].hiem(), hang[hang.length - 2].id());
		int tong = Arrays.stream(hang).mapToInt(LuatPhongKho.Hang::trong).sum(), hiem = Arrays.stream(hang).filter(LuatPhongKho.Hang::hiem).mapToInt(LuatPhongKho.Hang::trong).sum();
		Kiem.dung("kho: do hiem duoi 1/10", hiem * 10 < tong, hiem + "/" + tong);
		Kiem.dung("kho: moi mon co that", Arrays.stream(hang).allMatch(h -> BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(h.id()))), hang.length);
		Kiem.dung("kho: con gio, dung gan thi mo", !LuatPhongKho.sapDong(true, true, 5, 12, 100, 600), "mo");
		Kiem.dung("kho: het gio, di xa, chet hay doi chieu thi sap", LuatPhongKho.sapDong(true, true, 5, 12, 600, 600) && LuatPhongKho.sapDong(true, true, 13, 12, 100, 600)
			&& LuatPhongKho.sapDong(false, true, 5, 12, 100, 600) && LuatPhongKho.sapDong(true, false, 5, 12, 100, 600), "sap");
		Kiem.dung("kho: tran xui o lan thu 4", !Mon2.trung(1, 0, 2, 4) && Mon2.trung(1, 0, 3, 4), "chac=4");
	}

	private static void quai() {
		var tat = Kho2.tatCa("quai");
		java.util.function.Function<String, String> loai = ma -> tat.get(ma).get("loai").getAsString();
		for (String kieu : new String[] {"thu_dich", "tinh_anh", "hien", "trung_lap"}) {
			String ma = tat.keySet().stream().filter(m -> loai.apply(m).equals(kieu)).findFirst().orElse("");
			boolean du = kieu.equals("thu_dich") || kieu.equals("tinh_anh");
			Kiem.dung("quai " + kieu + ": la ban va so cong trinh tinh dung", !ma.isEmpty() && LuatLaBan.quaiDu(ma) == du && CongThucVung.quaiDu(ma) == du, ma);
		}
		Kiem.dung("quai: quai thuong khong co ma thi khong phai loai 2.0", !LuatLaBan.quaiDu("") && !CongThucVung.quaiDu(""), "rong");
		for (String vung : Vung.TAT) {
			var gac = LuatPhongKho.loaiGac(tat, vung);
			boolean dung = !gac.isEmpty() && gac.stream().allMatch(m -> loai.apply(m).equals("thu_dich") && tat.get(m).get("vung").getAsString().equals(vung)
				&& !tat.get(m).get("than").getAsString().equals("creeper"));
			Kiem.dung("kho: vung " + vung + " co quai du canh, khong thu hien, khong creeper", dung, gac.size());
		}
	}

	private static void duLieu() {
		String[] cac = {"hop_dong_tham_hiem", "so_cong_trinh_da_pha", "la_ban_linh_cam", "phong_kho_niem_phong"};
		for (int i = 0; i < cac.length; i++) {
			String ma = cac[i];
			JsonObject o = Kho2.mot("coche", ma);
			boolean du = o != null && !o.has("nhap") && o.get("cach_choi").getAsString().length() >= 40 && o.getAsJsonObject("so").has("tran_gio");
			boolean dungLop = du && o.get("lop").getAsString().equals(LOP[i].getName()) && dq2nen.CoChe.class.isAssignableFrom(LOP[i]);
			Kiem.dung("du lieu " + ma + ": het nhap, co tran moi gio, lop dung", dungLop, o == null ? "thieu tep" : o.get("lop"));
		}
	}
}
