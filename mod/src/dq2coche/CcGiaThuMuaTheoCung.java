package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;

/** Quầy thu mua: bán theo lô lấy ngọc lục bảo, món bán tràn thì giá tụt (chung cả thế giới), mỗi sáng hồi lại. Kèm đồ nghề chung của nhóm giao thương. */
public final class CcGiaThuMuaTheoCung implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		List<JsonObject> hang = Json2.ds(k.o.getAsJsonObject("so"), "hang");
		int nac = k.nguyen("lo_moi_nac", 2), san = k.nguyen("gia_san", 1), ngay = k.nguyen("hoi_ngay", 4), tran = k.nguyen("tran_gio", 48);
		k.ngayMoi((s, n) -> {
			JsonObject da = muc(k, "da");
			for (String m : List.copyOf(da.keySet())) da.addProperty(m, hoi(Json2.nguyen(da, m, 0), ngay));
			k.ghi();
		});
		k.trang("minecraft:emerald", (p, man) -> {
			man.them(Khoi.dong("Bán tràn một món thì giá món ấy tụt, mỗi sáng hồi " + ngay + " lô. Mỗi giờ chơi quầy trả bạn tối đa " + tran + " ngọc lục bảo."));
			for (int i = 0; i < hang.size() && i < 24; i++) {
				JsonObject h = hang.get(i);
				String id = Json2.chu(h, "mon", "");
				int lo = Json2.nguyen(h, "lo", 64), ban = Json2.nguyen(muc(k, "da"), id, 0);
				man.them(Khoi.muc(Json2.chu(h, "ten", id) + ": " + lo + " cái được " + gia(Json2.nguyen(h, "gia", 1), ban, nac, san) + " ngọc (đã thu " + ban + " lô, bạn có "
					+ dem(p, mon(id)) + ")").mon(id).nut("b:" + i, "Bán một lô"));
			}
		}, (p, nut) -> {
			for (int i = 0; i < hang.size() && !Guc.dangGuc(p); i++) if (nut.equals("b:" + i)) ban(k, p, hang.get(i), nac, san, tran);
			k.moTrang(p);
		});
	}

	private static void ban(KhungCoChe k, ServerPlayer p, JsonObject h, int nac, int san, int tran) {
		String id = Json2.chu(h, "mon", ""), ten = Json2.chu(h, "ten", id);
		int lo = Json2.nguyen(h, "lo", 64), ban = Json2.nguyen(muc(k, "da"), id, 0);
		if (dem(p, mon(id)) < lo) {
			k.nhanh(p, "Chưa đủ " + lo + " " + ten + " trong túi.", ChatFormatting.YELLOW);
			return;
		}
		int gia = gia(Json2.nguyen(h, "gia", 1), ban, nac, san), tra = k.tranGio(p, "ban", gia, tran);
		if (tra == 0) {
			k.nhanh(p, "Quầy đã hết ngọc cho bạn trong giờ chơi này, hàng vẫn ở trong túi.", ChatFormatting.YELLOW);
			return;
		}
		int lay = soMon(lo, tra, gia); // trần giờ còn ít hơn giá lô thì chỉ thu phần ứng với số ngọc trả được
		if (lay < lo) k.nhanh(p, "Trần giờ này chỉ còn " + tra + " ngọc nên quầy chỉ thu " + lay + " " + ten + ".", ChatFormatting.YELLOW);
		rut(p, mon(id), lay); muc(k, "da").addProperty(id, ban + 1);
		k.ghi();
		k.qua(p, "minecraft:emerald", tra);
	}

	/** Giá một lô: cứ nac lô đã thu thì bớt một ngọc, không xuống dưới san. */
	static int gia(int goc, int daBan, int nac, int san) { return Math.max(san, goc - daBan / Math.max(1, nac)); }
	/** Số lô còn tính sau một sáng hồi. */
	static int hoi(int daBan, int moiNgay) { return Math.max(0, daBan - moiNgay); }
	static Item mon(String id) { return BuiltInRegistries.ITEM.getValue(Identifier.parse(id)); }
	/** Đếm món nguyên bản (không tên riêng, không phù phép, không hao mòn) trong 36 ô túi. */
	static int dem(ServerPlayer p, Item m) {
		ItemStack mau = new ItemStack(m);
		return p.getInventory().getNonEquipmentItems().stream().filter(s -> ItemStack.isSameItemSameComponents(s, mau)).mapToInt(ItemStack::getCount).sum();
	}
	/** Lấy đúng so món nguyên bản khỏi túi; bên gọi đã đếm đủ. */
	static void rut(ServerPlayer p, Item m, int so) {
		ItemStack mau = new ItemStack(m);
		for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
			if (so <= 0 || !ItemStack.isSameItemSameComponents(s, mau)) continue;
			int lay = Math.min(so, s.getCount());
			s.shrink(lay);
			so -= lay;
		}
	}
	/** Mục con của sổ cơ chế, tạo khi chưa có. */
	static JsonObject muc(KhungCoChe k, String ten) { if (!k.soTheGioi().has(ten)) k.soTheGioi().add(ten, new JsonObject()); return k.soTheGioi().getAsJsonObject(ten); }
	static String soMoi(KhungCoChe k) { int stt = Json2.nguyen(k.soTheGioi(), "stt", 0) + 1; k.soTheGioi().addProperty("stt", stt); return "" + stt; }
	static int cuaAi(JsonObject so, String ai) { return (int) so.entrySet().stream().filter(e -> Json2.chu(e.getValue().getAsJsonObject(), "chu", "").equals(ai)).count(); }
	static int chinhSo(int so, int buoc, int toiDa) { return Math.max(1, Math.min(toiDa, so + buoc)); }
	/** Một trang mã từ mục tu (quá cuối thì về đầu): của người xem trước (để luôn gỡ được), rồi cũ tới mới, tối đa moi mục. */
	static List<String> xep(JsonObject so, String ai, int tu, int moi) {
		return so.keySet().stream().sorted(Comparator.comparing(id -> !Json2.chu(so.getAsJsonObject(id), "chu", "").equals(ai))).skip(tu < so.size() ? tu : 0).limit(moi).toList();
	}
	static int trangSau(int tu, int moi, int tong) { return tu + moi < tong ? tu + moi : 0; } // hết trang cuối thì quay về đầu
	static int soMon(int lo, int tra, int gia) { return (int) Math.ceilDiv((long) lo * tra, gia); } // số món ứng với tra ngọc trong lô giá gia
}
