package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;

/** Phòng sưu tập: bày cổ vật và phần boss lên kệ (shelf) quanh nhà; bộ đủ món khác nhau kể một chuyện và cộng điểm phòng. */
public final class CcPhongSuuTap implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int ban = k.nguyen("ban_kinh", 4), thuong = k.nguyen("thuong", 30), hoi = k.nguyen("hoi_xet", 60);
		JsonObject bo = k.o.getAsJsonObject("so").getAsJsonObject("bo");
		if (bo == null) return;
		k.trang("minecraft:oak_shelf", (p, man) -> {
			man.them(Khoi.dong("Đặt cổ vật và phần boss lên kệ gỗ, đứng cách kệ không quá " + ban + " khối rồi bấm Xét kệ. Mỗi bộ đủ món khác nhau kể một chuyện."));
			man.them(Khoi.the("Điểm phòng sưu tập: " + HoSo.docSo(p, k.khoa("diem"))).mau("gold"));
			Map<String, Integer> xem = k.nho(p, "xem", HashMap::new);
			bo.keySet().forEach(ma -> {
				JsonObject b = bo.getAsJsonObject(ma);
				int can = Json2.nguyen(b, "can", 3);
				boolean xong = HoSo.docSo(p, k.khoa("bo." + ma)) > 0;
				int co = xong ? can : Math.min(can, xem.getOrDefault(ma, 0));
				man.them(Khoi.thanh(Json2.chu(b, "ten", ma) + " " + co + "/" + can, (double) co / can).mau(xong ? "gold" : "gray"));
				man.them(Khoi.muc(xong ? Json2.chu(b, "chuyen", "") : Json2.chu(b, "goi_y", "")));
			});
			man.nut("xet", "Xét kệ quanh đây");
		}, (p, nut) -> {
			if (nut.equals("xet") && p.isAlive() && !p.isSpectator() && !Guc.dangGuc(p)) {
				if (k.hoi(p, "xet", hoi)) xet(k, p, bo, ban, thuong);
				else Chu.nhanh(p, "Vừa xét xong, chờ vài giây rồi bấm lại.", ChatFormatting.YELLOW);
			}
			k.moTrang(p);
		});
	}

	private static void xet(KhungCoChe k, ServerPlayer p, JsonObject bo, int ban, int thuong) {
		Set<String> thay = new HashSet<>();
		BlockPos o = p.blockPosition();
		for (BlockPos q : BlockPos.betweenClosed(o.offset(-ban, -2, -ban), o.offset(ban, 3, ban)))
			if (p.level().getBlockEntity(q) instanceof ShelfBlockEntity ke) for (ItemStack s : ke.getItems()) if (!s.isEmpty()) thay.add(khoa(s));
		Map<String, Integer> xem = k.nho(p, "xem", HashMap::new);
		int moi = 0;
		for (String ma : bo.keySet()) {
			JsonObject b = bo.getAsJsonObject(ma);
			int co = khop(thay, new HashSet<>(Json2.dsChu(b, "mon")), Json2.co(b, "boss", false));
			xem.put(ma, co);
			if (co < Json2.nguyen(b, "can", 3) || HoSo.docSo(p, k.khoa("bo." + ma)) > 0) continue;
			HoSo.ghiSo(p, k.khoa("bo." + ma), 1); // ghi trước khi trao: không bao giờ trao hai lần
			HoSo.congSo(p, k.khoa("diem"), Json2.nguyen(b, "diem", 5));
			Chu.chat(p, "Kệ đủ bộ " + Json2.chu(b, "ten", ma) + ". " + Json2.chu(b, "chuyen", ""), ChatFormatting.GOLD);
			k.qua(p, "nl:tro_canh", thuong);
			moi++;
		}
		if (moi == 0) Chu.nhanh(p, thay.isEmpty() ? "Quanh đây chưa có kệ nào bày đồ." : "Chưa thêm bộ nào đủ, xem số đếm trong trang.", ChatFormatting.YELLOW);
	}

	/** Khoá nhận diện một món: phần boss mang đầu "boss:", đồ thường là mã vật phẩm. */
	private static String khoa(ItemStack s) {
		CustomData cu = s.get(DataComponents.CUSTOM_DATA);
		String boss = cu == null ? "" : cu.copyTag().getStringOr("dq_boss", "");
		if (!boss.isEmpty()) return "boss:" + boss;
		String ma = Mon2.ma(s);
		JsonObject d = ma.isEmpty() ? null : Mon2.duLieu(ma);
		if (d != null && d.get("nguon") instanceof JsonObject n && n.has("boss")) return "boss:" + ma;
		return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
	}

	/** Số món khác nhau trên kệ thuộc bộ; bộ boss thì tính cả mọi món mang đầu "boss:". */
	static int khop(Set<String> thay, Set<String> mon, boolean boss) {
		return (int) thay.stream().filter(x -> mon.contains(x) || boss && x.startsWith("boss:")).count();
	}
}
