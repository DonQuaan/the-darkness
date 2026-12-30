package dq2coche;

import com.google.gson.*;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;

/** Đơn đặt hàng: đặt thêm món giống món đang cầm, thù lao gửi trước vào sổ; bạn giao từng phần lúc rảnh và lĩnh phần thưởng tương ứng. */
public final class CcDonDatHangGiuaBan implements CoChe {
	private record Don(String chu, String ten, String mon, int can, int da, int thuong) {}

	@Override
	public void mo(KhungCoChe k) {
		int toiDa = k.nguyen("toi_da_don", 3), datGio = k.nguyen("dat_gio", 8), thuongToiDa = k.nguyen("thuong_toi_da", 256);
		k.vao(p -> {
			long cho = don(k).size() - CcGiaThuMuaTheoCung.cuaAi(don(k), p.getStringUUID());
			if (cho > 0) Chu.chat(p, "Có " + cho + " đơn đặt hàng của bạn bè đang chờ giao, xem trong Sổ Thắp Đêm.", ChatFormatting.AQUA);
		});
		k.trang("minecraft:writable_book", (p, man) -> ve(k, p, man, toiDa), (p, nut) -> {
			if (Guc.dangGuc(p)) return;
			int[] dat = k.nho(p, "dat", () -> new int[] {16, 4});
			switch (nut) {
				case "s:-16", "s:-1", "s:1", "s:16" -> dat[0] = CcGiaThuMuaTheoCung.chinhSo(dat[0], Integer.parseInt(nut.substring(2)), 576);
				case "w:-8", "w:-1", "w:1", "w:8" -> dat[1] = CcGiaThuMuaTheoCung.chinhSo(dat[1], Integer.parseInt(nut.substring(2)), thuongToiDa);
				case "dat" -> datDon(k, p, dat[0], dat[1], toiDa, datGio);
				case "tiep" -> { int[] tu = k.nho(p, "trang", () -> new int[1]); tu[0] = CcGiaThuMuaTheoCung.trangSau(tu[0], 21, don(k).size()); }
				default -> xuLy(k, p, nut.substring(nut.indexOf(':') + 1), nut.startsWith("huy:"));
			}
			k.moTrang(p);
		});
	}

	private static void ve(KhungCoChe k, ServerPlayer p, Man man, int toiDa) {
		int[] dat = k.nho(p, "dat", () -> new int[] {16, 4});
		man.them(Khoi.dong("Cầm mẫu món cần rồi đặt " + dat[0] + " cái, thưởng " + dat[1] + " ngọc lục bảo. Tối đa " + toiDa + " đơn cùng lúc."));
		man.them(Khoi.the("Số lượng cần: " + dat[0]).nut("s:-16", "-16").nut("s:-1", "-1").nut("s:1", "+1").nut("s:16", "+16"));
		man.them(Khoi.the("Thù lao: " + dat[1] + " ngọc").nut("w:-8", "-8").nut("w:-1", "-1").nut("w:1", "+1").nut("w:8", "+8").nut("dat", "Đặt đơn"));
		if (don(k).size() > 21) man.them(Khoi.the("Còn đơn khác").nut("tiep", "Xem tiếp"));
		for (String id : CcGiaThuMuaTheoCung.xep(don(k), p.getStringUUID(), k.nho(p, "trang", () -> new int[1])[0], 21)) {
			JsonObject d = don(k).getAsJsonObject(id); String mon = Json2.chu(d, "mon", "");
			int can = Json2.nguyen(d, "can", 1), da = Json2.nguyen(d, "da", 0);
			boolean minh = Json2.chu(d, "chu", "").equals(p.getStringUUID());
			man.them(Khoi.muc(Json2.chu(d, "ten", "?") + " cần " + (can - da) + " x " + Mon2.ten(new ItemStack(CcGiaThuMuaTheoCung.mon(mon)))
				+ ", thưởng còn " + traPhan(Json2.nguyen(d, "thuong", 0), can, da, can - da) + " ngọc").mon(mon).nut((minh ? "huy:" : "giao:") + id, minh ? "Huỷ đơn" : "Giao hàng"));
		}
	}

	private static void datDon(KhungCoChe k, ServerPlayer p, int so, int thuong, int toiDa, int datGio) {
		ItemStack tay = p.getMainHandItem();
		if (tay.isEmpty() || tay.is(Items.EMERALD) || !ItemStack.isSameItemSameComponents(tay, new ItemStack(tay.getItem())) || CcGiaThuMuaTheoCung.cuaAi(don(k), p.getStringUUID()) >= toiDa
			|| CcGiaThuMuaTheoCung.dem(p, Items.EMERALD) < thuong || k.tranGio(p, "dat", 1, datGio) == 0) {
			k.nhanh(p, "Chưa đặt được: cầm một món thường làm mẫu, đủ ngọc thù lao và còn suất đơn.", ChatFormatting.YELLOW); return;
		}
		CcGiaThuMuaTheoCung.rut(p, Items.EMERALD, thuong);
		int can = Math.min(so, tay.getMaxStackSize() * 9); // quà tới người đặt cần đủ ô trống, nên mỗi đơn tối đa 9 chồng
		don(k).add(CcGiaThuMuaTheoCung.soMoi(k), new Gson().toJsonTree(new Don(p.getStringUUID(), p.getGameProfile().name(), BuiltInRegistries.ITEM.getKey(tay.getItem()).toString(),
			can, 0, thuong))); k.ghi();
		if (can < so) k.nhanh(p, "Món này mỗi đơn tối đa " + can + " cái, đơn của bạn ghi " + can + " cái.", ChatFormatting.YELLOW);
	}

	private static void xuLy(KhungCoChe k, ServerPlayer p, String id, boolean huy) {
		JsonObject d = don(k).getAsJsonObject(id);
		if (d == null || huy != Json2.chu(d, "chu", "").equals(p.getStringUUID())) return;
		String mon = Json2.chu(d, "mon", "");
		int can = Json2.nguyen(d, "can", 1), da = Json2.nguyen(d, "da", 0), thuong = Json2.nguyen(d, "thuong", 0);
		if (huy) { don(k).remove(id); k.ghi();
			k.qua(p, "minecraft:emerald", traPhan(thuong, can, da, can - da));
			return;
		}
		int them = Math.min(can - da, CcGiaThuMuaTheoCung.dem(p, CcGiaThuMuaTheoCung.mon(mon))), tra = traPhan(thuong, can, da, them);
		if (tra == 0) {
			k.nhanh(p, them == 0 ? "Trong túi chưa có món này loại thường (chưa đặt tên, chưa phù phép, chưa hao mòn)." : "Cần giao nhiều hơn trong một lượt mới đủ một ngọc thưởng.", ChatFormatting.YELLOW);
			return;
		}
		CcGiaThuMuaTheoCung.rut(p, CcGiaThuMuaTheoCung.mon(mon), them);
		if (da + them >= can) don(k).remove(id); else d.addProperty("da", da + them);
		k.ghi();
		Qua2.trao(p.level().getServer(), UUID.fromString(Json2.chu(d, "chu", "")), mon, 1, them, k.ten());
		k.qua(p, "minecraft:emerald", tra);
	}

	private static JsonObject don(KhungCoChe k) { return CcGiaThuMuaTheoCung.muc(k, "don"); }
	/** Thưởng cho lượt giao them món, sau da món: chia theo phần, cộng mọi lượt đúng bằng thuong. */
	static int traPhan(int thuong, int can, int da, int them) { return (int) ((long) thuong * (da + them) / can - (long) thuong * da / can); }
}
