package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.*;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;

/**
 * Đối chiếu cổ vật: cầm cổ vật bấm vào bàn làm cung (bàn giám định) để biết thật hay bản phỏng, chuyện của nó và nó dùng vào đâu.
 * Kết quả đóng dấu lên đúng món ấy nên không giám định lại được. Bảng cổ vật ở "so.co_vat": mã món -> [chuyện, công dụng].
 */
public final class CcDoiChieuCoVat implements CoChe {
	private static final String DAU = "cc127";

	@Override
	public void mo(KhungCoChe k) {
		JsonObject bang = k.o.getAsJsonObject("so").getAsJsonObject("co_vat");
		if (bang == null) return;
		k.dungKhoi((p, tay, o) -> {
			if (tay != InteractionHand.MAIN_HAND || Guc.dangGuc(p) || !p.level().getBlockState(o.getBlockPos()).is(Blocks.FLETCHING_TABLE)) return InteractionResult.PASS;
			ItemStack s = p.getMainHandItem();
			String ma = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
			if (s.isEmpty() || !bang.has(ma)) return InteractionResult.PASS;
			CustomData cu = s.get(DataComponents.CUSTOM_DATA);
			// món đã mang dữ liệu của hệ khác (đồ 2.0, báu vật boss dùng chung món gốc) không phải cổ vật nhặt được
			if (cu != null && !cu.copyTag().contains(DAU)) return InteractionResult.PASS;
			// client vẫn gửi tiếp lệnh dùng món sau khi bấm bàn; đặt hồi để sừng dê không bị thổi theo
			if (s.is(Items.GOAT_HORN)) p.getCooldowns().addCooldown(s, 20);
			if (cu == null) dinh(k, p, s, ma, bang.getAsJsonArray(ma));
			else if (k.hoi(p, "xem", 40)) doc(p, Mon2.ten(s), bang.getAsJsonArray(ma), cu.copyTag().getBooleanOr(DAU, false));
			return InteractionResult.SUCCESS;
		});
		k.trang("minecraft:fletching_table", (p, man) -> ve(k, p, man, bang), (p, nut) -> {});
	}

	private static void dinh(KhungCoChe k, ServerPlayer p, ItemStack s, String ma, JsonArray muc) {
		if (!k.hoi(p, "dinh", 20)) return;
		long phong = HoSo.docSo(p, k.khoa("phong"));
		boolean that = Mon2.trung(p.getRandom().nextDouble(), k.so("ti_le_that", 0.75), phong, k.nguyen("chac_that", 3));
		HoSo.ghiSo(p, k.khoa("phong"), that ? 0 : phong + 1);
		ItemStack mot = s.split(1);
		CustomData.update(DataComponents.CUSTOM_DATA, mot, t -> t.putBoolean(DAU, that));
		List<Component> dong = new ArrayList<>(mot.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
		if (dong.size() < ItemLore.MAX_LINES) dong.add(Chu.hien(that ? "Đã giám định: cổ vật thật" : "Đã giám định: bản phỏng chế", that ? ChatFormatting.GOLD : ChatFormatting.GRAY));
		mot.set(DataComponents.LORE, new ItemLore(dong));
		if (s.isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, mot);
		else if (!p.getInventory().add(mot)) p.spawnAtLocation(p.level(), mot);
		p.level().playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN.value(), SoundSource.BLOCKS, 1, that ? 1.2f : 0.7f);
		doc(p, Mon2.ten(mot), muc, that);
		if (!that) return;
		String biet = khoaBiet(k, ma);
		boolean moi = HoSo.docSo(p, biet) == 0;
		HoSo.ghiSo(p, biet, 1);
		if (k.tranGio(p, "thuong", 1, k.nguyen("tran_gio", 10)) > 0) k.qua(p, "nl:tro_canh", thuong(moi, k.nguyen("thuong_moi", 12), k.nguyen("thuong_cu", 2)));
		else Chu.chat(p, "Giờ chơi này bạn đã nhận đủ thưởng giám định, món này chỉ được ghi vào sổ.", ChatFormatting.GRAY);
	}

	private static void doc(ServerPlayer p, String ten, JsonArray muc, boolean that) {
		if (!that) {
			Chu.chat(p, ten + " này là bản phỏng chế đời sau. Dùng vẫn được, nhưng không có chuyện gì để kể.", ChatFormatting.GRAY);
			return;
		}
		Chu.chat(p, ten + " là đồ thật. " + muc.get(0).getAsString(), ChatFormatting.GOLD);
		Chu.chat(p, "Dùng được vào: " + muc.get(1).getAsString(), ChatFormatting.YELLOW);
	}

	private static void ve(KhungCoChe k, ServerPlayer p, Man man, JsonObject bang) {
		List<String> biet = bang.keySet().stream().filter(ma -> HoSo.docSo(p, khoaBiet(k, ma)) > 0).toList();
		man.them(Khoi.dong("Nhặt mảnh gốm, mảnh đĩa nhạc, vỏ ốc và các cổ vật khác, cầm trên tay rồi bấm chuột phải vào bàn làm cung. Đồ thật cho Tro Canh, loại chưa biết cho nhiều hơn."));
		man.them(Khoi.thanh("Đã đối chiếu " + biet.size() + " trên " + bang.size() + " loại", bang.size() == 0 ? 0 : (double) biet.size() / bang.size()).mau("gold"));
		Set<String> daGhi = new HashSet<>(); // các mảnh gốm chung một công dụng: ghi ở mảnh đầu là đủ
		for (String ma : biet) {
			String dung = bang.getAsJsonArray(ma).get(1).getAsString();
			man.them(Khoi.muc(bang.getAsJsonArray(ma).get(0).getAsString() + (daGhi.add(dung) ? " Dùng vào: " + dung : "")).mon("minecraft:" + ma));
		}
	}

	private static String khoaBiet(KhungCoChe k, String ma) { return Mon2.khoa(k.khoa("biet." + ma)); }

	/** Tro Canh cho một lần giám định ra đồ thật: loại mới được nhiều hơn loại đã biết. */
	static int thuong(boolean loaiMoi, int moi, int cu) { return loaiMoi ? moi : cu; }
}
