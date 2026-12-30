package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.*;

/** Chuỗi nhiệm vụ nhiều hồi: hạ quái qua nhiều vùng, có ngã rẽ; cuối mỗi nhánh được một thánh vật và một công thức làm được mãi. */
public final class CcChuoiNhiemVuNhieuHoi implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		JsonObject hoi = k.o.getAsJsonObject("hoi");
		int tran = k.nguyen("tran_ren", 3);
		k.haQuai((p, e, nguon) -> {
			if (!CcXuongGiaCongTheoGio.laDich(e) || !(e.level() instanceof ServerLevel w)) return;
			String nay = HoSo.docChu(p, k.khoa("hoi"));
			JsonObject h = hoi.getAsJsonObject(nay);
			if (h == null || !dungVung(Json2.chu(h, "vung", ""), Vung.cua(w, e.blockPosition()))) return;
			long da = CcXuongGiaCongTheoGio.doc(k, p, "dem"), can = Json2.nguyen(h, "can", 10);
			if (da >= can) return;
			CcXuongGiaCongTheoGio.ghi(k, p, "dem", da + 1);
			if (da + 1 < can) k.nhanh(p, Json2.chu(h, "ten", "") + ": " + (da + 1) + "/" + can, ChatFormatting.GRAY);
			else xongHoi(k, p, hoi, nay);
		});
		k.trang("minecraft:filled_map", (p, man) -> {
			man.them(Khoi.dong("Chuỗi việc của Khế Sử. Trọn một nhánh được một thánh vật và học một công thức riêng; đi lại từ đầu để lấy nhánh kia."));
			JsonObject h = hoi.getAsJsonObject(HoSo.docChu(p, k.khoa("hoi")));
			if (h == null) man.them(Khoi.the("Ngọn đèn cũ đang chờ người nhận việc.").nut("batdau", "Bắt đầu hồi đầu"));
			else {
				long da = CcXuongGiaCongTheoGio.doc(k, p, "dem"), can = Json2.nguyen(h, "can", 10);
				man.them(Khoi.dong(Json2.chu(h, "ten", "") + ". " + Json2.chu(h, "loi", "")).mau("gold")).them(Khoi.thanh(viec(h) + " " + da + "/" + can, (double) da / can));
				if (da >= can) for (String t : Json2.dsChu(h, "toi")) man.them(Khoi.the(Json2.chu(hoi.getAsJsonObject(t), "nut", t) + ". " + viec(hoi.getAsJsonObject(t))).nut("re:" + t, "Đi đường này"));
				man.them(Khoi.muc("Đổi ý thì bỏ tiến độ lượt này.").nut("batdau", "Đi lại từ đầu"));
			}
			for (String ma : hoi.keySet()) {
				JsonObject c = hoi.getAsJsonObject(ma), ct = c.getAsJsonObject("cong_thuc");
				if (ct == null || CcXuongGiaCongTheoGio.doc(k, p, "xong." + ma) == 0) continue;
				if (CcXuongGiaCongTheoGio.doc(k, p, "vat." + ma) == 0) man.them(Khoi.the("Thánh vật: " + Json2.chu(c.getAsJsonObject("vat"), "ten", "")).nut("vat:" + ma, "Nhận"));
				man.them(Khoi.the(Json2.chu(ct, "ten", "") + ": " + CcXuongGiaCongTheoGio.chu(ct.getAsJsonArray("gia")) + ", ra " + CcXuongGiaCongTheoGio.mot(ct.getAsJsonObject("duoc"))).nut("ren:" + ma, "Làm"));
			}
		}, (p, nut) -> {
			JsonObject h = hoi.getAsJsonObject(HoSo.docChu(p, k.khoa("hoi"))); // nút do người chơi gửi: kiểm lại điều kiện
			if (nut.equals("batdau")) sang(k, p, hoi, "mo");
			else if (nut.startsWith("re:") && h != null && CcXuongGiaCongTheoGio.doc(k, p, "dem") >= Json2.nguyen(h, "can", 10) && !tiep(h, nut.substring(3)).isEmpty()) sang(k, p, hoi, nut.substring(3));
			for (String ma : hoi.keySet()) {
				JsonObject c = hoi.getAsJsonObject(ma), ct = c.getAsJsonObject("cong_thuc");
				if (ct == null || CcXuongGiaCongTheoGio.doc(k, p, "xong." + ma) == 0) continue;
				if (nut.equals("vat:" + ma) && CcXuongGiaCongTheoGio.doc(k, p, "vat." + ma) == 0) trao(k, p, c.getAsJsonObject("vat"), "vat." + ma);
				if (!nut.equals("ren:" + ma)) continue;
				JsonObject duoc = ct.getAsJsonObject("duoc");
				if (!CcXuongGiaCongTheoGio.du(p, ct.getAsJsonArray("gia"))) Chu.nhanh(p, "Chưa đủ nguyên liệu cho công thức này.", ChatFormatting.RED);
				else if (k.tranGio(p, "ren", 1, tran) == 0) Chu.nhanh(p, "Giờ chơi này đã làm đủ " + tran + " lần.", ChatFormatting.YELLOW);
				else if (CcXuongGiaCongTheoGio.lay(p, ct.getAsJsonArray("gia"))) k.qua(p, Json2.chu(duoc, "mon", ""), Json2.nguyen(duoc, "so", 1));
			}
			k.moTrang(p);
		});
	}
	private static void xongHoi(KhungCoChe k, ServerPlayer p, JsonObject hoi, String nay) {
		List<String> toi = Json2.dsChu(hoi.getAsJsonObject(nay), "toi");
		if (toi.size() == 1) sang(k, p, hoi, toi.getFirst());
		else if (toi.size() > 1) Chu.chat(p, "Tới ngã rẽ. Mở Sổ Thắp Đêm để chọn đường.", ChatFormatting.GOLD);
		else {
			CcXuongGiaCongTheoGio.ghi(k, p, "xong." + nay, 1);
			HoSo.ghiChu(p, k.khoa("hoi"), "");
			Chu.chat(p, CcXuongGiaCongTheoGio.doc(k, p, "vat." + nay) == 0 ? "Trọn một nhánh. Thánh vật và công thức mới đang chờ trong Sổ Thắp Đêm." : "Trọn lại nhánh này. Thánh vật của nó bạn đã nhận rồi.", ChatFormatting.GOLD);
		}
	}
	private static void sang(KhungCoChe k, ServerPlayer p, JsonObject hoi, String ma) {
		JsonObject h = hoi.getAsJsonObject(ma);
		HoSo.ghiChu(p, k.khoa("hoi"), ma);
		CcXuongGiaCongTheoGio.ghi(k, p, "dem", 0);
		Chu.chat(p, Json2.chu(h, "ten", "") + ". " + Json2.chu(h, "loi", "") + " " + viec(h) + ".", ChatFormatting.AQUA);
	}
	private static void trao(KhungCoChe k, ServerPlayer p, JsonObject v, String duoi) {
		var mon = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(Json2.chu(v, "mon", "")));
		var vat = new net.minecraft.world.item.ItemStack(mon);
		vat.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Chu.hien(Json2.chu(v, "ten", ""), ChatFormatting.GOLD));
		if (p.getInventory().add(vat)) CcXuongGiaCongTheoGio.ghi(k, p, duoi, 1);
		else Chu.nhanh(p, "Túi đầy. Dọn một ô rồi nhận lại.", ChatFormatting.YELLOW);
	}
	private static String viec(JsonObject h) {
		String vung = Json2.chu(h, "vung", "");
		return "Hạ " + Json2.nguyen(h, "can", 10) + " quái thù địch" + (vung.isEmpty() ? "" : " ở vùng " + Vung.ten(vung));
	}
	static boolean dungVung(String can, String vung) { return can.isEmpty() || can.equals(vung); }
	static String tiep(JsonObject h, String chon) { return Json2.dsChu(h, "toi").contains(chon) ? chon : ""; }
}
