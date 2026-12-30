package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.CoChe;
import dq2nen.Kho2;
import dq2nen.KhungCoChe;
import dq2nen.Vung;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** Phần tính của bốn cơ chế: danh hiệu, thử thách, công thức rèn, tượng chiến công; và cả bốn mở được từ dữ liệu thật. */
public final class ThuCoChe26 {
	/** Nêu lớp chính trước để javac nạp tệp của chúng, rồi mới thấy các lớp phụ nằm chung tệp. */
	private static final Map<String, Class<? extends CoChe>> LOP = Map.of("danh_hieu_deo_duoc", CcDanhHieuDeoDuoc.class, "thu_thach_tu_dat_luat", CcThuThachTuDatLuat.class,
		"cong_thuc_ren_phai_tim_moi", CcCongThucRenPhaiTimMoi.class, "tuong_chien_cong", CcTuongChienCong.class);

	public static void main(String[] args) {
		Kiem.moGame();
		Kiem.moKho();
		danhHieu();
		thuThach();
		congThuc();
		tuong();
		mo();
		Kiem.xong();
	}

	static void danhHieu() {
		Kiem.gan("tho san chi manh khi doi duoi nua mau", LuatDanhHieu.heSo("tho_san", 0.06, true, 0.4, 20, 64, false, 1), 1.06, 1e-9);
		Kiem.gan("tho san khong manh khi doi con day mau", LuatDanhHieu.heSo("tho_san", 0.06, true, 0.9, 20, 64, false, 1), 1, 0);
		Kiem.gan("long dat bot don chiu o duoi do cao 0", LuatDanhHieu.heSo("long_dat", 0.06, false, 1, 20, -10, false, 1), 0.94, 1e-9);
		Kiem.gan("long dat khong bot don minh danh", LuatDanhHieu.heSo("long_dat", 0.06, true, 1, 20, -10, false, 1), 1, 0);
		Kiem.gan("canh dem can troi toi", LuatDanhHieu.heSo("dem", 0.05, true, 1, 20, 64, false, 1), 1, 0);
		Kiem.gan("gan li khi mau duoi mot phan ba", LuatDanhHieu.heSo("gan", 0.08, false, 1, 20, 64, false, 0.2), 0.92, 1e-9);
		Kiem.gan("san chua voi doi 100 mau", LuatDanhHieu.heSo("san_chua", 0.05, true, 1, 100, 64, false, 1), 1.05, 1e-9);
		Kiem.dung("ma la thi khong co danh hieu", LuatDanhHieu.tim("") == null && LuatDanhHieu.tim("khong_co") == null, "null");
		Kiem.gan("canh dem manh khi troi toi", LuatDanhHieu.heSo("dem", 0.05, true, 1, 20, 64, true, 1), 1.05, 1e-9);
		Kiem.gan("gan li khong bot don khi con du mau", LuatDanhHieu.heSo("gan", 0.08, false, 1, 20, 64, false, 0.5), 1, 0);
		Kiem.gan("san chua bo qua doi duoi 100 mau", LuatDanhHieu.heSo("san_chua", 0.05, true, 1, 99, 64, false, 1), 1, 0);
		var ma = new HashSet<String>();
		boolean nho = true;
		for (var h : LuatDanhHieu.DS) {
			ma.add(h.ma());
			nho &= h.can() > 0 && h.manh() > 0 && h.manh() <= 0.1 && ("cc.danh_hieu_deo_duoc.bao." + h.ma()).length() <= 48;
		}
		Kiem.dung("nam danh hieu khac ma, loi nho, khoa vua ho so", ma.size() == 5 && nho, ma);
	}

	static void thuThach() {
		Kiem.dung("dung luat thi khong mat luot", LuatThuThach.phaLuat(false, false, false, false) == null, "null");
		Kiem.dung("giap, guc, nguoi giup, qua han deu mat luot", LuatThuThach.phaLuat(true, false, false, false) != null && LuatThuThach.phaLuat(false, true, false, false) != null
			&& LuatThuThach.phaLuat(false, false, true, false) != null && LuatThuThach.phaLuat(false, false, false, true) != null, "4 ly do");
		Kiem.gan("vao tran thi mau hoi bi cat", LuatThuThach.giuMau(true, 12, 16), 12, 0);
		Kiem.gan("vao tran mat mau thi tran ha theo", LuatThuThach.giuMau(true, 12, 7), 7, 0);
		Kiem.gan("chua vao tran thi hoi thoai mai", LuatThuThach.giuMau(false, 12, 20), 20, 0);
		Kiem.dung("mot minh va bat du lau thi duoc an", LuatThuThach.chuaTinh(1, 900, 600, false, false) == null, "null");
		Kiem.dung("hai nguoi, bat sat gio, con giap thi chua tinh", LuatThuThach.chuaTinh(2, 900, 600, false, false) != null
			&& LuatThuThach.chuaTinh(1, 100, 600, false, false) != null && LuatThuThach.chuaTinh(1, 900, 600, true, false) != null, "3 ly do");
		Kiem.dung("vua danh boss thi chua bat duoc, du 5 phut hoac chua danh thi duoc", LuatThuThach.vuaDanhBoss(100, 6099, 6000)
			&& !LuatThuThach.vuaDanhBoss(100, 6100, 6000) && !LuatThuThach.vuaDanhBoss(-1_000_000, 0, 6000), "6099,6100,chua");
		String ds = LuatThuThach.them(LuatThuThach.them("", "a"), "ab");
		Kiem.dung("moi boss mot an", ds.equals("a,ab") && LuatThuThach.them(ds, "a").equals(ds) && LuatThuThach.them(ds, "b").equals("a,ab,b"), ds);
	}

	static void congThuc() {
		boolean moiVung = true;
		for (String v : Vung.TAT) moiVung &= LuatCongThuc.DS.stream().filter(c -> c.vung().contains(v)).count() == 1;
		Kiem.dung("moi vung dung mot cong thuc", moiVung, moiVung);
		boolean hopLe = true;
		for (var c : LuatCongThuc.DS) {
			for (String id : LuatCongThuc.doc(c.can()).keySet()) hopLe &= LuatCongThuc.TEN.containsKey(id) && coMon(id);
			hopLe &= coMon(c.mon()) && !LuatCongThuc.doc(c.phep()).isEmpty();
		}
		Kiem.dung("nguyen lieu va mon deu co trong game va co ten", hopLe, hopLe);
		Kiem.dung("mon mod khac trung ten khong tinh", LuatCongThuc.maGoc(net.minecraft.resources.Identifier.parse("minecraft:diamond")).equals("diamond")
			&& LuatCongThuc.maGoc(net.minecraft.resources.Identifier.parse("modkhac:diamond")).isEmpty(), "minecraft,modkhac");
		var so = net.minecraft.data.registries.VanillaRegistries.createWorldLookup().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
		boolean coPhep = true;
		for (var c : LuatCongThuc.DS) for (String id : LuatCongThuc.doc(c.phep()).keySet())
			coPhep &= so.get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT, net.minecraft.resources.Identifier.withDefaultNamespace(id))).isPresent();
		Kiem.dung("phep cua moi cong thuc deu co trong game", coPhep, coPhep);
		Map<String, Integer> can = LuatCongThuc.doc("diamond:3 blaze_rod:6"), co = new HashMap<>(Map.of("diamond", 3, "blaze_rod", 5));
		Kiem.dung("thieu mot que thi bao dung ma", "blaze_rod".equals(LuatCongThuc.thieu(co, can)), LuatCongThuc.thieu(co, can));
		co.put("blaze_rod", 6);
		Kiem.dung("du thi null", LuatCongThuc.thieu(co, can) == null, "null");
		String ds = LuatCongThuc.ghiRuong("", "w@1", 2);
		Kiem.dung("ruong da luc thi khong tinh lan nua", LuatCongThuc.ghiRuong(ds, "w@1", 2) == null, ds);
		ds = LuatCongThuc.ghiRuong(LuatCongThuc.ghiRuong(ds, "w@2", 2), "w@3", 2);
		Kiem.dung("chi giu cac ruong gan nhat", ds.equals("w@2|w@3"), ds);
	}

	private static boolean coMon(String id) {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.Identifier.withDefaultNamespace(id));
	}

	static void tuong() {
		Kiem.dung("lan dau mo mot moc, lan thu muoi mo them moc nhieu", LuatTuong.mocBoss(1, 10).equals(List.of("boss1")) && LuatTuong.mocBoss(10, 10).contains("boss_nhieu"), LuatTuong.mocBoss(10, 10));
		Kiem.dung("chua du thi chua mo, qua moc van chup bu duoc", LuatTuong.mocBoss(0, 10).isEmpty() && !LuatTuong.mocBoss(9, 10).contains("boss_nhieu")
			&& LuatTuong.mocBoss(11, 10).equals(List.of("boss1", "boss_nhieu")), "0,9,11");
		var ten = new HashSet<String>();
		for (String m : LuatTuong.DS) ten.add(LuatTuong.ten(m));
		Kiem.dung("bon moc bon ten, id nut hop le", ten.size() == 4 && LuatTuong.DS.stream().allMatch(m -> ("dung:" + m).matches("[A-Za-z0-9_.:|-]{1,100}")), ten);
	}

	static void mo() {
		for (String ma : LOP.keySet()) {
			String thay = "mo duoc";
			try {
				JsonObject o = Kho2.mot("coche", ma);
				var dung = KhungCoChe.class.getDeclaredConstructor(String.class, JsonObject.class);
				dung.setAccessible(true);
				if (!o.get("lop").getAsString().equals(LOP.get(ma).getName())) thay = "sai lop";
				LOP.get(ma).getConstructor().newInstance().mo(dung.newInstance(ma, o));
				if (o.has("nhap")) thay = "con nhap";
			} catch (Exception | LinkageError e) {
				thay = String.valueOf(e.getCause() != null ? e.getCause() : e);
			}
			Kiem.dung("co che " + ma + " dang ky moc va trang", thay.equals("mo duoc"), thay);
		}
	}
}
