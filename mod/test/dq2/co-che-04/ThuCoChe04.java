package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Phần tính của bốn cơ chế CC-040 tới CC-043, và dữ liệu khai đủ để khung mở được. */
public class ThuCoChe04 {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		truyenNghe();
		boDo();
		tayPhu();
		congCu();
		duLieu();
		Kiem.xong();
	}

	private static CompoundTag mon(String ma, int bac, long seri) {
		CompoundTag d = new CompoundTag(), ra = new CompoundTag();
		d.putString("m", ma);
		d.putInt("v", 1);
		d.putInt("bac", bac);
		d.putLong("sr", seri);
		ra.put("dq2", d);
		return ra;
	}

	private static void truyenNghe() {
		Kiem.dung("phẩm truyền hao một", CcTruyenNgheGiuaMon.bacDich(7, 2, 1, 11) == 6, CcTruyenNgheGiuaMon.bacDich(7, 2, 1, 11));
		Kiem.dung("không hơn món đang có thì không truyền", CcTruyenNgheGiuaMon.bacDich(5, 4, 1, 11) == 0 && CcTruyenNgheGiuaMon.bacDich(2, 9, 1, 11) == 0, "");
		Kiem.dung("không vượt trần phẩm, XII phải tự rèn", CcTruyenNgheGiuaMon.bacDich(12, 1, 0, 11) == 11, CcTruyenNgheGiuaMon.bacDich(12, 1, 0, 11));
		// phẩm sau khi truyền (món nhận cộng món cho về I) luôn ít hơn tổng trước, nên xoay qua lại không sinh lời
		boolean loi = false;
		for (int cho = 1; cho <= 12; cho++) for (int nhan = 1; nhan <= 12; nhan++) {
			int d = CcTruyenNgheGiuaMon.bacDich(cho, nhan, 1, 11);
			if (d > 0 && d + 1 >= cho + nhan) loi = true;
		}
		Kiem.dung("truyền qua lại không sinh thêm phẩm", !loi, "");
		String v = CcTruyenNgheGiuaMon.maDich("cay_te_tu_02", "cay_hiep_si_09_b", 8);
		Kiem.dung("lên VII trở đi lấy nhánh món cho", v.equals("cay_te_tu_08_b"), v);
		v = CcTruyenNgheGiuaMon.maDich("cay_hiep_si_08_a", "cay_te_tu_11_b", 10);
		Kiem.dung("món nhận đã có nhánh thì giữ", v.equals("cay_hiep_si_10_a"), v);
		v = CcTruyenNgheGiuaMon.maDich("cay_te_tu_08_a", "cay_hiep_si_09_b", 1);
		Kiem.dung("phẩm dưới VII không có nhánh", v.equals("cay_te_tu_01"), v);
		Kiem.dung("độc bản và đồ thường không truyền", CcTruyenNgheGiuaMon.maDich("doc_bai_trieu_mo_neo", "cay_hiep_si_04", 3).isEmpty()
			&& CcTruyenNgheGiuaMon.maDich("cay_hiep_si_04", "", 3).isEmpty(), "");

		CompoundTag cu = mon("cay_hiep_si_02", 2, 77);
		cu.putString("dqnguyen", "giu");
		CompoundTag g = CcTruyenNgheGiuaMon.gop(cu, mon("cay_hiep_si_06", 6, 999));
		CompoundTag d = g.getCompoundOrEmpty("dq2");
		Kiem.dung("dựng lại giữ số sê-ri và dữ liệu riêng", d.getLongOr("sr", 0) == 77 && d.getStringOr("m", "").equals("cay_hiep_si_06")
			&& d.getIntOr("bac", 0) == 6 && g.getStringOr("dqnguyen", "").equals("giu"), g);
		Kiem.dung("không sửa dữ liệu gốc", cu.getCompoundOrEmpty("dq2").getIntOr("bac", 0) == 2, cu);
		CompoundTag cho = new CompoundTag(), nhan = new CompoundTag();
		cho.putString("dq2an", "nay,hut");
		CcTruyenNgheGiuaMon.doiAn(cho, nhan, "dq2an", 2);
		Kiem.dung("hai ô trống: ấn dời hẳn sang món nhận", nhan.getStringOr("dq2an", "").equals("nay,hut") && !cho.contains("dq2an"), nhan);
		cho.putString("dq2an", "xuyen,nay");
		nhan.putString("dq2an", "nay");
		CcTruyenNgheGiuaMon.doiAn(cho, nhan, "dq2an", 2);
		Kiem.dung("ấn trùng thì ở lại, ấn khác vào ô trống", nhan.getStringOr("dq2an", "").equals("nay,xuyen") && cho.getStringOr("dq2an", "").equals("nay"), cho);
		cho.putString("dq2an", "hut");
		CcTruyenNgheGiuaMon.doiAn(cho, nhan, "dq2an", 2);
		Kiem.dung("hết ô thì không đè, không mất", nhan.getStringOr("dq2an", "").equals("nay,xuyen") && cho.getStringOr("dq2an", "").equals("hut"), nhan);

		CompoundTag khoa = new CompoundTag();
		Kiem.dung("món thường và món chưa ghi khoá thì truyền được", !CcTruyenNgheGiuaMon.biKhoa(null) && !CcTruyenNgheGiuaMon.biKhoa(khoa), khoa);
		khoa.putBoolean("khoa", false);
		Kiem.dung("đã mở khoá thì truyền được", !CcTruyenNgheGiuaMon.biKhoa(khoa), khoa);
		khoa.putString("khoa", "co");
		Kiem.dung("dấu khoá đọc không ra vẫn là khoá, như Lò Rèn", CcTruyenNgheGiuaMon.biKhoa(khoa), khoa);

		List<Component> giu = CcTruyenNgheGiuaMon.dongGiu(List.of(dong("khung", "dq2:mon"), dong("mốc", "dq2:lo"), dong("Cường hoá +3", "qt:giap"),
			Component.literal("Vết khắc: 2"), dong("đá rune", "rune:da")));
		List<String> chu = giu.stream().map(Component::getString).toList();
		Kiem.dung("giữ dòng Cường Hoá, vệt khắc, rune; bỏ dòng khung món", chu.equals(List.of("Cường hoá +3", "Vết khắc: 2", "đá rune")), chu);
		Kiem.dung("món không có dòng nào thì rỗng", CcTruyenNgheGiuaMon.dongGiu(List.of()).isEmpty(), "");
	}

	private static Component dong(String chu, String dau) {
		return Component.literal(chu).withStyle(x -> x.withInsertion(dau));
	}

	private static void boDo() {
		String bo = CcBoDoCongHuongTheoVai.dongNhieuNhat(List.of("", "te_tu", "hiep_si", "hiep_si"));
		Kiem.dung("dòng nhiều mảnh nhất thắng, mảnh chưa thêu không tính", bo.equals("hiep_si"), bo);
		Kiem.dung("chưa thêu gì thì không có dòng", CcBoDoCongHuongTheoVai.dongNhieuNhat(List.of("", "", "", "")).isEmpty(), "");
		Kiem.dung("mốc hai và bốn món", CcBoDoCongHuongTheoVai.capBo(1, 2, 4) == 0 && CcBoDoCongHuongTheoVai.capBo(2, 2, 4) == 1
			&& CcBoDoCongHuongTheoVai.capBo(3, 2, 4) == 1 && CcBoDoCongHuongTheoVai.capBo(4, 2, 4) == 2, "");
		boolean du = true;
		for (String v : "hiep_si thiet_ve tien_thu chu_su te_tu cuong_chien anh_sat thuong_ky trong_tran hoa_khi_su ngu_linh_su phong_an_su".split(" "))
			du &= !CcBoDoCongHuongTheoVai.nhom(v).isEmpty();
		Kiem.dung("mười hai vai đều có lối đánh", du && CcBoDoCongHuongTheoVai.nhom("la").isEmpty(), "");
	}

	private static void tayPhu() {
		Kiem.dung("nhận đúng bốn loại đồ tay phụ", CcTayPhuCoChucNang.loai("minecraft:soul_lantern").equals("den") && CcTayPhuCoChucNang.loai("minecraft:book").equals("sach")
			&& CcTayPhuCoChucNang.loai("minecraft:arrow").equals("ten") && CcTayPhuCoChucNang.loai("minecraft:goat_horn").equals("tu_va"), "");
		Kiem.dung("tên tẩm thuốc, tên phát quang không bị phóng phí", CcTayPhuCoChucNang.loai("minecraft:tipped_arrow").isEmpty()
			&& CcTayPhuCoChucNang.loai("minecraft:spectral_arrow").isEmpty(), "");
		Kiem.dung("khiên, đuốc, sách viết không bị chiếm nút", CcTayPhuCoChucNang.loai("minecraft:shield").isEmpty() && CcTayPhuCoChucNang.loai("minecraft:torch").isEmpty()
			&& CcTayPhuCoChucNang.loai("minecraft:writable_book").isEmpty(), "");
		Vec3 nhin = new Vec3(1, 0, 0);
		Kiem.dung("đích trong nón ngắm", CcTayPhuCoChucNang.trongNon(nhin, new Vec3(8, 1, 0), 0.95), "");
		Kiem.dung("đích lệch bên, sau lưng, trùng chỗ đều trượt", !CcTayPhuCoChucNang.trongNon(nhin, new Vec3(4, 0, 4), 0.95)
			&& !CcTayPhuCoChucNang.trongNon(nhin, new Vec3(-8, 0, 0), 0.95) && !CcTayPhuCoChucNang.trongNon(nhin, Vec3.ZERO, 0.95), "");
	}

	private static void congCu() {
		Kiem.dung("cuốc không bị nhận nhầm là rìu", CcCongCuCoPham.loai("minecraft:diamond_pickaxe").equals("cuoc") && CcCongCuCoPham.loai("minecraft:iron_axe").equals("riu"), "");
		Kiem.dung("xẻng, cần câu, đồ khác", CcCongCuCoPham.loai("minecraft:stone_shovel").equals("xeng") && CcCongCuCoPham.loai("minecraft:fishing_rod").equals("cau")
			&& CcCongCuCoPham.loai("minecraft:diamond_sword").isEmpty(), "");
		Kiem.dung("mốc phẩm", CcCongCuCoPham.pham(199, 200, 800) == 1 && CcCongCuCoPham.pham(200, 200, 800) == 2 && CcCongCuCoPham.pham(800, 200, 800) == 3, "");
		Kiem.dung("phẩm một chưa có thao tác, mỗi loại phẩm ba một kiểu", CcCongCuCoPham.moTa("cuoc", 1).equals("chưa có thao tác")
			&& !CcCongCuCoPham.moTa("cuoc", 3).equals(CcCongCuCoPham.moTa("riu", 3)) && !CcCongCuCoPham.moTa("riu", 3).equals(CcCongCuCoPham.moTa("xeng", 3)), "");
		Kiem.dung("nhận quặng", CcCongCuCoPham.laQuang("minecraft:deepslate_iron_ore") && CcCongCuCoPham.laQuang("minecraft:ancient_debris")
			&& !CcCongCuCoPham.laQuang("minecraft:stone"), "");
		String h = CcCongCuCoPham.huong(5, -3, 2);
		Kiem.dung("chỉ đường đông, thấp hơn", h.equals("hướng đông, thấp hơn 3 khối"), h);
		h = CcCongCuCoPham.huong(1, 2, -6);
		Kiem.dung("chỉ đường bắc, cao hơn", h.equals("hướng bắc, cao hơn 2 khối"), h);
		Kiem.dung("quặng ngay trên, ngay dưới, ngay chỗ đứng", CcCongCuCoPham.huong(0, 3, 0).equals("thẳng phía trên")
			&& CcCongCuCoPham.huong(0, -1, 0).equals("thẳng phía dưới") && CcCongCuCoPham.huong(0, 0, 0).equals("ngay chỗ bạn đứng"), "");
		Kiem.dung("phá thêm dừng khi đồ còn một điểm bền", CcCongCuCoPham.conBen(250, 248) && !CcCongCuCoPham.conBen(250, 249) && !CcCongCuCoPham.conBen(250, 250), "");
		Kiem.dung("đồ không có độ bền thì không chặn", CcCongCuCoPham.conBen(0, 0), "");
	}

	private static void duLieu() throws Exception {
		for (String ma : new String[] {"truyen_nghe_giua_mon", "bo_do_cong_huong_theo_vai", "tay_phu_co_chuc_nang", "cong_cu_co_pham"}) {
			JsonObject o = Kho2.mot("coche", ma);
			boolean du = o != null && !o.has("nhap") && o.get("cach_choi").getAsString().length() >= 40;
			Kiem.dung(ma + ": khai đủ, lớp dựng được", du && Class.forName(o.get("lop").getAsString()).getConstructor().newInstance() instanceof dq2nen.CoChe, ma);
		}
	}
}
