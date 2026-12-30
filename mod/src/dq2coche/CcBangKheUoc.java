package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.*;

/** Bảng khế ước: ba khế ước khó, một cái hợp vai, số lượng tăng theo bậc. Nhận thì cọc cấp kinh nghiệm, xong được trả cọc và vật liệu, bỏ thì mất. */
public final class CcBangKheUoc implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		List<JsonObject> viec = Json2.ds(k.o, "viec");
		int coc = k.nguyen("coc", 3), tran = k.nguyen("tran_nop", 3); double moiBac = k.so("moi_bac", 0.08), mauTo = k.so("mau_to", 40);
		k.haQuai((p, e, nguon) -> {
			if (CcXuongGiaCongTheoGio.laDich(e) && e.level() instanceof ServerLevel w)
				tien(k, p, viec, dau(nguon.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile, w.isDarkOutside(), p.getHealth() < p.getMaxHealth() / 2, p.getY() >= e.getY() + 1.5, e.getMaxHealth(), mauTo, Vung.cua(w, e.blockPosition())));
		});
		k.phaKhoi((p, o, cu) -> { if (CcXuongGiaCongTheoGio.daoQuang(p, cu)) tien(k, p, viec, Set.of("quang")); });
		k.trang("minecraft:writable_book", (p, man) -> {
			lap(k, p, viec, "");
			man.them(Khoi.dong("Nhận khế ước phải cọc " + coc + " cấp kinh nghiệm: xong thì được trả cọc kèm vật liệu, bỏ thì mất. Mỗi giờ chơi lĩnh tối đa " + tran + " lần."));
			for (int i = 0; i < 3; i++) {
				JsonObject v = theo(viec, HoSo.docChu(p, k.khoa("v" + i))); if (v == null) continue;
				JsonObject t = v.getAsJsonObject("thuong");
				long can = CcXuongGiaCongTheoGio.doc(k, p, "c" + i), da = CcXuongGiaCongTheoGio.doc(k, p, "d" + i);
				int goc = Json2.nguyen(v, "can", 10), moi = canLam(goc, Noi.bac.bac(p), moiBac);
				String chu = Json2.chu(v, "chu", ""), thuong = "Thưởng " + thuong(t, goc, can > 0 ? can : moi) + " " + CcXuongGiaCongTheoGio.tenMon(Json2.chu(t, "mon", ""), "");
				if (can == 0) man.them(Khoi.the(chu + ": " + moi + " lần. " + thuong).nut("nhan:" + i, "Nhận, cọc " + coc + " cấp"));
				else if (da >= can) man.them(Khoi.the(chu + ": đã xong. " + thuong).nut("linh:" + i, "Lĩnh thưởng"));
				else man.them(Khoi.thanh(chu + " " + da + "/" + can, (double) da / can)).them(Khoi.muc(thuong).nut("bo:" + i, "Bỏ, mất cọc"));
			}
		}, (p, nut) -> {
			for (int i = 0; i < 3; i++) if (nut.endsWith(":" + i)) bam(k, p, viec, nut.substring(0, nut.indexOf(':')), i, coc, tran, moiBac);
			k.moTrang(p); });
	}
	private static void bam(KhungCoChe k, ServerPlayer p, List<JsonObject> viec, String lam, int i, int coc, int tran, double moiBac) {
		JsonObject v = theo(viec, HoSo.docChu(p, k.khoa("v" + i))); if (v == null) return;
		long can = CcXuongGiaCongTheoGio.doc(k, p, "c" + i);
		int goc = Json2.nguyen(v, "can", 10), tra = p.hasInfiniteMaterials() ? 0 : coc;
		boolean linh = lam.equals("linh") && can > 0 && CcXuongGiaCongTheoGio.doc(k, p, "d" + i) >= can;
		if (lam.equals("nhan") && can == 0 && p.experienceLevel < tra) Chu.nhanh(p, "Cần " + coc + " cấp kinh nghiệm để đặt cọc.", ChatFormatting.RED);
		else if (lam.equals("nhan") && can == 0) {
			p.giveExperienceLevels(-tra); CcXuongGiaCongTheoGio.ghi(k, p, "p" + i, tra); // cọc đã thu, sau trả lại đúng số này
			CcXuongGiaCongTheoGio.ghi(k, p, "c" + i, canLam(goc, Noi.bac.bac(p), moiBac));
			CcXuongGiaCongTheoGio.ghi(k, p, "d" + i, 0);
		} else if (linh && k.tranGio(p, "nop", 1, tran) == 0) Chu.nhanh(p, "Giờ chơi này bảng đã trả đủ. Khế ước vẫn giữ, chơi thêm rồi lĩnh.", ChatFormatting.YELLOW);
		else if (linh || lam.equals("bo") && can > CcXuongGiaCongTheoGio.doc(k, p, "d" + i)) { // nút cũ không bỏ được khế ước đã xong
			HoSo.ghiChu(p, k.khoa("v" + i), ""); CcXuongGiaCongTheoGio.ghi(k, p, "c" + i, 0);
			if (linh) { p.giveExperienceLevels((int) CcXuongGiaCongTheoGio.doc(k, p, "p" + i)); k.qua(p, Json2.chu(v.getAsJsonObject("thuong"), "mon", ""), thuong(v.getAsJsonObject("thuong"), goc, can)); }
			lap(k, p, viec, Json2.chu(v, "ma", ""));
		}
	}
	private static void tien(KhungCoChe k, ServerPlayer p, List<JsonObject> viec, Set<String> dau) {
		for (int i = 0; i < 3; i++) {
			long can = CcXuongGiaCongTheoGio.doc(k, p, "c" + i), da = CcXuongGiaCongTheoGio.doc(k, p, "d" + i); // can = 0: chưa nhận
			JsonObject v = can > da ? theo(viec, HoSo.docChu(p, k.khoa("v" + i))) : null;
			if (v == null || !dau.contains(Json2.chu(v, "kieu", ""))) continue; CcXuongGiaCongTheoGio.ghi(k, p, "d" + i, da + 1);
			if (da + 1 >= can) Chu.chat(p, "Khế ước \"" + Json2.chu(v, "chu", "") + "\" đã xong. Mở Sổ Thắp Đêm lĩnh thưởng.", ChatFormatting.GREEN);
			else k.nhanh(p, "Khế ước " + Json2.chu(v, "chu", "") + ": " + (da + 1) + "/" + can, ChatFormatting.GRAY);
		}
	}
	/** Ô trống thì rút khế ước mới, ô đầu ưu tiên việc hợp vai; boQua là khế ước vừa rời bảng. */
	private static void lap(KhungCoChe k, ServerPlayer p, List<JsonObject> viec, String boQua) {
		for (int i = 0; i < 3; i++) {
			if (theo(viec, HoSo.docChu(p, k.khoa("v" + i))) != null) continue;
			Set<String> tranh = new HashSet<>(List.of(boQua)); for (int j = 0; j < 3; j++) tranh.add(HoSo.docChu(p, k.khoa("v" + j)));
			int chon = rut(viec, i == 0 ? Noi.vai.vai(p) : "", tranh, p.getRandom().nextDouble()); if (chon < 0) continue;
			HoSo.ghiChu(p, k.khoa("v" + i), Json2.chu(viec.get(chon), "ma", "")); CcXuongGiaCongTheoGio.ghi(k, p, "c" + i, 0);
		}
	}
	private static JsonObject theo(List<JsonObject> viec, String ma) { return viec.stream().filter(v -> ma.equals(Json2.chu(v, "ma", ""))).findFirst().orElse(null); }
	static int rut(List<JsonObject> viec, String vai, Set<String> tranh, double r) {
		List<Integer> con = java.util.stream.IntStream.range(0, viec.size()).filter(i -> !tranh.contains(Json2.chu(viec.get(i), "ma", ""))).boxed().toList();
		List<Integer> hop = con.stream().filter(i -> Json2.dsChu(viec.get(i), "vai").contains(vai)).toList(), ds = hop.isEmpty() ? con : hop;
		return ds.isEmpty() ? -1 : ds.get(Math.min(ds.size() - 1, (int) (r * ds.size())));
	}
	/** Những loại việc mà một con quái vừa hạ được tính vào. */
	static Set<String> dau(boolean tamXa, boolean dem, boolean nguy, boolean cao, double mau, double mauTo, String vung) {
		Set<String> ra = new HashSet<>(Set.of("quai"));
		if (tamXa) ra.add("xa"); if (dem) ra.add("dem"); if (nguy) ra.add("nguy");
		if (mau >= mauTo) ra.add("to"); if (vung.equals("long_dat")) ra.add("sau"); if (cao) ra.add("cao");
		return ra;
	}
	static int canLam(int goc, int bac, double moiBac) { return (int) Math.round(goc * (1 + Math.max(0, bac) * moiBac)); }
	/** Thưởng tăng cùng tỉ lệ với số việc phải làm. */
	static int thuong(JsonObject t, int canGoc, long canNhan) { return (int) Math.max(1, Math.round((double) Json2.nguyen(t, "so", 1) * canNhan / Math.max(1, canGoc))); }
}
